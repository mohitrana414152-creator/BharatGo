package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.core.catalog.MarketplaceModule
import com.example.core.localization.LocalizationProvider
import com.example.core.location.IndiaLocationDirectory
import com.example.core.location.OsmLivePlace
import com.example.core.location.OsmPlaceKind
import com.example.ui.components.PulsingBeaconDot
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
import java.io.File
import kotlin.math.roundToInt

private enum class MapFilterTab(
    val id: String,
    val labelHi: String,
    val labelEn: String
) {
    ALL("all", "सभी पिन", "All Pins"),
    RESTAURANTS("restaurants", "असली रेस्टोरेंट", "Restaurants"),
    HOTELS("hotels", "होटल व स्टे", "Hotels & Stays"),
    HOMES("homes", "घर / कमरा किराया", "Rental Homes"),
    SERVICES("services", "ड्राइवर व सेवाएं", "Drivers & Pros")
}

private sealed interface MapPinItem {
    val pinKey: String
    val latitude: Double
    val longitude: Double
    val distanceKm: Double

    data class ListingPin(val entry: ListingWithDistance) : MapPinItem {
        override val pinKey: String = "listing_${entry.listing.id}"
        override val latitude: Double = entry.listing.latitude
        override val longitude: Double = entry.listing.longitude
        override val distanceKm: Double = entry.distanceKm
    }

    data class RealOsmPin(val place: OsmLivePlace, override val distanceKm: Double) : MapPinItem {
        override val pinKey: String = "osm_${place.osmId}"
        override val latitude: Double = place.latitude
        override val longitude: Double = place.longitude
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
    onOpenOrBookOsmPlace: (OsmLivePlace, autoBook: Boolean, goToChat: Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val isHindi = strings.isHindi

    var selectedFilter by remember { mutableStateOf(MapFilterTab.ALL) }
    var selectedPinKey by remember { mutableStateOf<String?>(null) }

    val centerLoc = state.settings.selectedLocation

    // Auto-fetch real OpenStreetMap restaurants, hotels & places whenever location changes
    LaunchedEffect(centerLoc.latitude, centerLoc.longitude) {
        onFetchOsmPlaces(centerLoc.latitude, centerLoc.longitude, false)
    }

    val existingOsmCloudIds = remember(state.allListings) {
        state.allListings.mapNotNull { l -> l.cloudId.takeIf { it.startsWith("osm_") } }.toSet()
    }

    val mapPins = remember(state.allListings, state.liveOsmPlaces, centerLoc, selectedFilter, existingOsmCloudIds) {
        val partnerPins = state.allListings
            .filter { it.isActive }
            .filter { listing ->
                when (selectedFilter) {
                    MapFilterTab.ALL -> true
                    MapFilterTab.HOMES -> listing.moduleId == MarketplaceModule.PROPERTY.id
                    MapFilterTab.HOTELS -> listing.subcategory.contains("Hotel", true) ||
                        listing.subcategory.contains("Homestay", true) ||
                        listing.subcategory.contains("Guest House", true) ||
                        listing.subcategory.contains("Villa", true)
                    MapFilterTab.RESTAURANTS -> listing.moduleId == MarketplaceModule.RESTAURANTS.id &&
                        !listing.subcategory.contains("Hotel", true) &&
                        !listing.subcategory.contains("Guest House", true)
                    MapFilterTab.SERVICES -> listing.moduleId in listOf(
                        MarketplaceModule.HUMAN_SERVICES.id,
                        MarketplaceModule.HEALTHCARE.id,
                        MarketplaceModule.VEHICLES.id,
                        MarketplaceModule.DELIVERY_LOGISTICS.id,
                        MarketplaceModule.AGRICULTURE.id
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

        val liveOsmPins = state.liveOsmPlaces
            .filter { place -> "osm_${place.osmId}" !in existingOsmCloudIds }
            .filter { place ->
                when (selectedFilter) {
                    MapFilterTab.ALL -> true
                    MapFilterTab.RESTAURANTS -> place.kind == OsmPlaceKind.RESTAURANT
                    MapFilterTab.HOTELS -> place.kind == OsmPlaceKind.HOTEL
                    MapFilterTab.HOMES -> place.kind == OsmPlaceKind.HOTEL &&
                        (place.subcategory.contains("Guest", true) || place.subcategory.contains("Hostel", true))
                    MapFilterTab.SERVICES -> place.kind == OsmPlaceKind.HEALTHCARE || place.kind == OsmPlaceKind.SHOP
                }
            }
            .map { place ->
                val dist = IndiaLocationDirectory.haversineKm(
                    centerLoc.latitude, centerLoc.longitude,
                    place.latitude, place.longitude
                )
                MapPinItem.RealOsmPin(place, dist)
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
            controller.setZoom(13.5)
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

    // Center camera whenever user changes city or GPS fix updates
    LaunchedEffect(centerLoc) {
        mapView.controller.animateTo(GeoPoint(centerLoc.latitude, centerLoc.longitude), 13.6, 700L)
    }

    // Refresh map markers whenever filtered listings or live OSM places change
    LaunchedEffect(mapPins, centerLoc, isHindi) {
        mapView.overlays.clear()

        val centerMarker = Marker(mapView).apply {
            position = GeoPoint(centerLoc.latitude, centerLoc.longitude)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            title = if (isHindi) "आपका चयनित क्षेत्र: ${centerLoc.cityOrVillage}" else "Selected Area: ${centerLoc.cityOrVillage}"
            snippet = "PIN ${centerLoc.pinCode}"
        }
        mapView.overlays.add(centerMarker)

        mapPins.take(75).forEach { pin ->
            val titleStr: String
            val snippetStr: String
            when (pin) {
                is MapPinItem.ListingPin -> {
                    val l = pin.entry.listing
                    titleStr = l.title
                    snippetStr = "₹${l.priceInr.roundToInt()} ${l.billingUnit} • ${l.subcategory}"
                }
                is MapPinItem.RealOsmPin -> {
                    val p = pin.place
                    titleStr = "${p.displayName(isHindi)} (LIVE MAP)"
                    snippetStr = "₹${p.suggestedPriceInr.roundToInt()} ${if (isHindi) p.billingUnitHi else p.billingUnitEn} • ${p.cuisineOrCategory}"
                }
            }
            val marker = Marker(mapView).apply {
                position = GeoPoint(pin.latitude, pin.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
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

        // Top Floating Filter & Location Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                            PulsingBeaconDot(color = MaterialTheme.colorScheme.secondary, sizeDp = 12f)
                            Text(
                                text = if (isHindi) "BharatGo लाइव मैप (${mapPins.size} पिन)" else "BharatGo Live Map (${mapPins.size} pins)",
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
            }

            // Search current panned map center for real OpenStreetMap Restaurants & Hotels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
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
                    modifier = Modifier.testTag("map_search_area_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.isLoadingOsmPlaces) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                Icons.Filled.Restaurant,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = if (state.isLoadingOsmPlaces) {
                                if (isHindi) "असली रेस्टोरेंट व होटल खोज रहे हैं..." else "Fetching real restaurants & hotels..."
                            } else {
                                if (isHindi) "यहाँ के असली रेस्टोरेंट / होटल लोड करें" else "Search Real Places Here"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Bottom Selected Map Pin Card with smooth spring transition & 1-Tap Book Now
        AnimatedContent(
            targetState = selectedPin,
            transitionSpec = {
                (slideInVertically(
                    initialOffsetY = { it / 2 },
                    animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)
                ) + fadeIn()) togetherWith (slideOutVertically { it / 2 } + fadeOut())
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(12.dp),
            label = "map_pin_sheet"
        ) { pin ->
            when (pin) {
                is MapPinItem.ListingPin -> {
                    val l = pin.entry.listing
                    val mod = MarketplaceModule.fromId(l.moduleId)
                    val isLiveOsm = l.cloudId.startsWith("osm_")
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
                                            Text(
                                                text = "${l.subcategory} • ${pin.distanceKm.roundToInt()} km",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (isLiveOsm) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = EmeraldSuccessContainer
                                                ) {
                                                    Text(
                                                        text = "LIVE MAP",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = EmeraldSuccess,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = l.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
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
                                text = "${l.ownerName} • ${l.cityOrVillage}, ${l.district} (${l.pinCode})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onOpenChat(l.id, "listing_${l.id}") },
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isHindi) "चैट" else "Chat")
                                }
                                OutlinedButton(
                                    onClick = { onOpenListingDetail(l.id) },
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
                    val icon = when (p.kind) {
                        OsmPlaceKind.RESTAURANT -> Icons.Filled.Restaurant
                        OsmPlaceKind.HOTEL -> Icons.Filled.Hotel
                        OsmPlaceKind.HEALTHCARE -> Icons.Filled.LocalHospital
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
                                                text = "${String.format(java.util.Locale.US, "%.1f", pin.distanceKm)} km",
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
                                p.addressLine.ifBlank { centerLoc.shortLabel() },
                                p.openingHours
                            ).filter { it.isNotBlank() }.joinToString(" • ")

                            Text(
                                text = subDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onOpenOrBookOsmPlace(p, false, true) },
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isHindi) "पूछें" else "Ask")
                                }
                                OutlinedButton(
                                    onClick = { onOpenOrBookOsmPlace(p, false, false) },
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
                                            OsmPlaceKind.RESTAURANT -> if (isHindi) "टेबल / ऑर्डर बुक" else "Book Table"
                                            OsmPlaceKind.HOTEL -> if (isHindi) "रूम बुक करें" else "Book Room"
                                            else -> if (isHindi) "अभी बुक करें" else "Book Now"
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
                    java.util.Locale.US,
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
