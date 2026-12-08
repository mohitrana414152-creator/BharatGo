package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.catalog.MarketplaceModule
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalizationProvider
import com.example.core.location.IndiaLocationDirectory
import com.example.core.location.OsmLivePlace
import com.example.ui.components.*
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.viewmodel.ListingWithDistance
import com.example.ui.viewmodel.MarketplaceUiState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    state: MarketplaceUiState,
    onOpenLocationPicker: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenExplore: (MarketplaceModule?) -> Unit,
    onOpenLiveMap: () -> Unit = {},
    onOpenAssistant: (String?) -> Unit,
    onOpenListingDetail: (Long) -> Unit,
    onQuickBookOrCart: (Long, Boolean) -> Unit,
    onOpenOrBookOsmPlace: (OsmLivePlace, Boolean) -> Unit = { _, _ -> },
    onOpenChat: (Long, String) -> Unit,
    onToggleWishlist: (Long) -> Unit,
    onOpenCreateListing: () -> Unit,
    onOpenDriverSignup: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onOpenCart: () -> Unit,
    onOpenIntegrations: () -> Unit,
    onSearchSubmit: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val isHindi = strings.isHindi
    val listState = rememberLazyListState()
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleNotifications(true) else onToggleNotifications(false)
    }
    val scope = rememberCoroutineScope()
    val heroCollapse by rememberHeroCollapseProgress(listState, collapseRangePx = 380f)
    val scrollFraction by rememberListScrollFraction(listState)
    val showScrollTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex >= 2 || listState.firstVisibleItemScrollOffset > 520 }
    }

    var inlineQuery by remember { mutableStateOf("") }
    val launchVoice = rememberVoiceInputLauncher(
        onTextRecognized = { spoken ->
            inlineQuery = spoken
            onOpenAssistant(spoken)
        },
        onPermissionDenied = { },
        promptHindi = isHindi
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_lazy_column"),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            // 1. Parallax Scroll-Animated Hero Banner
            item(key = "hero_banner") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(302.dp)
                        .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_bharat_hero_1796568820822),
                        contentDescription = strings.appName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationY = heroCollapse * 95f
                                val zoom = 1f + (heroCollapse * 0.08f)
                                scaleX = zoom
                                scaleY = zoom
                                alpha = (1f - heroCollapse * 0.35f).coerceIn(0.6f, 1f)
                            }
                    )
                    // Deep editorial scrim overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xC0082523),
                                        Color(0x730D4A46),
                                        Color(0xEB071F1D)
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .graphicsLayer {
                                translationY = -heroCollapse * 32f
                                alpha = (1f - heroCollapse * 1.15f).coerceIn(0f, 1f)
                            },
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top bar inside hero
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onOpenLocationPicker,
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                                modifier = Modifier.testTag("hero_location_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.LocationOn,
                                        contentDescription = strings.tapToChangeLocation,
                                        tint = Color(0xFFFFB591),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${state.settings.selectedLocation.shortLabel()} • ${state.settings.searchRadius.display(isHindi)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        Icons.Filled.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    onClick = onToggleLanguage,
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                    modifier = Modifier.testTag("language_toggle_btn")
                                ) {
                                    Text(
                                        text = strings.switchLanguageLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }

                                BadgedBox(
                                    badge = {
                                        if (state.cartItems.isNotEmpty()) {
                                            Badge { Text("${state.cartItems.sumOf { it.quantity }}") }
                                        }
                                    }
                                ) {
                                    Surface(
                                        onClick = onOpenCart,
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.20f),
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("home_cart_btn")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Filled.ShoppingCart,
                                                contentDescription = if (isHindi) "कार्ट" else "Cart",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.5.dp, Color(0xFFF5B747)),
                                    shadowElevation = 6.dp,
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_bharatgo_brand_icon_1796730056177),
                                        contentDescription = strings.appName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "BharatGo",
                                            style = MaterialTheme.typography.displayLarge,
                                            color = Color.White
                                        )
                                        Surface(
                                            onClick = onOpenLiveMap,
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.secondary
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                PulsingBeaconDot(color = Color.White, sizeDp = 9f)
                                                Text(
                                                    text = if (isHindi) "लाइव मैप • भारतगो" else "LIVE MAP",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Text(
                                text = strings.tagline,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }

                        // Integrated Hero Search + Voice Bar
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                TextField(
                                    value = inlineQuery,
                                    onValueChange = { inlineQuery = it },
                                    placeholder = {
                                        Text(
                                            strings.searchPlaceholder,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    },
                                    singleLine = true,
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("home_search_field")
                                )
                                IconButton(
                                    onClick = launchVoice,
                                    modifier = Modifier.testTag("home_voice_btn")
                                ) {
                                    Icon(
                                        Icons.Filled.Mic,
                                        contentDescription = if (isHindi) "बोलकर खोजें" else "Voice search",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                FilledIconButton(
                                    onClick = { onSearchSubmit(inlineQuery) },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("home_search_submit_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = if (isHindi) "खोजें" else "Search")
                                }
                            }
                        }
                    }
                }
            }

            // 2. Quick AI Assistant & Partner Action Strip
            item(key = "quick_actions") {
                StaggeredSpringReveal(delayMillis = 70) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .scrollFocusMotion(listState, "quick_actions"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ElevatedCard(
                        onClick = { onOpenAssistant(null) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_ai_card"),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Column {
                                Text(strings.aiGuideCta, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    strings.aiGuideSub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    ElevatedCard(
                        onClick = onOpenCreateListing,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_post_listing_card"),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.AddBusiness,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            Column {
                                Text(strings.quickPublishCta, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    strings.quickPublishSub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
                }
            }

            // 2B. Real Map, Provider Registration & Notification Alerts Strip
            item(key = "driver_and_alerts_strip") {
                StaggeredSpringReveal(delayMillis = 150) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedCard(
                        onClick = onOpenLiveMap,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_live_map_card"),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Filled.Map,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    if (isHindi) "लाइव मैप" else "Live Map",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    if (isHindi) "घर, होटल, खाना" else "Homes & Dining",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    OutlinedCard(
                        onClick = onOpenDriverSignup,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_driver_signup_card"),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.WorkOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    if (isHindi) "सेवा प्रदाता जुड़ें" else "Join as Provider",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    if (isHindi) "ड्राइवर, नर्स, कारीगर (10s)" else "Driver, Nurse, Pro (10s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    val alertsOn = state.settings.notificationsEnabled
                    OutlinedCard(
                        onClick = {
                            if (alertsOn) {
                                onToggleNotifications(false)
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onToggleNotifications(true)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_notifications_toggle_card"),
                        border = BorderStroke(
                            1.dp,
                            if (alertsOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = if (alertsOn) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surfaceContainerLowest
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                if (alertsOn) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsNone,
                                contentDescription = null,
                                tint = if (alertsOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    if (alertsOn) (if (isHindi) "अलर्ट चालू हैं" else "Alerts On")
                                    else (if (isHindi) "अलर्ट चालू करें" else "Enable Alerts"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    if (isHindi) "नए ड्राइवर व बुकिंग" else "Drivers & bookings",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                }
            }

            // 3. All 12 Unified Marketplace Modules (Horizontal Scroll Ribbon with 3D Parallax)
            item(key = "categories_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.allCategories, style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { onOpenExplore(null) }) {
                        Text(strings.viewAll)
                    }
                }
            }

            item(key = "categories_ribbon") {
                val categoryRowState = rememberLazyListState()
                LazyRow(
                    state = categoryRowState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(MarketplaceModule.entries, key = { it.id }) { module ->
                        val palette = modulePalette(module)
                        Surface(
                            onClick = { onOpenExplore(module) },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            tonalElevation = 2.dp,
                            border = BorderStroke(1.dp, palette.gradientMid.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .width(156.dp)
                                .horizontalParallaxCardMotion(categoryRowState, module.id)
                                .testTag("module_card_${module.id}")
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .background(Brush.horizontalGradient(listOf(palette.gradientStart, palette.gradientEnd)))
                                )
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.gradientMid.copy(alpha = 0.14f),
                                        modifier = Modifier.size(42.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = moduleIcon(module),
                                                contentDescription = module.displayTitle(isHindi),
                                                tint = palette.gradientMid,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = module.displayTitle(isHindi),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (isHindi) "${module.subcategories.size} उप-श्रेणियां" else module.shortDescEn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Quick-Book Spotlight Carousel (makes instant booking obvious immediately)
            if (state.filteredListings.isNotEmpty()) {
                item(key = "quick_book_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(strings.quickBookSpotlightTitle, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = strings.quickBookSpotlightSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item(key = "quick_book_carousel") {
                    val spotlightState = rememberLazyListState()
                    val featured = state.filteredListings.take(6)
                    LazyRow(
                        state = spotlightState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(featured, key = { "spot_${it.listing.id}" }) { item ->
                            QuickBookSpotlightCard(
                                item = item,
                                isHindi = isHindi,
                                bookLabel = if (item.listing.moduleId == MarketplaceModule.BUY_SELL.id) strings.addToCart else strings.bookNow,
                                onOpenDetail = { onOpenListingDetail(item.listing.id) },
                                onBookNow = {
                                    onQuickBookOrCart(
                                        item.listing.id,
                                        item.listing.moduleId == MarketplaceModule.BUY_SELL.id
                                    )
                                },
                                modifier = Modifier.horizontalParallaxCardMotion(spotlightState, "spot_${item.listing.id}")
                            )
                        }
                    }
                }
            }

            // 5. Recent Searches + Promo Offer Card
            if (state.settings.recentSearches.isNotEmpty()) {
                item(key = "recent_searches") {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .scrollFocusMotion(listState, "recent_searches")
                    ) {
                        Text(strings.recentSearchesTitle, style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.settings.recentSearches) { recent ->
                                AssistChip(
                                    onClick = { onSearchSubmit(recent) },
                                    label = { Text(recent) },
                                    leadingIcon = { Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "offers_and_status") {
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .scrollFocusMotion(listState, "offers_and_status"),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.offerTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = strings.offerSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        TextButton(
                            onClick = onOpenIntegrations,
                            modifier = Modifier.testTag("home_integrations_btn")
                        ) {
                            Text(strings.statusBtn)
                        }
                    }
                }
            }

            // 6. Nearby Listings & Real Live Map Places Section Header
            item(key = "nearby_header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.nearbySectionTitle, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = if (isHindi) {
                                    "${state.filteredListings.size} मालिक लिस्टिंग • ${state.liveOsmPlaces.size} लाइव मैप स्थान (${state.settings.searchRadius.display(true)})"
                                } else {
                                    "${state.filteredListings.size} owner listing(s) • ${state.liveOsmPlaces.size} live map place(s)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = onOpenLocationPicker) {
                            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(state.settings.searchRadius.display(isHindi))
                        }
                    }
                }
            }

            // 7. Listings Feed + Real Live OpenStreetMap Places
            if (state.filteredListings.isEmpty() && state.liveOsmPlaces.isNotEmpty()) {
                val center = state.settings.selectedLocation
                items(state.liveOsmPlaces.take(12), key = { "home_osm_${it.osmId}" }) { osm ->
                    val distKm = IndiaLocationDirectory.haversineKm(center.latitude, center.longitude, osm.latitude, osm.longitude)
                    ElevatedCard(
                        onClick = { onOpenOrBookOsmPlace(osm, false) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .scrollFocusMotion(listState, "home_osm_${osm.osmId}")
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
                                Surface(color = EmeraldSuccessContainer, shape = RoundedCornerShape(50)) {
                                    Text(
                                        text = if (isHindi) "लाइव मैप • OpenStreetMap" else "LIVE MAP • OpenStreetMap",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldSuccess,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = "₹${osm.suggestedPriceInr.roundToInt()} ${if (isHindi) osm.billingUnitHi else osm.billingUnitEn}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = osm.displayName(isHindi),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${osm.subcategory} • ${String.format(java.util.Locale.US, "%.1f", distKm)} km • ${osm.addressLine.ifBlank { center.shortLabel() }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onOpenOrBookOsmPlace(osm, true) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isHindi) "अभी बुक करें" else "Book Now")
                                }
                                OutlinedButton(
                                    onClick = onOpenLiveMap,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isHindi) "मैप पर देखें" else "View on Map")
                                }
                            }
                        }
                    }
                }
            } else if (state.filteredListings.isEmpty()) {
                item(key = "empty_state") {
                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .scrollFocusMotion(listState, "empty_state"),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_marketplace_1796568822197),
                                contentDescription = strings.emptyListingsTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                            Text(
                                text = strings.emptyListingsTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = strings.emptyListingsBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onOpenLiveMap,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("empty_live_map_btn")
                                ) {
                                    Text(if (isHindi) "लाइव मैप खोलें" else "Open Live Map")
                                }
                                OutlinedButton(
                                    onClick = onOpenCreateListing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("empty_post_listing_btn")
                                ) {
                                    Text(strings.quickPublishCta)
                                }
                            }
                        }
                    }
                }
            } else {
                items(state.filteredListings, key = { "home_listing_${it.listing.id}" }) { item ->
                    ListingMarketplaceCard(
                        item = item,
                        isWishlisted = item.listing.id in state.wishlistIds,
                        isHindi = isHindi,
                        onToggleWishlist = { onToggleWishlist(item.listing.id) },
                        onOpenDetail = { onOpenListingDetail(item.listing.id) },
                        onQuickAction = {
                            onQuickBookOrCart(
                                item.listing.id,
                                item.listing.moduleId == MarketplaceModule.BUY_SELL.id
                            )
                        },
                        onChat = { onOpenChat(item.listing.id, "listing_${item.listing.id}") },
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .scrollFocusMotion(listState, "home_listing_${item.listing.id}")
                    )
                }
            }
        }

        // Morphing Docked Top Header when scrolled past hero
        if (heroCollapse > 0.72f) {
            val headerAlpha = ((heroCollapse - 0.72f) / 0.28f).coerceIn(0f, 1f)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .graphicsLayer { alpha = headerAlpha },
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 4.dp,
                shadowElevation = 4.dp
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${state.settings.selectedLocation.shortLabel()} (${state.settings.searchRadius.display(isHindi)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = onOpenLocationPicker) {
                                Icon(Icons.Filled.LocationOn, contentDescription = strings.tapToChangeLocation)
                            }
                            IconButton(onClick = { onOpenExplore(null) }) {
                                Icon(Icons.Filled.Search, contentDescription = if (isHindi) "खोजें" else "Search")
                            }
                        }
                    }
                    // Scroll Progress Hairline
                    LinearProgressIndicator(
                        progress = { scrollFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }

        // Scroll-to-Top Floating Pill
        AnimatedVisibility(
            visible = showScrollTop,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            SmallFloatingActionButton(
                onClick = { scope.launch { listState.animateScrollToItem(0) } },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("scroll_to_top_fab")
            ) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = if (isHindi) "ऊपर जाएं" else "Scroll to top")
            }
        }
    }
}

@Composable
private fun QuickBookSpotlightCard(
    item: ListingWithDistance,
    isHindi: Boolean,
    bookLabel: String,
    onOpenDetail: () -> Unit,
    onBookNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listing = item.listing
    val module = MarketplaceModule.fromId(listing.moduleId)

    ElevatedCard(
        onClick = onOpenDetail,
        modifier = modifier
            .width(248.dp)
            .testTag("spotlight_card_${listing.id}"),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
            ) {
                if (listing.imageUri.isNotBlank()) {
                    AsyncImage(
                        model = listing.imageUri,
                        contentDescription = listing.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CategoryArtworkHeader(
                        module = module,
                        isHindi = isHindi,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (listing.rateNegotiable) EmeraldSuccessContainer else MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = if (listing.rateNegotiable) {
                            if (isHindi) "प्रस्ताव संभव" else "OFFER OK"
                        } else {
                            if (isHindi) "मालिक दर" else "OWNER RATE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (listing.rateNegotiable) EmeraldSuccess else MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = if (isHindi) "${item.distanceKm.roundToInt()} किमी • ${listing.cityOrVillage}" else "${item.distanceKm.roundToInt()} km • ${listing.cityOrVillage}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = listing.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "₹${listing.priceInr.roundToInt()} / ${listing.billingUnit}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    if (listing.codEligible) {
                        Text(
                            text = "COD",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Button(
                    onClick = onBookNow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("spotlight_book_btn_${listing.id}"),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Text(text = "$bookLabel →", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
