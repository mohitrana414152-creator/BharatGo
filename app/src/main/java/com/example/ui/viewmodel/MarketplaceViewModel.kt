package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.catalog.MarketplaceModule
import com.example.core.catalog.UserRole
import com.example.core.localization.AppLanguage
import com.example.core.location.DeviceLocationHelper
import com.example.core.location.IndiaLocationDirectory
import com.example.core.location.IndiaLocationNode
import com.example.core.location.OsmLivePlace
import com.example.core.location.RealOsmPlacesService
import com.example.core.location.SearchRadius
import com.example.core.notifications.AppNotificationManager
import com.example.data.ai.AiAssistantResponse
import com.example.data.ai.GeminiMarketplaceAiRepository
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.*
import com.example.data.preferences.UserPreferencesStore
import com.example.data.preferences.UserSettingsState
import com.example.data.repository.MarketplaceRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ListingWithDistance(
    val listing: ListingEntity,
    val distanceKm: Double
)

data class MarketplaceUiState(
    val settings: UserSettingsState = UserSettingsState(),
    val userProfile: UserProfileEntity = UserProfileEntity(),
    val activeRole: UserRole = UserRole.CUSTOMER,
    val selectedModuleFilter: MarketplaceModule? = null,
    val selectedSubcategoryFilter: String? = null,
    val searchQuery: String = "",
    val maxPriceFilter: Double? = null,
    val codOnlyFilter: Boolean = false,
    val allListings: List<ListingEntity> = emptyList(),
    val filteredListings: List<ListingWithDistance> = emptyList(),
    val bookings: List<BookingOrderEntity> = emptyList(),
    val cartItems: List<CartItemEntity> = emptyList(),
    val wishlistIds: Set<Long> = emptySet(),
    val allChats: List<ChatMessageEntity> = emptyList(),
    val allReviews: List<ReviewEntity> = emptyList(),
    val commissionRules: List<CommissionRuleEntity> = emptyList(),
    val disputes: List<DisputeTicketEntity> = emptyList(),
    val auditLogs: List<AdminAuditLogEntity> = emptyList(),
    val aiResponse: AiAssistantResponse? = null,
    val isAiSearching: Boolean = false,
    val isDetectingGps: Boolean = false,
    val bannerMessage: String? = null,
    val liveOsmPlaces: List<OsmLivePlace> = emptyList(),
    val isLoadingOsmPlaces: Boolean = false,
    val osmPlacesError: String? = null
)

private data class MapAndStatusState(
    val isDetectingGps: Boolean,
    val bannerMessage: String?,
    val liveOsmPlaces: List<OsmLivePlace>,
    val isLoadingOsmPlaces: Boolean,
    val osmPlacesError: String?
)

private data class FilterInputs(
    val settings: UserSettingsState,
    val listings: List<ListingEntity>,
    val module: MarketplaceModule?,
    val subcategory: String?,
    val query: String,
    val maxPrice: Double?,
    val codOnly: Boolean
)

class MarketplaceViewModel(
    private val repository: MarketplaceRepository,
    private val prefsStore: UserPreferencesStore,
    private val currentUserId: String = "",
    private val firestoreSync: FirestoreSyncRepository? = null
) : ViewModel() {

    private val aiRepository = GeminiMarketplaceAiRepository()

    init {
        if (currentUserId.isNotBlank() && firestoreSync != null) {
            startCloudObservers(firestoreSync)
        }
        viewModelScope.launch {
            repository.clearLegacySampleRecordsIfPresent()
            val settings = prefsStore.settingsFlow.firstOrNull()
            val startLoc = settings?.selectedLocation ?: IndiaLocationDirectory.defaultLocation()
            loadNearbyOsmPlaces(startLoc.latitude, startLoc.longitude, forceRefresh = false)
            if (settings != null && (settings.quickUserName.isNotBlank() || settings.maskedMobile.isNotBlank())) {
                val local = repository.userProfile.firstOrNull() ?: UserProfileEntity()
                val shouldUpdateName = settings.quickUserName.isNotBlank() &&
                    local.displayName in listOf("Guest Member", "स्थानीय उपयोगकर्ता", "")
                val maskedNote = if (settings.maskedMobile.isNotBlank() && !local.kycReferenceNote.contains("••••••")) {
                    "Mob (Private): ${settings.maskedMobile}"
                } else local.kycReferenceNote
                if (shouldUpdateName || maskedNote != local.kycReferenceNote) {
                    repository.updateProfile(
                        local.copy(
                            displayName = if (shouldUpdateName) settings.quickUserName else local.displayName,
                            kycReferenceNote = maskedNote
                        )
                    )
                }
            }
        }
    }

    private fun startCloudObservers(sync: FirestoreSyncRepository) {
        viewModelScope.launch {
            sync.observeUserProfile()
                .catch { e ->
                    val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && e is CancellationException) throw e
                    Log.w("BharatGoVM", "User profile sync stopped: ${e.message}")
                }
                .collect { remote ->
                    val local = repository.userProfile.firstOrNull() ?: UserProfileEntity()
                    if (remote != null) {
                        val merged = local.copy(
                            displayName = remote.displayName.ifBlank { local.displayName },
                            activeRoleIdsCsv = remote.activeRoleIdsCsv.ifBlank { local.activeRoleIdsCsv },
                            preferredCity = remote.preferredCity.ifBlank { local.preferredCity },
                            preferredState = remote.preferredState.ifBlank { local.preferredState },
                            preferredPinCode = remote.preferredPinCode.ifBlank { local.preferredPinCode },
                            addressLine = remote.addressLine.ifBlank { local.addressLine },
                            kycReferenceNote = remote.kycReferenceNote.ifBlank { local.kycReferenceNote },
                            bankAccountMasked = remote.bankAccountMasked.ifBlank { local.bankAccountMasked }
                        )
                        repository.updateProfile(merged)
                    } else {
                        val googleName = Firebase.auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                        val initial = if (googleName != null && local.displayName in listOf("Guest Member", "स्थानीय उपयोगकर्ता", "")) {
                            local.copy(displayName = googleName)
                        } else local
                        repository.updateProfile(initial)
                        sync.upsertUserProfile(initial)
                    }
                }
        }

        viewModelScope.launch {
            sync.observeActiveListings()
                .catch { e ->
                    val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && e is CancellationException) throw e
                    Log.w("BharatGoVM", "Listings sync stopped: ${e.message}")
                }
                .collect { remoteListings ->
                    repository.syncCloudListingsToLocal(remoteListings)
                }
        }

        viewModelScope.launch {
            combine(
                sync.observeCustomerBookings(),
                sync.observeProviderBookings()
            ) { cust, prov ->
                (cust + prov).distinctBy { it.id }
            }
                .catch { e ->
                    val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && e is CancellationException) throw e
                    Log.w("BharatGoVM", "Bookings sync stopped: ${e.message}")
                }
                .collect { remoteBookings ->
                    repository.syncCloudBookingsToLocal(remoteBookings)
                }
        }
    }

    private val activeRoleFlow = MutableStateFlow(UserRole.CUSTOMER)
    private val selectedModuleFlow = MutableStateFlow<MarketplaceModule?>(null)
    private val selectedSubcategoryFlow = MutableStateFlow<String?>(null)
    private val searchQueryFlow = MutableStateFlow("")
    private val maxPriceFlow = MutableStateFlow<Double?>(null)
    private val codOnlyFlow = MutableStateFlow(false)
    private val aiResponseFlow = MutableStateFlow<AiAssistantResponse?>(null)
    private val isAiSearchingFlow = MutableStateFlow(false)
    private val isDetectingGpsFlow = MutableStateFlow(false)
    private val bannerMessageFlow = MutableStateFlow<String?>(null)
    private val liveOsmPlacesFlow = MutableStateFlow<List<OsmLivePlace>>(emptyList())
    private val isLoadingOsmPlacesFlow = MutableStateFlow(false)
    private val osmPlacesErrorFlow = MutableStateFlow<String?>(null)

    private val filterInputsFlow = combine(
        prefsStore.settingsFlow,
        repository.activeListings,
        selectedModuleFlow,
        selectedSubcategoryFlow,
        searchQueryFlow
    ) { settings, listings, module, subcat, query ->
        FilterInputs(settings, listings, module, subcat, query, null, false)
    }.combine(maxPriceFlow) { acc, maxP ->
        acc.copy(maxPrice = maxP)
    }.combine(codOnlyFlow) { acc, cod ->
        acc.copy(codOnly = cod)
    }

    private val filteredListingsFlow: Flow<List<ListingWithDistance>> = filterInputsFlow.map { input ->
        val loc = input.settings.selectedLocation
        val radius = input.settings.searchRadius
        val q = input.query.trim().lowercase()

        input.listings
            .filter { it.ownerName !in input.settings.blockedOwners }
            .map { listing ->
                val dist = IndiaLocationDirectory.haversineKm(
                    loc.latitude, loc.longitude,
                    listing.latitude, listing.longitude
                )
                ListingWithDistance(listing, dist)
            }
            .filter { (listing, dist) ->
                val locationMatches = when (radius) {
                    SearchRadius.INDIA -> true
                    SearchRadius.STATE -> listing.stateOrUt.equals(loc.stateOrUt, ignoreCase = true)
                    SearchRadius.DISTRICT -> listing.district.equals(loc.district, ignoreCase = true)
                    else -> dist <= (radius.km ?: 50.0)
                }
                val moduleMatches = input.module == null || listing.moduleId == input.module.id
                val subMatches = input.subcategory == null || listing.subcategory.equals(input.subcategory, ignoreCase = true)
                val priceMatches = input.maxPrice == null || listing.priceInr <= input.maxPrice
                val codMatches = !input.codOnly || listing.codEligible
                val queryMatches = q.isEmpty() ||
                    listing.title.lowercase().contains(q) ||
                    listing.description.lowercase().contains(q) ||
                    listing.subcategory.lowercase().contains(q) ||
                    listing.cityOrVillage.lowercase().contains(q) ||
                    listing.district.lowercase().contains(q) ||
                    listing.pinCode.contains(q) ||
                    listing.ownerName.lowercase().contains(q)

                locationMatches && moduleMatches && subMatches && priceMatches && codMatches && queryMatches
            }
            .sortedBy { it.distanceKm }
    }

    private val coreDataFlow = combine(
        prefsStore.settingsFlow,
        repository.userProfile,
        repository.allListings,
        filteredListingsFlow,
        repository.allBookings
    ) { settings, profile, allListings, filtered, bookings ->
        MarketplaceUiState(
            settings = settings,
            userProfile = profile ?: UserProfileEntity(),
            allListings = allListings,
            filteredListings = filtered,
            bookings = bookings
        )
    }

    private val secondaryDataFlow = combine(
        repository.cartItems,
        repository.wishlist,
        repository.allChats,
        repository.allReviews,
        repository.commissionRules
    ) { cart, wish, chats, reviews, rules ->
        listOf(cart, wish, chats, reviews, rules)
    }

    private val adminAndUiFlow = combine(
        repository.disputes,
        repository.auditLogs,
        activeRoleFlow,
        selectedModuleFlow,
        selectedSubcategoryFlow
    ) { disputes, logs, role, mod, sub ->
        listOf(disputes, logs, role, mod, sub)
    }

    private val transientFlow = combine(
        searchQueryFlow,
        maxPriceFlow,
        codOnlyFlow,
        aiResponseFlow,
        isAiSearchingFlow
    ) { q, maxP, cod, ai, aiLoad ->
        listOf(q, maxP, cod, ai, aiLoad)
    }

    private val mapAndStatusFlow = combine(
        isDetectingGpsFlow,
        bannerMessageFlow,
        liveOsmPlacesFlow,
        isLoadingOsmPlacesFlow,
        osmPlacesErrorFlow
    ) { gps, msg, osmList, osmLoading, osmErr ->
        MapAndStatusState(gps, msg, osmList, osmLoading, osmErr)
    }

    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<MarketplaceUiState> = combine(
        coreDataFlow,
        secondaryDataFlow,
        adminAndUiFlow,
        transientFlow,
        mapAndStatusFlow
    ) { core, sec, adm, trans, mapStatus ->
        core.copy(
            cartItems = sec[0] as List<CartItemEntity>,
            wishlistIds = (sec[1] as List<WishlistEntity>).map { it.listingId }.toSet(),
            allChats = sec[2] as List<ChatMessageEntity>,
            allReviews = sec[3] as List<ReviewEntity>,
            commissionRules = sec[4] as List<CommissionRuleEntity>,
            disputes = adm[0] as List<DisputeTicketEntity>,
            auditLogs = adm[1] as List<AdminAuditLogEntity>,
            activeRole = adm[2] as UserRole,
            selectedModuleFilter = adm[3] as MarketplaceModule?,
            selectedSubcategoryFilter = adm[4] as String?,
            searchQuery = trans[0] as String,
            maxPriceFilter = trans[1] as Double?,
            codOnlyFilter = trans[2] as Boolean,
            aiResponse = trans[3] as AiAssistantResponse?,
            isAiSearching = trans[4] as Boolean,
            isDetectingGps = mapStatus.isDetectingGps,
            bannerMessage = mapStatus.bannerMessage,
            liveOsmPlaces = mapStatus.liveOsmPlaces,
            isLoadingOsmPlaces = mapStatus.isLoadingOsmPlaces,
            osmPlacesError = mapStatus.osmPlacesError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MarketplaceUiState()
    )

    fun loadNearbyOsmPlaces(latitude: Double, longitude: Double, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            isLoadingOsmPlacesFlow.value = true
            osmPlacesErrorFlow.value = null
            RealOsmPlacesService.fetchNearbyRealPlaces(
                latitude = latitude,
                longitude = longitude,
                radiusMeters = 5000,
                forceRefresh = forceRefresh
            ).onSuccess { places ->
                liveOsmPlacesFlow.value = places
                if (places.isEmpty() && forceRefresh) {
                    showMessage(
                        if (isHindi()) "इस क्षेत्र में OpenStreetMap पर कोई रेस्टोरेंट/होटल टैग नहीं मिला — पिन या शहर बदलकर देखें।"
                        else "No tagged OpenStreetMap restaurants/hotels found in this exact spot — try another city or pin."
                    )
                }
            }.onFailure { err ->
                osmPlacesErrorFlow.value = err.message
                if (forceRefresh) {
                    showMessage(
                        if (isHindi()) "असली मैप स्थान लोड नहीं हो सके (इंटरनेट जांचें)।"
                        else "Could not fetch live map places (check internet)."
                    )
                }
            }
            isLoadingOsmPlacesFlow.value = false
        }
    }

    fun openOrBookOsmPlace(osmPlace: OsmLivePlace, onListingReady: (Long) -> Unit) {
        viewModelScope.launch {
            val id = repository.ensureOsmPlaceListing(
                osmPlace = osmPlace,
                anchorLocation = uiState.value.settings.selectedLocation,
                isHindi = isHindi()
            )
            onListingReady(id)
        }
    }

    fun claimOsmPlaceWithOwnerRate(
        osmPlace: OsmLivePlace,
        ownerName: String,
        mobileDigitsOnly: String,
        priceInr: Double,
        billingUnit: String,
        rateNegotiable: Boolean,
        minChargeInr: Double,
        rateNote: String,
        onListingReady: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val cleanName = ownerName.trim().ifBlank { uiState.value.userProfile.displayName }
            val masked = if (mobileDigitsOnly.length >= 4) "••••••${mobileDigitsOnly.takeLast(4)}" else ""
            if (masked.isNotBlank()) {
                prefsStore.updateMaskedMobile(masked)
            }
            val currentProfile = uiState.value.userProfile
            val roles = currentProfile.activeRoleIdsCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
            roles.add(UserRole.BUSINESS_OWNER.id)
            val updatedProfile = currentProfile.copy(
                displayName = cleanName,
                kycReferenceNote = if (masked.isNotBlank()) "Mob (Private): $masked" else currentProfile.kycReferenceNote,
                activeRoleIdsCsv = roles.joinToString(",")
            )
            repository.updateProfile(updatedProfile)
            firestoreSync?.upsertUserProfile(updatedProfile)

            val id = repository.ensureOsmPlaceListing(
                osmPlace = osmPlace,
                anchorLocation = uiState.value.settings.selectedLocation,
                isHindi = isHindi(),
                ownerOverridePriceInr = priceInr,
                ownerOverrideUnit = billingUnit,
                ownerOverrideName = cleanName,
                ownerRateNote = rateNote,
                rateNegotiable = rateNegotiable,
                minChargeInr = minChargeInr,
                isClaimedByOwner = true
            )
            val savedListing = uiState.value.allListings.firstOrNull { it.id == id }
                ?: osmPlace.toListingEntity(
                    anchorLocation = uiState.value.settings.selectedLocation,
                    isHindi = isHindi(),
                    ownerOverridePriceInr = priceInr,
                    ownerOverrideUnit = billingUnit,
                    ownerOverrideName = cleanName,
                    ownerRateNote = rateNote,
                    isClaimedByOwner = true
                ).copy(id = id)
            firestoreSync?.publishListingToCloud(savedListing)
            showMessage(
                if (isHindi()) "${osmPlace.displayName(true)} का मालिक रेट ₹${priceInr.toInt()} लाइव मैप पर सेट हो गया!"
                else "Owner rate ₹${priceInr.toInt()} published on Live Map for ${osmPlace.displayName(false)}!"
            )
            onListingReady(id)
        }
    }

    fun publishOwnerMapPinListing(
        module: MarketplaceModule,
        subcategory: String,
        title: String,
        description: String,
        ownerName: String,
        mobileDigitsOnly: String,
        priceInr: Double,
        billingUnit: String,
        rateNegotiable: Boolean,
        minChargeInr: Double,
        rateNote: String,
        latitude: Double,
        longitude: Double,
        codEligible: Boolean,
        notifyContext: Context? = null,
        onSuccess: (Long) -> Unit = {}
    ) {
        val loc = uiState.value.settings.selectedLocation
        val cleanOwner = ownerName.trim().ifBlank { uiState.value.userProfile.displayName }
        val listing = ListingEntity(
            moduleId = module.id,
            subcategory = subcategory,
            title = title.trim(),
            description = description.trim().ifBlank {
                if (isHindi()) "$title — सीधे लाइव मैप से बुक करें।" else "$title — book directly on BharatGo Live Map."
            },
            ownerName = cleanOwner,
            ownerRole = if (module == MarketplaceModule.PROPERTY) {
                UserRole.PROPERTY_OWNER.display(isHindi())
            } else if (module == MarketplaceModule.RESTAURANTS) {
                UserRole.BUSINESS_OWNER.display(isHindi())
            } else {
                UserRole.SERVICE_PROVIDER.display(isHindi())
            },
            priceInr = priceInr.coerceAtLeast(1.0),
            billingUnit = billingUnit.ifBlank { if (isHindi()) "प्रति सेवा" else "per service" },
            conditionLabel = "OWNER_PRICED_MAP",
            stockQty = 5,
            stateOrUt = loc.stateOrUt,
            district = loc.district,
            tehsil = loc.tehsil,
            cityOrVillage = loc.cityOrVillage,
            pinCode = loc.pinCode,
            latitude = latitude,
            longitude = longitude,
            codEligible = codEligible,
            bookingMode = module.bookingModeDefault,
            verificationStatus = "OWNER_VERIFIED",
            isActive = true,
            isFeatured = true,
            isDevSample = false,
            rateNegotiable = rateNegotiable,
            minChargeInr = minChargeInr.coerceIn(0.0, priceInr.coerceAtLeast(1.0)),
            customRateNote = rateNote.trim()
        )
        val role = when (module) {
            MarketplaceModule.PROPERTY -> UserRole.PROPERTY_OWNER
            MarketplaceModule.VEHICLES -> UserRole.VEHICLE_OWNER
            MarketplaceModule.MACHINERY, MarketplaceModule.AGRICULTURE -> UserRole.EQUIPMENT_OWNER
            MarketplaceModule.RESTAURANTS -> UserRole.BUSINESS_OWNER
            else -> UserRole.SERVICE_PROVIDER
        }
        registerServiceProvider(
            listing = listing,
            providerName = cleanOwner,
            mobileDigitsOnly = mobileDigitsOnly,
            primaryRole = role,
            notifyContext = notifyContext,
            onSuccess = onSuccess
        )
    }

    fun clearBanner() {
        bannerMessageFlow.value = null
    }

    fun showMessage(msg: String) {
        bannerMessageFlow.value = msg
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsStore.setLanguage(language) }
    }

    fun setActiveRole(role: UserRole) {
        activeRoleFlow.value = role
        viewModelScope.launch {
            val current = uiState.value.userProfile
            val roles = current.activeRoleIdsCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
            roles.add(role.id)
            val updated = current.copy(activeRoleIdsCsv = roles.joinToString(","))
            repository.updateProfile(updated)
            firestoreSync?.upsertUserProfile(updated)
        }
    }

    fun toggleUserRole(role: UserRole) {
        viewModelScope.launch {
            val current = uiState.value.userProfile
            val roles = current.activeRoleIdsCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
            if (roles.contains(role.id) && roles.size > 1) roles.remove(role.id) else roles.add(role.id)
            val updated = current.copy(activeRoleIdsCsv = roles.joinToString(","))
            repository.updateProfile(updated)
            firestoreSync?.upsertUserProfile(updated)
        }
    }

    private fun isHindi(): Boolean = uiState.value.settings.language == AppLanguage.HINDI

    fun updateProfileDetails(name: String, address: String, bankMasked: String, kycNote: String) {
        viewModelScope.launch {
            val current = uiState.value.userProfile
            val updated = current.copy(
                displayName = name.ifBlank { current.displayName },
                addressLine = address,
                bankAccountMasked = bankMasked,
                kycReferenceNote = kycNote
            )
            repository.updateProfile(updated)
            firestoreSync?.upsertUserProfile(updated)
                ?.onFailure { err ->
                    showMessage(err.localizedMessage ?: "Cloud profile sync failed.")
                }
            showMessage(if (isHindi()) "प्रोफ़ाइल जानकारी क्लाउड व डिवाइस पर सहेजी गई।" else "Profile details saved to cloud & device.")
        }
    }

    fun selectLocation(node: IndiaLocationNode) {
        viewModelScope.launch {
            prefsStore.setLocation(node)
            loadNearbyOsmPlaces(node.latitude, node.longitude, forceRefresh = false)
            showMessage(if (isHindi()) "स्थान सेट किया गया: ${node.shortLabel()} (${node.pinCode})" else "Location set to ${node.shortLabel()} (${node.pinCode})")
        }
    }

    fun setSearchRadius(radius: SearchRadius) {
        viewModelScope.launch { prefsStore.setSearchRadius(radius) }
    }

    fun setNotificationsEnabled(enabled: Boolean, context: Context) {
        viewModelScope.launch {
            prefsStore.setNotificationsEnabled(enabled)
            if (enabled) {
                AppNotificationManager.notifyAlertsEnabled(context, isHindi())
                showMessage(
                    if (isHindi()) "नोटिफिकेशन चालू! अब बुकिंग, OTP व नए ड्राइवर अलर्ट मिलेंगे।"
                    else "Notifications enabled! You'll receive booking, OTP & new driver alerts."
                )
            } else {
                showMessage(
                    if (isHindi()) "नोटिफिकेशन बंद किए गए।"
                    else "Notifications turned off."
                )
            }
        }
    }

    fun detectGpsLocation(context: Context) {
        viewModelScope.launch {
            isDetectingGpsFlow.value = true
            val result = DeviceLocationHelper.detectCurrentLocation(context)
            isDetectingGpsFlow.value = false
            result.onSuccess { gps ->
                prefsStore.setLocation(gps.matchedNode)
                loadNearbyOsmPlaces(gps.latitude, gps.longitude, forceRefresh = true)
                val info = gps.resolvedLocality ?: gps.matchedNode.cityOrVillage
                showMessage(if (isHindi()) "GPS स्थान मिला: $info (${gps.matchedNode.pinCode})" else "GPS matched $info (${gps.matchedNode.pinCode})")
            }.onFailure { err ->
                showMessage(err.message ?: if (isHindi()) "GPS उपलब्ध नहीं है; कृपया स्थान मैन्युअल चुनें।" else "GPS unavailable; choose location manually.")
            }
        }
    }

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun commitSearchHistory(query: String) {
        viewModelScope.launch { prefsStore.recordSearch(query) }
    }

    fun selectModule(module: MarketplaceModule?) {
        selectedModuleFlow.value = module
        selectedSubcategoryFlow.value = null
    }

    fun selectSubcategory(subcategory: String?) {
        selectedSubcategoryFlow.value = subcategory
    }

    fun setMaxPriceFilter(maxPrice: Double?) {
        maxPriceFlow.value = maxPrice
    }

    fun setCodOnlyFilter(codOnly: Boolean) {
        codOnlyFlow.value = codOnly
    }

    fun runAiQuery(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            isAiSearchingFlow.value = true
            try {
                prefsStore.recordSearch(query)
                val snapshot = uiState.value.allListings.filter { it.isActive }
                val finalResponse = aiRepository.analyzeAndStream(
                    query = query,
                    currentLocation = uiState.value.settings.selectedLocation,
                    allActiveListings = snapshot,
                    isHindi = isHindi(),
                    onPartialResponse = { partial ->
                        aiResponseFlow.value = partial
                    }
                )
                aiResponseFlow.value = finalResponse
            } finally {
                isAiSearchingFlow.value = false
            }
        }
    }

    fun publishListing(
        listing: ListingEntity,
        notifyContext: Context? = null,
        onSuccess: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val scopedListing = listing.copy(ownerUid = currentUserId.ifBlank { listing.ownerUid })
            repository.createListing(scopedListing)
                .onSuccess { id ->
                    val isDriver = scopedListing.subcategory.contains("Driver", ignoreCase = true) ||
                        scopedListing.title.contains("ड्राइवर")
                    if (isDriver) {
                        val current = uiState.value.userProfile
                        val roles = current.activeRoleIdsCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
                        if (roles.add(UserRole.SERVICE_PROVIDER.id)) {
                            val updatedProfile = current.copy(activeRoleIdsCsv = roles.joinToString(","))
                            repository.updateProfile(updatedProfile)
                            firestoreSync?.upsertUserProfile(updatedProfile)
                        }
                    }
                    firestoreSync?.publishListingToCloud(scopedListing.copy(id = id))
                        ?.onSuccess { cloudId ->
                            repository.updateListingCloudMetadata(id, cloudId, currentUserId)
                        }
                        ?.onFailure { err ->
                            Log.e("BharatGoVM", "Cloud publish error", err)
                        }
                    if (notifyContext != null && uiState.value.settings.notificationsEnabled) {
                        AppNotificationManager.notifyNewProviderLive(
                            context = notifyContext,
                            listingId = id,
                            titleText = scopedListing.title,
                            city = scopedListing.cityOrVillage,
                            isDriver = isDriver,
                            isHindi = isHindi()
                        )
                    }
                    showMessage(
                        if (isDriver) {
                            if (isHindi()) "असली ड्राइवर प्रोफ़ाइल BharatGo पर लाइव हो गई!"
                            else "Real Driver profile is now live on BharatGo!"
                        } else {
                            if (isHindi()) "लिस्टिंग BharatGo क्लाउड डेटाबेस में लाइव हो गई!"
                            else "Listing published to BharatGo live database!"
                        }
                    )
                    onSuccess(id)
                }
                .onFailure { err ->
                    showMessage(err.message ?: if (isHindi()) "लिस्टिंग प्रकाशित नहीं हो सकी।" else "Failed to publish listing.")
                }
        }
    }

    fun registerServiceProvider(
        listing: ListingEntity,
        providerName: String,
        mobileDigitsOnly: String,
        primaryRole: UserRole,
        notifyContext: Context? = null,
        onSuccess: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val cleanName = providerName.trim().ifBlank { uiState.value.userProfile.displayName }
            val maskedMobileNote = if (mobileDigitsOnly.length >= 4) {
                "Mob (Private): ••••••${mobileDigitsOnly.takeLast(4)}"
            } else {
                uiState.value.userProfile.kycReferenceNote
            }
            val current = uiState.value.userProfile
            val roles = current.activeRoleIdsCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
            roles.add(primaryRole.id)
            roles.add(UserRole.SERVICE_PROVIDER.id)
            val updatedProfile = current.copy(
                displayName = cleanName,
                kycReferenceNote = maskedMobileNote,
                preferredCity = listing.cityOrVillage,
                preferredState = listing.stateOrUt,
                preferredPinCode = listing.pinCode,
                activeRoleIdsCsv = roles.joinToString(",")
            )
            repository.updateProfile(updatedProfile)
            firestoreSync?.upsertUserProfile(updatedProfile)
            activeRoleFlow.value = primaryRole

            val safeListing = listing.copy(
                ownerName = cleanName,
                ownerUid = currentUserId.ifBlank { listing.ownerUid }
            )
            repository.createListing(safeListing)
                .onSuccess { id ->
                    firestoreSync?.publishListingToCloud(safeListing.copy(id = id))
                        ?.onSuccess { cloudId ->
                            repository.updateListingCloudMetadata(id, cloudId, currentUserId)
                        }
                    val isDriver = safeListing.subcategory.contains("Driver", ignoreCase = true)
                    if (notifyContext != null && uiState.value.settings.notificationsEnabled) {
                        AppNotificationManager.notifyNewProviderLive(
                            context = notifyContext,
                            listingId = id,
                            titleText = safeListing.title,
                            city = safeListing.cityOrVillage,
                            isDriver = isDriver,
                            isHindi = isHindi()
                        )
                    }
                    showMessage(
                        if (isHindi()) "बधाई हो! ${safeListing.subcategory} सेवा अब BharatGo पर लाइव है।"
                        else "Congrats! Your ${safeListing.subcategory} profile is now live on BharatGo."
                    )
                    onSuccess(id)
                }
                .onFailure { err ->
                    showMessage(err.message ?: if (isHindi()) "पंजीकरण पूरा नहीं हो सका।" else "Registration failed.")
                }
        }
    }

    fun toggleListingActive(listing: ListingEntity) {
        viewModelScope.launch {
            repository.toggleListingActive(listing)
            firestoreSync?.updateCloudListing(listing.copy(isActive = !listing.isActive))
        }
    }

    fun updateListingPriceStock(listing: ListingEntity, price: Double, stock: Int) {
        viewModelScope.launch {
            repository.updateListingPriceAndStock(listing, price, stock)
            firestoreSync?.updateCloudListing(
                listing.copy(priceInr = price.coerceAtLeast(1.0), stockQty = stock.coerceAtLeast(0))
            )
            showMessage(if (isHindi()) "${listing.title} का मूल्य व स्टॉक अपडेट किया गया" else "Updated price & stock for ${listing.title}")
        }
    }

    fun updateOwnerListingRateAndLocation(
        listing: ListingEntity,
        newPrice: Double,
        billingUnit: String,
        rateNegotiable: Boolean,
        minChargeInr: Double,
        customRateNote: String,
        latitude: Double = listing.latitude,
        longitude: Double = listing.longitude
    ) {
        viewModelScope.launch {
            repository.updateListingOwnerRate(
                listing = listing,
                newPrice = newPrice,
                billingUnit = billingUnit,
                rateNegotiable = rateNegotiable,
                minChargeInr = minChargeInr,
                customRateNote = customRateNote,
                latitude = latitude,
                longitude = longitude
            )
            firestoreSync?.updateCloudListing(
                listing.copy(
                    priceInr = newPrice.coerceAtLeast(1.0),
                    billingUnit = billingUnit.ifBlank { listing.billingUnit },
                    latitude = latitude,
                    longitude = longitude
                )
            )
            showMessage(
                if (isHindi()) "${listing.title} की मालिक दर ₹${newPrice.toInt()} व मैप पिन अपडेट हो गया!"
                else "Updated owner rate ₹${newPrice.toInt()} & map pin for ${listing.title}"
            )
        }
    }

    fun deleteListing(listingId: Long) {
        viewModelScope.launch {
            val target = uiState.value.allListings.firstOrNull { it.id == listingId }
            repository.deleteListing(listingId)
            if (target != null && target.cloudId.isNotBlank()) {
                firestoreSync?.deleteCloudListing(target.cloudId)
            }
            showMessage(if (isHindi()) "लिस्टिंग हटाई गई।" else "Listing removed.")
        }
    }

    suspend fun calculatePricing(
        listing: ListingEntity,
        units: Int,
        coupon: String,
        customUnitRateInr: Double? = null
    ) = repository.calculatePricing(listing, units, coupon, customUnitRateInr)

    fun placeBookingOrOrder(
        listing: ListingEntity,
        customerName: String,
        customerMobileDigits: String = "",
        startDay: Long,
        endDay: Long,
        startHour: Int,
        durationHours: Int,
        durationLabel: String,
        quantity: Int,
        paymentMethod: String,
        pickupAddress: String,
        dropAddress: String,
        weightKg: Double,
        notes: String,
        couponCode: String,
        proposedRateInr: Double = 0.0,
        notifyContext: Context? = null,
        onComplete: (BookingOrderEntity) -> Unit
    ) {
        viewModelScope.launch {
            val cleanDigits = customerMobileDigits.filter { it.isDigit() }
            val maskedSuffix = if (cleanDigits.length >= 4) "••••••${cleanDigits.takeLast(4)}" else ""
            if (maskedSuffix.isNotBlank()) {
                prefsStore.updateMaskedMobile(maskedSuffix)
                val currentProfile = uiState.value.userProfile
                if (!currentProfile.kycReferenceNote.contains(maskedSuffix)) {
                    repository.updateProfile(
                        currentProfile.copy(kycReferenceNote = "Mob (Private): $maskedSuffix")
                    )
                }
            }
            val safeNotes = listOfNotNull(
                notes.takeIf { it.isNotBlank() },
                maskedSuffix.takeIf { it.isNotBlank() }?.let { "Contact (Private): $it" }
            ).joinToString(" | ")

            repository.createBookingOrOrder(
                listing = listing,
                customerName = customerName,
                startDateEpochDay = startDay,
                endDateEpochDay = endDay,
                startHour = startHour,
                durationHours = durationHours,
                durationLabel = durationLabel,
                quantity = quantity,
                paymentMethod = paymentMethod,
                pickupAddress = pickupAddress,
                dropAddress = dropAddress,
                packageWeightKg = weightKg,
                deliveryNotes = safeNotes,
                couponCode = couponCode,
                proposedRateInr = proposedRateInr
            ).onSuccess { booking ->
                firestoreSync?.createCloudBooking(booking, listing)
                    ?.onSuccess { cloudId ->
                        repository.updateBookingCloudMetadata(
                            booking.id,
                            cloudId,
                            listing.ownerUid.ifBlank { currentUserId }
                        )
                    }
                if (notifyContext != null && uiState.value.settings.notificationsEnabled) {
                    AppNotificationManager.notifyBookingConfirmed(
                        context = notifyContext,
                        bookingId = booking.id,
                        listingTitle = booking.listingTitle,
                        otp = booking.deliveryOtp,
                        isHindi = isHindi()
                    )
                }
                showMessage(
                    if (booking.proposedRateInr > 0.0) {
                        if (isHindi()) "₹${booking.proposedRateInr.toInt()} का प्रस्ताव #${booking.id} भेजा गया! मालिक स्वीकृति प्रतीक्षित।"
                        else "Rate offer ₹${booking.proposedRateInr.toInt()} sent on #${booking.id}! Waiting for owner confirmation."
                    } else {
                        if (isHindi()) "बुकिंग #${booking.id} पक्की हुई! हैंडओवर OTP: ${booking.deliveryOtp}"
                        else "Confirmed #${booking.id}! Delivery/Service OTP: ${booking.deliveryOtp}"
                    }
                )
                onComplete(booking)
            }.onFailure { err ->
                showMessage(err.message ?: if (isHindi()) "बुकिंग विफल रही।" else "Booking failed.")
            }
        }
    }

    fun sendBookingCounterOffer(booking: BookingOrderEntity, counterRateInr: Double) {
        viewModelScope.launch {
            val updated = repository.sendBookingCounterOffer(booking, counterRateInr)
            showMessage(
                if (isHindi()) "बुकिंग #${booking.id} के लिए नया मालिक रेट ₹${updated.ownerCounterRateInr.toInt()} भेजा गया।"
                else "Sent owner counter-rate ₹${updated.ownerCounterRateInr.toInt()} on #${booking.id}."
            )
        }
    }

    fun updateBookingStatus(booking: BookingOrderEntity, status: String) {
        viewModelScope.launch {
            repository.updateBookingStatus(booking, status)
            firestoreSync?.updateCloudBookingStatus(booking, status)
            showMessage(if (isHindi()) "बुकिंग #${booking.id} की स्थिति $status अपडेट हुई" else "Booking #${booking.id} updated to $status")
        }
    }

    fun verifyOtpAndComplete(booking: BookingOrderEntity, enteredOtp: String, proofNote: String) {
        viewModelScope.launch {
            repository.verifyOtpAndComplete(booking, enteredOtp, proofNote)
                .onSuccess {
                    firestoreSync?.verifyCloudBookingOtp(booking, proofNote)
                    showMessage(if (isHindi()) "OTP सत्यापित! बुकिंग #${booking.id} पूरी हुई।" else "OTP Verified! Booking #${booking.id} completed.")
                }
                .onFailure { err -> showMessage(err.message ?: if (isHindi()) "OTP सत्यापन विफल।" else "OTP verification failed.") }
        }
    }

    fun addToCart(listingId: Long) {
        viewModelScope.launch {
            repository.addToCart(listingId)
            showMessage(if (isHindi()) "कार्ट में जोड़ा गया" else "Added to cart")
        }
    }

    fun updateCartQty(item: CartItemEntity, delta: Int) {
        viewModelScope.launch { repository.updateCartQty(item, delta) }
    }

    fun checkoutCartCod(customerName: String, deliveryAddress: String) {
        viewModelScope.launch {
            val cart = uiState.value.cartItems
            val listingsById = uiState.value.allListings.associateBy { it.id }
            var successCount = 0
            val today = System.currentTimeMillis() / 86_400_000L
            for (item in cart) {
                val listing = listingsById[item.listingId] ?: continue
                if (!listing.codEligible) continue
                val res = repository.createBookingOrOrder(
                    listing = listing,
                    customerName = customerName,
                    startDateEpochDay = today,
                    endDateEpochDay = today,
                    startHour = 10,
                    durationHours = 1,
                    durationLabel = "Cart Order",
                    quantity = item.quantity,
                    paymentMethod = "COD",
                    pickupAddress = "${listing.cityOrVillage}, ${listing.pinCode}",
                    dropAddress = deliveryAddress,
                    packageWeightKg = 1.0,
                    deliveryNotes = "Cart COD checkout",
                    couponCode = ""
                )
                if (res.isSuccess) successCount++
            }
            if (successCount > 0) {
                repository.clearCart()
                showMessage(
                    if (isHindi()) "$successCount COD ऑर्डर पक्के हुए! डिलीवरी OTP बुकिंग टैब में देखें।"
                    else "Placed $successCount COD order(s). Check Orders tab for Delivery OTPs."
                )
            } else {
                showMessage(
                    if (isHindi()) "कोई COD ऑर्डर नहीं हो सका। स्टॉक या COD पात्रता जांचें।"
                    else "No COD-eligible items could be ordered. Check stock or seller COD settings."
                )
            }
        }
    }

    fun toggleWishlist(listingId: Long) {
        viewModelScope.launch {
            val saved = listingId in uiState.value.wishlistIds
            repository.toggleWishlist(listingId, saved)
            val target = uiState.value.allListings.firstOrNull { it.id == listingId }
            if (target != null && target.cloudId.isNotBlank()) {
                firestoreSync?.toggleCloudWishlist(target.cloudId, target.title, saved)
            }
        }
    }

    fun sendChatMessage(listingId: Long, threadKey: String, text: String) {
        viewModelScope.launch {
            repository.sendChatMessage(
                listingId = listingId,
                threadKey = threadKey,
                senderName = uiState.value.userProfile.displayName,
                senderRole = uiState.value.activeRole.display(isHindi()),
                rawText = text
            )
        }
    }

    fun reportMessage(messageId: Long) {
        viewModelScope.launch {
            repository.reportChatMessage(messageId)
            showMessage(if (isHindi()) "संदेश जांच के लिए रिपोर्ट किया गया।" else "Message reported for moderation.")
        }
    }

    fun toggleBlockOwner(ownerName: String) {
        viewModelScope.launch {
            prefsStore.toggleBlockOwner(ownerName)
            showMessage(if (isHindi()) "$ownerName की ब्लॉक स्थिति बदली गई" else "Updated block status for $ownerName")
        }
    }

    fun submitReview(listingId: Long, bookingId: Long, rating: Int, comment: String) {
        viewModelScope.launch {
            repository.submitReview(listingId, bookingId, uiState.value.userProfile.displayName, rating, comment)
            showMessage(if (isHindi()) "समीक्षा सहेजी गई!" else "Review submitted!")
        }
    }

    fun replyToReview(reviewId: Long, reply: String) {
        viewModelScope.launch {
            repository.replyToReview(reviewId, reply)
            showMessage(if (isHindi()) "उत्तर प्रकाशित हुआ।" else "Reply posted.")
        }
    }

    fun updateCommissionRule(rule: CommissionRuleEntity) {
        viewModelScope.launch {
            repository.updateCommissionRule(rule)
            showMessage(if (isHindi()) "${rule.moduleName} कमीशन नीति अपडेट हुई।" else "Updated ${rule.moduleName} commission policy.")
        }
    }

    fun verifyListingAsAdmin(listing: ListingEntity, status: String) {
        viewModelScope.launch {
            repository.verifyListingAsAdmin(listing, status)
            showMessage(if (isHindi()) "लिस्टिंग सत्यापन स्थिति: $status" else "Listing verification updated to $status")
        }
    }

    fun fileDispute(refId: Long, type: String, subject: String, details: String) {
        viewModelScope.launch {
            repository.fileDispute(refId, type, subject, details)
            showMessage(if (isHindi()) "सहायता / शिकायत टिकट दर्ज किया गया।" else "Support/Dispute ticket submitted.")
        }
    }

    fun resolveDispute(id: Long, status: String, note: String) {
        viewModelScope.launch {
            repository.resolveDispute(id, status, note)
            showMessage(if (isHindi()) "टिकट #$id को $status चिह्नित किया गया" else "Dispute #$id marked $status")
        }
    }

    fun saveLegalNote(note: String) {
        viewModelScope.launch {
            prefsStore.saveLegalNote(note)
            showMessage(if (isHindi()) "कानूनी नीति नोट सहेजा गया।" else "Legal policy note saved.")
        }
    }

    fun clearUserPrivacyData() {
        viewModelScope.launch {
            prefsStore.clearPrivacyPreferences()
            val current = uiState.value.userProfile
            repository.updateProfile(
                current.copy(
                    displayName = if (isHindi()) "स्थानीय उपयोगकर्ता" else "Guest Member",
                    addressLine = "",
                    bankAccountMasked = "",
                    kycReferenceNote = if (isHindi()) "स्वैच्छिक सत्यापन बाकी" else "Pending KYC Verification"
                )
            )
            showMessage(if (isHindi()) "आपकी निजी प्रोफ़ाइल और खोज इतिहास सुरक्षित रूप से साफ़ कर दिया गया।" else "Your local privacy data and search history have been cleared.")
        }
    }
}
