package com.example.core.location

import android.util.Log
import com.example.core.catalog.MarketplaceModule
import com.example.data.local.ListingEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class OsmPlaceKind(
    val id: String,
    val labelHi: String,
    val labelEn: String
) {
    RESTAURANT("restaurant", "असली रेस्टोरेंट / कैफ़े", "Real Restaurant / Cafe"),
    HOTEL("hotel", "असली होटल / स्टे", "Real Hotel / Stay"),
    HEALTHCARE("healthcare", "अस्पताल / क्लिनिक", "Clinic / Pharmacy"),
    SHOP("shop", "दुकान / बाज़ार", "Local Shop / Store")
}

data class OsmLivePlace(
    val osmId: String,
    val name: String,
    val nameHi: String,
    val kind: OsmPlaceKind,
    val moduleId: String,
    val subcategory: String,
    val cuisineOrCategory: String,
    val addressLine: String,
    val pinCode: String,
    val openingHours: String,
    val latitude: Double,
    val longitude: Double,
    val suggestedPriceInr: Double,
    val billingUnitEn: String,
    val billingUnitHi: String
) {
    fun displayName(isHindi: Boolean): String = if (isHindi && nameHi.isNotBlank()) nameHi else name

    fun toListingEntity(anchorLocation: IndiaLocationNode, isHindi: Boolean): ListingEntity {
        val cleanName = displayName(isHindi)
        val desc = buildString {
            append(if (isHindi) "OpenStreetMap लाइव मैप पर सत्यापित असली स्थान" else "Verified real place on OpenStreetMap Live Map")
            if (cuisineOrCategory.isNotBlank()) append(" • $cuisineOrCategory")
            if (addressLine.isNotBlank()) append(" • $addressLine")
            append(". ${if (isHindi) "टेबल / कमरा / विज़िट सीधे BharatGo से बुक करें।" else "Book table, stay or visit directly via BharatGo."}")
        }
        return ListingEntity(
            cloudId = "osm_$osmId",
            ownerUid = "osm_public_$osmId",
            moduleId = moduleId,
            subcategory = subcategory,
            title = cleanName,
            description = desc,
            ownerName = "$cleanName Desk",
            ownerRole = if (isHindi) kind.labelHi else kind.labelEn,
            priceInr = suggestedPriceInr,
            billingUnit = if (isHindi) billingUnitHi else billingUnitEn,
            depositInr = 0.0,
            transportFeeInr = 0.0,
            conditionLabel = "LIVE_OSM_MAP",
            stockQty = 15,
            stateOrUt = anchorLocation.stateOrUt,
            district = anchorLocation.district,
            tehsil = anchorLocation.tehsil,
            cityOrVillage = anchorLocation.cityOrVillage,
            pinCode = pinCode.ifBlank { anchorLocation.pinCode },
            latitude = latitude,
            longitude = longitude,
            codEligible = true,
            bookingMode = "REQUEST_TO_BOOK",
            workingHours = openingHours.ifBlank { "08:00 AM - 10:30 PM" },
            amenitiesCsv = cuisineOrCategory.ifBlank { "Live Map Spot, Direct Booking, Pay at Venue / UPI" },
            verificationStatus = "OSM_LIVE_PLACE",
            isActive = true,
            isFeatured = false,
            isDevSample = false
        )
    }
}

/**
 * Fetches real OpenStreetMap businesses (Restaurants, Cafes, Dhabas, Hotels, Hostels, Clinics, Shops)
 * around any GPS or city coordinate via the public Overpass API (no API key required).
 */
object RealOsmPlacesService {

    private const val TAG = "RealOsmPlaces"
    private val ENDPOINTS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )
    private val cache = ConcurrentHashMap<String, List<OsmLivePlace>>()

    suspend fun fetchNearbyRealPlaces(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int = 5000,
        forceRefresh: Boolean = false
    ): Result<List<OsmLivePlace>> = withContext(Dispatchers.IO) {
        val cacheKey = String.format(Locale.US, "%.2f_%.2f_%d", latitude, longitude, radiusMeters)
        if (!forceRefresh) {
            cache[cacheKey]?.let { cached ->
                if (cached.isNotEmpty()) return@withContext Result.success(cached)
            }
        }

        val query = """
            [out:json][timeout:14];
            (
              node["amenity"~"^(restaurant|cafe|fast_food|food_court)$"]["name"](around:$radiusMeters,$latitude,$longitude);
              way["amenity"~"^(restaurant|cafe|fast_food|food_court)$"]["name"](around:$radiusMeters,$latitude,$longitude);
              node["tourism"~"^(hotel|guest_house|hostel|motel|resort)$"]["name"](around:$radiusMeters,$latitude,$longitude);
              way["tourism"~"^(hotel|guest_house|hostel|motel|resort)$"]["name"](around:$radiusMeters,$latitude,$longitude);
              node["amenity"~"^(hospital|clinic|pharmacy)$"]["name"](around:$radiusMeters,$latitude,$longitude);
              node["shop"~"^(supermarket|convenience|bakery|electronics|hardware)$"]["name"](around:$radiusMeters,$latitude,$longitude);
            );
            out center 60;
        """.trimIndent()

        var lastError: Exception? = null
        for (endpoint in ENDPOINTS) {
            try {
                val rawJson = postOverpassQuery(endpoint, query)
                val parsed = parseOverpassResponse(rawJson)
                cache[cacheKey] = parsed
                return@withContext Result.success(parsed)
            } catch (e: Exception) {
                Log.w(TAG, "Overpass endpoint failed ($endpoint): ${e.message}")
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("Could not load real map places right now."))
    }

    private fun postOverpassQuery(endpoint: String, query: String): String {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 14_000
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            setRequestProperty("User-Agent", "BharatGoIndiaMarketplace/1.0")
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write("data=${URLEncoder.encode(query, "UTF-8")}")
                writer.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            if (code !in 200..299) {
                throw IllegalStateException("Overpass HTTP $code")
            }
            return body
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseOverpassResponse(rawJson: String): List<OsmLivePlace> {
        val root = JSONObject(rawJson)
        val elements = root.optJSONArray("elements") ?: return emptyList()
        val seenIds = HashSet<String>()
        val results = mutableListOf<OsmLivePlace>()

        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            val tags = el.optJSONObject("tags") ?: continue
            val name = tags.optString("name").trim()
            if (name.isBlank()) continue

            val type = el.optString("type", "node")
            val numId = el.optLong("id", 0L)
            if (numId == 0L) continue
            val osmId = "${type}_$numId"
            if (!seenIds.add(osmId)) continue

            val centerObj = el.optJSONObject("center")
            val lat = centerObj?.optDouble("lat") ?: el.optDouble("lat", Double.NaN)
            val lon = centerObj?.optDouble("lon") ?: el.optDouble("lon", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue

            val amenity = tags.optString("amenity").lowercase()
            val tourism = tags.optString("tourism").lowercase()
            val shop = tags.optString("shop").lowercase()

            val kind: OsmPlaceKind
            val moduleId: String
            val subcategory: String
            val defaultPrice: Double
            val unitEn: String
            val unitHi: String

            when {
                tourism in listOf("hotel", "guest_house", "hostel", "motel", "resort") -> {
                    kind = OsmPlaceKind.HOTEL
                    moduleId = MarketplaceModule.RESTAURANTS.id
                    subcategory = if (tourism == "guest_house" || tourism == "hostel") "Guest Houses" else "Hotels & Rooms"
                    defaultPrice = if (tourism == "hostel") 650.0 else if (tourism == "guest_house") 950.0 else 1450.0
                    unitEn = "per night"
                    unitHi = "प्रति रात"
                }
                amenity in listOf("restaurant", "cafe", "fast_food", "food_court") -> {
                    kind = OsmPlaceKind.RESTAURANT
                    moduleId = MarketplaceModule.RESTAURANTS.id
                    subcategory = when (amenity) {
                        "cafe" -> "Cafes & Bakeries"
                        "fast_food" -> "Dhaba & Highway Food"
                        else -> "Table Booking"
                    }
                    defaultPrice = if (amenity == "cafe") 199.0 else 299.0
                    unitEn = "table / meal"
                    unitHi = "टेबल / भोजन"
                }
                amenity in listOf("hospital", "clinic", "pharmacy") -> {
                    kind = OsmPlaceKind.HEALTHCARE
                    moduleId = MarketplaceModule.HEALTHCARE.id
                    subcategory = "Appointment Booking"
                    defaultPrice = 400.0
                    unitEn = "per visit"
                    unitHi = "प्रति विज़िट"
                }
                else -> {
                    kind = OsmPlaceKind.SHOP
                    moduleId = MarketplaceModule.DAILY_NEEDS.id
                    subcategory = if (shop == "bakery") "Grocery Delivery" else "Other Local Services"
                    defaultPrice = 249.0
                    unitEn = "per order"
                    unitHi = "प्रति ऑर्डर"
                }
            }

            val nameHi = tags.optString("name:hi").trim().ifBlank { name }
            val cuisineRaw = tags.optString("cuisine")
                .replace(";", ", ")
                .replace("_", " ")
                .trim()
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            val categoryLabel = when {
                cuisineRaw.isNotBlank() -> cuisineRaw
                tourism.isNotBlank() -> tourism.replace("_", " ").replaceFirstChar { it.uppercase() }
                amenity.isNotBlank() -> amenity.replace("_", " ").replaceFirstChar { it.uppercase() }
                shop.isNotBlank() -> shop.replace("_", " ").replaceFirstChar { it.uppercase() }
                else -> ""
            }
            val addressParts = listOf(
                tags.optString("addr:housename").trim(),
                tags.optString("addr:street").trim(),
                tags.optString("addr:suburb").trim(),
                tags.optString("addr:city").trim()
            ).filter { it.isNotBlank() }.distinct()
            val addressLine = addressParts.joinToString(", ")
            val pinCode = tags.optString("addr:postcode").trim().filter { it.isDigit() }.take(6)
            val hours = tags.optString("opening_hours").trim()

            results.add(
                OsmLivePlace(
                    osmId = osmId,
                    name = name,
                    nameHi = nameHi,
                    kind = kind,
                    moduleId = moduleId,
                    subcategory = subcategory,
                    cuisineOrCategory = categoryLabel,
                    addressLine = addressLine,
                    pinCode = pinCode,
                    openingHours = hours,
                    latitude = lat,
                    longitude = lon,
                    suggestedPriceInr = defaultPrice,
                    billingUnitEn = unitEn,
                    billingUnitHi = unitHi
                )
            )
        }
        return results
    }
}
