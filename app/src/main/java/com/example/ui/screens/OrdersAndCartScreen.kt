package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.catalog.MarketplaceModule
import com.example.core.localization.LocalizationProvider
import com.example.data.local.BookingOrderEntity
import com.example.ui.components.BookingProcessStepper
import com.example.ui.components.moduleIcon
import com.example.ui.components.scrollFocusMotion
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.viewmodel.MarketplaceUiState
import kotlin.math.roundToInt

@Composable
fun OrdersAndCartScreen(
    state: MarketplaceUiState,
    initialTab: Int = 0,
    onUpdateBookingStatus: (BookingOrderEntity, String) -> Unit,
    onOpenChat: (Long, String) -> Unit,
    onFileDispute: (Long, String, String, String) -> Unit,
    onSubmitReview: (Long, Long, Int, String) -> Unit,
    onUpdateCartQty: (com.example.data.local.CartItemEntity, Int) -> Unit,
    onCheckoutCartCod: (String, String) -> Unit,
    onOpenListingDetail: (Long) -> Unit
) {
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val isHindi = strings.isHindi
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    val listState = rememberLazyListState()

    var disputeBooking by remember { mutableStateOf<BookingOrderEntity?>(null) }
    var reviewBooking by remember { mutableStateOf<BookingOrderEntity?>(null) }
    var qrPayBooking by remember { mutableStateOf<BookingOrderEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Text(
            text = strings.ordersTitle,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(if (isHindi) "बुकिंग (${state.bookings.size})" else "Bookings (${state.bookings.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(if (isHindi) "कार्ट (${state.cartItems.sumOf { it.quantity }})" else "Cart (${state.cartItems.sumOf { it.quantity }})") }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(if (isHindi) "पसंद (${state.wishlistIds.size})" else "Saved (${state.wishlistIds.size})") }
            )
        }

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally { it / 5 * dir } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it / 5 * dir } + fadeOut())
            },
            label = "orders_tab_content"
        ) { currentTab ->
        when (currentTab) {
            0 -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("orders_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.bookings.isEmpty()) {
                        item {
                            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(if (isHindi) "अभी कोई बुकिंग या ऑर्डर नहीं है" else "No bookings or orders yet", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        if (isHindi) "आपकी सभी सेवा बुकिंग, किराया, COD ऑर्डर और हैंडओवर OTP यहां दिखाई देंगे।"
                                        else "Your real bookings, rental reservations, COD orders, and handover OTPs will appear here.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(state.bookings, key = { "booking_${it.id}" }) { booking ->
                            BookingOrderCard(
                                booking = booking,
                                isHindi = isHindi,
                                onOpenChat = { onOpenChat(booking.listingId, "booking_${booking.id}") },
                                onAcceptCounterRate = { onUpdateBookingStatus(booking, "ACCEPTED") },
                                onCancel = { onUpdateBookingStatus(booking, "CANCELLED") },
                                onDispute = { disputeBooking = booking },
                                onReview = { reviewBooking = booking },
                                onShowQr = { qrPayBooking = booking },
                                modifier = Modifier.scrollFocusMotion(listState, "booking_${booking.id}")
                            )
                        }
                    }
                }
            }

            1 -> {
                val listingsMap = state.allListings.associateBy { it.id }
                var deliveryAddress by remember {
                    mutableStateOf(state.userProfile.addressLine.ifBlank { state.settings.selectedLocation.fullHierarchy() })
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.cartItems.isEmpty()) {
                        item {
                            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(if (isHindi) "आपका कार्ट खाली है" else "Your cart is empty", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    } else {
                        items(state.cartItems, key = { "cart_${it.id}" }) { cartItem ->
                            val listing = listingsMap[cartItem.listingId]
                            if (listing != null) {
                                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(listing.title, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                if (isHindi) "₹${listing.priceInr.roundToInt()} प्रति यूनिट • ${if (listing.codEligible) "COD उपलब्ध" else "COD नहीं"}"
                                                else "₹${listing.priceInr.roundToInt()} each • ${if (listing.codEligible) "COD OK" else "No COD"}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { onUpdateCartQty(cartItem, -1) }) {
                                                Icon(Icons.Filled.Remove, contentDescription = "Decrease")
                                            }
                                            Text("${cartItem.quantity}", style = MaterialTheme.typography.titleSmall)
                                            IconButton(onClick = { onUpdateCartQty(cartItem, 1) }) {
                                                Icon(Icons.Filled.Add, contentDescription = "Increase")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            val total = state.cartItems.sumOf { item ->
                                (listingsMap[item.listingId]?.priceInr ?: 0.0) * item.quantity
                            }
                            var showCartQr by remember { mutableStateOf(false) }
                            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(if (isHindi) "कार्ट कुल राशि: ₹${total.roundToInt()}" else "Cart Subtotal: ₹${total.roundToInt()}", style = MaterialTheme.typography.titleMedium)
                                    OutlinedTextField(
                                        value = deliveryAddress,
                                        onValueChange = { deliveryAddress = it },
                                        label = { Text(if (isHindi) "डिलीवरी का पता" else "Delivery Address") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedButton(
                                        onClick = { showCartQr = !showCartQr },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (showCartQr) (if (isHindi) "UPI QR कोड छिपाएं" else "Hide UPI QR")
                                            else (if (isHindi) "UPI QR स्कैन से भुगतान देखें (नंबर गुप्त)" else "Show Scan UPI QR (Number Hidden)")
                                        )
                                    }
                                    if (showCartQr) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Image(
                                                    painter = painterResource(id = R.drawable.qr_apnilo_upi),
                                                    contentDescription = if (isHindi) "BharatGo UPI भुगतान QR" else "BharatGo UPI Payment QR",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.size(176.dp).clip(RoundedCornerShape(10.dp))
                                                )
                                                Text(
                                                    if (isHindi) "कोई फ़ोन नंबर या निजी UPI ID प्रदर्शित नहीं है।"
                                                    else "No mobile number or personal UPI ID is displayed.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF455A58)
                                                )
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = { onCheckoutCartCod(state.userProfile.displayName, deliveryAddress) },
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Text(if (isHindi) "COD ऑर्डर पक्का करें" else "Checkout COD-Eligible Items")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                val saved = state.allListings.filter { it.id in state.wishlistIds }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (saved.isEmpty()) {
                        item {
                            Text(
                                if (isHindi) "पसंद सूची में अभी कोई आइटम सहेजा नहीं गया है।" else "No saved items in wishlist yet.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        items(saved) { listing ->
                            ElevatedCard(
                                onClick = { onOpenListingDetail(listing.id) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(listing.title, style = MaterialTheme.typography.titleSmall)
                                        Text("${MarketplaceModule.fromId(listing.moduleId).displayTitle(isHindi)} • ${listing.cityOrVillage}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text("₹${listing.priceInr.roundToInt()}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    disputeBooking?.let { booking ->
        var subject by remember { mutableStateOf(if (isHindi) "बुकिंग / रिफंड / डिलीवरी समस्या" else "Booking / Refund / Delivery Issue") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { disputeBooking = null },
            title = { Text(if (isHindi) "शिकायत दर्ज करें (#${booking.id})" else "Raise Dispute (#${booking.id})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text(if (isHindi) "विषय" else "Issue") })
                    OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text(if (isHindi) "समस्या का विवरण लिखें" else "Describe what happened") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onFileDispute(booking.id, "BOOKING_DISPUTE", subject, details)
                    onUpdateBookingStatus(booking, "DISPUTED")
                    disputeBooking = null
                }) { Text(if (isHindi) "भेजें" else "Submit") }
            },
            dismissButton = { TextButton(onClick = { disputeBooking = null }) { Text(if (isHindi) "रद्द करें" else "Cancel") } }
        )
    }

    reviewBooking?.let { booking ->
        var rating by remember { mutableIntStateOf(5) }
        var comment by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reviewBooking = null },
            title = { Text(if (isHindi) "समीक्षा दें: ${booking.listingTitle}" else "Rate ${booking.listingTitle}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row {
                        (1..5).forEach { s ->
                            IconButton(onClick = { rating = s }) {
                                Icon(Icons.Filled.Star, contentDescription = "$s", tint = if (s <= rating) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                    OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text(if (isHindi) "आपका अनुभव" else "Review comment") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSubmitReview(booking.listingId, booking.id, rating, comment)
                    reviewBooking = null
                }) { Text(if (isHindi) "समीक्षा सबमिट करें" else "Submit Review") }
            },
            dismissButton = { TextButton(onClick = { reviewBooking = null }) { Text(if (isHindi) "रद्द करें" else "Cancel") } }
        )
    }

    qrPayBooking?.let { booking ->
        AlertDialog(
            onDismissRequest = { qrPayBooking = null },
            title = { Text(if (isHindi) "UPI QR भुगतान • ₹${booking.totalPayable.roundToInt()}" else "Scan UPI QR • ₹${booking.totalPayable.roundToInt()}") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = booking.listingTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.qr_apnilo_upi),
                            contentDescription = if (isHindi) "BharatGo UPI भुगतान QR" else "BharatGo UPI QR",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(196.dp).padding(8.dp)
                        )
                    }
                    Text(
                        text = if (isHindi) "प्राइवेसी सुरक्षित: कोई मोबाइल नंबर या निजी UPI ID नहीं दिखाया गया है।"
                        else "Privacy Protected: No mobile number or personal UPI ID shown.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = { qrPayBooking = null }) { Text(if (isHindi) "बंद करें" else "Done") }
            }
        )
    }
}

@Composable
private fun BookingOrderCard(
    booking: BookingOrderEntity,
    isHindi: Boolean,
    onOpenChat: () -> Unit,
    onAcceptCounterRate: () -> Unit,
    onCancel: () -> Unit,
    onDispute: () -> Unit,
    onReview: () -> Unit,
    onShowQr: () -> Unit,
    modifier: Modifier = Modifier
) {
    val module = MarketplaceModule.fromId(booking.moduleId)
    val isCompleted = booking.bookingStatus == "COMPLETED"
    val statusText = if (isHindi) when (booking.bookingStatus) {
        "REQUESTED" -> "अनुरोधित"
        "ACCEPTED" -> "स्वीकृत"
        "COMPLETED" -> "पूर्ण"
        "CANCELLED" -> "रद्द"
        "REJECTED" -> "अस्वीकृत"
        "DISPUTED" -> "विवादित"
        else -> booking.bookingStatus
    } else booking.bookingStatus

    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = moduleIcon(module),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "#${booking.id} • ${module.displayTitle(isHindi)} (${booking.subcategory})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isCompleted) EmeraldSuccessContainer else AmberWarningContainer
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCompleted) EmeraldSuccess else AmberWarning,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(booking.listingTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = if (isHindi) "प्रदाता: ${booking.providerName} • ${booking.durationLabel} (${booking.durationHours} यूनिट / मात्रा ${booking.quantity})"
                else "Provider: ${booking.providerName} • ${booking.durationLabel} (${booking.durationHours}u / qty ${booking.quantity})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Live 4-step booking process tracker
            BookingProcessStepper(
                bookingStatus = booking.bookingStatus,
                otpVerified = booking.otpVerified,
                isHindi = isHindi
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isHindi) "कुल राशि: ₹${booking.totalPayable.roundToInt()}" else "Total: ₹${booking.totalPayable.roundToInt()}", style = MaterialTheme.typography.titleSmall)
                        Text("${booking.paymentMethod} • ${booking.paymentStatus}", style = MaterialTheme.typography.bodySmall)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (booking.otpVerified) {
                                if (isHindi) "OTP सत्यापित ✓" else "OTP VERIFIED"
                            } else {
                                if (isHindi) "हैंडओवर OTP: ${booking.deliveryOtp}" else "Handover OTP: ${booking.deliveryOtp}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (booking.proposedRateInr > 0.0 || booking.ownerCounterRateInr > 0.0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (booking.proposedRateInr > 0.0) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isHindi) "प्रस्तावित रेट: ₹${booking.proposedRateInr.roundToInt()}" else "Offered: ₹${booking.proposedRateInr.roundToInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (booking.ownerCounterRateInr > 0.0) {
                        Surface(
                            color = EmeraldSuccessContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isHindi) "मालिक का नया रेट: ₹${booking.ownerCounterRateInr.roundToInt()}" else "Owner Counter: ₹${booking.ownerCounterRateInr.roundToInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSuccess,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                if (booking.ownerCounterRateInr > 0.0 && booking.bookingStatus == "REQUESTED") {
                    Button(
                        onClick = onAcceptCounterRate,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        modifier = Modifier.fillMaxWidth().testTag("accept_counter_rate_${booking.id}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isHindi) "मालिक रेट स्वीकार करें (Accept ₹${booking.ownerCounterRateInr.roundToInt()})"
                            else "Accept Owner Rate (₹${booking.ownerCounterRateInr.roundToInt()})"
                        )
                    }
                }
            }

            if (booking.paymentMethod == "UPI_QR" && !isCompleted && booking.bookingStatus != "CANCELLED") {
                OutlinedButton(onClick = onShowQr, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isHindi) "UPI QR भुगतान खोलें (नंबर गुप्त)" else "Open Scan UPI QR (Number Hidden)")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenChat, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isHindi) "चैट" else "Chat")
                }
                if (booking.bookingStatus in listOf("REQUESTED", "ACCEPTED")) {
                    OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                        Text(if (isHindi) "रद्द करें" else "Cancel")
                    }
                }
                if (isCompleted) {
                    Button(onClick = onReview, modifier = Modifier.weight(1f)) {
                        Text(if (isHindi) "समीक्षा" else "Review")
                    }
                } else if (booking.bookingStatus != "CANCELLED") {
                    TextButton(onClick = onDispute) {
                        Text(if (isHindi) "शिकायत" else "Dispute")
                    }
                }
            }
        }
    }
}
