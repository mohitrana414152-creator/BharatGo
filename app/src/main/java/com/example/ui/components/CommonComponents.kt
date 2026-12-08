package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.core.catalog.MarketplaceModule
import com.example.core.location.IndiaLocationDirectory
import com.example.core.location.IndiaLocationNode
import com.example.core.location.SearchRadius
import com.example.data.local.ListingEntity
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.viewmodel.ListingWithDistance
import java.util.Locale
import kotlin.math.roundToInt

fun moduleIcon(module: MarketplaceModule): ImageVector = when (module) {
    MarketplaceModule.HUMAN_SERVICES -> Icons.Filled.Engineering
    MarketplaceModule.PROPERTY -> Icons.Filled.Apartment
    MarketplaceModule.VEHICLES -> Icons.Filled.DirectionsCar
    MarketplaceModule.MACHINERY -> Icons.Filled.Construction
    MarketplaceModule.BUY_SELL -> Icons.Filled.ShoppingBag
    MarketplaceModule.DELIVERY_LOGISTICS -> Icons.Filled.LocalShipping
    MarketplaceModule.EDUCATION -> Icons.Filled.School
    MarketplaceModule.HEALTHCARE -> Icons.Filled.MedicalServices
    MarketplaceModule.EVENTS -> Icons.Filled.Celebration
    MarketplaceModule.PROFESSIONAL -> Icons.Filled.BusinessCenter
    MarketplaceModule.AGRICULTURE -> Icons.Filled.Agriculture
    MarketplaceModule.DAILY_NEEDS -> Icons.Filled.LocalLaundryService
    MarketplaceModule.RESTAURANTS -> Icons.Filled.RestaurantMenu
    MarketplaceModule.BEAUTY_WELLNESS -> Icons.Filled.FaceRetouchingNatural
    MarketplaceModule.AUTO_CARE_ROADSIDE -> Icons.Filled.CarRepair
    MarketplaceModule.SOLAR_TECH_SMART -> Icons.Filled.SolarPower
}

data class ModulePalette(
    val gradientStart: Color,
    val gradientMid: Color,
    val gradientEnd: Color,
    val accentGlow: Color
)

fun modulePalette(module: MarketplaceModule): ModulePalette = when (module) {
    MarketplaceModule.HUMAN_SERVICES -> ModulePalette(Color(0xFF0B4F4A), Color(0xFF157068), Color(0xFF288D7F), Color(0xFFFFD099))
    MarketplaceModule.PROPERTY -> ModulePalette(Color(0xFF213C5E), Color(0xFF2F5885), Color(0xFF4778A8), Color(0xFFFFDFB0))
    MarketplaceModule.VEHICLES -> ModulePalette(Color(0xFF6B2A14), Color(0xFFB34717), Color(0xFFDC6E2B), Color(0xFFFFE5B8))
    MarketplaceModule.MACHINERY -> ModulePalette(Color(0xFF4A3310), Color(0xFF835B12), Color(0xFFB47F18), Color(0xFFFFEEBD))
    MarketplaceModule.BUY_SELL -> ModulePalette(Color(0xFF4D1E4B), Color(0xFF7D2E76), Color(0xFFA64A97), Color(0xFFFFD6F4))
    MarketplaceModule.DELIVERY_LOGISTICS -> ModulePalette(Color(0xFF0E4761), Color(0xFF16698C), Color(0xFF2A8FB3), Color(0xFFBDF0FF))
    MarketplaceModule.EDUCATION -> ModulePalette(Color(0xFF28357A), Color(0xFF3E50A8), Color(0xFF5D72CC), Color(0xFFFFE29A))
    MarketplaceModule.HEALTHCARE -> ModulePalette(Color(0xFF0E5341), Color(0xFF187C60), Color(0xFF29A682), Color(0xFFCFFFE9))
    MarketplaceModule.EVENTS -> ModulePalette(Color(0xFF731E3A), Color(0xFFAB2C55), Color(0xFFD65178), Color(0xFFFFE1A8))
    MarketplaceModule.PROFESSIONAL -> ModulePalette(Color(0xFF263238), Color(0xFF3B4D56), Color(0xFF546D7A), Color(0xFFD7ECFF))
    MarketplaceModule.AGRICULTURE -> ModulePalette(Color(0xFF254E1A), Color(0xFF3C7829), Color(0xFF5A9E3C), Color(0xFFFFEAA0))
    MarketplaceModule.DAILY_NEEDS -> ModulePalette(Color(0xFF5B3719), Color(0xFF8E5624), Color(0xFFBD7836), Color(0xFFFFE5BE))
    MarketplaceModule.RESTAURANTS -> ModulePalette(Color(0xFF7A1C1C), Color(0xFFB73225), Color(0xFFE05A36), Color(0xFFFFE0A6))
    MarketplaceModule.BEAUTY_WELLNESS -> ModulePalette(Color(0xFF6B1E4B), Color(0xFF9E2B6E), Color(0xFFCB5598), Color(0xFFFFD9EE))
    MarketplaceModule.AUTO_CARE_ROADSIDE -> ModulePalette(Color(0xFF1D3557), Color(0xFF2B4C7E), Color(0xFF457B9D), Color(0xFFD8F3FF))
    MarketplaceModule.SOLAR_TECH_SMART -> ModulePalette(Color(0xFF1F4E2E), Color(0xFF2F7546), Color(0xFF499E65), Color(0xFFE9FFBC))
}

@Composable
fun CategoryArtworkHeader(
    module: MarketplaceModule,
    isHindi: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = modulePalette(module)
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(palette.gradientStart, palette.gradientMid, palette.gradientEnd)
            )
        )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Radiant editorial glow orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.accentGlow.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(w * 0.78f, h * 0.28f),
                    radius = h * 0.95f
                ),
                radius = h * 0.95f,
                center = Offset(w * 0.78f, h * 0.28f)
            )

            // Architectural subtle lattice rings
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = h * 0.62f,
                center = Offset(w * 0.84f, h * 0.85f),
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = h * 0.42f,
                center = Offset(w * 0.14f, h * 0.18f),
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Flowing horizon wave ribbon
            val wave = Path().apply {
                moveTo(0f, h * 0.72f)
                cubicTo(w * 0.30f, h * 0.48f, w * 0.65f, h * 0.94f, w, h * 0.56f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(path = wave, color = Color.Black.copy(alpha = 0.18f))

            // Subtle geometric pattern bars (Indian textile motif hint)
            for (i in 0..4) {
                val x = w * (0.08f + i * 0.045f)
                drawRoundRect(
                    color = palette.accentGlow.copy(alpha = 0.18f - i * 0.025f),
                    topLeft = Offset(x, h * 0.36f),
                    size = Size(6.dp.toPx(), h * 0.28f),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }

        // Centered frosted glass medallion + module label
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.18f),
                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.42f)),
                modifier = Modifier.size(58.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = moduleIcon(module),
                        contentDescription = module.displayTitle(isHindi),
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Text(
                text = module.displayTitle(isHindi),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.95f),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun rememberVoiceInputLauncher(
    onTextRecognized: (String) -> Unit,
    onPermissionDenied: () -> Unit,
    promptHindi: Boolean = true
): () -> Unit {
    val context = LocalContext.current

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val text = matches?.firstOrNull().orEmpty()
            if (text.isNotBlank()) onTextRecognized(text)
        }
    }

    fun launchSpeech() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (promptHindi) "hi-IN" else "en-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, if (promptHindi) "हिंदी या अंग्रेज़ी में बोलें..." else "Speak in Hindi or English...")
        }
        runCatching { speechLauncher.launch(intent) }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchSpeech() else onPermissionDenied()
    }

    return {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) launchSpeech() else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
}

@Composable
fun ListingMarketplaceCard(
    item: ListingWithDistance,
    isWishlisted: Boolean,
    isHindi: Boolean = true,
    onToggleWishlist: () -> Unit,
    onOpenDetail: () -> Unit,
    onQuickAction: () -> Unit,
    onChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listing = item.listing
    val module = MarketplaceModule.fromId(listing.moduleId)
    val heartTint by animateColorAsState(
        targetValue = if (isWishlisted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "heart_tint"
    )
    val heartScale by animateFloatAsState(
        targetValue = if (isWishlisted) 1.24f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "heart_scale"
    )
    val cardInteraction = remember { MutableInteractionSource() }
    val isPressed by cardInteraction.collectIsPressedAsState()

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .bouncyPressScale(pressed = isPressed, pressedScale = 0.975f)
            .testTag("listing_card_${listing.id}")
            .clickable(
                interactionSource = cardInteraction,
                indication = LocalIndication.current,
                onClick = onOpenDetail
            ),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        )
    ) {
        Column {
            // Visual Banner: Photo or rich bespoke Module Artwork
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(158.dp)
            ) {
                if (listing.imageUri.isNotBlank()) {
                    AsyncImage(
                        model = listing.imageUri,
                        contentDescription = listing.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                                )
                            )
                    )
                } else {
                    CategoryArtworkHeader(
                        module = module,
                        isHindi = isHindi,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Top badges row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        ) {
                            Text(
                                text = listing.subcategory,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = EmeraldSuccessContainer
                        ) {
                            Text(
                                text = when {
                                    listing.verificationStatus == "OWNER_VERIFIED" || listing.conditionLabel == "OWNER_PRICED_MAP" ->
                                        if (isHindi) "मालिक रेट तय" else "OWNER PRICED"
                                    listing.cloudId.startsWith("osm_") ->
                                        if (isHindi) "लाइव मैप" else "LIVE MAP"
                                    else ->
                                        if (isHindi) "सक्रिय सेवा" else "LIVE LISTING"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSuccess,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleWishlist,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                            .testTag("wishlist_btn_${listing.id}")
                    ) {
                        Icon(
                            imageVector = if (isWishlisted) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isHindi) "पसंद में सहेजें" else "Save to wishlist",
                            tint = heartTint,
                            modifier = Modifier.graphicsLayer {
                                scaleX = heartScale
                                scaleY = heartScale
                            }
                        )
                    }
                }

                // Distance & city chip (bottom-left)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NearMe,
                            contentDescription = null,
                            tint = Color(0xFFFFD099),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isHindi) "${item.distanceKm.roundToInt()} किमी दूर • ${listing.cityOrVillage}" else "${item.distanceKm.roundToInt()} km • ${listing.cityOrVillage}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Instant Rating Pill (bottom-right)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val isVerified = listing.verificationStatus == "VERIFIED"
                        Icon(
                            if (isVerified) Icons.Filled.Verified else Icons.Filled.Star,
                            contentDescription = null,
                            tint = if (isVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = when {
                                isVerified && listing.experienceYears > 0 ->
                                    if (isHindi) "सत्यापित • ${listing.experienceYears}+ वर्ष" else "Verified • ${listing.experienceYears}y+"
                                isVerified -> if (isHindi) "सत्यापित" else "Verified"
                                else -> if (isHindi) "नया" else "New"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = listing.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        val statusLabel = when (listing.verificationStatus) {
                            "VERIFIED" -> if (isHindi) "सत्यापित पार्टनर" else "VERIFIED"
                            "SELF_REGISTERED" -> if (isHindi) "लाइव प्रदाता" else "LIVE PROVIDER"
                            "PENDING_REVIEW" -> if (isHindi) "सत्यापन बाकी" else "PENDING REVIEW"
                            else -> listing.verificationStatus
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (listing.verificationStatus == "VERIFIED") Icons.Filled.Verified else Icons.Filled.Badge,
                                contentDescription = null,
                                tint = if (listing.verificationStatus == "VERIFIED") EmeraldSuccess else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${listing.ownerName} • $statusLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "₹${listing.priceInr.roundToInt()}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = listing.billingUnit,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = listing.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (listing.codEligible) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EmeraldSuccessContainer
                        ) {
                            Text(
                                text = if (isHindi) "COD उपलब्ध" else "COD Eligible",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSuccess,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (listing.depositInr > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = if (isHindi) "जमा राशि ₹${listing.depositInr.roundToInt()}" else "Deposit ₹${listing.depositInr.roundToInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (listing.rateNegotiable) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        }
                    ) {
                        Text(
                            text = if (listing.rateNegotiable) {
                                if (isHindi) "रेट मोलभाव संभव" else "Negotiable Rate"
                            } else {
                                if (isHindi) "तय मालिक रेट" else "Fixed Owner Rate"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (listing.rateNegotiable) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = if (isHindi) "OTP सुरक्षित" else "OTP Verified",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onChat,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("chat_btn_${listing.id}"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isHindi) "चैट" else "Chat")
                    }
                    Button(
                        onClick = onQuickAction,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("book_btn_${listing.id}"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = if (listing.moduleId == MarketplaceModule.BUY_SELL.id) Icons.Filled.AddShoppingCart else Icons.Filled.EventAvailable,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (listing.moduleId == MarketplaceModule.BUY_SELL.id) {
                                if (isHindi) "कार्ट में जोड़ें" else "Add to Cart"
                            } else {
                                if (isHindi) "अभी बुक करें" else "Book Now"
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPickerBottomSheet(
    currentLocation: IndiaLocationNode,
    currentRadius: SearchRadius,
    nearbyListings: List<ListingWithDistance>,
    isDetectingGps: Boolean,
    isHindi: Boolean = true,
    onDetectGps: () -> Unit,
    onSelectLocation: (IndiaLocationNode) -> Unit,
    onSelectRadius: (SearchRadius) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selectedStateFilter by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onDetectGps()
    }

    val filteredLocations = remember(query, selectedStateFilter) {
        IndiaLocationDirectory.search(query).filter {
            selectedStateFilter == null || it.stateOrUt == selectedStateFilter
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (isHindi) "भारत स्थान और खोज दायरा" else "India Location & Radius",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = currentLocation.fullHierarchy(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) onDetectGps() else permLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                    enabled = !isDetectingGps,
                    modifier = Modifier.testTag("gps_detect_button")
                ) {
                    if (isDetectingGps) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (isHindi) "GPS से खोजें" else "Use GPS")
                }
            }

            // Live Radar Map Visualizer
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isHindi) "नजदीकी रडार (${currentRadius.display(true)})" else "Nearby Radar (${currentRadius.label})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isHindi) "${nearbyListings.size} सक्रिय लिस्टिंग" else "${nearbyListings.size} active in zone",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    NearbyDistanceRadar(
                        centerLocation = currentLocation,
                        radius = currentRadius,
                        nearbyListings = nearbyListings
                    )
                }
            }

            // Search Radius Chips (1km -> Entire India)
            Text(if (isHindi) "खोज का दायरा चुनें" else "Search Radius", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SearchRadius.entries) { radius ->
                    FilterChip(
                        selected = radius == currentRadius,
                        onClick = { onSelectRadius(radius) },
                        label = { Text(radius.display(isHindi)) },
                        modifier = Modifier.testTag("radius_chip_${radius.name}")
                    )
                }
            }

            // Search by State / District / City / Village / PIN
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(if (isHindi) "राज्य, ज़िला, शहर, गाँव या पिन कोड खोजें" else "Search State, UT, District, City, Village or PIN") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("location_search_input"),
                shape = RoundedCornerShape(14.dp)
            )

            // All 36 States & Union Territories Filter Strip
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedStateFilter == null,
                        onClick = { selectedStateFilter = null },
                        label = { Text(if (isHindi) "सभी 36 राज्य / UT" else "All 36 States/UTs") }
                    )
                }
                items(IndiaLocationDirectory.allStatesAndUts) { state ->
                    FilterChip(
                        selected = selectedStateFilter == state,
                        onClick = { selectedStateFilter = if (selectedStateFilter == state) null else state },
                        label = { Text(state) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filteredLocations) { node ->
                    val selected = node.pinCode == currentLocation.pinCode && node.cityOrVillage == currentLocation.cityOrVillage
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectLocation(node)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${node.cityOrVillage} • ${node.wardOrLocality}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${node.district}, ${node.stateOrUt} • PIN ${node.pinCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun BookingProcessStepper(
    bookingStatus: String,
    otpVerified: Boolean,
    isHindi: Boolean,
    modifier: Modifier = Modifier
) {
    val isTerminated = bookingStatus in listOf("CANCELLED", "REJECTED", "DISPUTED")
    if (isTerminated) {
        val label = if (isHindi) when (bookingStatus) {
            "CANCELLED" -> "यह बुकिंग रद्द कर दी गई है"
            "REJECTED" -> "प्रदाता द्वारा अस्वीकृत"
            else -> "शिकायत / विवाद समीक्षाधीन"
        } else "Status: $bookingStatus"
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
        return
    }

    val currentStep = when {
        bookingStatus == "COMPLETED" -> 4
        otpVerified -> 3
        bookingStatus == "ACCEPTED" -> 2
        else -> 1
    }

    val steps = if (isHindi) {
        listOf("1. दर्ज", "2. स्वीकृत", "3. OTP", "4. पूर्ण")
    } else {
        listOf("1. Booked", "2. Accepted", "3. OTP", "4. Done")
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { idx, label ->
                val stepNum = idx + 1
                val done = stepNum <= currentStep
                val isCurrent = stepNum == currentStep
                val bgColor by animateColorAsState(
                    targetValue = when {
                        done && stepNum == 4 -> EmeraldSuccessContainer
                        done -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    label = "step_bg_$idx"
                )
                val fgColor by animateColorAsState(
                    targetValue = when {
                        done && stepNum == 4 -> EmeraldSuccess
                        done -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    label = "step_fg_$idx"
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = bgColor,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isCurrent || done) FontWeight.Bold else FontWeight.Normal,
                        color = fgColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                    )
                }
            }
        }
        Text(
            text = if (isHindi) when (currentStep) {
                1 -> "वर्तमान चरण: पार्टनर की स्वीकृति बाकी है (ऊपर दिया 4-अंक OTP सुरक्षित रखें)"
                2 -> "वर्तमान चरण: बुकिंग स्वीकृत है — सेवा या डिलीवरी पर 4-अंक OTP बताएं"
                3 -> "वर्तमान चरण: OTP सत्यापित हो गया है, कार्य अंतिम चरण में है"
                else -> "वर्तमान चरण: बुकिंग सफलतापूर्वक पूर्ण हो चुकी है ✓"
            } else when (currentStep) {
                1 -> "Step 1/4: Waiting for provider acceptance (keep your 4-digit OTP ready)"
                2 -> "Step 2/4: Accepted — share 4-digit OTP at service start or delivery"
                3 -> "Step 3/4: OTP verified — finishing handover"
                else -> "Step 4/4: Completed ✓"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

