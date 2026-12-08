package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.catalog.MarketplaceModule
import com.example.core.catalog.UserRole
import com.example.core.localization.LocalizationProvider
import com.example.data.local.ListingEntity
import com.example.ui.components.rememberCameraCaptureLauncher
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.viewmodel.MarketplaceUiState
import kotlin.math.roundToInt

private data class QuickProfessionPreset(
    val id: String,
    val labelHi: String,
    val labelEn: String,
    val module: MarketplaceModule,
    val subcategory: String,
    val defaultRateInr: Int,
    val unitHi: String,
    val unitEn: String,
    val defaultDescHi: String,
    val defaultDescEn: String,
    val role: UserRole,
    val icon: ImageVector
)

private val quickProfessions = listOf(
    QuickProfessionPreset(
        id = "driver",
        labelHi = "ड्राइवर",
        labelEn = "Driver",
        module = MarketplaceModule.HUMAN_SERVICES,
        subcategory = "Personal Drivers",
        defaultRateInr = 800,
        unitHi = "प्रति दिन",
        unitEn = "per day",
        defaultDescHi = "अनुभवी व समय के पाबंद ड्राइवर। लोकल, आउटस्टेशन व पारिवारिक सफ़र के लिए उपलब्ध।",
        defaultDescEn = "Experienced & punctual driver available for local, outstation & daily rides.",
        role = UserRole.SERVICE_PROVIDER,
        icon = Icons.Filled.DirectionsCar
    ),
    QuickProfessionPreset(
        id = "nurse",
        labelHi = "नर्स / केयर",
        labelEn = "Nurse / Care",
        module = MarketplaceModule.HEALTHCARE,
        subcategory = "Verified Nurses",
        defaultRateInr = 1200,
        unitHi = "प्रति दिन",
        unitEn = "per day",
        defaultDescHi = "होम केयर नर्सिंग, मरीज़ देखभाल, दवा/ड्रिप सहायता और बुज़ुर्ग सेवा के लिए उपलब्ध।",
        defaultDescEn = "Trained nurse available for home patient care, vitals monitoring & elder support.",
        role = UserRole.SERVICE_PROVIDER,
        icon = Icons.Filled.MedicalServices
    ),
    QuickProfessionPreset(
        id = "electrician",
        labelHi = "इलेक्ट्रीशियन",
        labelEn = "Electrician",
        module = MarketplaceModule.HUMAN_SERVICES,
        subcategory = "Electricians",
        defaultRateInr = 300,
        unitHi = "प्रति विज़िट",
        unitEn = "per visit",
        defaultDescHi = "घरेलू वायरिंग, पंखा, MCB, इन्वर्टर व बिजली सुधार के लिए त्वरित सेवा।",
        defaultDescEn = "Quick home electrical repair, wiring, MCB, fan & inverter fitting service.",
        role = UserRole.SERVICE_PROVIDER,
        icon = Icons.Filled.ElectricalServices
    ),
    QuickProfessionPreset(
        id = "plumber",
        labelHi = "प्लंबर",
        labelEn = "Plumber",
        module = MarketplaceModule.HUMAN_SERVICES,
        subcategory = "Plumbers",
        defaultRateInr = 300,
        unitHi = "प्रति विज़िट",
        unitEn = "per visit",
        defaultDescHi = "नल, पाइप लीकेज, टंकी फिटिंग व बाथरूम प्लंबिंग कार्य के लिए उपलब्ध।",
        defaultDescEn = "Tap, pipe leakage, overhead tank & bathroom plumbing services.",
        role = UserRole.SERVICE_PROVIDER,
        icon = Icons.Filled.Plumbing
    ),
    QuickProfessionPreset(
        id = "cook",
        labelHi = "रसोइया / कुक",
        labelEn = "Cook",
        module = MarketplaceModule.HUMAN_SERVICES,
        subcategory = "Cooks",
        defaultRateInr = 500,
        unitHi = "प्रति दिन",
        unitEn = "per day",
        defaultDescHi = "घर का साफ़-सुथरा व स्वादिष्ट भारतीय भोजन बनाने के लिए अनुभवी कुक उपलब्ध।",
        defaultDescEn = "Hygienic home-style Indian cooking service for families & events.",
        role = UserRole.SERVICE_PROVIDER,
        icon = Icons.Filled.Restaurant
    ),
    QuickProfessionPreset(
        id = "helper",
        labelHi = "घरेलू मदद",
        labelEn = "Helper / Cleaner",
        module = MarketplaceModule.HUMAN_SERVICES,
        subcategory = "Domestic Helpers",
        defaultRateInr = 400,
        unitHi = "प्रति दिन",
        unitEn = "per day",
        defaultDescHi = "घर की सफाई, बर्तन, कपड़े व दैनिक घरेलू सहायता के लिए विश्वसनीय सेवा।",
        defaultDescEn = "Reliable home cleaning, housekeeping & daily domestic assistance.",
        role = UserRole.SERVICE_PROVIDER,
        icon = Icons.Filled.CleaningServices
    ),
    QuickProfessionPreset(
        id = "guard",
        labelHi = "सुरक्षा गार्ड",
        labelEn = "Security Guard",
        module = MarketplaceModule.HUMAN_SERVICES,
        subcategory = "Security Guards",
        defaultRateInr = 600,
        unitHi = "प्रति शिफ्ट",
        unitEn = "per shift",
        defaultDescHi = "घर, दुकान, गोदाम या सोसाइटी सुरक्षा के लिए सतर्क व अनुभवी गार्ड।",
        defaultDescEn = "Alert security guard for homes, shops, warehouses & events.",
        role = UserRole.SERVICE_PROVIDER,
        icon = Icons.Filled.Shield
    ),
    QuickProfessionPreset(
        id = "tractor",
        labelHi = "ट्रैक्टर / मशीन",
        labelEn = "Tractor / Operator",
        module = MarketplaceModule.AGRICULTURE,
        subcategory = "Tractor Operators",
        defaultRateInr = 700,
        unitHi = "प्रति घंटे",
        unitEn = "per hour",
        defaultDescHi = "जुताई, बुआई व कृषि माल ढुलाई के लिए ट्रैक्टर व ऑपरेटर सहित सेवा।",
        defaultDescEn = "Tractor & operator service for ploughing, sowing & farm transport.",
        role = UserRole.EQUIPMENT_OWNER,
        icon = Icons.Filled.Agriculture
    ),
    QuickProfessionPreset(
        id = "delivery",
        labelHi = "डिलीवरी पार्टनर",
        labelEn = "Delivery Partner",
        module = MarketplaceModule.DELIVERY_LOGISTICS,
        subcategory = "Local Delivery",
        defaultRateInr = 150,
        unitHi = "प्रति ट्रिप",
        unitEn = "per trip",
        defaultDescHi = "स्थानीय पार्सल, राशन व सामान तेज़ी से व OTP सुरक्षा के साथ पहुंचाने की सेवा।",
        defaultDescEn = "Fast local parcel & goods pickup/drop with 4-digit OTP handover.",
        role = UserRole.DELIVERY_PARTNER,
        icon = Icons.Filled.LocalShipping
    ),
    QuickProfessionPreset(
        id = "tutor",
        labelHi = "टीचर / ट्यूटर",
        labelEn = "Tutor",
        module = MarketplaceModule.EDUCATION,
        subcategory = "Home Tutors",
        defaultRateInr = 350,
        unitHi = "प्रति घंटे",
        unitEn = "per hour",
        defaultDescHi = "स्कूल विषयों व परीक्षा तैयारी के लिए होम ट्यूशन और मार्गदर्शन।",
        defaultDescEn = "Dedicated home tutor for school subjects and exam preparation.",
        role = UserRole.SERVICE_PROVIDER,
        icon = Icons.Filled.School
    ),
    QuickProfessionPreset(
        id = "mechanic",
        labelHi = "मैकेनिक",
        labelEn = "Mechanic",
        module = MarketplaceModule.HUMAN_SERVICES,
        subcategory = "Mechanics",
        defaultRateInr = 400,
        unitHi = "प्रति विज़िट",
        unitEn = "per visit",
        defaultDescHi = "बाइक, कार या पंप/उपकरण मरम्मत के लिए ऑन-साइट मैकेनिक सेवा।",
        defaultDescEn = "On-site bike, car and equipment breakdown repair mechanic.",
        role = UserRole.SERVICE_PROVIDER,
        icon = Icons.Filled.Build
    ),
    QuickProfessionPreset(
        id = "carpenter",
        labelHi = "मिस्त्री / बढ़ई",
        labelEn = "Carpenter",
        module = MarketplaceModule.HUMAN_SERVICES,
        subcategory = "Carpenters",
        defaultRateInr = 700,
        unitHi = "प्रति दिन",
        unitEn = "per day",
        defaultDescHi = "दरवाज़ा, फर्नीचर, अलमारी व लकड़ी की मरम्मत के लिए कुशल बढ़ई सेवा।",
        defaultDescEn = "Skilled carpentry work for doors, furniture, shelves and fittings.",
        role = UserRole.SERVICE_PROVIDER,
        icon = Icons.Filled.Handyman
    ),
    QuickProfessionPreset(
        id = "house_rent",
        labelHi = "घर / कमरा किराया",
        labelEn = "House / Room Rent",
        module = MarketplaceModule.PROPERTY,
        subcategory = "Houses",
        defaultRateInr = 6500,
        unitHi = "प्रति माह",
        unitEn = "per month",
        defaultDescHi = "साफ-सुथरा किराए का घर / कमरा, बिजली-पानी, पार्किंग और पारिवारिक सुविधा के साथ।",
        defaultDescEn = "Clean rental house/room with water, electricity, parking and family-friendly access.",
        role = UserRole.PROPERTY_OWNER,
        icon = Icons.Filled.HomeWork
    ),
    QuickProfessionPreset(
        id = "hotel_restaurant",
        labelHi = "होटल / रेस्टोरेंट",
        labelEn = "Hotel / Restaurant",
        module = MarketplaceModule.RESTAURANTS,
        subcategory = "Hotels & Rooms",
        defaultRateInr = 1400,
        unitHi = "प्रति रात / थाली",
        unitEn = "per night / meal",
        defaultDescHi = "साफ़ AC कमरा, ताज़ा भोजन, टेबल बुकिंग और आसान चेक-इन सुविधा।",
        defaultDescEn = "Clean AC stay, fresh dining, instant table booking & guest check-in.",
        role = UserRole.BUSINESS_OWNER,
        icon = Icons.Filled.RestaurantMenu
    ),
    QuickProfessionPreset(
        id = "salon_beauty",
        labelHi = "सैलून / ब्यूटी / योग",
        labelEn = "Salon / Beauty / Yoga",
        module = MarketplaceModule.BEAUTY_WELLNESS,
        subcategory = "Men's & Women's Salon",
        defaultRateInr = 500,
        unitHi = "प्रति विज़िट",
        unitEn = "per visit",
        defaultDescHi = "हेयरकट, ब्राइडल/मेकअप, मसाज या होम फिटनेस व योग ट्रेनर सेवा।",
        defaultDescEn = "Home or studio haircut, beauty, bridal, spa & personal fitness trainer.",
        role = UserRole.SERVICE_PROVIDER,
        icon = Icons.Filled.FaceRetouchingNatural
    ),
    QuickProfessionPreset(
        id = "auto_ev",
        labelHi = "कार / EV / रोडसाइड",
        labelEn = "Car / EV / Roadside",
        module = MarketplaceModule.AUTO_CARE_ROADSIDE,
        subcategory = "EV Charging Points",
        defaultRateInr = 350,
        unitHi = "प्रति विज़िट",
        unitEn = "per visit",
        defaultDescHi = "कार वॉश, बैटरी जम्प-स्टार्ट, पंचर सहायता, टोइंग या EV चार्जिंग प्वाइंट।",
        defaultDescEn = "Mobile car wash, jump-start, puncture help, towing & EV charging station.",
        role = UserRole.BUSINESS_OWNER,
        icon = Icons.Filled.EvStation
    ),
    QuickProfessionPreset(
        id = "solar_tech",
        labelHi = "सोलर / CCTV / Wi-Fi",
        labelEn = "Solar / CCTV / Tech",
        module = MarketplaceModule.SOLAR_TECH_SMART,
        subcategory = "CCTV & Smart Security",
        defaultRateInr = 600,
        unitHi = "प्रति सेवा",
        unitEn = "per service",
        defaultDescHi = "सोलर पैनल फिटिंग, इन्वर्टर, CCTV कैमरा, स्मार्ट होम और Wi-Fi सेटअप।",
        defaultDescEn = "Solar panel service, inverter, CCTV camera, Wi-Fi & smart-home technician.",
        role = UserRole.SERVICE_PROVIDER,
        icon = Icons.Filled.SolarPower
    ),
    QuickProfessionPreset(
        id = "banquet_event",
        labelHi = "बैंक्वेट / इवेंट / टेंट",
        labelEn = "Banquet / Event / DJ",
        module = MarketplaceModule.EVENTS,
        subcategory = "Marriage Garden / Banquet",
        defaultRateInr = 5000,
        unitHi = "प्रति दिन",
        unitEn = "per day",
        defaultDescHi = "शादी-समारोह, मंडप, टेंट हाउस, कैटरिंग, DJ व फ़ोटोग्राफ़ी की पूरी व्यवस्था।",
        defaultDescEn = "Complete marriage hall, tent, lighting, catering, DJ & photography booking.",
        role = UserRole.BUSINESS_OWNER,
        icon = Icons.Filled.Celebration
    )
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateListingScreen(
    state: MarketplaceUiState,
    presetMode: String = "default",
    onBack: () -> Unit,
    onPublishListing: (ListingEntity) -> Unit,
    onQuickRegisterProvider: (
        listing: ListingEntity,
        providerName: String,
        mobileDigitsOnly: String,
        primaryRole: UserRole
    ) -> Unit = { listing, _, _, _ -> onPublishListing(listing) }
) {
    val isHindi = LocalizationProvider.getStrings(state.settings.language).isHindi
    val startQuickProviderMode = presetMode == "driver" || presetMode == "provider"
    var isQuickProviderMode by remember { mutableStateOf(startQuickProviderMode) }

    // Quick 10-second Service Provider state
    var selectedPreset by remember {
        mutableStateOf(
            if (presetMode == "driver") quickProfessions.first()
            else quickProfessions.first()
        )
    }
    var quickName by remember {
        mutableStateOf(
            state.userProfile.displayName.takeIf {
                it != "Guest Member" && it != "स्थानीय उपयोगकर्ता" && it.isNotBlank()
            }.orEmpty()
        )
    }
    var mobileDigits by remember { mutableStateOf("") }
    var quickRateText by remember { mutableStateOf(selectedPreset.defaultRateInr.toString()) }
    var quickUnitText by remember { mutableStateOf(if (isHindi) selectedPreset.unitHi else selectedPreset.unitEn) }
    var quickRateNegotiable by remember { mutableStateOf(true) }
    var quickMinChargeText by remember { mutableStateOf("") }
    var quickRateNote by remember { mutableStateOf("") }
    var showOptionalQuickDetails by remember { mutableStateOf(false) }

    // Shared / Full-Form state
    var selectedModule by remember { mutableStateOf(MarketplaceModule.HUMAN_SERVICES) }
    var selectedSubcategory by remember {
        mutableStateOf(
            if (presetMode == "driver") "Personal Drivers" else selectedModule.subcategories.first()
        )
    }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf(state.userProfile.displayName) }
    var priceText by remember { mutableStateOf("") }
    var billingUnit by remember { mutableStateOf(if (isHindi) "प्रति दिन" else "per day") }
    var depositText by remember { mutableStateOf("0") }
    var transportFeeText by remember { mutableStateOf("0") }
    var stockQtyText by remember { mutableStateOf("1") }
    var conditionLabel by remember { mutableStateOf("New") }
    var brand by remember { mutableStateOf("") }
    var certificate by remember { mutableStateOf("") }
    var experienceYearsText by remember { mutableStateOf("") }
    var workingHoursText by remember { mutableStateOf("07:00 AM - 09:00 PM") }
    var amenities by remember { mutableStateOf("") }
    var fuelPolicy by remember { mutableStateOf("") }
    var warranty by remember { mutableStateOf("") }
    var codEligible by remember { mutableStateOf(true) }
    var operatorIncluded by remember { mutableStateOf(false) }
    var pickedImageUri by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val loc = state.settings.selectedLocation
    var customLat by remember(loc) { mutableDoubleStateOf(loc.latitude) }
    var customLng by remember(loc) { mutableDoubleStateOf(loc.longitude) }
    var showMapPinPicker by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { pickedImageUri = it.toString() }
    }

    val launchCamera = rememberCameraCaptureLauncher(
        onPhotoCaptured = { uri -> pickedImageUri = uri.toString() }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            isQuickProviderMode && isHindi -> "10-सेकंड सेवा पंजीकरण"
                            isQuickProviderMode -> "Quick Service Registration"
                            isHindi -> "नई लिस्टिंग प्रकाशित करें"
                            else -> "Publish Real Listing"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isHindi) "वापस" else "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mode Switcher between 10-sec Provider Signup vs Full Asset/Product Form
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = isQuickProviderMode,
                        onClick = {
                            isQuickProviderMode = true
                            validationError = null
                        },
                        leadingIcon = { Icon(Icons.Filled.FlashOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(if (isHindi) "मैं सेवा देता हूँ (10 सेकंड)" else "I Offer a Service (Quick)")
                        },
                        modifier = Modifier.weight(1f).testTag("mode_quick_provider_chip")
                    )
                    FilterChip(
                        selected = !isQuickProviderMode,
                        onClick = {
                            isQuickProviderMode = false
                            validationError = null
                        },
                        leadingIcon = { Icon(Icons.Filled.Storefront, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(if (isHindi) "सामान / प्रॉपर्टी / वाहन" else "Goods / Property / Full Form")
                        },
                        modifier = Modifier.weight(1f).testTag("mode_full_listing_chip")
                    )
                }
            }

            if (isQuickProviderMode) {
                // Hero explanation card
                item {
                    ElevatedCard(
                        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isHindi) "बस बताएं आप कौन हैं, नंबर व दर — तुरंत बुक होने के लिए तैयार!"
                                else "Pick your role, private number & rate — go live in seconds!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (isHindi) "स्थान अपने आप सेट है: ${loc.shortLabel()} (${loc.pinCode})। आपका मोबाइल नंबर किसी को नहीं दिखेगा।"
                                else "Location auto-set: ${loc.shortLabel()} (${loc.pinCode}). Your phone number stays 100% private.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                            )
                        }
                    }
                }

                // Step 1: Pick Profession ("Main Kaun Hoon?")
                item {
                    Text(
                        text = if (isHindi) "1. मैं कौन हूँ? (सेवा चुनें)" else "1. Who am I? (Pick Your Service)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickProfessions.forEach { preset ->
                            val selected = preset.id == selectedPreset.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedPreset = preset
                                    quickRateText = preset.defaultRateInr.toString()
                                    quickUnitText = if (isHindi) preset.unitHi else preset.unitEn
                                    validationError = null
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = preset.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(if (isHindi) preset.labelHi else preset.labelEn) },
                                modifier = Modifier.testTag("profession_chip_${preset.id}")
                            )
                        }
                    }
                }

                // Step 2: Only Name, Private Number, Rate/Dar
                item {
                    Text(
                        text = if (isHindi) "2. बस नाम, गोपनीय नंबर और अपनी दर बताएं" else "2. Enter Name, Private Number & Your Rate",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = quickName,
                        onValueChange = { quickName = it },
                        label = { Text(if (isHindi) "आपका नाम (जैसे सुरेश / प्रिया)" else "Your Name (e.g. Suresh / Priya)") },
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("quick_name_input")
                    )

                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = mobileDigits,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() }.take(10)
                            mobileDigits = filtered
                            validationError = null
                        },
                        label = { Text(if (isHindi) "10-अंक मोबाइल नंबर (गोपनीय)" else "10-Digit Mobile Number (Private)") },
                        placeholder = { Text(if (isHindi) "उदा. 98XXXXXX10" else "e.g. 98XXXXXX10") },
                        leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("quick_mobile_input")
                    )

                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldSuccessContainer,
                        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isHindi) "गोपनीय सुरक्षा: आपका नंबर विज्ञापन या कार्ड पर नहीं दिखेगा। ग्राहक आपको सीधे BharatGo ऐप से बुक व चैट करेंगे।"
                                else "Privacy Shield: Your phone number is never shown publicly on listings. Customers book & chat inside BharatGo.",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSuccess
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = quickRateText,
                            onValueChange = {
                                quickRateText = it.filter { ch -> ch.isDigit() }
                                validationError = null
                            },
                            label = { Text(if (isHindi) "आपकी दर (₹) *" else "Your Rate (₹) *") },
                            leadingIcon = { Icon(Icons.Filled.CurrencyRupee, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("quick_rate_input")
                        )
                        OutlinedTextField(
                            value = quickUnitText,
                            onValueChange = { quickUnitText = it },
                            label = { Text(if (isHindi) "दर की इकाई" else "Billing Unit") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(300, 500, 800, 1200, 1500)) { amt ->
                            AssistChip(
                                onClick = { quickRateText = amt.toString() },
                                label = { Text("₹$amt") }
                            )
                        }
                        val unitChoices = if (isHindi) {
                            listOf("प्रति दिन", "प्रति घंटे", "प्रति विज़िट", "प्रति माह")
                        } else {
                            listOf("per day", "per hour", "per visit", "per month")
                        }
                        items(unitChoices) { unit ->
                            FilterChip(
                                selected = quickUnitText == unit,
                                onClick = { quickUnitText = unit },
                                label = { Text(unit) }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isHindi) "ग्राहक प्रस्ताव / मोलभाव स्वीकार करें" else "Allow Customer Rate Offers",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(checked = quickRateNegotiable, onCheckedChange = { quickRateNegotiable = it })
                    }
                    if (quickRateNegotiable) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = quickMinChargeText,
                                onValueChange = { quickMinChargeText = it.filter { ch -> ch.isDigit() } },
                                label = { Text(if (isHindi) "न्यूनतम दर (₹)" else "Min Rate (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(0.9f)
                            )
                            OutlinedTextField(
                                value = quickRateNote,
                                onValueChange = { quickRateNote = it },
                                label = { Text(if (isHindi) "दर नोट (वैकल्पिक)" else "Rate Note (Optional)") },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    FilledTonalButton(
                        onClick = { showMapPinPicker = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("quick_map_pin_btn")
                    ) {
                        Icon(Icons.Filled.PinDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isHindi) "मैप पर अपना सटीक पिन लगाएं (${String.format(java.util.Locale.US, "%.3f, %.3f", customLat, customLng)})"
                            else "Drop Exact Pin on Live Map (${String.format(java.util.Locale.US, "%.3f, %.3f", customLat, customLng)})"
                        )
                    }
                }

                // Step 3: Collapsed Optional Details
                item {
                    OutlinedButton(
                        onClick = { showOptionalQuickDetails = !showOptionalQuickDetails },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            if (showOptionalQuickDetails) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (showOptionalQuickDetails) (if (isHindi) "वैकल्पिक जानकारी छुपाएं" else "Hide Optional Info")
                            else (if (isHindi) "लाइसेंस, अनुभव या फ़ोटो जोड़ें (वैकल्पिक)" else "Add Licence, Experience or Photo (Optional)")
                        )
                    }

                    if (showOptionalQuickDetails) {
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isHindi) "गैलरी फ़ोटो" else "Gallery")
                                }
                                OutlinedButton(
                                    onClick = launchCamera,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("quick_camera_btn")
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isHindi) "कैमरे से लें" else "Camera")
                                }
                            }
                            if (pickedImageUri.isNotBlank()) {
                                AsyncImage(
                                    model = pickedImageUri,
                                    contentDescription = "Provider photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(150.dp)
                                )
                            }
                            OutlinedTextField(
                                value = certificate,
                                onValueChange = { certificate = it },
                                label = {
                                    Text(
                                        if (selectedPreset.id == "driver") {
                                            if (isHindi) "ड्राइविंग लाइसेंस (DL) नंबर (वैकल्पिक)" else "Driving Licence (DL) No. (Optional)"
                                        } else if (selectedPreset.id == "nurse") {
                                            if (isHindi) "नर्सिंग रजिस्ट्रेशन / प्रमाणपत्र (वैकल्पिक)" else "Nursing Reg / Certificate (Optional)"
                                        } else {
                                            if (isHindi) "लाइसेंस / प्रमाणपत्र / पहचान नोट (वैकल्पिक)" else "Licence / Certificate Note (Optional)"
                                        }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().testTag("create_licence_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = experienceYearsText,
                                    onValueChange = { experienceYearsText = it.filter { ch -> ch.isDigit() } },
                                    label = { Text(if (isHindi) "अनुभव (वर्ष)" else "Experience (Yrs)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = workingHoursText,
                                    onValueChange = { workingHoursText = it },
                                    label = { Text(if (isHindi) "कार्य समय" else "Working Hours") },
                                    modifier = Modifier.weight(1.4f)
                                )
                            }
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text(if (isHindi) "अतिरिक्त विवरण (वैकल्पिक)" else "Extra Details (Optional)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = codEligible, onCheckedChange = { codEligible = it })
                                Text(if (isHindi) "नकद भुगतान (COD) स्वीकार करें" else "Accept Cash / COD")
                            }
                        }
                    }
                }

                validationError?.let { err ->
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.fillMaxWidth().padding(12.dp)
                            )
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            val parsedRate = quickRateText.toDoubleOrNull() ?: 0.0
                            if (parsedRate <= 0.0) {
                                validationError = if (isHindi) "कृपया अपनी सेवा दर (₹) दर्ज करें।" else "Please enter your valid rate in ₹."
                                return@Button
                            }
                            if (mobileDigits.isNotEmpty() && mobileDigits.length < 10) {
                                validationError = if (isHindi) "कृपया पूरा 10-अंक मोबाइल नंबर लिखें या खाली छोड़ें।" else "Enter all 10 digits for mobile or leave blank."
                                return@Button
                            }
                            val finalName = quickName.trim().ifBlank {
                                if (isHindi) "स्थानीय ${selectedPreset.labelHi}" else "Local ${selectedPreset.labelEn}"
                            }
                            val autoTitle = title.trim().ifBlank {
                                if (isHindi) "$finalName • अनुभवी ${selectedPreset.labelHi}"
                                else "$finalName • ${selectedPreset.labelEn}"
                            }
                            val autoDesc = description.trim().ifBlank {
                                if (isHindi) selectedPreset.defaultDescHi else selectedPreset.defaultDescEn
                            }
                            val listing = ListingEntity(
                                moduleId = selectedPreset.module.id,
                                subcategory = selectedPreset.subcategory,
                                title = autoTitle,
                                description = autoDesc,
                                ownerName = finalName,
                                ownerRole = selectedPreset.role.display(isHindi),
                                priceInr = parsedRate,
                                billingUnit = quickUnitText.ifBlank { if (isHindi) selectedPreset.unitHi else selectedPreset.unitEn },
                                depositInr = 0.0,
                                transportFeeInr = 0.0,
                                conditionLabel = if (isHindi) "असली सेवा प्रदाता" else "Real Service Provider",
                                stockQty = 1,
                                imageUri = pickedImageUri,
                                stateOrUt = loc.stateOrUt,
                                district = loc.district,
                                tehsil = loc.tehsil,
                                cityOrVillage = loc.cityOrVillage,
                                pinCode = loc.pinCode,
                                latitude = customLat,
                                longitude = customLng,
                                codEligible = codEligible,
                                bookingMode = selectedPreset.module.bookingModeDefault,
                                certificateOrLicence = certificate.trim(),
                                experienceYears = experienceYearsText.toIntOrNull() ?: 1,
                                workingHours = workingHoursText.ifBlank { "07:00 AM - 09:00 PM" },
                                operatorIncluded = selectedPreset.id == "tractor",
                                verificationStatus = "OWNER_VERIFIED",
                                isActive = true,
                                isDevSample = false,
                                rateNegotiable = quickRateNegotiable,
                                minChargeInr = quickMinChargeText.toDoubleOrNull()?.coerceIn(0.0, parsedRate) ?: 0.0,
                                customRateNote = quickRateNote.trim()
                            )
                            onQuickRegisterProvider(listing, finalName, mobileDigits, selectedPreset.role)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("quick_provider_submit_btn")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "अभी लाइव करें • ₹${quickRateText.ifBlank { selectedPreset.defaultRateInr.toString() }} पर बुक हों"
                            else "Go Live Now • Get Booked at ₹${quickRateText.ifBlank { selectedPreset.defaultRateInr.toString() }}",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                }
            } else {
                // Full Marketplace Asset / Product / Vehicle / Property Listing Form
                item {
                    Text(if (isHindi) "1. बाज़ार श्रेणी चुनें" else "1. Choose Marketplace Module", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MarketplaceModule.entries) { mod ->
                            FilterChip(
                                selected = mod == selectedModule,
                                onClick = {
                                    selectedModule = mod
                                    selectedSubcategory = mod.subcategories.first()
                                    codEligible = mod.codAllowedByDefault
                                    billingUnit = if (isHindi) {
                                        when (mod) {
                                            MarketplaceModule.BUY_SELL -> "प्रति पीस"
                                            MarketplaceModule.PROPERTY -> "प्रति दिन"
                                            MarketplaceModule.VEHICLES -> "प्रति दिन"
                                            MarketplaceModule.DELIVERY_LOGISTICS -> "प्रति ट्रिप"
                                            else -> "प्रति घंटे"
                                        }
                                    } else {
                                        when (mod) {
                                            MarketplaceModule.BUY_SELL -> "per unit"
                                            MarketplaceModule.PROPERTY -> "per day"
                                            MarketplaceModule.VEHICLES -> "per day"
                                            MarketplaceModule.DELIVERY_LOGISTICS -> "per trip"
                                            else -> "per hour"
                                        }
                                    }
                                },
                                label = { Text(mod.displayTitle(isHindi)) }
                            )
                        }
                    }
                }

                item {
                    Text(if (isHindi) "2. उप-श्रेणी चुनें" else "2. Select Subcategory", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isHindi) "गैलरी फ़ोटो" else "Photo Picker")
                        }
                        OutlinedButton(
                            onClick = launchCamera,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("full_camera_btn")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isHindi) "कैमरा फोटो" else "Take Photo")
                        }
                    }
                    if (pickedImageUri.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        AsyncImage(
                            model = pickedImageUri,
                            contentDescription = "Selected listing photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(160.dp)
                        )
                    }
                }

                item {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (isHindi) "शीर्षक (Title) *" else "Listing Title *") }, modifier = Modifier.fillMaxWidth().testTag("create_title_input"))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(if (isHindi) "विवरण और नियम *" else "Description & Rules *") }, minLines = 2, modifier = Modifier.fillMaxWidth().testTag("create_desc_input"))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text(if (isHindi) "प्रदाता / विक्रेता का नाम" else "Provider / Seller Name") }, modifier = Modifier.fillMaxWidth())
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { priceText = it },
                            label = { Text(if (isHindi) "मूल्य (₹) *" else "Price (₹) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("create_price_input")
                        )
                        OutlinedTextField(
                            value = billingUnit,
                            onValueChange = { billingUnit = it },
                            label = { Text(if (isHindi) "इकाई (प्रति घंटे/दिन)" else "Unit (per hour/day/unit)") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = depositText, onValueChange = { depositText = it }, label = { Text(if (isHindi) "सुरक्षा जमा (₹)" else "Security Deposit (₹)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = transportFeeText, onValueChange = { transportFeeText = it }, label = { Text(if (isHindi) "ट्रांसपोर्ट शुल्क (₹)" else "Transport / Extra Fee (₹)") }, modifier = Modifier.weight(1f))
                    }
                }

                if (selectedModule == MarketplaceModule.BUY_SELL) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = conditionLabel == "New", onClick = { conditionLabel = "New" }, label = { Text(if (isHindi) "नया (New)" else "New") })
                            FilterChip(selected = conditionLabel == "Used - Like New", onClick = { conditionLabel = "Used - Like New" }, label = { Text(if (isHindi) "पुराना (Used)" else "Used") })
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text(if (isHindi) "ब्रांड" else "Brand") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = stockQtyText, onValueChange = { stockQtyText = it }, label = { Text(if (isHindi) "स्टॉक संख्या" else "Stock Qty") }, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = warranty, onValueChange = { warranty = it }, label = { Text(if (isHindi) "वारंटी और बिल जानकारी" else "Warranty & Invoice Info") }, modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    item {
                        OutlinedTextField(
                            value = certificate,
                            onValueChange = { certificate = it },
                            label = { Text(if (isHindi) "लाइसेंस / परमिट / बीमा / योग्यता" else "Licence / Permit / Insurance / Qualification") },
                            modifier = Modifier.fillMaxWidth().testTag("create_licence_input")
                        )
                        if (selectedModule == MarketplaceModule.HUMAN_SERVICES || selectedModule == MarketplaceModule.HEALTHCARE) {
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = experienceYearsText,
                                    onValueChange = { experienceYearsText = it },
                                    label = { Text(if (isHindi) "अनुभव (वर्ष)" else "Experience (Years)") },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = workingHoursText,
                                    onValueChange = { workingHoursText = it },
                                    label = { Text(if (isHindi) "कार्य समय" else "Working Hours") },
                                    modifier = Modifier.weight(1.4f)
                                )
                            }
                        }
                        if (selectedModule == MarketplaceModule.PROPERTY) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = amenities, onValueChange = { amenities = it }, label = { Text(if (isHindi) "सुविधाएं (Wi-Fi, AC, पार्किंग...)" else "Amenities (Wi-Fi, AC, Parking...)") }, modifier = Modifier.fillMaxWidth())
                        }
                        if (selectedModule == MarketplaceModule.VEHICLES) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = fuelPolicy, onValueChange = { fuelPolicy = it }, label = { Text(if (isHindi) "ईंधन व माइलेज नियम" else "Fuel & Mileage Rules") }, modifier = Modifier.fillMaxWidth())
                        }
                        if (selectedModule == MarketplaceModule.MACHINERY || selectedModule == MarketplaceModule.AGRICULTURE) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Checkbox(checked = operatorIncluded, onCheckedChange = { operatorIncluded = it })
                                Text(if (isHindi) "ऑपरेटर / ड्राइवर शामिल है" else "Operator Included", modifier = Modifier.padding(top = 12.dp))
                            }
                        }
                    }
                }

                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (isHindi) "स्थान: ${loc.fullHierarchy()}" else "Location: ${loc.fullHierarchy()}", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(
                                onClick = { showMapPinPicker = true },
                                modifier = Modifier.fillMaxWidth().testTag("full_map_pin_btn")
                            ) {
                                Icon(Icons.Filled.PinDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (isHindi) "मैप पर घर / होटल / दुकान पिन चुनें (${String.format(java.util.Locale.US, "%.4f, %.4f", customLat, customLng)})"
                                    else "Pick Map Pin (${String.format(java.util.Locale.US, "%.4f, %.4f", customLat, customLng)})"
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Checkbox(checked = codEligible, onCheckedChange = { codEligible = it })
                                Text(if (isHindi) "कैश ऑन डिलीवरी (COD) स्वीकार करें" else "Allow Cash on Delivery (COD)", modifier = Modifier.padding(top = 12.dp))
                            }
                            Text(if (isHindi) "अनुपालन नियम: ${selectedModule.complianceNote}" else "Compliance: ${selectedModule.complianceNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            val listing = ListingEntity(
                                moduleId = selectedModule.id,
                                subcategory = selectedSubcategory,
                                title = title.trim(),
                                description = description.trim(),
                                ownerName = ownerName.ifBlank { state.userProfile.displayName },
                                ownerRole = state.activeRole.display(isHindi),
                                priceInr = priceText.toDoubleOrNull() ?: 0.0,
                                billingUnit = billingUnit.ifBlank { if (isHindi) "प्रति यूनिट" else "per unit" },
                                depositInr = depositText.toDoubleOrNull() ?: 0.0,
                                transportFeeInr = transportFeeText.toDoubleOrNull() ?: 0.0,
                                conditionLabel = conditionLabel,
                                brand = brand,
                                stockQty = stockQtyText.toIntOrNull() ?: 1,
                                imageUri = pickedImageUri,
                                stateOrUt = loc.stateOrUt,
                                district = loc.district,
                                tehsil = loc.tehsil,
                                cityOrVillage = loc.cityOrVillage,
                                pinCode = loc.pinCode,
                                latitude = customLat,
                                longitude = customLng,
                                codEligible = codEligible,
                                bookingMode = selectedModule.bookingModeDefault,
                                certificateOrLicence = certificate,
                                experienceYears = experienceYearsText.toIntOrNull() ?: 0,
                                workingHours = workingHoursText.ifBlank { "08:00 AM - 08:00 PM" },
                                amenitiesCsv = amenities,
                                fuelPolicy = fuelPolicy,
                                warrantyInfo = warranty,
                                operatorIncluded = operatorIncluded,
                                verificationStatus = "OWNER_VERIFIED",
                                isDevSample = false,
                                rateNegotiable = quickRateNegotiable,
                                minChargeInr = quickMinChargeText.toDoubleOrNull() ?: 0.0,
                                customRateNote = quickRateNote.trim()
                            )
                            onPublishListing(listing)
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("publish_listing_submit_btn")
                    ) {
                        Text(if (isHindi) "लिस्टिंग प्रकाशित करें" else "Publish Real Listing")
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }

    if (showMapPinPicker) {
        MapPinPickerBottomSheet(
            initialLat = customLat,
            initialLng = customLng,
            isHindi = isHindi,
            onConfirmPin = { lat, lng ->
                customLat = lat
                customLng = lng
            },
            onDismiss = { showMapPinPicker = false }
        )
    }
}
