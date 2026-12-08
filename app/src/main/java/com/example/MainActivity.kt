package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.credentials.CredentialManager
import com.example.core.catalog.MarketplaceModule
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizationProvider
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.firebase.configureAppCheck
import com.example.data.local.BharatDatabase
import com.example.data.local.BookingOrderEntity
import com.example.data.local.UserProfileEntity
import com.example.data.preferences.UserPreferencesStore
import com.example.data.repository.MarketplaceRepository
import com.example.ui.components.BookingCelebrationBadge
import com.example.ui.components.BookingProcessStepper
import com.example.ui.components.LocationPickerBottomSheet
import com.example.ui.screens.*
import com.example.ui.theme.LokvyomTheme
import com.example.ui.viewmodel.MarketplaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlin.math.roundToInt

private object AppRoutes {
    const val HOME = "home"
    const val MAP = "live_map"
    const val EXPLORE = "explore"
    const val ASSISTANT = "assistant"
    const val ORDERS = "orders"
    const val HUB = "hub"
    const val CREATE_LISTING = "create_listing?preset={preset}"
    const val PARTNER_DASHBOARD = "partner_dashboard"
    const val DELIVERY_HUB = "delivery_hub"
    const val ADMIN_CONSOLE = "admin_console"
    const val INTEGRATIONS = "integrations"
    const val DISPUTES_LEGAL = "disputes_legal"
    const val DETAIL = "detail/{listingId}?autoBook={autoBook}"
    const val CHAT = "chat/{listingId}/{threadKey}"

    fun createListing(preset: String = "default") = "create_listing?preset=$preset"
    fun detail(listingId: Long, autoBook: Boolean = false) = "detail/$listingId?autoBook=$autoBook"
    fun chat(listingId: Long, threadKey: String) = "chat/$listingId/${Uri.encode(threadKey)}"
}

private data class TopTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        val deepLinkListingId = intent?.data?.lastPathSegment?.toLongOrNull()
        setContent {
            LokvyomTheme {
                BharatGoAppRoot(initialDeepLinkListingId = deepLinkListingId)
            }
        }
    }
}

@Composable
fun BharatGoAppRoot(initialDeepLinkListingId: Long? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsStore = remember(context) { UserPreferencesStore(context.applicationContext) }
    val settingsState by prefsStore.settingsFlow.collectAsStateWithLifecycle(initialValue = null)

    val auth = Firebase.auth
    var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val loadedSettings = settingsState
    if (loadedSettings == null) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }

    AnimatedContent(
        targetState = loadedSettings.quickEntryCompleted,
        transitionSpec = {
            (fadeIn(tween(320)) + scaleIn(initialScale = 0.96f, animationSpec = tween(320))) togetherWith
                fadeOut(tween(220))
        },
        label = "root_entry_transition"
    ) { completed ->
        if (!completed) {
            QuickEntryScreen(
                initialName = loadedSettings.quickUserName,
                initialIsHindi = loadedSettings.language == AppLanguage.HINDI,
                onLanguageChange = { lang ->
                    scope.launch { prefsStore.setLanguage(lang) }
                },
                onCompleteEntry = { displayName, mobileDigits ->
                    scope.launch {
                        val masked = if (mobileDigits.length >= 4) "••••••${mobileDigits.takeLast(4)}" else ""
                        prefsStore.completeQuickEntry(displayName, masked)
                        val dao = BharatDatabase.getInstance(context.applicationContext).marketplaceDao()
                        val existing = dao.observeUserProfile().firstOrNull()
                        val updatedProfile = (existing ?: UserProfileEntity()).copy(
                            displayName = displayName,
                            kycReferenceNote = if (masked.isNotBlank()) "Mob (Private): $masked" else existing?.kycReferenceNote ?: "Quick Entry Profile"
                        )
                        dao.upsertUserProfile(updatedProfile)
                    }
                }
            )
        } else {
            key(currentUser?.uid ?: "local_member") {
                LokvyomApp(
                    currentUser = currentUser,
                    initialDeepLinkListingId = initialDeepLinkListingId
                )
            }
        }
    }
}

@Composable
fun LokvyomApp(
    currentUser: FirebaseUser?,
    initialDeepLinkListingId: Long? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val viewModel: MarketplaceViewModel = viewModel(
        key = currentUser?.uid ?: "local_member",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = BharatDatabase.getInstance(app)
                val firestore = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MarketplaceViewModel(
                    repository = MarketplaceRepository(db.marketplaceDao()),
                    prefsStore = UserPreferencesStore(app),
                    currentUserId = currentUser?.uid.orEmpty(),
                    firestoreSync = if (currentUser != null) FirestoreSyncRepository(firestore, Firebase.auth) else null
                )
            }
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var showLocationSheet by remember { mutableStateOf(false) }
    var pendingAiPrompt by remember { mutableStateOf<String?>(null) }
    var initialOrdersTab by remember { mutableIntStateOf(0) }
    var confirmedBookingReceipt by remember { mutableStateOf<BookingOrderEntity?>(null) }
    var registeredProviderListing by remember { mutableStateOf<com.example.data.local.ListingEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(initialDeepLinkListingId) {
        if (initialDeepLinkListingId != null && initialDeepLinkListingId > 0L) {
            navController.navigate(AppRoutes.detail(initialDeepLinkListingId, autoBook = false))
        }
    }

    LaunchedEffect(state.bannerMessage) {
        state.bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val tabs = listOf(
        TopTabItem(AppRoutes.HOME, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        TopTabItem(AppRoutes.MAP, strings.navMap, Icons.Filled.Map, Icons.Outlined.Map, "nav_map"),
        TopTabItem(AppRoutes.EXPLORE, strings.navExplore, Icons.Filled.Explore, Icons.Outlined.Explore, "nav_explore"),
        TopTabItem(AppRoutes.ORDERS, strings.navOrders, Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_orders"),
        TopTabItem(AppRoutes.HUB, strings.navHub, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_hub")
    )

    val showTopLevelNav = currentRoute in tabs.map { it.route }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.18f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "nav_icon_scale"
                            )
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useRail) {
                    NavigationRail(
                        modifier = Modifier.statusBarsPadding()
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val railScale by animateFloatAsState(
                                targetValue = if (selected) 1.18f else 1f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                label = "rail_icon_scale"
                            )
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = railScale
                                            scaleY = railScale
                                        }
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.HOME,
                        enterTransition = { fadeIn(tween(240)) + scaleIn(initialScale = 0.985f, animationSpec = tween(240)) },
                        exitTransition = { fadeOut(tween(180)) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(AppRoutes.HOME) {
                            HomeScreen(
                                state = state,
                                onOpenLocationPicker = { showLocationSheet = true },
                                onToggleLanguage = {
                                    val next = if (state.settings.language == AppLanguage.HINDI) AppLanguage.ENGLISH else AppLanguage.HINDI
                                    viewModel.setLanguage(next)
                                },
                                onOpenExplore = { mod ->
                                    viewModel.selectModule(mod)
                                    navigateTopTab(AppRoutes.EXPLORE)
                                },
                                onOpenLiveMap = {
                                    navigateTopTab(AppRoutes.MAP)
                                },
                                onOpenAssistant = { prompt ->
                                    pendingAiPrompt = prompt
                                    navController.navigate(AppRoutes.ASSISTANT) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenListingDetail = { id -> navController.navigate(AppRoutes.detail(id, autoBook = false)) },
                                onQuickBookOrCart = { id, isProduct ->
                                    if (isProduct) viewModel.addToCart(id) else navController.navigate(AppRoutes.detail(id, autoBook = true))
                                },
                                onOpenOrBookOsmPlace = { osmPlace, autoBook ->
                                    viewModel.openOrBookOsmPlace(osmPlace) { listingId ->
                                        navController.navigate(AppRoutes.detail(listingId, autoBook = autoBook))
                                    }
                                },
                                onOpenChat = { id, key -> navController.navigate(AppRoutes.chat(id, key)) },
                                onToggleWishlist = viewModel::toggleWishlist,
                                onOpenCreateListing = { navController.navigate(AppRoutes.createListing("default")) },
                                onOpenDriverSignup = { navController.navigate(AppRoutes.createListing("provider")) },
                                onToggleNotifications = { enabled -> viewModel.setNotificationsEnabled(enabled, context) },
                                onOpenCart = {
                                    initialOrdersTab = 1
                                    navigateTopTab(AppRoutes.ORDERS)
                                },
                                onOpenIntegrations = { navController.navigate(AppRoutes.INTEGRATIONS) },
                                onSearchSubmit = { q ->
                                    viewModel.setSearchQuery(q)
                                    viewModel.commitSearchHistory(q)
                                    navigateTopTab(AppRoutes.EXPLORE)
                                }
                            )
                        }

                        composable(AppRoutes.MAP) {
                            RealMapScreen(
                                state = state,
                                onDetectGps = { viewModel.detectGpsLocation(context) },
                                onOpenLocationPicker = { showLocationSheet = true },
                                onFetchOsmPlaces = viewModel::loadNearbyOsmPlaces,
                                onOpenListingDetail = { id -> navController.navigate(AppRoutes.detail(id, autoBook = false)) },
                                onQuickBookOrCart = { id, isProduct ->
                                    if (isProduct) viewModel.addToCart(id) else navController.navigate(AppRoutes.detail(id, autoBook = true))
                                },
                                onOpenChat = { id, key -> navController.navigate(AppRoutes.chat(id, key)) },
                                onOpenOrBookOsmPlace = { osmPlace, autoBook, goToChat ->
                                    viewModel.openOrBookOsmPlace(osmPlace) { listingId ->
                                        if (goToChat) {
                                            navController.navigate(AppRoutes.chat(listingId, "listing_$listingId"))
                                        } else {
                                            navController.navigate(AppRoutes.detail(listingId, autoBook = autoBook))
                                        }
                                    }
                                },
                                onClaimOsmPlaceWithOwnerRate = { osm, owner, mob, price, unit, neg, minC, note ->
                                    viewModel.claimOsmPlaceWithOwnerRate(
                                        osmPlace = osm,
                                        ownerName = owner,
                                        mobileDigitsOnly = mob,
                                        priceInr = price,
                                        billingUnit = unit,
                                        rateNegotiable = neg,
                                        minChargeInr = minC,
                                        rateNote = note
                                    )
                                },
                                onPublishOwnerMapPin = { mod, sub, title, desc, owner, mob, price, unit, neg, minC, note, lat, lng, cod ->
                                    viewModel.publishOwnerMapPinListing(
                                        module = mod,
                                        subcategory = sub,
                                        title = title,
                                        description = desc,
                                        ownerName = owner,
                                        mobileDigitsOnly = mob,
                                        priceInr = price,
                                        billingUnit = unit,
                                        rateNegotiable = neg,
                                        minChargeInr = minC,
                                        rateNote = note,
                                        latitude = lat,
                                        longitude = lng,
                                        codEligible = cod,
                                        notifyContext = context
                                    )
                                }
                            )
                        }

                        composable(AppRoutes.EXPLORE) {
                            ExploreScreen(
                                state = state,
                                onSearchChange = viewModel::setSearchQuery,
                                onSelectModule = viewModel::selectModule,
                                onSelectSubcategory = viewModel::selectSubcategory,
                                onSetMaxPrice = viewModel::setMaxPriceFilter,
                                onSetCodOnly = viewModel::setCodOnlyFilter,
                                onOpenLocationPicker = { showLocationSheet = true },
                                onOpenListingDetail = { id -> navController.navigate(AppRoutes.detail(id, autoBook = false)) },
                                onQuickBookOrCart = { id, isProduct ->
                                    if (isProduct) viewModel.addToCart(id) else navController.navigate(AppRoutes.detail(id, autoBook = true))
                                },
                                onOpenChat = { id, key -> navController.navigate(AppRoutes.chat(id, key)) },
                                onToggleWishlist = viewModel::toggleWishlist,
                                onOpenCreateListing = { navController.navigate(AppRoutes.createListing("default")) }
                            )
                        }

                        composable(AppRoutes.ASSISTANT) {
                            AiAssistantScreen(
                                state = state,
                                initialPrompt = pendingAiPrompt,
                                onBack = { navController.popBackStack() },
                                onRunAiQuery = viewModel::runAiQuery,
                                onOpenListingDetail = { id -> navController.navigate(AppRoutes.detail(id, autoBook = false)) },
                                onQuickBookOrCart = { id, isProduct ->
                                    if (isProduct) viewModel.addToCart(id) else navController.navigate(AppRoutes.detail(id, autoBook = true))
                                },
                                onOpenChat = { id, key -> navController.navigate(AppRoutes.chat(id, key)) },
                                onToggleWishlist = viewModel::toggleWishlist,
                                onOpenIntegrations = { navController.navigate(AppRoutes.INTEGRATIONS) }
                            )
                        }

                        composable(AppRoutes.ORDERS) {
                            OrdersAndCartScreen(
                                state = state,
                                initialTab = initialOrdersTab,
                                onUpdateBookingStatus = viewModel::updateBookingStatus,
                                onOpenChat = { id, key -> navController.navigate(AppRoutes.chat(id, key)) },
                                onFileDispute = viewModel::fileDispute,
                                onSubmitReview = viewModel::submitReview,
                                onUpdateCartQty = viewModel::updateCartQty,
                                onCheckoutCartCod = viewModel::checkoutCartCod,
                                onOpenListingDetail = { id -> navController.navigate(AppRoutes.detail(id)) }
                            )
                        }

                        composable(AppRoutes.HUB) {
                            HubMenuScreen(
                                state = state,
                                signedInName = currentUser?.displayName,
                                signedInEmail = currentUser?.email,
                                onLinkGoogleCloud = {
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            viewModel.showMessage(
                                                if (strings.isHindi) "Google क्लाउड बैकअप जुड़ गया!"
                                                else "Google Cloud Backup linked!"
                                            )
                                        },
                                        onAuthError = { msg -> viewModel.showMessage(msg) },
                                        scope = scope
                                    )
                                },
                                onSignOut = {
                                    signOutFromBrizlo(
                                        credentialManager = credentialManager,
                                        scope = scope
                                    )
                                },
                                onSelectActiveRole = viewModel::setActiveRole,
                                onToggleRoleCapability = viewModel::toggleUserRole,
                                onSaveProfile = viewModel::updateProfileDetails,
                                onOpenQuickProviderSignup = { navController.navigate(AppRoutes.createListing("provider")) },
                                onOpenCreateListing = { navController.navigate(AppRoutes.createListing("default")) },
                                onOpenPartnerDashboard = { navController.navigate(AppRoutes.PARTNER_DASHBOARD) },
                                onOpenDeliveryHub = { navController.navigate(AppRoutes.DELIVERY_HUB) },
                                onOpenAdminConsole = { navController.navigate(AppRoutes.ADMIN_CONSOLE) },
                                onOpenIntegrations = { navController.navigate(AppRoutes.INTEGRATIONS) },
                                onOpenDisputesLegal = { navController.navigate(AppRoutes.DISPUTES_LEGAL) }
                            )
                        }

                        composable(
                            route = AppRoutes.CREATE_LISTING,
                            arguments = listOf(
                                navArgument("preset") {
                                    type = NavType.StringType
                                    defaultValue = "default"
                                }
                            )
                        ) { entry ->
                            val preset = entry.arguments?.getString("preset") ?: "default"
                            CreateListingScreen(
                                state = state,
                                presetMode = preset,
                                onBack = { navController.popBackStack() },
                                onPublishListing = { listing ->
                                    viewModel.publishListing(listing, notifyContext = context) {
                                        navController.popBackStack()
                                    }
                                },
                                onQuickRegisterProvider = { listing, name, digits, role ->
                                    viewModel.registerServiceProvider(
                                        listing = listing,
                                        providerName = name,
                                        mobileDigitsOnly = digits,
                                        primaryRole = role,
                                        notifyContext = context
                                    ) {
                                        navController.popBackStack()
                                        registeredProviderListing = listing
                                    }
                                }
                            )
                        }

                        composable(AppRoutes.PARTNER_DASHBOARD) {
                            PartnerDashboardScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onOpenCreateListing = { navController.navigate(AppRoutes.createListing("provider")) },
                                onToggleActive = viewModel::toggleListingActive,
                                onUpdatePriceStock = viewModel::updateListingPriceStock,
                                onUpdateOwnerListingFull = viewModel::updateOwnerListingRateAndLocation,
                                onDeleteListing = viewModel::deleteListing,
                                onUpdateBookingStatus = viewModel::updateBookingStatus,
                                onSendCounterOffer = viewModel::sendBookingCounterOffer,
                                onVerifyOtpComplete = viewModel::verifyOtpAndComplete
                            )
                        }

                        composable(AppRoutes.DELIVERY_HUB) {
                            DeliveryHubScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onVerifyOtpComplete = viewModel::verifyOtpAndComplete
                            )
                        }

                        composable(AppRoutes.ADMIN_CONSOLE) {
                            AdminConsoleScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onUpdateCommissionRule = viewModel::updateCommissionRule,
                                onVerifyListing = viewModel::verifyListingAsAdmin,
                                onResolveDispute = viewModel::resolveDispute
                            )
                        }

                        composable(AppRoutes.INTEGRATIONS) {
                            IntegrationStatusScreen(
                                state = state,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(AppRoutes.DISPUTES_LEGAL) {
                            DisputesAndLegalScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onFileDispute = viewModel::fileDispute,
                                onSaveLegalNote = viewModel::saveLegalNote,
                                onClearPrivacyData = viewModel::clearUserPrivacyData
                            )
                        }

                        composable(
                            route = AppRoutes.DETAIL,
                            arguments = listOf(
                                navArgument("listingId") { type = NavType.LongType },
                                navArgument("autoBook") {
                                    type = NavType.BoolType
                                    defaultValue = false
                                }
                            )
                        ) { entry ->
                            val listingId = entry.arguments?.getLong("listingId") ?: 0L
                            val autoBook = entry.arguments?.getBoolean("autoBook") ?: false
                            ListingDetailScreen(
                                listingId = listingId,
                                autoOpenCheckout = autoBook,
                                state = state,
                                calculatePricing = viewModel::calculatePricing,
                                onBack = { navController.popBackStack() },
                                onAddToCart = viewModel::addToCart,
                                onPlaceBooking = { l, cust, mobileDigits, sDay, eDay, sHr, durHrs, durLabel, qty, pay, pick, drop, wt, notes, coupon, proposedRate, onDone ->
                                    viewModel.placeBookingOrOrder(
                                        listing = l,
                                        customerName = cust,
                                        customerMobileDigits = mobileDigits,
                                        startDay = sDay,
                                        endDay = eDay,
                                        startHour = sHr,
                                        durationHours = durHrs,
                                        durationLabel = durLabel,
                                        quantity = qty,
                                        paymentMethod = pay,
                                        pickupAddress = pick,
                                        dropAddress = drop,
                                        weightKg = wt,
                                        notes = notes,
                                        couponCode = coupon,
                                        proposedRateInr = proposedRate,
                                        notifyContext = context
                                    ) { booking ->
                                        onDone(booking)
                                        confirmedBookingReceipt = booking
                                        initialOrdersTab = 0
                                        navigateTopTab(AppRoutes.ORDERS)
                                    }
                                },
                                onOpenChat = { id, key -> navController.navigate(AppRoutes.chat(id, key)) },
                                onSubmitReview = viewModel::submitReview,
                                onFileDispute = viewModel::fileDispute,
                                onBlockOwner = viewModel::toggleBlockOwner
                            )
                        }

                        composable(
                            route = AppRoutes.CHAT,
                            arguments = listOf(
                                navArgument("listingId") { type = NavType.LongType },
                                navArgument("threadKey") { type = NavType.StringType }
                            )
                        ) { entry ->
                            val listingId = entry.arguments?.getLong("listingId") ?: 0L
                            val threadKey = entry.arguments?.getString("threadKey") ?: "general"
                            ChatThreadScreen(
                                listingId = listingId,
                                threadKey = threadKey,
                                state = state,
                                onBack = { navController.popBackStack() },
                                onSendMessage = viewModel::sendChatMessage,
                                onReportMessage = viewModel::reportMessage,
                                onBlockOwner = viewModel::toggleBlockOwner
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLocationSheet) {
        LocationPickerBottomSheet(
            currentLocation = state.settings.selectedLocation,
            currentRadius = state.settings.searchRadius,
            nearbyListings = state.filteredListings,
            isDetectingGps = state.isDetectingGps,
            isHindi = strings.isHindi,
            onDetectGps = { viewModel.detectGpsLocation(context) },
            onSelectLocation = viewModel::selectLocation,
            onSelectRadius = viewModel::setSearchRadius,
            onDismiss = { showLocationSheet = false }
        )
    }

    confirmedBookingReceipt?.let { receipt ->
        val isHindi = strings.isHindi
        val mod = MarketplaceModule.fromId(receipt.moduleId)
        AlertDialog(
            onDismissRequest = { confirmedBookingReceipt = null },
            icon = { BookingCelebrationBadge() },
            title = {
                Text(
                    if (isHindi) "बुकिंग #${receipt.id} पक्की हुई!"
                    else "Booking #${receipt.id} Confirmed!"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isHindi) "क्या बुक हुआ: ${mod.displayTitle(true)} • ${receipt.subcategory}"
                                else "Booked Item: ${mod.displayTitle(false)} • ${receipt.subcategory}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(receipt.listingTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (isHindi) "प्रदाता: ${receipt.providerName} • कुल ₹${receipt.totalPayable.roundToInt()}"
                                else "Provider: ${receipt.providerName} • Total ₹${receipt.totalPayable.roundToInt()}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = if (isHindi) "आपका 4-अंक हैंडओवर OTP: ${receipt.deliveryOtp}"
                                else "4-Digit Handover OTP: ${receipt.deliveryOtp}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    BookingProcessStepper(
                        bookingStatus = receipt.bookingStatus,
                        otpVerified = receipt.otpVerified,
                        isHindi = isHindi
                    )
                }
            },
            confirmButton = {
                Button(onClick = { confirmedBookingReceipt = null }) {
                    Text(if (isHindi) "लाइव ट्रैकिंग देखें" else "Track Booking")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmedBookingReceipt = null
                    navController.navigate(AppRoutes.chat(receipt.listingId, "booking_${receipt.id}"))
                }) {
                    Text(if (isHindi) "प्रदाता से चैट करें" else "Chat Provider")
                }
            }
        )
    }

    registeredProviderListing?.let { live ->
        val isHindi = strings.isHindi
        AlertDialog(
            onDismissRequest = { registeredProviderListing = null },
            icon = { BookingCelebrationBadge() },
            title = {
                Text(
                    if (isHindi) "आप अब BharatGo पर लाइव हैं!"
                    else "You're Live on BharatGo!"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = live.subcategory,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(live.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "₹${live.priceInr.roundToInt()} ${live.billingUnit} • ${live.cityOrVillage} (${live.pinCode})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    Text(
                        text = if (isHindi) "अब आपके आस-पास के ग्राहक आपको खोज व बुक कर सकेंगे। आने वाली बुकिंग स्वीकार करने और 4-अंक OTP सत्यापित करने के लिए 'पार्टनर डैशबोर्ड' खोलें। आपका मोबाइल नंबर गोपनीय है।"
                        else "Customers nearby can now discover & book you. Open Partner Dashboard anytime to toggle availability, accept bookings & verify 4-digit OTPs. Your mobile number stays private.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    registeredProviderListing = null
                    navController.navigate(AppRoutes.PARTNER_DASHBOARD)
                }) {
                    Text(if (isHindi) "पार्टनर डैशबोर्ड खोलें" else "Open Partner Dashboard")
                }
            },
            dismissButton = {
                TextButton(onClick = { registeredProviderListing = null }) {
                    Text(if (isHindi) "ठीक है" else "Done")
                }
            }
        )
    }
}
