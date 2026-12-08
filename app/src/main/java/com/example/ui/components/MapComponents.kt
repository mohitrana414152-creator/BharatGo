package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.catalog.MarketplaceModule
import com.example.core.location.OsmLivePlace
import com.example.core.location.OsmPlaceKind
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Generates crisp price-pill map markers (e.g. "₹800 • ड्राइवर" or "₹1450 ★")
 * directly onto OpenStreetMap so customers can inspect rates right on the map.
 */
fun createPricePinDrawable(
    context: Context,
    priceInr: Int,
    shortLabel: String,
    isSelected: Boolean,
    isOwnerVerified: Boolean,
    bgColorInt: Int,
    borderColorInt: Int
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val prefix = if (isOwnerVerified) "★ ₹$priceInr" else "₹$priceInr"
    val cleanTag = if (shortLabel.length > 12) shortLabel.take(11) + "…" else shortLabel
    val text = if (cleanTag.isNotBlank()) "$prefix • $cleanTag" else prefix

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = (if (isSelected) 12.5f else 11.2f) * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    val textWidth = textPaint.measureText(text)
    val padH = (11f * density)
    val pillW = (textWidth + padH * 2).coerceAtLeast(52f * density)
    val pillH = (if (isSelected) 30f else 26f) * density
    val pointerH = 7f * density
    val shadowPad = 3f * density

    val totalW = (pillW + shadowPad * 2).roundToInt()
    val totalH = (pillH + pointerH + shadowPad * 2).roundToInt()
    val bmp = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bgColorInt
        style = Paint.Style.FILL
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isSelected) android.graphics.Color.WHITE else borderColorInt
        style = Paint.Style.STROKE
        strokeWidth = (if (isSelected) 2.2f else 1.4f) * density
    }

    val rect = RectF(shadowPad, shadowPad, shadowPad + pillW, shadowPad + pillH)
    val radius = pillH / 2f
    canvas.drawRoundRect(rect, radius, radius, fillPaint)
    canvas.drawRoundRect(rect, radius, radius, strokePaint)

    val centerX = totalW / 2f
    val tri = Path().apply {
        moveTo(centerX - 6f * density, shadowPad + pillH - 1f)
        lineTo(centerX + 6f * density, shadowPad + pillH - 1f)
        lineTo(centerX, shadowPad + pillH + pointerH)
        close()
    }
    canvas.drawPath(tri, fillPaint)

    val textY = rect.centerY() - ((textPaint.descent() + textPaint.ascent()) / 2f)
    canvas.drawText(text, rect.left + padH, textY, textPaint)

    return BitmapDrawable(context.resources, bmp)
}

fun formatTravelEta(distanceKm: Double, isHindi: Boolean): String {
    val walkMins = ((distanceKm / 4.5) * 60).roundToInt().coerceAtLeast(2)
    val bikeMins = ((distanceKm / 26.0) * 60).roundToInt().coerceAtLeast(2)
    val carMins = ((distanceKm / 32.0) * 60).roundToInt().coerceAtLeast(2)
    return if (distanceKm < 1.2) {
        if (isHindi) "${walkMins} मिनट पैदल • ${bikeMins} मिनट बाइक"
        else "${walkMins}m walk • ${bikeMins}m bike"
    } else {
        if (isHindi) "${bikeMins} मिनट बाइक • ${carMins} मिनट कार"
        else "${bikeMins}m bike • ${carMins}m car"
    }
}

fun launchExternalMapDirections(context: Context, lat: Double, lng: Double, label: String) {
    val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

/**
 * Interactive Owner Rate & Map Pin Studio ModalBottomSheet.
 * Supports:
 * 1) Dropping a fresh owner pin at tapped map coordinates across all 16 modules.
 * 2) Claiming an existing live OpenStreetMap place so its owner sets custom pricing, units & rules.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerMapPinRateSheet(
    latitude: Double,
    longitude: Double,
    isHindi: Boolean,
    defaultOwnerName: String,
    cityLabel: String,
    claimingOsmPlace: OsmLivePlace? = null,
    onPublishNewPin: (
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
        codEligible: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onClaimOsmPlace: (
        osmPlace: OsmLivePlace,
        ownerName: String,
        mobileDigitsOnly: String,
        priceInr: Double,
        billingUnit: String,
        rateNegotiable: Boolean,
        minChargeInr: Double,
        rateNote: String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDismiss: () -> Unit
) {
    val isClaimMode = claimingOsmPlace != null
    val initialModule = claimingOsmPlace?.let { MarketplaceModule.fromId(it.moduleId) } ?: MarketplaceModule.HUMAN_SERVICES
    var selectedModule by remember { mutableStateOf(initialModule) }
    var selectedSubcategory by remember { mutableStateOf(claimingOsmPlace?.subcategory ?: initialModule.subcategories.first()) }
    var title by remember { mutableStateOf(claimingOsmPlace?.displayName(isHindi) ?: "") }
    var ownerName by remember {
        mutableStateOf(
            defaultOwnerName.takeIf { it.isNotBlank() && it != "Guest Member" && it != "स्थानीय उपयोगकर्ता" }.orEmpty()
        )
    }
    var mobileDigits by remember { mutableStateOf("") }
    var priceText by remember {
        mutableStateOf((claimingOsmPlace?.suggestedPriceInr?.roundToInt() ?: 500).toString())
    }
    var billingUnit by remember {
        mutableStateOf(
            claimingOsmPlace?.let { if (isHindi) it.billingUnitHi else it.billingUnitEn }
                ?: if (isHindi) "प्रति सेवा" else "per service"
        )
    }
    var rateNegotiable by remember { mutableStateOf(true) }
    var minChargeText by remember { mutableStateOf("") }
    var rateNote by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var codEligible by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val quickUnits = if (isHindi) {
        listOf("प्रति घंटे", "प्रति दिन", "प्रति माह", "प्रति विज़िट", "प्रति थाली", "प्रति रात", "प्रति ट्रिप", "प्रति किमी")
    } else {
        listOf("per hour", "per day", "per month", "per visit", "per meal", "per night", "per trip", "per km")
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (isClaimMode) Icons.Filled.Verified else Icons.Filled.AddLocationAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isClaimMode) {
                                if (isHindi) "मालिक रेट सेट करें • ${claimingOsmPlace!!.displayName(true)}"
                                else "Set Owner Rate • ${claimingOsmPlace!!.displayName(false)}"
                            } else {
                                if (isHindi) "लाइव मैप पर अपना पिन व रेट लगाएं" else "Drop Pin & Set Your Rate on Map"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "%s • Lat %.4f, Lng %.4f",
                                cityLabel, latitude, longitude
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (!isClaimMode) {
                item {
                    Text(if (isHindi) "1. सेवा / श्रेणी चुनें (सभी 16 श्रेणियां)" else "1. Choose Category (All 16 Modules)", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(MarketplaceModule.entries) { mod ->
                            FilterChip(
                                selected = mod == selectedModule,
                                onClick = {
                                    selectedModule = mod
                                    selectedSubcategory = mod.subcategories.first()
                                    codEligible = mod.codAllowedByDefault
                                },
                                label = { Text(mod.displayTitle(isHindi)) }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(selectedModule.subcategories) { sub ->
                            FilterChip(
                                selected = sub == selectedSubcategory,
                                onClick = { selectedSubcategory = sub },
                                label = { Text(sub) }
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it; errorMsg = null },
                        label = { Text(if (isHindi) "दुकान, होटल, घर या सेवा का नाम *" else "Business, Home or Service Name *") },
                        leadingIcon = { Icon(Icons.Filled.Storefront, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("map_studio_title_input")
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = { Text(if (isHindi) "मालिक का नाम *" else "Owner Name *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mobileDigits,
                        onValueChange = { mobileDigits = it.filter { c -> c.isDigit() }.take(10) },
                        label = { Text(if (isHindi) "मोबाइल (गुप्त)" else "Mobile (Private)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Text(
                    if (isHindi) "मालिक द्वारा तय मूल्य व दर (Owner Rate Control)" else "Owner Rate Control",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { c -> c.isDigit() }; errorMsg = null },
                        label = { Text(if (isHindi) "आपका रेट (₹) *" else "Your Rate (₹) *") },
                        leadingIcon = { Icon(Icons.Filled.CurrencyRupee, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("map_studio_rate_input")
                    )
                    OutlinedTextField(
                        value = billingUnit,
                        onValueChange = { billingUnit = it },
                        label = { Text(if (isHindi) "इकाई" else "Billing Unit") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickUnits) { u ->
                        FilterChip(
                            selected = billingUnit == u,
                            onClick = { billingUnit = u },
                            label = { Text(u) }
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldSuccessContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (rateNegotiable) {
                                        if (isHindi) "मोलभाव व ग्राहक ऑफर चालू" else "Customer Rate Offers Allowed"
                                    } else {
                                        if (isHindi) "तय रेट (कोई मोलभाव नहीं)" else "Fixed Rate Only"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldSuccess
                                )
                                Text(
                                    text = if (isHindi) "चाहें तो ग्राहक को रेट ऑफर भेजने दें या तय रेट लॉक करें।"
                                    else "Allow customers to propose a rate offer or lock a strict fixed price.",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Switch(checked = rateNegotiable, onCheckedChange = { rateNegotiable = it })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (rateNegotiable) {
                                OutlinedTextField(
                                    value = minChargeText,
                                    onValueChange = { minChargeText = it.filter { c -> c.isDigit() } },
                                    label = { Text(if (isHindi) "न्यूनतम रेट (₹)" else "Min Rate (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = rateNote,
                                onValueChange = { rateNote = it },
                                label = { Text(if (isHindi) "रेट नोट (जैसे: डीजल अलग/नाश्ता शामिल)" else "Rate Note (e.g. Fuel/Breakfast info)") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                        }
                    }
                }
            }

            if (!isClaimMode) {
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(if (isHindi) "विवरण (वैकल्पिक)" else "Description (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = codEligible, onCheckedChange = { codEligible = it })
                        Text(if (isHindi) "कैश / मौके पर भुगतान (COD) स्वीकार करें" else "Accept Cash / Pay on Spot (COD)")
                    }
                }
            }

            errorMsg?.let { err ->
                item {
                    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            item {
                Button(
                    onClick = {
                        val priceVal = priceText.toDoubleOrNull() ?: 0.0
                        if (priceVal <= 0.0) {
                            errorMsg = if (isHindi) "कृपया ₹ में सही रेट दर्ज करें।" else "Please enter a valid positive rate in ₹."
                            return@Button
                        }
                        if (!isClaimMode && title.isBlank()) {
                            errorMsg = if (isHindi) "कृपया नाम या शीर्षक दर्ज करें।" else "Please enter a title or name."
                            return@Button
                        }
                        val minVal = minChargeText.toDoubleOrNull() ?: 0.0
                        val safeOwner = ownerName.trim().ifBlank { if (isHindi) "स्थानीय मालिक" else "Local Owner" }
                        if (isClaimMode) {
                            onClaimOsmPlace(
                                claimingOsmPlace!!,
                                safeOwner,
                                mobileDigits,
                                priceVal,
                                billingUnit.ifBlank { if (isHindi) "प्रति सेवा" else "per service" },
                                rateNegotiable,
                                minVal,
                                rateNote
                            )
                        } else {
                            onPublishNewPin(
                                selectedModule,
                                selectedSubcategory,
                                title.trim(),
                                description.trim(),
                                safeOwner,
                                mobileDigits,
                                priceVal,
                                billingUnit.ifBlank { if (isHindi) "प्रति सेवा" else "per service" },
                                rateNegotiable,
                                minVal,
                                rateNote,
                                codEligible
                            )
                        }
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("map_studio_submit_btn")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isClaimMode) {
                            if (isHindi) "मालिक रेट ₹${priceText.ifBlank { "0" }} पक्का करें"
                            else "Confirm Owner Rate ₹${priceText.ifBlank { "0" }}"
                        } else {
                            if (isHindi) "मैप पर पिन लाइव करें • ₹${priceText.ifBlank { "0" }}"
                            else "Publish Live Map Pin • ₹${priceText.ifBlank { "0" }}"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
