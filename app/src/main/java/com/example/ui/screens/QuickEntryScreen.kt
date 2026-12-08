package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.localization.AppLanguage
import com.example.ui.components.PulsingBeaconDot
import com.example.ui.components.StaggeredSpringReveal
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer

/**
 * Privacy-first quick welcome entry for BharatGo:
 * Only asks Display Name + optional/10-digit Mobile Number (masked publicly, zero login/password wall).
 */
@Composable
fun QuickEntryScreen(
    initialName: String,
    initialIsHindi: Boolean = true,
    onLanguageChange: (AppLanguage) -> Unit,
    onCompleteEntry: (displayName: String, mobileDigitsOnly: String) -> Unit
) {
    var isHindi by remember(initialIsHindi) { mutableStateOf(initialIsHindi) }
    var name by remember {
        mutableStateOf(
            if (initialName in listOf("Guest Member", "स्थानीय उपयोगकर्ता", "")) "" else initialName
        )
    }
    var mobileDigits by remember { mutableStateOf("") }
    var validationHint by remember { mutableStateOf<String?>(null) }

    val infiniteTransition = rememberInfiniteTransition(label = "quick_entry_bg")
    val floatPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_float"
    )
    val logoScale by animateFloatAsState(
        targetValue = 1f + floatPhase * 0.045f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "logo_scale"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Subtle animated atmospheric orbs
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.18f, size.height * (0.14f + floatPhase * 0.04f)),
                    radius = size.minDimension * 0.52f
                ),
                radius = size.minDimension * 0.52f,
                center = Offset(size.width * 0.18f, size.height * (0.14f + floatPhase * 0.04f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryColor.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(size.width * 0.84f, size.height * (0.82f - floatPhase * 0.04f)),
                    radius = size.minDimension * 0.48f
                ),
                radius = size.minDimension * 0.48f,
                center = Offset(size.width * 0.84f, size.height * (0.82f - floatPhase * 0.04f))
            )
        }

        Surface(
            onClick = {
                isHindi = !isHindi
                onLanguageChange(if (isHindi) AppLanguage.HINDI else AppLanguage.ENGLISH)
            },
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .testTag("quick_entry_lang_toggle")
        ) {
            Text(
                text = if (isHindi) "English" else "हिन्दी",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            StaggeredSpringReveal(delayMillis = 0) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .size(92.dp)
                            .graphicsLayer {
                                scaleX = logoScale
                                scaleY = logoScale
                            }
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_bharatgo_brand_icon_1796730056177),
                            contentDescription = "BharatGo Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "BharatGo",
                            style = MaterialTheme.typography.displayLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                PulsingBeaconDot(color = MaterialTheme.colorScheme.secondary, sizeDp = 10f)
                                Text(
                                    text = if (isHindi) "लाइव मैप" else "LIVE MAP",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isHindi) "कमरा, घर किराया, होटल, खाना, ड्राइवर व सेवाएं — बस एक टैप में"
                        else "Rental homes, hotels, dining, drivers & services — ready in one tap",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp, bottom = 18.dp)
                    )
                }
            }

            StaggeredSpringReveal(delayMillis = 120) {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (isHindi) "तुरंत प्रवेश (कोई लॉगिन या पासवर्ड नहीं)"
                            else "Quick Entry (No Login or Password)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                validationHint = null
                            },
                            label = { Text(if (isHindi) "आपका नाम *" else "Your Name *") },
                            placeholder = { Text(if (isHindi) "जैसे: मोहित राणा" else "e.g. Mohit Rana") },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_entry_name_input")
                        )

                        OutlinedTextField(
                            value = mobileDigits,
                            onValueChange = { raw ->
                                mobileDigits = raw.filter { it.isDigit() }.take(10)
                                validationHint = null
                            },
                            label = { Text(if (isHindi) "10-अंक मोबाइल नंबर (गोपनीय)" else "10-Digit Mobile Number (Private)") },
                            placeholder = { Text("98••••••••") },
                            leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null) },
                            trailingIcon = {
                                if (mobileDigits.length == 10) {
                                    Icon(
                                        Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = EmeraldSuccess
                                    )
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_entry_mobile_input")
                        )

                        // Privacy guarantee badge
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldSuccessContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isHindi) "प्राइवेसी सुरक्षित: आपका नंबर कभी पब्लिक नहीं दिखेगा (सिर्फ ••••••${mobileDigits.takeLast(4).ifEmpty { "XXXX" }} के रूप में सुरक्षित रहेगा)।"
                                    else "Privacy Protected: Your number is never shown publicly (stored masked as ••••••${mobileDigits.takeLast(4).ifEmpty { "XXXX" }}).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSuccess
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = validationHint != null,
                            enter = expandVertically() + fadeIn(),
                            exit = fadeOut()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = validationHint.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val cleanName = name.trim()
                                if (cleanName.isEmpty()) {
                                    validationHint = if (isHindi) "कृपया आगे बढ़ने के लिए अपना नाम दर्ज करें।"
                                    else "Please enter your name to continue."
                                    return@Button
                                }
                                if (mobileDigits.isNotEmpty() && mobileDigits.length < 10) {
                                    validationHint = if (isHindi) "कृपया पूरा 10-अंक मोबाइल नंबर लिखें या खाली छोड़ें।"
                                    else "Please enter a full 10-digit mobile number or leave it blank."
                                    return@Button
                                }
                                onCompleteEntry(cleanName, mobileDigits)
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("quick_entry_submit_btn")
                        ) {
                            Text(
                                text = if (isHindi) "BharatGo शुरू करें →" else "Enter BharatGo →",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        TextButton(
                            onClick = {
                                val fallback = name.trim().ifBlank {
                                    if (isHindi) "स्थानीय उपयोगकर्ता" else "Guest Member"
                                }
                                onCompleteEntry(fallback, "")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_entry_skip_btn")
                        ) {
                            Text(
                                text = if (isHindi) "बिना मोबाइल नंबर अभी ब्राउज़ करें (बुकिंग के समय जोड़ें)"
                                else "Browse first without mobile number (add at booking)",
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            StaggeredSpringReveal(delayMillis = 240) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickTrustPill(
                        icon = Icons.Filled.Map,
                        label = if (isHindi) "असली मैप" else "Real Map",
                        modifier = Modifier.weight(1f)
                    )
                    QuickTrustPill(
                        icon = Icons.Filled.QrCode2,
                        label = if (isHindi) "गोपनीय UPI" else "Private UPI",
                        modifier = Modifier.weight(1f)
                    )
                    QuickTrustPill(
                        icon = Icons.Filled.Verified,
                        label = if (isHindi) "4-अंक OTP" else "4-Digit OTP",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickTrustPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
