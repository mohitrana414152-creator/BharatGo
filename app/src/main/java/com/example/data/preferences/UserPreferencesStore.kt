package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.localization.AppLanguage
import com.example.core.location.IndiaLocationDirectory
import com.example.core.location.IndiaLocationNode
import com.example.core.location.SearchRadius
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "bharat_setu_prefs")

data class UserSettingsState(
    val language: AppLanguage = AppLanguage.HINDI,
    val selectedLocation: IndiaLocationNode = IndiaLocationDirectory.defaultLocation(),
    val searchRadius: SearchRadius = SearchRadius.KM_50,
    val recentSearches: List<String> = emptyList(),
    val blockedOwners: Set<String> = emptySet(),
    val editableLegalOverride: String = "",
    val notificationsEnabled: Boolean = false,
    val quickEntryCompleted: Boolean = false,
    val quickUserName: String = "",
    val maskedMobile: String = ""
)

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val STATE = stringPreferencesKey("loc_state")
        val DISTRICT = stringPreferencesKey("loc_district")
        val TEHSIL = stringPreferencesKey("loc_tehsil")
        val BLOCK = stringPreferencesKey("loc_block")
        val CITY = stringPreferencesKey("loc_city")
        val WARD = stringPreferencesKey("loc_ward")
        val PIN = stringPreferencesKey("loc_pin")
        val LAT = doublePreferencesKey("loc_lat")
        val LNG = doublePreferencesKey("loc_lng")
        val RADIUS = stringPreferencesKey("search_radius")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val BLOCKED_OWNERS = stringPreferencesKey("blocked_owners")
        val LEGAL_OVERRIDE = stringPreferencesKey("legal_override")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val QUICK_ENTRY_DONE = booleanPreferencesKey("quick_entry_done")
        val QUICK_USER_NAME = stringPreferencesKey("quick_user_name")
        val MASKED_MOBILE = stringPreferencesKey("masked_mobile")
    }

    val settingsFlow: Flow<UserSettingsState> = context.dataStore.data.map { prefs ->
        val defaultLoc = IndiaLocationDirectory.defaultLocation()
        val langCode = prefs[Keys.LANGUAGE] ?: AppLanguage.HINDI.code
        val lang = AppLanguage.entries.firstOrNull { it.code == langCode } ?: AppLanguage.HINDI
        val radiusName = prefs[Keys.RADIUS] ?: SearchRadius.KM_50.name
        val radius = SearchRadius.entries.firstOrNull { it.name == radiusName } ?: SearchRadius.KM_50

        val location = IndiaLocationNode(
            stateOrUt = prefs[Keys.STATE] ?: defaultLoc.stateOrUt,
            isUnionTerritory = false,
            district = prefs[Keys.DISTRICT] ?: defaultLoc.district,
            tehsil = prefs[Keys.TEHSIL] ?: defaultLoc.tehsil,
            block = prefs[Keys.BLOCK] ?: defaultLoc.block,
            cityOrVillage = prefs[Keys.CITY] ?: defaultLoc.cityOrVillage,
            wardOrLocality = prefs[Keys.WARD] ?: defaultLoc.wardOrLocality,
            pinCode = prefs[Keys.PIN] ?: defaultLoc.pinCode,
            latitude = prefs[Keys.LAT] ?: defaultLoc.latitude,
            longitude = prefs[Keys.LNG] ?: defaultLoc.longitude
        )

        val recent = prefs[Keys.RECENT_SEARCHES]
            ?.split("||")
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        val blocked = prefs[Keys.BLOCKED_OWNERS]
            ?.split("||")
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()

        UserSettingsState(
            language = lang,
            selectedLocation = location,
            searchRadius = radius,
            recentSearches = recent,
            blockedOwners = blocked,
            editableLegalOverride = prefs[Keys.LEGAL_OVERRIDE].orEmpty(),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            quickEntryCompleted = prefs[Keys.QUICK_ENTRY_DONE] ?: false,
            quickUserName = prefs[Keys.QUICK_USER_NAME].orEmpty(),
            maskedMobile = prefs[Keys.MASKED_MOBILE].orEmpty()
        )
    }

    suspend fun completeQuickEntry(displayName: String, maskedMobile: String) {
        context.dataStore.edit {
            it[Keys.QUICK_ENTRY_DONE] = true
            if (displayName.isNotBlank()) it[Keys.QUICK_USER_NAME] = displayName.trim()
            if (maskedMobile.isNotBlank()) it[Keys.MASKED_MOBILE] = maskedMobile
        }
    }

    suspend fun updateMaskedMobile(maskedMobile: String) {
        if (maskedMobile.isBlank()) return
        context.dataStore.edit {
            it[Keys.MASKED_MOBILE] = maskedMobile
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setLocation(node: IndiaLocationNode) {
        context.dataStore.edit {
            it[Keys.STATE] = node.stateOrUt
            it[Keys.DISTRICT] = node.district
            it[Keys.TEHSIL] = node.tehsil
            it[Keys.BLOCK] = node.block
            it[Keys.CITY] = node.cityOrVillage
            it[Keys.WARD] = node.wardOrLocality
            it[Keys.PIN] = node.pinCode
            it[Keys.LAT] = node.latitude
            it[Keys.LNG] = node.longitude
        }
    }

    suspend fun setSearchRadius(radius: SearchRadius) {
        context.dataStore.edit { it[Keys.RADIUS] = radius.name }
    }

    suspend fun recordSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split("||")
                ?.filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
                ?: emptyList()
            val updated = (listOf(clean) + current).take(8)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("||")
        }
    }

    suspend fun toggleBlockOwner(ownerName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.BLOCKED_OWNERS]
                ?.split("||")
                ?.filter { it.isNotBlank() }
                ?.toMutableSet()
                ?: mutableSetOf()
            if (current.contains(ownerName)) current.remove(ownerName) else current.add(ownerName)
            prefs[Keys.BLOCKED_OWNERS] = current.joinToString("||")
        }
    }

    suspend fun saveLegalNote(note: String) {
        context.dataStore.edit { it[Keys.LEGAL_OVERRIDE] = note }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun clearPrivacyPreferences() {
        context.dataStore.edit {
            it.remove(Keys.RECENT_SEARCHES)
            it.remove(Keys.BLOCKED_OWNERS)
            it.remove(Keys.LEGAL_OVERRIDE)
            it.remove(Keys.MASKED_MOBILE)
        }
    }
}
