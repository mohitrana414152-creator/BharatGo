package com.example

import com.example.core.catalog.MarketplaceCompliance
import com.example.core.catalog.MarketplaceModule
import com.example.core.location.IndiaLocationDirectory
import com.example.core.location.OsmLivePlace
import com.example.core.location.OsmPlaceKind
import com.example.data.ai.LocalMarketplaceAiRepository
import com.example.data.local.ListingEntity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class MarketplaceLogicUnitTest {

    @Test
    fun indiaDirectoryHasAll36StatesAndUnionTerritories() {
        assertEquals(36, IndiaLocationDirectory.allStatesAndUts.size)
        assertTrue(IndiaLocationDirectory.allStatesAndUts.contains("Chhattisgarh"))
        assertTrue(IndiaLocationDirectory.allStatesAndUts.contains("Ladakh"))
        assertTrue(IndiaLocationDirectory.allStatesAndUts.contains("Delhi (NCT)"))
    }

    @Test
    fun haversineDistanceIsAccurateBetweenRaipurAndBilaspur() {
        val bilaspur = IndiaLocationDirectory.locations.first { it.cityOrVillage == "Bilaspur" && it.stateOrUt == "Chhattisgarh" }
        val raipur = IndiaLocationDirectory.locations.first { it.cityOrVillage == "Raipur" }
        val dist = IndiaLocationDirectory.haversineKm(bilaspur.latitude, bilaspur.longitude, raipur.latitude, raipur.longitude)
        assertTrue("Expected ~105km between Bilaspur and Raipur, got $dist", dist in 90.0..125.0)
    }

    @Test
    fun prohibitedContentFilterBlocksUnsafeListings() {
        assertNotNull(MarketplaceCompliance.containsProhibitedContent("Selling illegal weapon"))
        assertNull(MarketplaceCompliance.containsProhibitedContent("Experienced highway car driver in Bilaspur"))
    }

    @Test
    fun aiGuideSearchesOnlyRealListingsAndNeverInventsFakeOnes() = runTest {
        val ai = LocalMarketplaceAiRepository()
        val bilaspur = IndiaLocationDirectory.defaultLocation()

        // 1. Empty database must return 0 matches (never fabricate providers)
        val emptyRes = ai.analyzeAndSearch(
            query = "I need a driver tomorrow from 9 AM to 5 PM in Bilaspur",
            currentLocation = bilaspur,
            allActiveListings = emptyList()
        )
        assertEquals(MarketplaceModule.HUMAN_SERVICES, emptyRes.parsedIntent.detectedModule)
        assertTrue(emptyRes.matches.isEmpty())
        assertTrue(emptyRes.requiresFirebaseNotice)

        // 2. Real listing present -> matches accurately within radius
        val realDriver = ListingEntity(
            id = 1L,
            moduleId = MarketplaceModule.HUMAN_SERVICES.id,
            subcategory = "Personal Drivers",
            title = "Verified Car Driver",
            description = "Full-day city & highway driver",
            ownerName = "Real Provider",
            ownerRole = "Service Provider",
            priceInr = 300.0,
            billingUnit = "per hour",
            stateOrUt = bilaspur.stateOrUt,
            district = bilaspur.district,
            cityOrVillage = bilaspur.cityOrVillage,
            pinCode = bilaspur.pinCode,
            latitude = bilaspur.latitude,
            longitude = bilaspur.longitude
        )
        val matchedRes = ai.analyzeAndSearch(
            query = "Find a driver within 5 km in Bilaspur under 500",
            currentLocation = bilaspur,
            allActiveListings = listOf(realDriver)
        )
        assertEquals(1, matchedRes.matches.size)
        assertEquals("Verified Car Driver", matchedRes.matches.first().listing.title)
        assertEquals(5.0, matchedRes.parsedIntent.maxRadiusKm ?: 0.0, 0.01)
        assertEquals(500.0, matchedRes.parsedIntent.maxBudgetInr ?: 0.0, 0.01)
    }

    @Test
    fun realOsmRestaurantConvertsToBookableListingEntity() {
        val bilaspur = IndiaLocationDirectory.defaultLocation()
        val place = OsmLivePlace(
            osmId = "node_998877",
            name = "Shree Annapurna Family Restaurant",
            nameHi = "श्री अन्नपूर्णा फैमिली रेस्टोरेंट",
            kind = OsmPlaceKind.RESTAURANT,
            moduleId = MarketplaceModule.RESTAURANTS.id,
            subcategory = "Table Booking",
            cuisineOrCategory = "Indian, North Indian",
            addressLine = "Link Road, Bilaspur",
            pinCode = "495001",
            openingHours = "10:00 AM - 11:00 PM",
            latitude = bilaspur.latitude,
            longitude = bilaspur.longitude,
            suggestedPriceInr = 299.0,
            billingUnitEn = "table / meal",
            billingUnitHi = "टेबल / भोजन"
        )
        val entity = place.toListingEntity(bilaspur, isHindi = true)
        assertEquals("osm_node_998877", entity.cloudId)
        assertEquals(MarketplaceModule.RESTAURANTS.id, entity.moduleId)
        assertEquals("श्री अन्नपूर्णा फैमिली रेस्टोरेंट", entity.title)
        assertTrue(entity.codEligible)
        assertEquals("OSM_LIVE_PLACE", entity.verificationStatus)
    }

    @Test
    fun ownerCanClaimOsmPlaceWithCustomRateAndUnit() {
        val bilaspur = IndiaLocationDirectory.defaultLocation()
        val place = OsmLivePlace(
            osmId = "way_551122",
            name = "Bilaspur Auto & EV Hub",
            nameHi = "बिलासपुर ऑटो व EV हब",
            kind = OsmPlaceKind.AUTO_EV,
            moduleId = MarketplaceModule.AUTO_CARE_ROADSIDE.id,
            subcategory = "EV Charging Points",
            cuisineOrCategory = "EV Fast Charger",
            addressLine = "Vyapar Vihar, Bilaspur",
            pinCode = "495001",
            openingHours = "24x7",
            latitude = bilaspur.latitude,
            longitude = bilaspur.longitude,
            suggestedPriceInr = 250.0,
            billingUnitEn = "per charge",
            billingUnitHi = "प्रति चार्ज"
        )
        val claimed = place.toListingEntity(
            anchorLocation = bilaspur,
            isHindi = true,
            ownerOverridePriceInr = 420.0,
            ownerOverrideUnit = "प्रति फुल चार्ज",
            ownerOverrideName = "Ramesh EV",
            ownerRateNote = "Fast DC 30kW included",
            isClaimedByOwner = true
        )
        assertEquals(420.0, claimed.priceInr, 0.01)
        assertEquals("प्रति फुल चार्ज", claimed.billingUnit)
        assertEquals("Ramesh EV", claimed.ownerName)
        assertEquals("Fast DC 30kW included", claimed.customRateNote)
        assertEquals("OWNER_VERIFIED", claimed.verificationStatus)
        assertEquals(false, claimed.isDevSample)
    }

    @Test
    fun catalogCoversAllSixteenGlobalServicesModules() {
        assertEquals(16, MarketplaceModule.entries.size)
        assertTrue(MarketplaceModule.entries.contains(MarketplaceModule.BEAUTY_WELLNESS))
        assertTrue(MarketplaceModule.entries.contains(MarketplaceModule.AUTO_CARE_ROADSIDE))
        assertTrue(MarketplaceModule.entries.contains(MarketplaceModule.SOLAR_TECH_SMART))
    }
}
