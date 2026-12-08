package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.catalog.MarketplaceModule
import com.example.core.localization.LocalizationProvider
import com.example.core.location.IndiaLocationDirectory
import com.example.core.location.OsmLivePlace
import com.example.core.location.OsmPlaceKind
import com.example.ui.components.OwnerMapPinRateSheet
import com.example.ui.components.PulsingBeaconDot
import com.example.ui.components.createPricePinDrawable
import com.example.ui.components.formatTravelEta
import com.example.ui.components.launchExternalMapDirections
import com.example.ui.components.moduleIcon
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.viewmodel.ListingWithDistance
import com.example.ui.viewmodel.MarketplaceUiState
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

private enum class MapFilterTab(
    val id: String,
    val labelHi: String,
    val labelEn: String
) {
    ALL("all", "सभी पिन", "All Pins"),
    OWNER_PRICED("owner_priced", "मालिक रेट तय", "Owner Priced"),
    RESTAURANTS("restaurants", "रेस्टोरेंट", "Restaurants"),
    HOTELS("hotels", "होटल / स्टे", "Hotels & Stays"),
    HOMES("homes", "घर / कमरा", "Rental Homes"),
    SERVICES("services", "ड्राइवर व काम", "Drivers & Pros"),
    AUTO_EV("auto_ev", "गैराज / EV", "Auto & EV")
}

private sealed interface MapPinItem {
    val pinKey: String
    val latitude: Double
    val longitude: Double
    val distanceKm: Double
    val priceInr: Double

    data class ListingPin(val entry: ListingWithDistance) : MapPinItem {
        override val pinKey: String = "listing_${entry.listing.id}"
        override val latitude: Double = entry.listing.latitude
        override val longitude: Double = entry.listing.longitude
        override val distanceKm: Double = entry.distanceKm
        override val priceInr: Double = entry.listing.priceInr
    }

    data class RealOsmPin(val place: OsmLivePlace, override val distanceKm: Double) : MapPinItem {
        override val pinKey: String = "osm_${place.osmId}"
        override val latitude: Double = place.latitude
        override val longitude: Double = place.longitude
        override val priceInr: Double = place.suggestedPriceInr
    }
}

private fun configureOsmInternalStorage(context: Context) {
    val osmBase = File(context.cacheDir, "osmdroid").apply { mkdirs() }
    val osmTiles = File(osmBase, "tiles").apply { mkdirs() }
    Configuration.getInstance().apply {
        userAgentValue = context.packageName
        osmdroidBasePath = osmBase
        osmdroidTileCache = osmTiles
    }
}

@Composable
fun RealMapScreen(
    state: MarketplaceUiState,
    onDetectGps: () -> Unit,
    onOpenLocationPicker: () -> Unit,
    onFetchOsmPlaces: (lat: Double, lng: Double, forceRefresh: Boolean) -> Unit,
    onOpenListingDetail: (Long) -> Unit,
    onQuickBookOrCart: (Long, Boolean) -> Unit,
    onOpenChat: (Long, String) -> Unit,
    onOpenOrBookOsmPlace: (OsmLivePlace, autoBook: Boolean, goToChat: Boolean) -> Unit,
    onClaimOsmPlaceWithOwnerRate: (
        osmPlace: OsmLivePlace,
        ownerName: String,
        mobileDigitsOnly: String,
        priceInr: Double,
        billingUnit: String,
        rateNegotiable: Boolean,
        minChargeInr: Double,
        rateNote: String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onPublishOwnerMapPin: (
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
        codEligible: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val isHindi = strings.isHindi

    var selectedFilter by remember { mutableStateOf(MapFilterTab.ALL) }
    var budgetCapInr by remember { mutableStateOf<Double?>(null) }
    var selectedPinKey by remember { mutableStateOf<String?>(null) }
    var isDropPinMode by remember { mutableStateOf(false) }
    var dropPinTarget by remember { mutableStateOf<GeoPoint?>(null) }
    var claimingOsmPlace by remember { mutableStateOf<OsmLivePlace?>(null) }

    val centerLoc = state.settings.selectedLocation

    LaunchedEffect(centerLoc.latitude, centerLoc.longitude) {
        onFetchOsmPlaces(centerLoc.latitude, centerLoc.longitude, false)
    }

    val existingOsmCloudIds = remember(state.allListings) {
        state.allListings.mapNotNull { l -> l.cloudId.takeIf { it.startsWith("osm_") } }.toSet()
    }

    val mapPins = remember(
        state.allListings,
        state.liveOsmPlaces,
        centerLoc,
        selectedFilter,
        budgetCapInr,
        existingOsmCloudIds
    ) {
        val partnerPins = state.allListings
            .filter { it.isActive }
            .filter { budgetCapInr == null || it.priceInr <= budgetCapInr!! }
            .filter { listing ->
                when (selectedFilter) {
                    MapFilterTab.ALL -> true
                    MapFilterTab.OWNER_PRICED -> true
                    MapFilterTab.HOMES -> listing.moduleId == MarketplaceModule.PROPERTY.id
                    MapFilterTab.HOTELS -> listing.subcategory.contains("Hotel", true) ||
                        listing.subcategory.contains("Lodge", true) ||
                        listing.subcategory.contains("Resort", true) ||
                        listing.subcategory.contains("Guest House", true) ||
                        listing.subcategory.contains("Villa", true)
                    MapFilterTab.RESTAURANTS -> listing.moduleId == MarketplaceModule.RESTAURANTS.id &&
                        !listing.subcategory.contains("Hotel", true) &&
                        !listing.subcategory.contains("Lodge", true) &&
                        !listing.subcategory.contains("Resort", true)
                    MapFilterTab.AUTO_EV -> listing.moduleId == MarketplaceModule.AUTO_CARE_ROADSIDE.id ||
                        listing.moduleId == MarketplaceModule.VEHICLES.id
                    MapFilterTab.SERVICES -> listing.moduleId in listOf(
                        MarketplaceModule.HUMAN_SERVICES.id,
                        MarketplaceModule.HEALTHCARE.id,
                        MarketplaceModule.DELIVERY_LOGISTICS.id,
                        MarketplaceModule.AGRICULTURE.id,
                        MarketplaceModule.BEAUTY_WELLNESS.id,
                        MarketplaceModule.SOLAR_TECH_SMART.id
                    )
                }
            }
            .map { l ->
                val dist = IndiaLocationDirectory.haversineKm(
                    centerLoc.latitude, centerLoc.longitude,
                    l.latitude, l.longitude
                )
                MapPinItem.ListingPin(ListingWithDistance(l, dist))
            }

        val liveOsmPins = if (selectedFilter == MapFilterTab.OWNER_PRICED) {
            emptyList()
        } else {
            state.liveOsmPlaces
                .filter { place -> "osm_${place.osmId}" !in existingOsmCloudIds }
                .filter { budgetCapInr == null || it.suggestedPriceInr <= budgetCapInr!! }
                .filter { place ->
                    when (selectedFilter) {
                        MapFilterTab.ALL -> true
                        MapFilterTab.OWNER_PRICED -> false
                        MapFilterTab.RESTAURANTS -> place.kind == OsmPlaceKind.RESTAURANT
                        MapFilterTab.HOTELS -> place.kind == OsmPlaceKind.HOTEL
                        MapFilterTab.HOMES -> place.kind == OsmPlaceKind.HOTEL &&
                            (place.subcategory.contains("Lodge", true) || place.subcategory.contains("Hostel", true))
                        MapFilterTab.AUTO_EV -> place.kind == OsmPlaceKind.AUTO_EV
                        MapFilterTab.SERVICES -> place.kind in listOf(
                            OsmPlaceKind.HEALTHCARE,
                            OsmPlaceKind.SALON_FITNESS,
                            OsmPlaceKind.SHOP
                        )
                    }
                }
                .map { place ->
                    val dist = IndiaLocationDirectory.haversineKm(
                        centerLoc.latitude, centerLoc.longitude,
                        place.latitude, place.longitude
                    )
                    MapPinItem.RealOsmPin(place, dist)
                }
        }

        (partnerPins + liveOsmPins).sortedBy { it.distanceKm }
    }

    val selectedPin = remember(mapPins, selectedPinKey) {
        mapPins.firstOrNull { it.pinKey == selectedPinKey } ?: mapPins.firstOrNull()
    }

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) onDetectGps()
    }

    val mapView = remember {
        configureOsmInternalStorage(context.applicationContext)
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(13.8)
            controller.setCenter(GeoPoint(centerLoc.latitude, centerLoc.longitude))
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    LaunchedEffect(centerLoc) {
        mapView.controller.animateTo(GeoPoint(centerLoc.latitude, centerLoc.longitude), 13.8, 650L)
    }

    // Draw route polyline, tap-to-drop-pin receiver, and crisp custom Price-Tag Markers
    LaunchedEffect(mapPins, selectedPin?.pinKey, centerLoc, isHindi, isDropPinMode) {
        mapView.overlays.clear()

        if (isDropPinMode) {
            val tapOverlay = MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                    p?.let {
                        dropPinTarget = it
                        isDropPinMode = false
                    }
                    return true
                }
                override fun longPressHelper(p: GeoPoint?): Boolean = false
            })
            mapView.overlays.add(tapOverlay)
        }

        // Route line from user's location center to selected map pin
        selectedPin?.let { sel ->
            val routeLine = Polyline().apply {
                addPoint(GeoPoint(centerLoc.latitude, centerLoc.longitude))
                addPoint(GeoPoint(sel.latitude, sel.longitude))
                outlinePaint.color = AndroidColor.parseColor("#0B6E68")
                outlinePaint.strokeWidth = 7f
            }
            mapView.overlays.add(routeLine)
        }

        val centerMarker = Marker(mapView).apply {
            position = GeoPoint(centerLoc.latitude, centerLoc.longitude)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            title = if (isHindi) "आपका क्षेत्र: ${centerLoc.cityOrVillage}" else "Your Area: ${centerLoc.cityOrVillage}"
            snippet = "PIN ${centerLoc.pinCode}"
        }
        mapView.overlays.add(centerMarker)

        mapPins.take(75).forEach { pin ->
            val isSelected = pin.pinKey == selectedPin?.pinKey
            val titleStr: String
            val snippetStr: String
            val shortChipLabel: String
            val isOwnerVerified: Boolean
            val pinColor: Int

            when (pin) {
                is MapPinItem.ListingPin -> {
                    val l = pin.entry.listing
                    titleStr = l.title
                    snippetStr = "₹${l.priceInr.roundToInt()} ${l.billingUnit} • ${l.ownerName}"
                    shortChipLabel = l.subcategory.split(" ").firstOrNull().orEmpty()
                    isOwnerVerified = true
                    pinColor = if (isSelected) AndroidColor.parseColor("#C2410C") else AndroidColor.parseColor("#0B6E68")
                }
                is MapPinItem.RealOsmPin -> {
                    val p = pin.place
                    titleStr = p.displayName(isHindi)
                    snippetStr = "₹${p.suggestedPriceInr.roundToInt()} ${if (isHindi) p.billingUnitHi else p.billingUnitEn} • ${p.cuisineOrCategory}"
                    shortChipLabel = p.displayName(isHindi).split(" ").firstOrNull().orEmpty()
                    isOwnerVerified = false
                    pinColor = when {
                        isSelected -> AndroidColor.parseColor("#C2410C")
                        p.kind == OsmPlaceKind.RESTAURANT -> AndroidColor.parseColor("#B45309")
                        p.kind == OsmPlaceKind.HOTEL -> AndroidColor.parseColor("#1D4ED8")
                        p.kind == OsmPlaceKind.HEALTHCARE -> AndroidColor.parseColor("#047857")
                        p.kind == OsmPlaceKind.AUTO_EV -> AndroidColor.parseColor("#334155")
                        p.kind == OsmPlaceKind.SALON_FITNESS -> AndroidColor.parseColor("#9D174D")
                        else -> AndroidColor.parseColor("#475569")
                    }
                }
            }

            val marker = Marker(mapView).apply {
                position = GeoPoint(pin.latitude, pin.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                icon = createPricePinDrawable(
                    context = context,
                    priceInr = pin.priceInr.roundToInt(),
                    shortLabel = shortChipLabel,
                    isSelected = isSelected,
                    isOwnerVerified = isOwnerVerified,
                    bgColorInt = pinColor,
                    borderColorInt = AndroidColor.parseColor("#E2E8F0")
                )
                title = titleStr
                snippet = snippetStr
                setOnMarkerClickListener { _, _ ->
                    selectedPinKey = pin.pinKey
                    mapView.controller.animateTo(GeoPoint(pin.latitude, pin.longitude))
                    true
                }
            }
            mapView.overlays.add(marker)
        }
        mapView.invalidate()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier
                .fillMaxSize()
                .testTag("real_osm_map_view")
        )

        // Top Controls Overlay
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 6.dp,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PulsingBeaconDot(color = MaterialTheme.colorScheme.secondary, sizeDp = 11f)
                            Text(
                                text = if (isHindi) "BharatGo लाइव रेट मैप (${mapPins.size})" else "BharatGo Live Rate Map (${mapPins.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${centerLoc.shortLabel()} • PIN ${centerLoc.pinCode}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalIconButton(
                            onClick = onOpenLocationPicker,
                            modifier = Modifier.testTag("map_city_picker_btn")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = if (isHindi) "शहर बदलें" else "Change City")
                        }
                        FilledIconButton(
                            onClick = {
                                val fineGranted = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.ACCESS_FINE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                val coarseGranted = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.ACCESS_COARSE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                if (fineGranted || coarseGranted) {
                                    onDetectGps()
                                } else {
                                    gpsPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.testTag("map_gps_center_btn")
                        ) {
                            if (state.isDetectingGps) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Filled.MyLocation, contentDescription = if (isHindi) "मेरा GPS" else "My GPS")
                            }
                        }
                    }
                }
            }

            // Category & Budget Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(MapFilterTab.entries) { tab ->
                    val selected = tab == selectedFilter
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedFilter = tab
                            selectedPinKey = null
                        },
                        label = { Text(if (isHindi) tab.labelHi else tab.labelEn) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        ),
                        modifier = Modifier.testTag("map_filter_${tab.id}")
                    )
                }
                item {
                    FilterChip(
                        selected = budgetCapInr == 500.0,
                        onClick = { budgetCapInr = if (budgetCapInr == 500.0) null else 500.0 },
                        label = { Text(if (isHindi) "₹500 तक" else "Under ₹500") },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = budgetCapInr == 1500.0,
                        onClick = { budgetCapInr = if (budgetCapInr == 1500.0) null else 1500.0 },
                        label = { Text(if (isHindi) "₹1,500 तक" else "Under ₹1,500") },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        )
                    )
                }
            }

            // Dual Action Pill Row: Reload Real Places + Owner Drop-Pin Rate Studio
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = {
                        val center = mapView.mapCenter
                        onFetchOsmPlaces(center.latitude, center.longitude, true)
                    },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f),
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.weight(1f).testTag("map_search_area_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (state.isLoadingOsmPlaces) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Explore, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isHindi) "इस क्षेत्र के असली स्थान" else "Scan This Area",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = { isDropPinMode = !isDropPinMode },
                    shape = RoundedCornerShape(50),
                    color = if (isDropPinMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
                    modifier = Modifier.weight(1.1f).testTag("map_drop_pin_toggle_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            if (isDropPinMode) Icons.Filled.TouchApp else Icons.Filled.AddLocationAlt,
                            contentDescription = null,
                            tint = if (isDropPinMode) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = when {
                                isDropPinMode && isHindi -> "अब मैप पर टैप करें!"
                                isDropPinMode -> "Tap Map Spot Now!"
                                isHindi -> "अपना पिन व रेट लगाएं"
                                else -> "Drop Pin & Set Rate"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDropPinMode) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Bottom Selected Pin Sheet + Quick Horizontal Switcher
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (mapPins.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(mapPins.take(16), key = { "strip_${it.pinKey}" }) { pin ->
                        val active = pin.pinKey == selectedPin?.pinKey
                        val title = when (pin) {
                            is MapPinItem.ListingPin -> pin.entry.listing.title
                            is MapPinItem.RealOsmPin -> pin.place.displayName(isHindi)
                        }
                        Surface(
                            onClick = {
                                selectedPinKey = pin.pinKey
                                mapView.controller.animateTo(GeoPoint(pin.latitude, pin.longitude))
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            shadowElevation = 4.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "₹${pin.priceInr.roundToInt()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 120.dp)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = selectedPin,
                transitionSpec = {
                    (slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)
                    ) + fadeIn()) togetherWith (slideOutVertically { it / 2 } + fadeOut())
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                label = "map_pin_sheet"
            ) { pin ->
                when (pin) {
                    is MapPinItem.ListingPin -> {
                        val l = pin.entry.listing
                        val mod = MarketplaceModule.fromId(l.moduleId)
                        val etaText = formatTravelEta(pin.distanceKm, isHindi)
                        ElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("map_selected_pin_card"),
                            shape = RoundedCornerShape(20.dp),
                            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(moduleIcon(mod), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = EmeraldSuccessContainer
                                                ) {
                                                    Text(
                                                        text = if (isHindi) "मालिक रेट तय" else "OWNER RATE",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = EmeraldSuccess,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "${String.format(Locale.US, "%.1f", pin.distanceKm)} km",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Text(
                                                text = l.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "₹${l.priceInr.roundToInt()}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(l.billingUnit, style = MaterialTheme.typography.labelSmall)
                                    }
                                }

                                Text(
                                    text = "${l.ownerName} • $etaText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { launchExternalMapDirections(context, l.latitude, l.longitude, l.title) },
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Icon(Icons.Filled.Directions, contentDescription = if (isHindi) "रास्ता" else "Route", modifier = Modifier.size(16.dp))
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenChat(l.id, "listing_${l.id}") },
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenListingDetail(l.id) },
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Text(if (isHindi) "विवरण" else "Details")
                                    }
                                    Button(
                                        onClick = {
                                            onQuickBookOrCart(l.id, l.moduleId == MarketplaceModule.BUY_SELL.id)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("map_book_now_btn")
                                    ) {
                                        Icon(Icons.Filled.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (l.moduleId == MarketplaceModule.BUY_SELL.id) {
                                                if (isHindi) "कार्ट" else "Cart"
                                            } else {
                                                if (isHindi) "बुक करें" else "Book Now"
                                            },
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is MapPinItem.RealOsmPin -> {
                        val p = pin.place
                        val etaText = formatTravelEta(pin.distanceKm, isHindi)
                        val icon = when (p.kind) {
                            OsmPlaceKind.RESTAURANT -> Icons.Filled.Restaurant
                            OsmPlaceKind.HOTEL -> Icons.Filled.Hotel
                            OsmPlaceKind.HEALTHCARE -> Icons.Filled.LocalHospital
                            OsmPlaceKind.AUTO_EV -> Icons.Filled.CarRepair
                            OsmPlaceKind.SALON_FITNESS -> Icons.Filled.FaceRetouchingNatural
                            OsmPlaceKind.SHOP -> Icons.Filled.Storefront
                        }
                        ElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("map_selected_osm_pin_card"),
                            shape = RoundedCornerShape(20.dp),
                            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                            }
                                        }
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = EmeraldSuccessContainer
                                                ) {
                                                    Text(
                                                        text = if (isHindi) "असली मैप स्थान" else "LIVE REAL PLACE",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = EmeraldSuccess,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "${String.format(Locale.US, "%.1f", pin.distanceKm)} km",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Text(
                                                text = p.displayName(isHindi),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "₹${p.suggestedPriceInr.roundToInt()}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = if (isHindi) p.billingUnitHi else p.billingUnitEn,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }

                                val subDetail = listOf(
                                    p.cuisineOrCategory,
                                    etaText,
                                    p.addressLine.ifBlank { centerLoc.shortLabel() }
                                ).filter { it.isNotBlank() }.joinToString(" • ")

                                Text(
                                    text = subDetail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                // Owner Claim Bar + Action Row
                                Surface(
                                    onClick = { claimingOsmPlace = p },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                                    modifier = Modifier.fillMaxWidth().testTag("map_claim_owner_rate_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (isHindi) "क्या आप इसके मालिक हैं? अपना असली रेट तय करें"
                                            else "Are you the owner? Set your own live rate",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = if (isHindi) "रेट सेट करें →" else "Set Rate →",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { launchExternalMapDirections(context, p.latitude, p.longitude, p.displayName(isHindi)) },
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Icon(Icons.Filled.Directions, contentDescription = if (isHindi) "रास्ता" else "Route", modifier = Modifier.size(16.dp))
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenOrBookOsmPlace(p, false, true) },
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenOrBookOsmPlace(p, false, false) },
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Text(if (isHindi) "विवरण" else "Details")
                                    }
                                    Button(
                                        onClick = { onOpenOrBookOsmPlace(p, true, false) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("map_book_real_place_btn")
                                    ) {
                                        Icon(Icons.Filled.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = when (p.kind) {
                                                OsmPlaceKind.RESTAURANT -> if (isHindi) "टेबल बुक" else "Book Table"
                                                OsmPlaceKind.HOTEL -> if (isHindi) "रूम बुक" else "Book Room"
                                                else -> if (isHindi) "बुक करें" else "Book Now"
                                            },
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    null -> {}
                }
            }
        }
    }

    dropPinTarget?.let { geo ->
        OwnerMapPinRateSheet(
            latitude = geo.latitude,
            longitude = geo.longitude,
            isHindi = isHindi,
            defaultOwnerName = state.userProfile.displayName,
            cityLabel = centerLoc.cityOrVillage,
            onPublishNewPin = { mod, sub, title, desc, owner, mob, price, unit, negotiable, minCharge, note, cod ->
                onPublishOwnerMapPin(
                    mod, sub, title, desc, owner, mob, price, unit, negotiable, minCharge, note,
                    geo.latitude, geo.longitude, cod
                )
            },
            onDismiss = { dropPinTarget = null }
        )
    }

    claimingOsmPlace?.let { osmPlace ->
        OwnerMapPinRateSheet(
            latitude = osmPlace.latitude,
            longitude = osmPlace.longitude,
            isHindi = isHindi,
            defaultOwnerName = state.userProfile.displayName,
            cityLabel = centerLoc.cityOrVillage,
            claimingOsmPlace = osmPlace,
            onClaimOsmPlace = { place, owner, mob, price, unit, negotiable, minCharge, note ->
                onClaimOsmPlaceWithOwnerRate(place, owner, mob, price, unit, negotiable, minCharge, note)
                selectedPinKey = null
            },
            onDismiss = { claimingOsmPlace = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapPinPickerBottomSheet(
    initialLat: Double,
    initialLng: Double,
    isHindi: Boolean,
    onConfirmPin: (Double, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var pickedLat by remember { mutableDoubleStateOf(initialLat) }
    var pickedLng by remember { mutableDoubleStateOf(initialLng) }

    val mapView = remember {
        configureOsmInternalStorage(context.applicationContext)
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(14.0)
            controller.setCenter(GeoPoint(initialLat, initialLng))
        }
    }

    LaunchedEffect(pickedLat, pickedLng) {
        mapView.overlays.clear()
        val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                p?.let {
                    pickedLat = it.latitude
                    pickedLng = it.longitude
                }
                return true
            }
            override fun longPressHelper(p: GeoPoint?): Boolean = false
        })
        mapView.overlays.add(eventsOverlay)
        val pin = Marker(mapView).apply {
            position = GeoPoint(pickedLat, pickedLng)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            title = if (isHindi) "चयनित पिन स्थान" else "Selected Pin"
        }
        mapView.overlays.add(pin)
        mapView.invalidate()
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isHindi) "मैप पर सटीक स्थान पिन चुनें" else "Tap Map to Pick Exact Location Pin",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = String.format(
                    Locale.US,
                    "Lat: %.5f, Lng: %.5f",
                    pickedLat,
                    pickedLng
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
            ) {
                AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
            }
            Button(
                onClick = {
                    onConfirmPin(pickedLat, pickedLng)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isHindi) "यह मैप पिन पक्का करें" else "Confirm This Map Pin")
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
