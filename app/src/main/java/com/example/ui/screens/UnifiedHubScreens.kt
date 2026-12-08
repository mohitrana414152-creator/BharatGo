package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.catalog.UserRole
import com.example.core.localization.LocalizationProvider
import com.example.data.integrations.IntegrationHealth
import com.example.data.integrations.IntegrationStatusRegistry
import com.example.data.local.BookingOrderEntity
import com.example.data.local.CommissionRuleEntity
import com.example.data.local.ListingEntity
import android.os.Build
import com.example.ui.components.BookingProcessStepper
import com.example.ui.components.PermissionsHubCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.MarketplaceUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlin.math.roundToInt

@Composable
fun HubMenuScreen(
    state: MarketplaceUiState,
    signedInName: String? = null,
    signedInEmail: String? = null,
    onLinkGoogleCloud: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onSelectActiveRole: (UserRole) -> Unit,
    onToggleRoleCapability: (UserRole) -> Unit,
    onSaveProfile: (String, String, String, String) -> Unit,
    onOpenQuickProviderSignup: () -> Unit,
    onOpenCreateListing: () -> Unit,
    onOpenPartnerDashboard: () -> Unit,
    onOpenDeliveryHub: () -> Unit,
    onOpenAdminConsole: () -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenDisputesLegal: () -> Unit
) {
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val isHindi = strings.isHindi
    var name by remember(state.userProfile.displayName) { mutableStateOf(state.userProfile.displayName) }
    var address by remember(state.userProfile.addressLine) { mutableStateOf(state.userProfile.addressLine) }
    var bankMasked by remember(state.userProfile.bankAccountMasked) { mutableStateOf(state.userProfile.bankAccountMasked) }
    var kycNote by remember(state.userProfile.kycReferenceNote) { mutableStateOf(state.userProfile.kycReferenceNote) }
    val enabledRoles = state.userProfile.activeRoleIdsCsv.split(",").filter { it.isNotBlank() }.toSet()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Image(
                        painter = painterResource(id = R.drawable.img_partner_banner_1796568821333),
                        contentDescription = strings.hubTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    )
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(strings.hubTitle, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            strings.hubSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            val isCloudLinked = !signedInEmail.isNullOrBlank()
            val maskedMob = state.settings.maskedMobile.takeIf { it.isNotBlank() }
                ?: state.userProfile.kycReferenceNote
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isCloudLinked) Icons.Filled.CloudDone else Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.userProfile.displayName.takeIf { it.isNotBlank() }
                                ?: signedInName.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isCloudLinked) {
                                "$signedInEmail • $maskedMob"
                            } else {
                                if (isHindi) "प्राइवेट मोड सक्रिय • $maskedMob" else "Private Mode • $maskedMob"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isCloudLinked) {
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("hub_signout_btn")
                        ) {
                            Text(if (isHindi) "हटाएं" else "Unlink")
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onLinkGoogleCloud,
                            modifier = Modifier.testTag("hub_cloud_link_btn")
                        ) {
                            Text(if (isHindi) "बैकअप" else "Cloud Sync")
                        }
                    }
                }
            }
        }

        item {
            PermissionsHubCard(isHindi = isHindi)
        }

        item {
            Text(if (isHindi) "सक्रिय भूमिका बदलें" else "Switch Active Mode", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(UserRole.entries) { role ->
                    FilterChip(
                        selected = state.activeRole == role,
                        onClick = { onSelectActiveRole(role) },
                        label = { Text(role.display(isHindi)) },
                        leadingIcon = if (role.id in enabledRoles) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                        } else null
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HubNavCard(
                    title = if (isHindi) "ड्राइवर, नर्स या सेवा प्रदाता बनें (10 सेकंड)" else "Register as Driver, Nurse or Service Pro (10s)",
                    subtitle = if (isHindi) "बस पेशा, गोपनीय नंबर और दर बताएं — ग्राहक सीधे बुक कर सकेंगे" else "Just pick your role, private number & rate to get booked",
                    icon = Icons.Filled.FlashOn,
                    onClick = onOpenQuickProviderSignup,
                    tag = "hub_quick_provider_card"
                )
                HubNavCard(
                    title = if (isHindi) "सेवा, कमरा, वाहन या सामान डालें" else "Post Service, Property, Vehicle or Product",
                    subtitle = if (isHindi) "बाज़ार में अपनी नई वास्तविक लिस्टिंग प्रकाशित करें" else "Publish a real listing into the marketplace",
                    icon = Icons.Filled.AddCircle,
                    onClick = onOpenCreateListing,
                    tag = "hub_create_listing_card"
                )
                HubNavCard(
                    title = strings.partnerDashboardTitle,
                    subtitle = if (isHindi) "लिस्टिंग संभालें, बुकिंग स्वीकार करें और कमाई देखें" else "Manage listings, accept bookings & track net earnings",
                    icon = Icons.Filled.Storefront,
                    onClick = onOpenPartnerDashboard,
                    tag = "hub_partner_card"
                )
                HubNavCard(
                    title = strings.deliveryHubTitle,
                    subtitle = if (isHindi) "ग्राहक का 4-अंक OTP सत्यापित करें और COD वसूली देखें" else "Verify customer 4-digit OTP & COD collection",
                    icon = Icons.Filled.LocalShipping,
                    onClick = onOpenDeliveryHub,
                    tag = "hub_delivery_card"
                )
                HubNavCard(
                    title = strings.adminDashboardTitle,
                    subtitle = if (isHindi) "कमीशन नियम तय करें, लिस्टिंग सत्यापित करें व विश्लेषण देखें" else "Set module commissions, moderate listings & analytics",
                    icon = Icons.Filled.AdminPanelSettings,
                    onClick = onOpenAdminConsole,
                    tag = "hub_admin_card"
                )
                HubNavCard(
                    title = strings.integrationStatusTitle,
                    subtitle = if (isHindi) "AI, OTP, पेमेंट, मैप्स व लाइव GPS नियंत्रण" else "Live health of AI, OTP, Payment, Maps & GPS",
                    icon = Icons.Filled.SettingsInputComponent,
                    onClick = onOpenIntegrations,
                    tag = "hub_integrations_card"
                )
                HubNavCard(
                    title = strings.legalComplianceTitle,
                    subtitle = if (isHindi) "हेल्पलाइन नंबर, शिकायत टिकट और DPDP / GST नियम" else "Emergency helplines, grievance tickets & DPDP/GST rules",
                    icon = Icons.Filled.Gavel,
                    onClick = onOpenDisputesLegal,
                    tag = "hub_legal_card"
                )
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isHindi) "प्रोफ़ाइल और भुगतान विवरण" else "Progressive Profile & Payout Details", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isHindi) "प्रदर्शित नाम / व्यवसाय" else "Display / Business Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(if (isHindi) "पता / कार्य क्षेत्र" else "Address / Service Base") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bankMasked, onValueChange = { bankMasked = it }, label = { Text(if (isHindi) "मास्क्ड बैंक / UPI संदर्भ (जैसे HDFC ••••4821)" else "Masked Bank / UPI Payout Note (e.g. HDFC ••••4821)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = kycNote, onValueChange = { kycNote = it }, label = { Text(if (isHindi) "सत्यापन / लाइसेंस नोट" else "Verification / Licence Note") }, modifier = Modifier.fillMaxWidth())
                    Text(if (isHindi) "सक्रिय भूमिकाएं (चुनने के लिए टैप करें)" else "Enabled Account Roles (tap to toggle)", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(UserRole.entries) { role ->
                            FilterChip(
                                selected = role.id in enabledRoles,
                                onClick = { onToggleRoleCapability(role) },
                                label = { Text(role.display(isHindi)) }
                            )
                        }
                    }
                    Button(
                        onClick = { onSaveProfile(name, address, bankMasked, kycNote) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (isHindi) "प्रोफ़ाइल सहेजें" else "Save Profile") }
                }
            }
        }
    }
}

@Composable
private fun HubNavCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    tag: String
) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartnerDashboardScreen(
    state: MarketplaceUiState,
    onBack: () -> Unit,
    onOpenCreateListing: () -> Unit,
    onToggleActive: (ListingEntity) -> Unit,
    onUpdatePriceStock: (ListingEntity, Double, Int) -> Unit,
    onUpdateOwnerListingFull: (
        listing: ListingEntity,
        newPrice: Double,
        billingUnit: String,
        rateNegotiable: Boolean,
        minChargeInr: Double,
        customRateNote: String,
        latitude: Double,
        longitude: Double
    ) -> Unit = { l, p, _, _, _, _, _, _ -> onUpdatePriceStock(l, p, l.stockQty) },
    onDeleteListing: (Long) -> Unit,
    onUpdateBookingStatus: (BookingOrderEntity, String) -> Unit,
    onSendCounterOffer: (BookingOrderEntity, Double) -> Unit = { _, _ -> },
    onVerifyOtpComplete: (BookingOrderEntity, String, String) -> Unit = { _, _, _ -> }
) {
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val isHindi = strings.isHindi
    val completed = state.bookings.filter { it.bookingStatus == "COMPLETED" }
    val gross by animateIntAsState(completed.sumOf { it.baseAmount + it.additionalCharges }.roundToInt(), spring(), label = "gross")
    val commission by animateIntAsState(completed.sumOf { it.commissionAmount }.roundToInt(), spring(), label = "comm")
    val netPayable by animateIntAsState(completed.sumOf { it.netProviderPayout }.roundToInt(), spring(), label = "net")

    var pinPickerListing by remember { mutableStateOf<ListingEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.partnerDashboardTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isHindi) "वापस" else "Back") }
                },
                actions = {
                    IconButton(onClick = onOpenCreateListing) { Icon(Icons.Filled.Add, contentDescription = if (isHindi) "नई लिस्टिंग" else "Create listing") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (isHindi) "पूर्ण बुकिंग से असली कमाई खाता" else "Real Completed Earnings Ledger", style = MaterialTheme.typography.titleMedium)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricTile(if (isHindi) "कुल कमाई" else "Gross", "₹$gross")
                            MetricTile(if (isHindi) "कमीशन" else "Commission", "₹$commission")
                            MetricTile(if (isHindi) "नेट भुगतान" else "Net Payable", "₹$netPayable")
                        }
                        Text(
                            if (isHindi) "जब ग्राहक आपको बुक करता है: 1) स्वीकार करें या नया रेट भेजें → 2) ग्राहक से 4-अंक OTP लेकर दर्ज करें → 3) बुकिंग पूर्ण व कमाई दर्ज!"
                            else "How jobs work: 1) Accept or send counter-rate → 2) Enter customer's 4-digit OTP on completion → 3) Earnings settle!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                        )
                    }
                }
            }

            item { Text(if (isHindi) "आने वाली बुकिंग (${state.bookings.size})" else "Incoming Bookings (${state.bookings.size})", style = MaterialTheme.typography.titleMedium) }
            items(state.bookings, key = { "partner_booking_${it.id}" }) { b ->
                var otpEntry by remember(b.id) { mutableStateOf("") }
                var showCounterBox by remember(b.id) { mutableStateOf(false) }
                var counterRateText by remember(b.id, b.proposedRateInr, b.totalPayable) {
                    val seed = if (b.proposedRateInr > 0) b.proposedRateInr else b.baseAmount
                    mutableStateOf(seed.roundToInt().toString())
                }
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("#${b.id} • ${b.listingTitle}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (isHindi) "ग्राहक: ${b.customerName} • नेट भुगतान: ₹${b.netProviderPayout.roundToInt()} (${b.paymentMethod})"
                            else "Customer: ${b.customerName} • Net Payout: ₹${b.netProviderPayout.roundToInt()} (${b.paymentMethod})",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (b.proposedRateInr > 0.0 || b.ownerCounterRateInr > 0.0) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (b.proposedRateInr > 0.0) {
                                    Surface(color = AmberWarningContainer, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = if (isHindi) "ग्राहक प्रस्ताव: ₹${b.proposedRateInr.roundToInt()}" else "Client Offer: ₹${b.proposedRateInr.roundToInt()}",
                                            color = AmberWarning,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (b.ownerCounterRateInr > 0.0) {
                                    Surface(color = EmeraldSuccessContainer, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = if (isHindi) "भेजा गया रेट: ₹${b.ownerCounterRateInr.roundToInt()}" else "Counter Sent: ₹${b.ownerCounterRateInr.roundToInt()}",
                                            color = EmeraldSuccess,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                        BookingProcessStepper(
                            bookingStatus = b.bookingStatus,
                            otpVerified = b.otpVerified,
                            isHindi = isHindi
                        )
                        if (b.bookingStatus == "REQUESTED") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onUpdateBookingStatus(b, "ACCEPTED") }, modifier = Modifier.weight(1f)) {
                                    Text(if (isHindi) "स्वीकार करें" else "Accept Job")
                                }
                                FilledTonalButton(onClick = { showCounterBox = !showCounterBox }, modifier = Modifier.weight(1f)) {
                                    Text(if (isHindi) "नया रेट (₹)" else "Counter ₹")
                                }
                                OutlinedButton(onClick = { onUpdateBookingStatus(b, "REJECTED") }) {
                                    Text(if (isHindi) "अस्वीकार" else "Reject")
                                }
                            }
                            if (showCounterBox) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = counterRateText,
                                        onValueChange = { counterRateText = it.filter { ch -> ch.isDigit() } },
                                        label = { Text(if (isHindi) "मालिक काउंटर रेट (₹)" else "Counter Rate (₹)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("counter_rate_input_${b.id}")
                                    )
                                    Button(
                                        onClick = {
                                            val rate = counterRateText.toDoubleOrNull() ?: return@Button
                                            if (rate > 0.0) {
                                                onSendCounterOffer(b, rate)
                                                showCounterBox = false
                                            }
                                        },
                                        modifier = Modifier.testTag("counter_rate_send_${b.id}")
                                    ) {
                                        Text(if (isHindi) "भेजें" else "Send")
                                    }
                                }
                            }
                        } else if (b.bookingStatus == "ACCEPTED" && !b.otpVerified) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = otpEntry,
                                    onValueChange = { otpEntry = it.filter { ch -> ch.isDigit() }.take(4) },
                                    label = { Text(if (isHindi) "ग्राहक 4-अंक OTP" else "4-Digit OTP") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { onVerifyOtpComplete(b, otpEntry, "Provider OTP verified") },
                                    enabled = otpEntry.length == 4
                                ) {
                                    Text(if (isHindi) "पूर्ण करें" else "Verify & Complete")
                                }
                            }
                        }
                    }
                }
            }

            item { Text(if (isHindi) "मेरी सेवाएं, रेट और मैप पिन (${state.allListings.size})" else "My Services, Rates & Map Pins (${state.allListings.size})", style = MaterialTheme.typography.titleMedium) }
            items(state.allListings, key = { "partner_listing_${it.id}" }) { l ->
                var editPrice by remember(l.id, l.priceInr) { mutableStateOf(l.priceInr.roundToInt().toString()) }
                var editUnit by remember(l.id, l.billingUnit) { mutableStateOf(l.billingUnit) }
                var editNegotiable by remember(l.id, l.rateNegotiable) { mutableStateOf(l.rateNegotiable) }
                var editMinCharge by remember(l.id, l.minChargeInr) { mutableStateOf(if (l.minChargeInr > 0) l.minChargeInr.roundToInt().toString() else "") }
                var editRateNote by remember(l.id, l.customRateNote) { mutableStateOf(l.customRateNote) }
                var editStock by remember(l.id, l.stockQty) { mutableStateOf(l.stockQty.toString()) }
                var showAdvancedRates by remember(l.id) { mutableStateOf(false) }

                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(l.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (l.isActive) (if (isHindi) "${l.subcategory} • ऑनलाइन (${l.billingUnit})" else "${l.subcategory} • Online (${l.billingUnit})")
                                    else (if (isHindi) "${l.subcategory} • ऑफलाइन (बंद)" else "${l.subcategory} • Offline"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (l.isActive) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = l.isActive, onCheckedChange = { onToggleActive(l) })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = editPrice, onValueChange = { editPrice = it.filter { ch -> ch.isDigit() } }, label = { Text(if (isHindi) "दर ₹" else "Rate ₹") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = editStock, onValueChange = { editStock = it.filter { ch -> ch.isDigit() } }, label = { Text(if (isHindi) "स्टॉक" else "Stock") }, singleLine = true, modifier = Modifier.weight(0.75f))
                            IconButton(onClick = { showAdvancedRates = !showAdvancedRates }) {
                                Icon(
                                    if (showAdvancedRates) Icons.Filled.ExpandLess else Icons.Filled.Tune,
                                    contentDescription = if (isHindi) "दर नियम" else "Rate options"
                                )
                            }
                            IconButton(onClick = { onDeleteListing(l.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = if (isHindi) "हटाएं" else "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (showAdvancedRates) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = editUnit, onValueChange = { editUnit = it }, label = { Text(if (isHindi) "इकाई" else "Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = editMinCharge, onValueChange = { editMinCharge = it.filter { ch -> ch.isDigit() } }, label = { Text(if (isHindi) "न्यूनतम ₹" else "Min ₹") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            OutlinedTextField(
                                value = editRateNote,
                                onValueChange = { editRateNote = it },
                                label = { Text(if (isHindi) "दर नोट (जैसे रात चार्ज / टूल्स)" else "Rate Note (e.g. tools, extra km)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(if (isHindi) "ग्राहक मोलभाव (Negotiable)" else "Allow Customer Offers", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = editNegotiable, onCheckedChange = { editNegotiable = it })
                            }
                            OutlinedButton(
                                onClick = { pinPickerListing = l },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.PinDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isHindi) "मैप पिन स्थान बदलें" else "Move Map Pin Location")
                            }
                        }
                        Button(
                            onClick = {
                                val finalPrice = editPrice.toDoubleOrNull() ?: l.priceInr
                                val finalMin = editMinCharge.toDoubleOrNull() ?: 0.0
                                onUpdatePriceStock(l, finalPrice, editStock.toIntOrNull() ?: l.stockQty)
                                onUpdateOwnerListingFull(
                                    l,
                                    finalPrice,
                                    editUnit.ifBlank { l.billingUnit },
                                    editNegotiable,
                                    finalMin,
                                    editRateNote,
                                    l.latitude,
                                    l.longitude
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isHindi) "मालिक दर व विवरण सहेजें" else "Save Owner Rate & Details")
                        }
                    }
                }
            }
        }
    }

    pinPickerListing?.let { targetListing ->
        MapPinPickerBottomSheet(
            initialLat = targetListing.latitude,
            initialLng = targetListing.longitude,
            isHindi = isHindi,
            onConfirmPin = { newLat, newLng ->
                onUpdateOwnerListingFull(
                    targetListing,
                    targetListing.priceInr,
                    targetListing.billingUnit,
                    targetListing.rateNegotiable,
                    targetListing.minChargeInr,
                    targetListing.customRateNote,
                    newLat,
                    newLng
                )
            },
            onDismiss = { pinPickerListing = null }
        )
    }
}

@Composable
private fun MetricTile(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveryHubScreen(
    state: MarketplaceUiState,
    onBack: () -> Unit,
    onVerifyOtpComplete: (BookingOrderEntity, String, String) -> Unit
) {
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val isHindi = strings.isHindi

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.deliveryHubTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isHindi) "वापस" else "Back") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(color = EmeraldSuccessContainer, shape = MaterialTheme.shapes.medium) {
                    Text(
                        if (isHindi) "OpenStreetMap लाइव मैप और GPS सक्रिय हैं। डिलीवरी और COD संग्रह पक्का करने के लिए ग्राहक का 4-अंक हैंडओवर OTP दर्ज करें।"
                        else "OpenStreetMap Live Map & GPS are active. Enter the customer's 4-digit Handover OTP to verify delivery & COD collection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldSuccess,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            val activeDeliveries = state.bookings.filter { it.bookingStatus !in listOf("CANCELLED", "REJECTED") }
            if (activeDeliveries.isEmpty()) {
                item {
                    Text(
                        if (isHindi) "अभी कोई सक्रिय डिलीवरी या सेवा ऑर्डर नहीं है।" else "No active orders or deliveries assigned yet.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                items(activeDeliveries, key = { "del_${it.id}" }) { b ->
                    var otpInput by remember { mutableStateOf("") }
                    var proofNote by remember { mutableStateOf("") }
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${if (isHindi) "ऑर्डर" else "Order"} #${b.id} • ${b.listingTitle}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${if (isHindi) "पिकअप" else "Pickup"}: ${b.pickupAddress.ifBlank { if (isHindi) "विक्रेता स्थान" else "Seller Location" }} → ${if (isHindi) "गंतव्य" else "Drop"}: ${b.dropAddress.ifBlank { if (isHindi) "ग्राहक पता" else "Customer Address" }}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "${if (isHindi) "वसूली" else "Collect"}: ₹${b.totalPayable.roundToInt()} (${b.paymentMethod} • ${b.paymentStatus})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (b.otpVerified) {
                                Surface(color = EmeraldSuccessContainer, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        if (isHindi) "OTP सत्यापित व डिलीवरी पूर्ण ✓" else "OTP Verified & Delivered",
                                        color = EmeraldSuccess,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = otpInput,
                                        onValueChange = { otpInput = it },
                                        label = { Text(if (isHindi) "4-अंक OTP" else "4-digit OTP") },
                                        modifier = Modifier.weight(1f).testTag("delivery_otp_input_${b.id}")
                                    )
                                    OutlinedTextField(
                                        value = proofNote,
                                        onValueChange = { proofNote = it },
                                        label = { Text(if (isHindi) "डिलीवरी नोट" else "Proof Note") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Button(
                                    onClick = { onVerifyOtpComplete(b, otpInput, proofNote) },
                                    modifier = Modifier.fillMaxWidth().testTag("verify_otp_btn_${b.id}")
                                ) {
                                    Text(if (isHindi) "OTP सत्यापित करें और पूर्ण चिह्नित करें" else "Verify OTP & Mark Delivered")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminConsoleScreen(
    state: MarketplaceUiState,
    onBack: () -> Unit,
    onUpdateCommissionRule: (CommissionRuleEntity) -> Unit,
    onVerifyListing: (ListingEntity, String) -> Unit,
    onResolveDispute: (Long, String, String) -> Unit
) {
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val isHindi = strings.isHindi
    val gtv = state.bookings.filter { it.bookingStatus != "CANCELLED" }.sumOf { it.totalPayable }.roundToInt()
    val revenue = state.bookings.filter { it.bookingStatus != "CANCELLED" }.sumOf { it.commissionAmount }.roundToInt()
    val codPending = state.bookings.count { it.paymentStatus == "COD_PENDING" }
    val codCollected = state.bookings.filter { it.paymentStatus == "COD_COLLECTED" }.sumOf { it.totalPayable }.roundToInt()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.adminDashboardTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isHindi) "वापस" else "Back") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (isHindi) "लाइव बाज़ार विश्लेषण" else "Live Marketplace Analytics", style = MaterialTheme.typography.titleMedium)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricTile(if (isHindi) "लिस्टिंग" else "Listings", "${state.allListings.size}")
                            MetricTile(if (isHindi) "बुकिंग" else "Bookings", "${state.bookings.size}")
                            MetricTile("GTV", "₹$gtv")
                            MetricTile(if (isHindi) "कमाई" else "Revenue", "₹$revenue")
                        }
                        Text(
                            if (isHindi) "COD बाकी: $codPending ऑर्डर • COD प्राप्त: ₹$codCollected"
                            else "COD Pending: $codPending orders • COD Reconciled: ₹$codCollected",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item { Text(if (isHindi) "श्रेणी कमीशन नियम" else "Category Commission Rules", style = MaterialTheme.typography.titleMedium) }
            items(state.commissionRules, key = { it.moduleId }) { rule ->
                var pctText by remember(rule.moduleId, rule.commissionPct) { mutableStateOf(rule.commissionPct.toString()) }
                var fixedText by remember(rule.moduleId, rule.fixedFeeInr) { mutableStateOf(rule.fixedFeeInr.toString()) }
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1.1f)) {
                            Text(rule.moduleName, style = MaterialTheme.typography.titleSmall)
                            Text("GST ${rule.gstPct}% • COD: ${if (rule.codAllowed) (if (isHindi) "हाँ" else "Yes") else (if (isHindi) "नहीं" else "No")}", style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedTextField(value = pctText, onValueChange = { pctText = it }, label = { Text("%") }, modifier = Modifier.width(72.dp))
                        OutlinedTextField(value = fixedText, onValueChange = { fixedText = it }, label = { Text("₹") }, modifier = Modifier.width(72.dp))
                        Button(onClick = {
                            onUpdateCommissionRule(
                                rule.copy(
                                    commissionPct = pctText.toDoubleOrNull() ?: rule.commissionPct,
                                    fixedFeeInr = fixedText.toDoubleOrNull() ?: rule.fixedFeeInr
                                )
                            )
                        }) { Text(if (isHindi) "सेट" else "Set") }
                    }
                }
            }

            if (state.allListings.isNotEmpty()) {
                item { Text(if (isHindi) "लिस्टिंग सत्यापन व जांच" else "Listing Moderation & Verification", style = MaterialTheme.typography.titleMedium) }
                items(state.allListings) { l ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(l.title, style = MaterialTheme.typography.titleSmall)
                                Text("${l.ownerName} • ${l.verificationStatus}", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { onVerifyListing(l, "VERIFIED") }) { Text(if (isHindi) "सत्यापित करें" else "Verify") }
                            TextButton(onClick = { onVerifyListing(l, "REJECTED") }) { Text(if (isHindi) "अस्वीकार" else "Reject") }
                        }
                    }
                }
            }

            if (state.disputes.isNotEmpty()) {
                item { Text(if (isHindi) "शिकायत / विवाद कतार" else "Disputes Queue", style = MaterialTheme.typography.titleMedium) }
                items(state.disputes) { d ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("#${d.id} ${d.subject} (${d.status})", style = MaterialTheme.typography.titleSmall)
                                Text(d.details, style = MaterialTheme.typography.bodySmall)
                            }
                            if (d.status == "OPEN") {
                                Button(onClick = { onResolveDispute(d.id, "RESOLVED", if (isHindi) "एडमिन द्वारा सुलझाया गया" else "Resolved by Admin") }) {
                                    Text(if (isHindi) "सुलझाएं" else "Resolve")
                                }
                            }
                        }
                    }
                }
            }

            if (state.auditLogs.isNotEmpty()) {
                item { Text(if (isHindi) "एडमिन ऑडिट लॉग" else "Admin Audit Logs", style = MaterialTheme.typography.titleMedium) }
                items(state.auditLogs.take(10)) { log ->
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(10.dp)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                            Text("${log.actionTitle} • ${log.targetEntity}", style = MaterialTheme.typography.labelMedium)
                            Text(log.detail, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntegrationStatusScreen(
    state: MarketplaceUiState,
    onBack: () -> Unit
) {
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val isHindi = strings.isHindi
    val context = LocalContext.current
    val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val hasAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val hasCamera = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true
    val isSignedInCloud = Firebase.auth.currentUser != null
    val items = remember(hasLoc, hasAudio, hasCamera, hasNotif, isSignedInCloud, isHindi) {
        IntegrationStatusRegistry.getStatuses(
            hasLocationPermission = hasLoc,
            hasAudioPermission = hasAudio,
            hasCameraPermission = hasCamera,
            hasNotificationPermission = hasNotif,
            isSignedInCloud = isSignedInCloud,
            isHindi = isHindi
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.integrationStatusTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isHindi) "वापस" else "Back") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ElevatedCard(
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (isHindi) "BharatGo लाइव सिस्टम व गोपनीयता"
                            else "BharatGo Live System & Privacy",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            if (isHindi) "असली मैप, सुरक्षित बुकिंग, 4-अंक OTP और स्मार्ट खोज सक्रिय हैं। आपका मोबाइल नंबर हमेशा गुप्त रहता है।"
                            else "Live street map, OTP-protected bookings, and smart search are active with masked mobile privacy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            item {
                PermissionsHubCard(isHindi = isHindi)
            }

            items(items) { status ->
                val badgeBg = when (status.health) {
                    IntegrationHealth.ACTIVE -> EmeraldSuccessContainer
                    IntegrationHealth.PERMISSION_GATED -> AmberWarningContainer
                    IntegrationHealth.NOT_CONFIGURED -> CrimsonErrorContainer
                }
                val badgeFg = when (status.health) {
                    IntegrationHealth.ACTIVE -> EmeraldSuccess
                    IntegrationHealth.PERMISSION_GATED -> AmberWarning
                    IntegrationHealth.NOT_CONFIGURED -> CrimsonError
                }
                val healthLabel = if (isHindi) when (status.health) {
                    IntegrationHealth.ACTIVE -> "सक्रिय"
                    IntegrationHealth.PERMISSION_GATED -> "अनुमति बाकी"
                    IntegrationHealth.NOT_CONFIGURED -> "सेटअप बाकी"
                } else status.health.name.replace("_", " ")

                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(status.name, style = MaterialTheme.typography.titleSmall)
                                Text(status.provider, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                                Text(
                                    text = healthLabel,
                                    color = badgeFg,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(status.summary, style = MaterialTheme.typography.bodySmall)
                        Text("${if (isHindi) "सेटअप" else "Setup"}: ${status.setupInstructions}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
