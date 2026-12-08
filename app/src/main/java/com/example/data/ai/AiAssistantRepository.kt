package com.example.data.ai

import android.util.Log
import com.example.core.catalog.MarketplaceModule
import com.example.core.location.IndiaLocationDirectory
import com.example.core.location.IndiaLocationNode
import com.example.data.local.ListingEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlin.math.roundToInt

private const val TAG = "BharatGoAi"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ParsedMarketplaceIntent(
    val detectedModule: MarketplaceModule?,
    val detectedCategoryKeyword: String?,
    val detectedLocationName: String?,
    val maxRadiusKm: Double?,
    val maxBudgetInr: Double?,
    val detectedTimeWindow: String?
)

data class AiListingMatch(
    val listing: ListingEntity,
    val distanceKm: Double,
    val estimatedTotalInr: Double
)

data class AiAssistantResponse(
    val summaryMessage: String,
    val parsedIntent: ParsedMarketplaceIntent,
    val matches: List<AiListingMatch>,
    val requiresFirebaseNotice: Boolean = false,
    val isAiStreaming: Boolean = false,
    val aiErrorMessage: String? = null,
    val suggestedActionPrompt: String? = null
)

interface AiAssistantRepository {
    suspend fun analyzeAndSearch(
        query: String,
        currentLocation: IndiaLocationNode,
        allActiveListings: List<ListingEntity>,
        isHindi: Boolean = true
    ): AiAssistantResponse
}

/**
 * Real-database intent matcher (also used directly in unit tests).
 */
class LocalMarketplaceAiRepository : AiAssistantRepository {

    override suspend fun analyzeAndSearch(
        query: String,
        currentLocation: IndiaLocationNode,
        allActiveListings: List<ListingEntity>,
        isHindi: Boolean
    ): AiAssistantResponse {
        val lower = query.lowercase().trim()

        val detectedModule = when {
            listOf("hotel", "restaurant", "dining", "cafe", "dhaba", "thali", "tiffin", "food", "table", "homestay", "villa", "resort", "होटल", "रेस्टोरेंट", "खाना", "ढाबा", "थाली", "टिफिन", "कैफे", "रूम बुक").any { it in lower } -> MarketplaceModule.RESTAURANTS
            listOf("driver", "plumber", "electrician", "cook", "helper", "maid", "babysitter", "guard", "carpenter", "painter", "mechanic", "cleaner", "ड्राइवर", "प्लंबर", "इलेक्ट्रीशियन", "बिजली", "रसोइया", "मिस्त्री").any { it in lower } -> MarketplaceModule.HUMAN_SERVICES
            listOf("room", "flat", "house", "pg", "hostel", "rent", "shop", "office", "warehouse", "hall", "land", "कमरा", "मकान", "घर", "किराए", "पीजी", "दुकान", "हॉल").any { it in lower } -> MarketplaceModule.PROPERTY
            listOf("car", "bike", "scooter", "ev", "bus", "truck", "tempo", "vehicle", "गाड़ी", "कार", "बाइक", "स्कूटर", "बोलेरो", "टेम्पो").any { it in lower } -> MarketplaceModule.VEHICLES
            listOf("jcb", "excavator", "generator", "camera", "lens", "welding", "machinery", "equipment", "मशीन", "जेसीबी", "जनरेटर", "कैमरा").any { it in lower } -> MarketplaceModule.MACHINERY
            listOf("tractor", "harvester", "farm", "agri", "cold storage", "खेती", "ट्रैक्टर", "किसान", "कोल्ड").any { it in lower } -> MarketplaceModule.AGRICULTURE
            listOf("buy", "laptop", "mobile", "phone", "furniture", "book", "appliance", "खरीद", "लैपटॉप", "मोबाइल", "सामान", "फर्नीचर").any { it in lower } -> MarketplaceModule.BUY_SELL
            listOf("delivery", "parcel", "shift", "packers", "movers", "mini truck", "transport", "डिलीवरी", "पार्सल", "सामान भेज", "ट्रांसपोर्ट").any { it in lower } -> MarketplaceModule.DELIVERY_LOGISTICS
            listOf("tutor", "teacher", "coding", "music", "dance", "coach", "ट्यूशन", "टीचर", "शिक्षक").any { it in lower } -> MarketplaceModule.EDUCATION
            listOf("nurse", "physio", "health", "patient", "medical", "नर्स", "मरीज", "फिजियो", "इलाज").any { it in lower } -> MarketplaceModule.HEALTHCARE
            listOf("wedding", "caterer", "dj", "decorator", "tent", "photographer", "शादी", "टेंट", "कैटरर", "फोटोग्राफर").any { it in lower } -> MarketplaceModule.EVENTS
            listOf("lawyer", "ca", "chartered", "architect", "engineer", "designer", "developer", "वकील", "आर्किटेक्ट").any { it in lower } -> MarketplaceModule.PROFESSIONAL
            listOf("laundry", "tailor", "repair", "grocery", "लॉन्ड्री", "दुकान", "कपड़े", "सिलाई").any { it in lower } -> MarketplaceModule.DAILY_NEEDS
            else -> null
        }

        val radiusRegex = Regex("""(?:within|अंदर|तक)\s*(\d+(?:\.\d+)?)\s*(?:km|किमी)""", RegexOption.IGNORE_CASE)
        val altRadiusRegex = Regex("""(\d+(?:\.\d+)?)\s*(?:km|किमी)""", RegexOption.IGNORE_CASE)
        val maxRadiusKm = (radiusRegex.find(lower) ?: altRadiusRegex.find(lower))?.groupValues?.getOrNull(1)?.toDoubleOrNull()

        val budgetRegex = Regex("""(?:under|below|budget|max|₹|rs\.?|तक|बजट)\s*(\d+(?:,\d+)*)""", RegexOption.IGNORE_CASE)
        val maxBudget = budgetRegex.find(lower)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()

        val timeRegex = Regex("""(\d{1,2}\s*(?:am|pm)\s*(?:to|-)\s*\d{1,2}\s*(?:am|pm)|\d+\s*(?:days?|hours?|months?|weeks?|दिन|घंटे|महीने))""", RegexOption.IGNORE_CASE)
        val timeWindow = timeRegex.find(lower)?.value

        val hindiCityAliases = mapOf(
            "बिलासपुर" to "Bilaspur",
            "रायपुर" to "Raipur",
            "जयपुर" to "Jaipur",
            "दिल्ली" to "New Delhi",
            "बेंगलुरु" to "Bengaluru",
            "मुंबई" to "Mumbai",
            "पुणे" to "Pune",
            "लखनऊ" to "Lucknow",
            "पटना" to "Patna",
            "इंदौर" to "Indore",
            "भोपाल" to "Bhopal"
        )
        val aliasCity = hindiCityAliases.entries.firstOrNull { lower.contains(it.key) }?.value

        val matchedCityNode = IndiaLocationDirectory.locations.firstOrNull { node ->
            (aliasCity != null && node.cityOrVillage.equals(aliasCity, ignoreCase = true)) ||
                lower.contains(node.cityOrVillage.lowercase()) ||
                lower.contains(node.district.lowercase()) ||
                lower.contains(node.pinCode)
        }
        val anchorLat = matchedCityNode?.latitude ?: currentLocation.latitude
        val anchorLng = matchedCityNode?.longitude ?: currentLocation.longitude

        val stopWords = setOf(
            "need", "find", "want", "near", "within", "from", "for", "the", "and", "with",
            "tomorrow", "today", "current", "location", "मुझे", "चाहिए", "खोजें", "के", "अंदर",
            "में", "पर", "कल", "आज", "लिए", "किराए", "पास", "या", "और"
        )
        val keywordTokens = lower.split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopWords && !it.all { ch -> ch.isDigit() } }

        val matches = allActiveListings.map { listing ->
            val dist = IndiaLocationDirectory.haversineKm(anchorLat, anchorLng, listing.latitude, listing.longitude)
            AiListingMatch(
                listing = listing,
                distanceKm = dist,
                estimatedTotalInr = listing.priceInr + listing.transportFeeInr + listing.depositInr
            )
        }.filter { match ->
            val l = match.listing
            val moduleOk = detectedModule == null || l.moduleId == detectedModule.id ||
                (detectedModule == MarketplaceModule.RESTAURANTS && l.moduleId == MarketplaceModule.PROPERTY.id && (l.subcategory.contains("Hotel", true) || l.subcategory.contains("Homestay", true))) ||
                (detectedModule == MarketplaceModule.PROPERTY && l.moduleId == MarketplaceModule.RESTAURANTS.id && (l.subcategory.contains("Hotel", true) || l.subcategory.contains("Room", true))) ||
                (detectedModule == MarketplaceModule.AGRICULTURE && (l.subcategory.contains("tractor", true) || l.title.contains("ट्रैक्टर"))) ||
                (detectedModule == MarketplaceModule.VEHICLES && (l.subcategory.contains("tractor", true) || l.title.contains("ट्रैक्टर")))
            val radiusOk = maxRadiusKm == null || match.distanceKm <= maxRadiusKm
            val budgetOk = maxBudget == null || l.priceInr <= maxBudget
            val cityOk = matchedCityNode == null ||
                l.cityOrVillage.equals(matchedCityNode.cityOrVillage, ignoreCase = true) ||
                l.district.equals(matchedCityNode.district, ignoreCase = true) ||
                match.distanceKm <= (maxRadiusKm ?: 60.0)
            val textOk = detectedModule != null || keywordTokens.isEmpty() || keywordTokens.any { token ->
                l.title.lowercase().contains(token) ||
                    l.subcategory.lowercase().contains(token) ||
                    l.description.lowercase().contains(token) ||
                    l.cityOrVillage.lowercase().contains(token)
            }
            moduleOk && radiusOk && budgetOk && cityOk && textOk
        }.sortedBy { it.distanceKm }

        val intent = ParsedMarketplaceIntent(
            detectedModule = detectedModule,
            detectedCategoryKeyword = keywordTokens.firstOrNull(),
            detectedLocationName = matchedCityNode?.shortLabel() ?: currentLocation.shortLabel(),
            maxRadiusKm = maxRadiusKm,
            maxBudgetInr = maxBudget,
            detectedTimeWindow = timeWindow
        )

        val summary = if (matches.isEmpty()) {
            if (isHindi) {
                buildString {
                    append("${intent.detectedLocationName} के पास असली डेटाबेस रिकॉर्ड खोजे गए")
                    if (detectedModule != null) append(" (${detectedModule.titleHi})")
                    if (maxRadiusKm != null) append(" • ${maxRadiusKm.toInt()} किमी दायरे में")
                    append("। अभी इस खोज के अनुरूप कोई सक्रिय लिस्टिंग नहीं मिली — BharatGo कभी नकली प्रदाता नहीं जोड़ता।")
                }
            } else {
                buildString {
                    append("Searched real marketplace records near ${intent.detectedLocationName}")
                    if (detectedModule != null) append(" in ${detectedModule.titleEn}")
                    if (maxRadiusKm != null) append(" within ${maxRadiusKm.toInt()} km")
                    append(". No registered providers or listings match right now — BharatGo never invents fake listings.")
                }
            }
        } else {
            val cheapest = matches.minByOrNull { it.listing.priceInr }
            if (isHindi) {
                buildString {
                    append("${intent.detectedLocationName} के आसपास ${matches.size} असली विकल्प मिले")
                    if (timeWindow != null) append(" ($timeWindow के लिए)")
                    append("। न्यूनतम शुल्क: ₹${cheapest?.listing?.priceInr?.toInt()} (${cheapest?.listing?.billingUnit})।")
                }
            } else {
                buildString {
                    append("Found ${matches.size} real database listing(s) near ${intent.detectedLocationName}")
                    if (timeWindow != null) append(" for $timeWindow")
                    append(". Lowest base rate: ₹${cheapest?.listing?.priceInr?.toInt()} (${cheapest?.listing?.billingUnit}).")
                }
            }
        }

        return AiAssistantResponse(
            summaryMessage = summary,
            parsedIntent = intent,
            matches = matches,
            requiresFirebaseNotice = true,
            suggestedActionPrompt = if (matches.isNotEmpty()) {
                if (isHindi) "तारीख, समय और OTP के लिए नीचे किसी भी विकल्प को बुक करें।"
                else "Tap any match below to inspect transparent charges and confirm booking."
            } else null
        )
    }
}

/**
 * Cloud Gemini AI + Real Marketplace Search powered by Firebase AI Logic (`Firebase.ai`) and App Check.
 * Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with split-timeout failover to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`).
 */
class GeminiMarketplaceAiRepository : AiAssistantRepository {
    private val localMatcher = LocalMarketplaceAiRepository()

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model hit transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyzeAndStream(
        query: String,
        currentLocation: IndiaLocationNode,
        allActiveListings: List<ListingEntity>,
        isHindi: Boolean,
        onPartialResponse: (AiAssistantResponse) -> Unit
    ): AiAssistantResponse {
        val localResult = localMatcher.analyzeAndSearch(
            query = query,
            currentLocation = currentLocation,
            allActiveListings = allActiveListings,
            isHindi = isHindi
        )

        val topCatalogContext = localResult.matches.take(6).joinToString("\n") { m ->
            "- ${m.listing.title} (${m.listing.subcategory}, ₹${m.listing.priceInr.roundToInt()} ${m.listing.billingUnit}, ${m.distanceKm.roundToInt()} km away, ${m.listing.cityOrVillage})"
        }.ifBlank { "No exact active listings matched in local/cloud index yet." }

        val langInstruction = if (isHindi) "Reply concisely in natural Hindi (3-4 short sentences max)." else "Reply concisely in friendly English (3-4 short sentences max)."
        val prompt = """
            You are BharatGo AI Concierge for India's unified real-map marketplace (Rental Houses, Hotels, Restaurants, Drivers, Nurses, Technicians, Vehicles, Goods).
            User query: "$query"
            Active area: ${localResult.parsedIntent.detectedLocationName}
            Matched real listings from Firebase Firestore & device cache:
            $topCatalogContext

            Rules:
            1. Only reference the real matched listings above; NEVER invent fake addresses, phone numbers, or prices.
            2. Help the user choose the best option or suggest adjusting filters / opening Live Map / registering a listing if empty.
            3. $langInstruction
        """.trimIndent()

        // Emit immediate local match results while Gemini streams live guidance
        val initialStreaming = localResult.copy(
            requiresFirebaseNotice = false,
            isAiStreaming = true
        )
        onPartialResponse(initialStreaming)

        return try {
            val streamedText = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onPartialResponse(
                            initialStreaming.copy(
                                summaryMessage = buffer.toString(),
                                isAiStreaming = true
                            )
                        )
                    }
                }
                buffer.toString()
            }
            if (streamedText.isNotBlank()) {
                localResult.copy(
                    summaryMessage = streamedText.trim(),
                    requiresFirebaseNotice = false,
                    isAiStreaming = false,
                    aiErrorMessage = null
                )
            } else {
                localResult.copy(
                    requiresFirebaseNotice = false,
                    isAiStreaming = false,
                    aiErrorMessage = if (isHindi) "Gemini ने खाली उत्तर दिया।" else "Gemini returned an empty response."
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out", e)
            localResult.copy(
                requiresFirebaseNotice = false,
                isAiStreaming = false,
                aiErrorMessage = if (isHindi) "Gemini AI समय सीमा समाप्त हुई। कृपया पुनः प्रयास करें।" else "Gemini AI request timed out. Please retry."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini AI inference failed", e)
            localResult.copy(
                requiresFirebaseNotice = false,
                isAiStreaming = false,
                aiErrorMessage = e.localizedMessage ?: "Gemini AI error"
            )
        }
    }

    override suspend fun analyzeAndSearch(
        query: String,
        currentLocation: IndiaLocationNode,
        allActiveListings: List<ListingEntity>,
        isHindi: Boolean
    ): AiAssistantResponse {
        var latest: AiAssistantResponse? = null
        val final = analyzeAndStream(query, currentLocation, allActiveListings, isHindi) { partial ->
            latest = partial
        }
        return latest?.takeIf { !it.isAiStreaming } ?: final
    }
}
