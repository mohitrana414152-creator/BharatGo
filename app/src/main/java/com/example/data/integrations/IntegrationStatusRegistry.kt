package com.example.data.integrations

enum class IntegrationHealth {
    ACTIVE,
    PERMISSION_GATED,
    NOT_CONFIGURED
}

data class IntegrationStatusItem(
    val id: String,
    val name: String,
    val provider: String,
    val health: IntegrationHealth,
    val summary: String,
    val setupInstructions: String
)

object IntegrationStatusRegistry {
    fun getStatuses(
        hasLocationPermission: Boolean,
        hasAudioPermission: Boolean,
        hasCameraPermission: Boolean = false,
        hasNotificationPermission: Boolean = false,
        isSignedInCloud: Boolean = false,
        isHindi: Boolean = true
    ): List<IntegrationStatusItem> = if (isHindi) {
        listOf(
            IntegrationStatusItem(
                id = "firebase_cloud",
                name = "क्लाउड बैकअप व सिंक (वैकल्पिक)",
                provider = "Cloud Sync",
                health = if (isSignedInCloud) IntegrationHealth.ACTIVE else IntegrationHealth.PERMISSION_GATED,
                summary = if (isSignedInCloud) {
                    "क्लाउड बैकअप सक्रिय है। लिस्टिंग व बुकिंग रीयल-टाइम सिंक होते हैं।"
                } else {
                    "बिना लॉगिन ऐप तुरंत काम करता है; मल्टी-डिवाइस बैकअप के लिए हब से 'बैकअप' जोड़ सकते हैं।"
                },
                setupInstructions = "जरूरी नहीं — लोकल बुकिंग व लाइव मैप सीधे चलते हैं।"
            ),
            IntegrationStatusItem(
                id = "ai_provider",
                name = "Gemini स्मार्ट खोज सहायक",
                provider = "Firebase AI Logic (Gemini 4 Hydrogen + App Check)",
                health = IntegrationHealth.ACTIVE,
                summary = "Firebase AI Logic + App Check सक्रिय है। बोलकर या लिखकर असली डेटाबेस पर स्मार्ट स्ट्रीमिंग खोज काम कर रही है।",
                setupInstructions = "AI गाइड में कोई भी प्रश्न पूछें या माइक का उपयोग करें।"
            ),
            IntegrationStatusItem(
                id = "maps_sdk",
                name = "असली इंटरैक्टिव लाइव मैप",
                provider = "OpenStreetMap (osmdroid) + Live Pin Picker",
                health = IntegrationHealth.ACTIVE,
                summary = "असली स्ट्रीट मैप सक्रिय है — किराए के घर, होटल, रेस्टोरेंट और ड्राइवर सीधे मैप पर पिन के साथ दिखते और बुक होते हैं।",
                setupInstructions = "नीचे 'लाइव मैप' टैब से किसी भी पिन पर टैप करके तुरंत बुक करें।"
            ),
            IntegrationStatusItem(
                id = "location_gps",
                name = "GPS व सटीक लोकेशन इंजन",
                provider = "Android LocationManager + Geocoder",
                health = if (hasLocationPermission) IntegrationHealth.ACTIVE else IntegrationHealth.PERMISSION_GATED,
                summary = if (hasLocationPermission) "लोकेशन अनुमति प्राप्त है। असली GPS + 36 राज्य/UT निर्देशिका सक्रिय है।" else "GPS अनुमति अभी नहीं मिली। नीचे अनुमति कार्ड से चालू करें।",
                setupInstructions = "लाइव मैप या अनुमति केंद्र में GPS बटन दबाकर अनुमति दें।"
            ),
            IntegrationStatusItem(
                id = "camera_capture",
                name = "लाइव कैमरा फ़ोटो (शून्य-स्टोरेज अनुमति)",
                provider = "Camera TakePicture + FileProvider",
                health = if (hasCameraPermission) IntegrationHealth.ACTIVE else IntegrationHealth.PERMISSION_GATED,
                summary = if (hasCameraPermission) "कैमरा अनुमति सक्रिय है। घर, होटल व सेवा की असली फ़ोटो सीधे खींच सकते हैं।" else "कैमरे से लिस्टिंग फ़ोटो लेने के लिए CAMERA अनुमति दें।",
                setupInstructions = "नई लिस्टिंग बनाते समय 'कैमरे से लें' या नीचे अनुमति केंद्र से चालू करें।"
            ),
            IntegrationStatusItem(
                id = "voice_search",
                name = "माइक्रोफ़ोन और वॉइस खोज",
                provider = "Android SpeechRecognizer",
                health = if (hasAudioPermission) IntegrationHealth.ACTIVE else IntegrationHealth.PERMISSION_GATED,
                summary = if (hasAudioPermission) "हिंदी/अंग्रेज़ी बोलकर खोजने के लिए माइक्रोफ़ोन अनुमति सक्रिय है।" else "बोलकर खोजने के लिए माइक्रोफ़ोन अनुमति आवश्यक है।",
                setupInstructions = "खोज बॉक्स या AI गाइड में माइक आइकन दबाकर अनुमति दें।"
            ),
            IntegrationStatusItem(
                id = "notifications_storage",
                name = "Android बुकिंग व अलर्ट नोटिफिकेशन",
                provider = "Android NotificationCompat",
                health = if (hasNotificationPermission) IntegrationHealth.ACTIVE else IntegrationHealth.PERMISSION_GATED,
                summary = if (hasNotificationPermission) "डिवाइस पर असली बुकिंग, OTP व नए पार्टनर अलर्ट सक्रिय हैं।" else "बुकिंग व OTP अलर्ट पाने के लिए नोटिफिकेशन अनुमति दें।",
                setupInstructions = "नीचे अनुमति केंद्र में 'सभी अनुमति दें' बटन दबाएं।"
            ),
            IntegrationStatusItem(
                id = "payment_gateway",
                name = "कैश (COD), UPI QR और ऑनलाइन गेटवे",
                provider = "COD + Privacy-Safe UPI QR + Razorpay (Optional)",
                health = IntegrationHealth.ACTIVE,
                summary = "कैश ऑन डिलीवरी (COD), प्राइवेसी-सुरक्षित UPI QR और अनुरोध-बुकिंग सक्रिय हैं। ऑटोमैटिक कार्ड वेबहुक हेतु Razorpay कुंजी जोड़ी जा सकती है।",
                setupInstructions = "कार्ड वेबहुक की ज़रूरत होने पर AI Studio Secrets में Razorpay कुंजी जोड़ें।"
            )
        )
    } else {
        listOf(
            IntegrationStatusItem(
                id = "firebase_cloud",
                name = "Cloud Backup & Sync (Optional)",
                provider = "Cloud Sync",
                health = if (isSignedInCloud) IntegrationHealth.ACTIVE else IntegrationHealth.PERMISSION_GATED,
                summary = if (isSignedInCloud) {
                    "Cloud sync is active across devices."
                } else {
                    "App works instantly with Name & Mobile. Link Google optionally from Hub for cross-device backup."
                },
                setupInstructions = "Optional — local bookings & Live Map work right away."
            ),
            IntegrationStatusItem(
                id = "ai_provider",
                name = "Gemini Smart Marketplace Assistant",
                provider = "Firebase AI Logic (Gemini 4 Hydrogen + App Check)",
                health = IntegrationHealth.ACTIVE,
                summary = "Firebase AI Logic with App Check is active for streaming bilingual reasoning over real marketplace listings.",
                setupInstructions = "Open Gemini AI Guide from Home or use the voice button."
            ),
            IntegrationStatusItem(
                id = "maps_sdk",
                name = "Real Interactive Street Map",
                provider = "OpenStreetMap (osmdroid) + Pin Picker",
                health = IntegrationHealth.ACTIVE,
                summary = "Interactive street map active — rental houses, hotels, restaurants, and drivers appear with live bookable pins.",
                setupInstructions = "Open the Live Map tab to browse pins and book directly."
            ),
            IntegrationStatusItem(
                id = "location_gps",
                name = "GPS & India Location Engine",
                provider = "Android LocationManager + Geocoder",
                health = if (hasLocationPermission) IntegrationHealth.ACTIVE else IntegrationHealth.PERMISSION_GATED,
                summary = if (hasLocationPermission) "Location permission granted. Real GPS + 36 States/UTs directory active." else "Location permission not yet granted. Tap Allow below.",
                setupInstructions = "Grant FINE/COARSE location from Live Map or Permissions Hub."
            ),
            IntegrationStatusItem(
                id = "camera_capture",
                name = "Live Camera Capture (Zero Storage Perm)",
                provider = "ActivityResultContracts.TakePicture + FileProvider",
                health = if (hasCameraPermission) IntegrationHealth.ACTIVE else IntegrationHealth.PERMISSION_GATED,
                summary = if (hasCameraPermission) "Camera permission active for capturing live photos of homes, hotels, meals & services." else "Grant CAMERA permission to snap live listing photos.",
                setupInstructions = "Grant CAMERA permission below or tap Camera in Create Listing."
            ),
            IntegrationStatusItem(
                id = "voice_search",
                name = "Microphone & Voice Search",
                provider = "Android SpeechRecognizer",
                health = if (hasAudioPermission) IntegrationHealth.ACTIVE else IntegrationHealth.PERMISSION_GATED,
                summary = if (hasAudioPermission) "Microphone permission granted for voice search & Gemini AI dictation." else "Microphone permission required for voice dictation.",
                setupInstructions = "Tap Mic in Search/AI Guide or Allow below."
            ),
            IntegrationStatusItem(
                id = "notifications_storage",
                name = "Booking & Growth Notifications",
                provider = "Android NotificationCompat",
                health = if (hasNotificationPermission) IntegrationHealth.ACTIVE else IntegrationHealth.PERMISSION_GATED,
                summary = if (hasNotificationPermission) "Live booking confirmation, OTP, and nearby provider notifications are enabled." else "Grant notification permission for instant alerts.",
                setupInstructions = "Grant POST_NOTIFICATIONS below."
            ),
            IntegrationStatusItem(
                id = "payment_gateway",
                name = "COD, Privacy-Safe UPI QR & Settlements",
                provider = "COD + Masked QR + Request-to-Book",
                health = IntegrationHealth.ACTIVE,
                summary = "Cash on Delivery, privacy-safe UPI QR scan, and Request-to-Book are active. Add Razorpay keys only if automated card webhooks are needed.",
                setupInstructions = "Ready to use immediately."
            )
        )
    }
}
