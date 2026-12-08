package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.catalog.MarketplaceModule
import com.example.core.localization.LocalizationProvider
import com.example.core.location.IndiaLocationDirectory
import com.example.data.local.BookingOrderEntity
import com.example.data.local.ListingEntity
import com.example.data.local.ReviewEntity
import com.example.data.repository.PricingBreakdown
import com.example.ui.components.CategoryArtworkHeader
import com.example.ui.components.formatTravelEta
import com.example.ui.components.launchExternalMapDirections
import com.example.ui.components.moduleIcon
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.viewmodel.MarketplaceUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListingDetailScreen(
    listingId: Long,
    autoOpenCheckout: Boolean = false,
    state: MarketplaceUiState,
    calculatePricing: suspend (ListingEntity, Int, String, Double?) -> PricingBreakdown,
    onBack: () -> Unit,
    onAddToCart: (Long) -> Unit,
    onPlaceBooking: (
        listing: ListingEntity,
        customerName: String,
        customerMobileDigits: String,
        startDay: Long,
        endDay: Long,
        startHour: Int,
        durationHours: Int,
        durationLabel: String,
        quantity: Int,
        paymentMethod: String,
        pickup: String,
        drop: String,
        weightKg: Double,
        notes: String,
        coupon: String,
        proposedRateInr: Double,
        onDone: (BookingOrderEntity) -> Unit
    ) -> Unit,
    onOpenChat: (Long, String) -> Unit,
    onSubmitReview: (Long, Long, Int, String) -> Unit,
    onFileDispute: (Long, String, String, String) -> Unit,
    onBlockOwner: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val isHindi = strings.isHindi
    val listing = state.allListings.firstOrNull { it.id == listingId }
    if (listing == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (isHindi) "लिस्टिंग विवरण" else "Listing Details") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isHindi) "वापस" else "Back")
                        }
                    }
                )
            }
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                Text(if (isHindi) "यह लिस्टिंग उपलब्ध नहीं है या हटा दी गई है।" else "Listing not found or deleted.")
            }
        }
        return
    }

    val module = MarketplaceModule.fromId(listing.moduleId)
    val loc = state.settings.selectedLocation
    val distanceKm = IndiaLocationDirectory.haversineKm(loc.latitude, loc.longitude, listing.latitude, listing.longitude)
    val reviews = state.allReviews.filter { it.listingId == listing.id }
    val completedBookingForReview = state.bookings.firstOrNull {
        it.listingId == listing.id && it.bookingStatus == "COMPLETED"
    }

    var showCheckoutSheet by remember(listingId, autoOpenCheckout) { mutableStateOf(autoOpenCheckout) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showReviewDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(module.displayTitle(isHindi), maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isHindi) "वापस" else "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showReportDialog = true }) {
                        Icon(Icons.Filled.Flag, contentDescription = if (isHindi) "रिपोर्ट करें" else "Report listing")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "₹${listing.priceInr.roundToInt()}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(listing.billingUnit, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(
                        onClick = { onOpenChat(listing.id, "listing_${listing.id}") },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.chatProvider)
                    }
                    if (listing.moduleId == MarketplaceModule.BUY_SELL.id) {
                        OutlinedButton(
                            onClick = { onAddToCart(listing.id) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(if (isHindi) "कार्ट" else "Cart")
                        }
                    }
                    Button(
                        onClick = { showCheckoutSheet = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("detail_book_now_btn")
                    ) {
                        Text(
                            if (listing.moduleId == MarketplaceModule.BUY_SELL.id) strings.buyNow else strings.bookNow,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                if (listing.imageUri.isNotBlank()) {
                    AsyncImage(
                        model = listing.imageUri,
                        contentDescription = listing.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(MaterialTheme.shapes.large)
                    )
                } else {
                    CategoryArtworkHeader(
                        module = module,
                        isHindi = isHindi,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(MaterialTheme.shapes.large)
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = {}, label = { Text(listing.subcategory) })
                        AssistChip(
                            onClick = {},
                            label = { Text(if (isHindi) "${distanceKm.roundToInt()} किमी दूर" else "${distanceKm.roundToInt()} km away") }
                        )
                        Surface(
                            color = if (listing.rateNegotiable) EmeraldSuccessContainer else MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (listing.rateNegotiable) {
                                    if (isHindi) "रेट प्रस्ताव संभव" else "NEGOTIABLE"
                                } else {
                                    if (isHindi) "मालिक तय रेट" else "OWNER RATE"
                                },
                                color = if (listing.rateNegotiable) EmeraldSuccess else MaterialTheme.colorScheme.onSecondaryContainer,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Text(listing.title, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${listing.cityOrVillage}, ${listing.district}, ${listing.stateOrUt} - ${listing.pinCode} • ${formatTravelEta(distanceKm, isHindi)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = { launchExternalMapDirections(context, listing.latitude, listing.longitude, listing.title) },
                        modifier = Modifier.fillMaxWidth().testTag("detail_directions_btn")
                    ) {
                        Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isHindi) "मैप पर रास्ता व दूरी खोलें (Directions)" else "Open Map Directions & Route")
                    }
                }
            }

            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (isHindi) "मालिक दर, विवरण और नियम" else "Owner Rate, Description & Terms", style = MaterialTheme.typography.titleMedium)
                        Text(listing.description, style = MaterialTheme.typography.bodyMedium)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        DetailSpecRow(
                            if (isHindi) "रेट नीति" else "Rate Policy",
                            if (listing.rateNegotiable) (if (isHindi) "ग्राहक प्रस्ताव / मोलभाव संभव" else "Negotiable / Custom Offer Allowed")
                            else (if (isHindi) "मालिक द्वारा निश्चित दर" else "Fixed Owner Rate")
                        )
                        if (listing.minChargeInr > 0) {
                            DetailSpecRow(if (isHindi) "न्यूनतम स्वीकार्य दर" else "Minimum Charge", "₹${listing.minChargeInr.roundToInt()}")
                        }
                        if (listing.customRateNote.isNotBlank()) {
                            DetailSpecRow(if (isHindi) "मालिक दर नोट" else "Owner Rate Note", listing.customRateNote)
                        }
                        DetailSpecRow(if (isHindi) "प्रदाता / विक्रेता" else "Provider / Seller", "${listing.ownerName} (${listing.ownerRole})")
                        DetailSpecRow(if (isHindi) "सत्यापन स्थिति" else "Verification Status", listing.verificationStatus)
                        DetailSpecRow(if (isHindi) "बुकिंग मोड" else "Booking Mode", listing.bookingMode.replace("_", " "))
                        DetailSpecRow(if (isHindi) "कार्य समय" else "Working Hours", listing.workingHours)
                        if (listing.experienceYears > 0) DetailSpecRow(if (isHindi) "अनुभव" else "Experience", if (isHindi) "${listing.experienceYears} वर्ष" else "${listing.experienceYears} years")
                        if (listing.certificateOrLicence.isNotBlank()) DetailSpecRow(if (isHindi) "लाइसेंस / प्रमाणपत्र" else "Licence / Cert", listing.certificateOrLicence)
                        if (listing.depositInr > 0) DetailSpecRow(if (isHindi) "सुरक्षा जमा" else "Security Deposit", "₹${listing.depositInr.roundToInt()}")
                        if (listing.transportFeeInr > 0) DetailSpecRow(if (isHindi) "ट्रांसपोर्ट शुल्क" else "Transport Charge", "₹${listing.transportFeeInr.roundToInt()}")
                        if (listing.fuelPolicy.isNotBlank()) DetailSpecRow(if (isHindi) "ईंधन नीति" else "Fuel Policy", listing.fuelPolicy)
                        if (listing.mileageRules.isNotBlank()) DetailSpecRow(if (isHindi) "माइलेज नियम" else "Mileage Policy", listing.mileageRules)
                        if (listing.amenitiesCsv.isNotBlank()) DetailSpecRow(if (isHindi) "सुविधाएं" else "Amenities", listing.amenitiesCsv)
                        if (listing.warrantyInfo.isNotBlank()) DetailSpecRow(if (isHindi) "वारंटी" else "Warranty", listing.warrantyInfo)
                        DetailSpecRow(if (isHindi) "रद्दीकरण नीति" else "Cancellation", listing.cancellationPolicy)
                        DetailSpecRow(if (isHindi) "अनुपालन नियम" else "Compliance Rule", module.complianceNote)
                    }
                }
            }

            // Reviews Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isHindi) "सत्यापित समीक्षाएं (${reviews.size})" else "Verified Reviews (${reviews.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (completedBookingForReview != null) {
                        TextButton(onClick = { showReviewDialog = true }) {
                            Text(if (isHindi) "समीक्षा लिखें" else "Write Review")
                        }
                    }
                }
                if (reviews.isEmpty()) {
                    Text(
                        if (isHindi) "अभी कोई समीक्षा नहीं है। बुकिंग पूरी होने के बाद ग्राहक यहां अनुभव लिख सकते हैं।"
                        else "No reviews yet. Reviews can only be posted after a genuinely completed booking or order.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(reviews) { review ->
                ReviewCard(review = review, isHindi = isHindi)
            }
        }
    }

    if (showCheckoutSheet) {
        BookingCheckoutBottomSheet(
            listing = listing,
            isHindi = isHindi,
            defaultCustomerName = state.userProfile.displayName,
            defaultMaskedMobile = state.settings.maskedMobile,
            defaultAddress = state.userProfile.addressLine.ifBlank { state.settings.selectedLocation.fullHierarchy() },
            calculatePricing = calculatePricing,
            onConfirmBooking = { cust, mobileDigits, sDay, eDay, sHr, durHrs, durLabel, qty, payMethod, pickup, drop, wt, notes, coupon, proposedRate ->
                onPlaceBooking(
                    listing, cust, mobileDigits, sDay, eDay, sHr, durHrs, durLabel, qty, payMethod,
                    pickup, drop, wt, notes, coupon, proposedRate
                ) {
                    showCheckoutSheet = false
                }
            },
            onDismiss = { showCheckoutSheet = false }
        )
    }

    if (showReportDialog) {
        var subject by remember { mutableStateOf(if (isHindi) "गलत या भ्रामक जानकारी" else "Fake or Misleading Listing") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text(if (isHindi) "सुरक्षा और रिपोर्ट" else "Safety & Moderation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text(if (isHindi) "कारण" else "Reason") })
                    OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text(if (isHindi) "विवरण" else "Details") })
                    TextButton(onClick = {
                        onBlockOwner(listing.ownerName)
                        showReportDialog = false
                    }) {
                        Text(if (isHindi) "${listing.ownerName} को ब्लॉक करें" else "Block ${listing.ownerName}")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onFileDispute(listing.id, "LISTING_REPORT", subject, details.ifBlank { "Reported from listing detail" })
                    showReportDialog = false
                }) { Text(if (isHindi) "रिपोर्ट भेजें" else "Submit Report") }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text(if (isHindi) "रद्द करें" else "Cancel") } }
        )
    }

    if (showReviewDialog && completedBookingForReview != null) {
        var rating by remember { mutableIntStateOf(5) }
        var comment by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReviewDialog = false },
            title = { Text(if (isHindi) "सेवा की रेटिंग दें" else "Rate Completed Service") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row {
                        (1..5).forEach { star ->
                            IconButton(onClick = { rating = star }) {
                                Icon(
                                    Icons.Filled.Star,
                                    contentDescription = "$star stars",
                                    tint = if (star <= rating) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text(if (isHindi) "आपका अनुभव" else "Your experience") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSubmitReview(listing.id, completedBookingForReview.id, rating, comment)
                    showReviewDialog = false
                }) { Text(if (isHindi) "सबमिट करें" else "Submit") }
            },
            dismissButton = { TextButton(onClick = { showReviewDialog = false }) { Text(if (isHindi) "रद्द करें" else "Cancel") } }
        )
    }
}

@Composable
private fun DetailSpecRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.42f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(0.58f))
    }
}

@Composable
private fun ReviewCard(review: ReviewEntity, isHindi: Boolean) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(review.reviewerName, style = MaterialTheme.typography.titleSmall)
                Text("★ ${review.rating}/5", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            }
            Text(review.comment, style = MaterialTheme.typography.bodyMedium)
            if (review.providerReply.isNotBlank()) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        if (isHindi) "प्रदाता का उत्तर: ${review.providerReply}" else "Provider reply: ${review.providerReply}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingCheckoutBottomSheet(
    listing: ListingEntity,
    isHindi: Boolean = true,
    defaultCustomerName: String,
    defaultMaskedMobile: String = "",
    defaultAddress: String,
    calculatePricing: suspend (ListingEntity, Int, String, Double?) -> PricingBreakdown,
    onConfirmBooking: (
        customerName: String,
        customerMobileDigits: String,
        startDay: Long,
        endDay: Long,
        startHour: Int,
        durationHours: Int,
        durationLabel: String,
        quantity: Int,
        paymentMethod: String,
        pickup: String,
        drop: String,
        weightKg: Double,
        notes: String,
        coupon: String,
        proposedRateInr: Double
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val module = MarketplaceModule.fromId(listing.moduleId)
    val todayEpochDay = remember { System.currentTimeMillis() / 86_400_000L }

    var customerName by remember { mutableStateOf(defaultCustomerName) }
    var customerMobileDigits by remember { mutableStateOf("") }
    var dayOffset by remember { mutableIntStateOf(0) }
    var startHour by remember { mutableIntStateOf(9) }
    var durationHours by remember { mutableIntStateOf(if (module == MarketplaceModule.PROPERTY || module == MarketplaceModule.VEHICLES) 1 else 4) }
    var selectedDurationType by remember { mutableStateOf(module.supportedDurations.firstOrNull() ?: "Hourly") }
    var quantity by remember { mutableIntStateOf(1) }
    var pickupAddress by remember { mutableStateOf("${listing.cityOrVillage}, ${listing.pinCode}") }
    var dropAddress by remember { mutableStateOf(defaultAddress) }
    var weightKg by remember { mutableStateOf("5") }
    var notes by remember { mutableStateOf("") }
    var couponCode by remember { mutableStateOf("") }
    var upiUtrRef by remember { mutableStateOf("") }
    var showOptionalFields by remember { mutableStateOf(false) }
    var useCustomOfferRate by remember { mutableStateOf(false) }
    var customRateText by remember(listing.id, listing.priceInr) {
        mutableStateOf(listing.priceInr.roundToInt().toString())
    }
    var selectedPayment by remember {
        mutableStateOf(if (listing.codEligible) "COD" else "UPI_QR")
    }

    val units = if (module == MarketplaceModule.BUY_SELL) quantity else durationHours
    val customRateArg = if (useCustomOfferRate && listing.rateNegotiable) {
        val raw = customRateText.toDoubleOrNull()?.coerceAtLeast(1.0)
        if (raw != null && listing.minChargeInr > 0.0) raw.coerceAtLeast(listing.minChargeInr) else raw
    } else null

    val pricing by produceState<PricingBreakdown?>(initialValue = null, units, couponCode, customRateArg) {
        value = calculatePricing(listing, units, couponCode, customRateArg)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Crystal-clear summary of WHAT is being booked
            item {
                ElevatedCard(
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = moduleIcon(module),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${module.displayTitle(isHindi)} • ${listing.subcategory}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = listing.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isHindi) "प्रदाता: ${listing.ownerName} • ₹${listing.priceInr.roundToInt()} ${listing.billingUnit}"
                                else "Provider: ${listing.ownerName} • ₹${listing.priceInr.roundToInt()} ${listing.billingUnit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            if (module == MarketplaceModule.BUY_SELL) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isHindi) "मात्रा (स्टॉक: ${listing.stockQty})" else "Quantity (Stock: ${listing.stockQty})", style = MaterialTheme.typography.titleSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (quantity > 1) quantity-- }) { Icon(Icons.Filled.Remove, contentDescription = "Decrease") }
                            Text("$quantity", style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { if (quantity < listing.stockQty) quantity++ }) { Icon(Icons.Filled.Add, contentDescription = "Increase") }
                        }
                    }
                }
            } else {
                item {
                    Text(if (isHindi) "कब चाहिए? (तारीख व समय)" else "When do you need it?", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items((0..4).toList()) { offset ->
                            val label = when (offset) {
                                0 -> if (isHindi) "आज" else "Today"
                                1 -> if (isHindi) "कल" else "Tomorrow"
                                else -> if (isHindi) "+$offset दिन" else "+$offset days"
                            }
                            FilterChip(
                                selected = dayOffset == offset,
                                onClick = { dayOffset = offset },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isHindi) "शुरू: ${startHour}:00 बजे | अवधि: $durationHours यूनिट" else "Start: ${startHour}:00 | Units: $durationHours",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row {
                            IconButton(onClick = { if (startHour > 6) startHour-- }) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Earlier") }
                            IconButton(onClick = { if (startHour < 20) startHour++ }) { Icon(Icons.Filled.ChevronRight, contentDescription = "Later") }
                            IconButton(onClick = { if (durationHours > 1) durationHours-- }) { Icon(Icons.Filled.Remove, contentDescription = "Fewer") }
                            IconButton(onClick = { if (durationHours < 24) durationHours++ }) { Icon(Icons.Filled.Add, contentDescription = "More") }
                        }
                    }
                }
            }

            // Compact privacy-masked mobile input for booking confirmation
            item {
                OutlinedTextField(
                    value = customerMobileDigits,
                    onValueChange = { raw -> customerMobileDigits = raw.filter { it.isDigit() }.take(10) },
                    label = {
                        Text(
                            if (defaultMaskedMobile.isNotBlank()) {
                                if (isHindi) "मोबाइल नंबर ($defaultMaskedMobile सहेजा है • बदलें)" else "Mobile Number ($defaultMaskedMobile saved • update)"
                            } else {
                                if (isHindi) "मोबाइल नंबर (गोपनीय • वैकल्पिक)" else "Mobile Number (Private • Optional)"
                            }
                        )
                    },
                    placeholder = { Text("98••••••••") },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("checkout_mobile_input")
                )
            }

            // Collapsible extra fields so user doesn't have to fill lots of info
            item {
                OutlinedButton(
                    onClick = { showOptionalFields = !showOptionalFields },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        if (showOptionalFields) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (showOptionalFields) (if (isHindi) "अतिरिक्त जानकारी छुपाएं" else "Hide Extra Details")
                        else (if (isHindi) "नाम, पता, कूपन या निर्देश बदलें (वैकल्पिक)" else "Edit Name, Address, Coupon or Notes (Optional)")
                    )
                }

                AnimatedVisibility(
                    visible = showOptionalFields,
                    enter = expandVertically() + fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customerName,
                            onValueChange = { customerName = it },
                            label = { Text(if (isHindi) "आपका नाम" else "Your Name") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (module != MarketplaceModule.BUY_SELL) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(module.supportedDurations) { d ->
                                    FilterChip(
                                        selected = selectedDurationType == d,
                                        onClick = { selectedDurationType = d },
                                        label = { Text(d) }
                                    )
                                }
                            }
                        }
                        if (module == MarketplaceModule.DELIVERY_LOGISTICS || module == MarketplaceModule.BUY_SELL) {
                            OutlinedTextField(value = pickupAddress, onValueChange = { pickupAddress = it }, label = { Text(if (isHindi) "पिकअप पता" else "Pickup Address") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = dropAddress, onValueChange = { dropAddress = it }, label = { Text(if (isHindi) "डिलीवरी पता" else "Delivery Address") }, modifier = Modifier.fillMaxWidth())
                            if (module == MarketplaceModule.DELIVERY_LOGISTICS) {
                                OutlinedTextField(value = weightKg, onValueChange = { weightKg = it }, label = { Text(if (isHindi) "वजन (किग्रा)" else "Weight (kg)") }, modifier = Modifier.fillMaxWidth())
                            }
                        } else {
                            OutlinedTextField(value = dropAddress, onValueChange = { dropAddress = it }, label = { Text(if (isHindi) "आपका पता / स्थान" else "Your Location / Address") }, modifier = Modifier.fillMaxWidth())
                        }
                        OutlinedTextField(
                            value = couponCode,
                            onValueChange = { couponCode = it },
                            label = { Text(if (isHindi) "कूपन कोड (₹500+ पर BHARAT50)" else "Coupon (try BHARAT50)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text(if (isHindi) "विशेष निर्देश (वैकल्पिक)" else "Notes (Optional)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (listing.rateNegotiable) {
                item {
                    OutlinedCard(
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isHindi) "अपना प्रस्तावित रेट भेजें (मोलभाव)" else "Propose Your Offer Rate",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isHindi) "मालिक दर ₹${listing.priceInr.roundToInt()} ${listing.billingUnit}"
                                        else "Owner rate ₹${listing.priceInr.roundToInt()} ${listing.billingUnit}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = useCustomOfferRate,
                                    onCheckedChange = { useCustomOfferRate = it },
                                    modifier = Modifier.testTag("propose_rate_switch")
                                )
                            }
                            if (useCustomOfferRate) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val floor = listing.minChargeInr.takeIf { it > 0 } ?: 1.0
                                    val minus10 = (listing.priceInr * 0.90).roundToInt().toDouble().coerceAtLeast(floor).roundToInt()
                                    val ownerAmt = listing.priceInr.roundToInt()
                                    val plus10 = (listing.priceInr * 1.10).roundToInt()
                                    items(listOf(minus10, ownerAmt, plus10).distinct()) { suggestion ->
                                        AssistChip(
                                            onClick = { customRateText = suggestion.toString() },
                                            label = { Text("₹$suggestion") }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = customRateText,
                                    onValueChange = { customRateText = it.filter { ch -> ch.isDigit() } },
                                    label = {
                                        Text(
                                            if (isHindi) "प्रस्तावित दर (₹ / ${listing.billingUnit})"
                                            else "Proposed Rate (₹ / ${listing.billingUnit})"
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Filled.CurrencyRupee, contentDescription = null) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("propose_rate_input")
                                )
                                if (listing.minChargeInr > 0) {
                                    Text(
                                        text = if (isHindi) "मालिक न्यूनतम दर: ₹${listing.minChargeInr.roundToInt()} से कम लागू नहीं होगा।"
                                        else "Minimum owner floor: ₹${listing.minChargeInr.roundToInt()} applies.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Transparent Charge & Commission Breakdown
            pricing?.let { p ->
                val effectiveUnitRate = customRateArg ?: listing.priceInr
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (isHindi) "पारदर्शी बिल विवरण" else "Transparent Price Breakdown", style = MaterialTheme.typography.titleSmall)
                            DetailSpecRow(
                                if (isHindi) "मूल शुल्क (${units}x ₹${effectiveUnitRate.roundToInt()})" else "Base (${units}x ₹${effectiveUnitRate.roundToInt()})",
                                "₹${p.baseAmount.roundToInt()}"
                            )
                            if (p.additionalCharges > 0) DetailSpecRow(if (isHindi) "ट्रांसपोर्ट / प्लेटफ़ॉर्म शुल्क" else "Transport / Platform Fixed Fee", "₹${p.additionalCharges.roundToInt()}")
                            if (p.depositAmount > 0) DetailSpecRow(if (isHindi) "वापसी योग्य सुरक्षा जमा" else "Refundable Security Deposit", "₹${p.depositAmount.roundToInt()}")
                            DetailSpecRow(if (isHindi) "GST (${p.commissionPctUsed}% कमीशन पर)" else "GST (on ${p.commissionPctUsed}% platform fee)", "₹${p.gstAmount.roundToInt()}")
                            if (p.discountAmount > 0) DetailSpecRow(if (isHindi) "कूपन छूट" else "Coupon Discount", "-₹${p.discountAmount.roundToInt()}")
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            DetailSpecRow(if (isHindi) "कुल देय राशि" else "Total Payable", "₹${p.totalPayable.roundToInt()}")
                            Text(
                                text = if (isHindi) "पार्टनर को नेट भुगतान: ₹${p.netProviderPayout.roundToInt()} (₹${p.commissionAmount.roundToInt()} कमीशन काटकर)"
                                else "Provider Net Settlement: ₹${p.netProviderPayout.roundToInt()} (after ₹${p.commissionAmount.roundToInt()} platform commission)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Payment Method Selector
            item {
                Text(if (isHindi) "भुगतान का तरीका चुनें" else "Payment Method", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (listing.codEligible) {
                        FilterChip(
                            selected = selectedPayment == "COD",
                            onClick = { selectedPayment = "COD" },
                            label = { Text(if (isHindi) "कैश ऑन डिलीवरी (COD) • OTP सुरक्षित" else "Cash on Delivery (COD) • OTP Verified") },
                            leadingIcon = { Icon(Icons.Filled.LocalAtm, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                    FilterChip(
                        selected = selectedPayment == "UPI_QR",
                        onClick = { selectedPayment = "UPI_QR" },
                        label = { Text(if (isHindi) "UPI QR स्कैन भुगतान (नंबर गुप्त)" else "Scan UPI QR (Phone Number Hidden)") },
                        leadingIcon = { Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("payment_upi_qr_chip")
                    )
                    AnimatedVisibility(
                        visible = selectedPayment == "UPI_QR",
                        enter = expandVertically() + fadeIn(),
                        exit = fadeOut()
                    ) {
                        ElevatedCard(
                            colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isHindi) "किसी भी UPI ऐप से QR स्कैन करें" else "Scan with any UPI App",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF103B38)
                                )
                                Image(
                                    painter = painterResource(id = R.drawable.qr_apnilo_upi),
                                    contentDescription = if (isHindi) "BharatGo UPI भुगतान QR कोड" else "BharatGo UPI Payment QR Code",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(196.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Text(
                                    text = if (isHindi) "नंबर और निजी UPI ID सुरक्षित रूप से छुपी है। भुगतान के बाद नीचे UTR डाल सकते हैं।"
                                    else "Mobile number and UPI ID remain hidden. Optionally enter UTR ref below.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF455A58)
                                )
                                OutlinedTextField(
                                    value = upiUtrRef,
                                    onValueChange = { upiUtrRef = it },
                                    label = { Text(if (isHindi) "UPI ट्रांज़ैक्शन / UTR नंबर (वैकल्पिक)" else "UPI Transaction / UTR Ref (Optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    FilterChip(
                        selected = selectedPayment == "PAY_ON_CONFIRMATION",
                        onClick = { selectedPayment = "PAY_ON_CONFIRMATION" },
                        label = { Text(if (isHindi) "बुकिंग अनुरोध (सेवा/स्वीकृति पर भुगतान)" else "Request-to-Book (Pay directly on acceptance)") },
                        leadingIcon = { Icon(Icons.Filled.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }

            item {
                Button(
                    onClick = {
                        val combinedNotes = if (selectedPayment == "UPI_QR" && upiUtrRef.isNotBlank()) {
                            listOfNotNull(
                                notes.takeIf { it.isNotBlank() },
                                "UPI UTR: ${upiUtrRef.trim()}"
                            ).joinToString(" | ")
                        } else notes
                        onConfirmBooking(
                            customerName,
                            customerMobileDigits,
                            todayEpochDay + dayOffset,
                            todayEpochDay + dayOffset,
                            startHour,
                            durationHours,
                            selectedDurationType,
                            quantity,
                            selectedPayment,
                            pickupAddress,
                            dropAddress,
                            weightKg.toDoubleOrNull() ?: 0.0,
                            combinedNotes,
                            couponCode,
                            customRateArg ?: 0.0
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("confirm_booking_btn")
                ) {
                    Text(
                        text = if (customRateArg != null) {
                            if (isHindi) "प्रस्ताव ₹${customRateArg.roundToInt()} भेजें व OTP पाएं"
                            else "Send Offer ₹${customRateArg.roundToInt()} & Get OTP"
                        } else {
                            if (isHindi) "बुकिंग पक्की करें और 4-अंक OTP पाएं"
                            else "Confirm & Generate Handover OTP"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
