package com.skyplus.shopping.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "skyplus_settings")

/** Small key-value store: household identity, member name, budget, mobile. */
class SettingsStore(context: Context) {

    private val store = context.applicationContext.settingsDataStore

    private val safeData: Flow<Preferences> = store.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }

    val budget: Flow<Double> = safeData.map { prefs -> prefs[BUDGET_KEY] ?: 0.0 }
    val memberName: Flow<String> = safeData.map { prefs -> prefs[MEMBER_KEY] ?: "" }
    val householdCode: Flow<String> = safeData.map { prefs -> prefs[HOUSEHOLD_KEY] ?: "" }
    val mobileNumber: Flow<String> = safeData.map { prefs -> prefs[MOBILE_KEY] ?: "" }
    val filter: Flow<String> = safeData.map { prefs -> prefs[FILTER_KEY] ?: "to_buy" }
    val sort: Flow<String> = safeData.map { prefs -> prefs[SORT_KEY] ?: "added" }

    /**
     * The Cognito account this household belongs to, empty when nobody has claimed it yet.
     *
     * Stamping is how an existing local list is "linked" to a new account: nothing is copied and
     * nothing is deleted, the household simply gains an owner. A copy would need a merge rule and a
     * way to fail halfway; a stamp cannot lose data because it never moves any.
     */
    val ownerSubject: Flow<String> = safeData.map { prefs -> prefs[OWNER_SUBJECT_KEY] ?: "" }
    val ownerIdentifier: Flow<String> = safeData.map { prefs -> prefs[OWNER_ID_KEY] ?: "" }

    /**
     * When the notifications screen was last opened, as an epoch millisecond. 0 means never.
     *
     * This is the only state the whole notifications feature adds. Everything else on that screen
     * is read from the four tables that already exist, so nothing is stored twice and no database
     * version changes.
     */
    val notificationsSeenAt: Flow<Long> = safeData.map { prefs -> prefs[NOTIF_SEEN_KEY] ?: 0L }

    /** "system", "light" or "dark". Stored as a string so a new mode needs no migration. */
    val themeMode: Flow<String> = safeData.map { prefs -> prefs[THEME_KEY] ?: "system" }

    /**
     * True once the welcome screen has been shown.
     *
     * Stored rather than derived: "first launch" cannot be worked out from the data, because a
     * household code and a name can both exist before the welcome has ever been seen on a phone
     * restored from a backup.
     */
    /** Which list the List tab is showing. "default" is the one everybody starts with. */
    val activeListId: Flow<String> = safeData.map { prefs -> prefs[ACTIVE_LIST_KEY] ?: "default" }

    /**
     * The user's named lists, as "id|name" pairs joined by newlines.
     *
     * A string rather than a table: a list is a name and an id, there are a handful of them, and
     * they never need to be queried - only read once and shown in a row.
     */
    val namedLists: Flow<List<Pair<String, String>>> = safeData.map { prefs ->
        (prefs[LISTS_KEY] ?: "").split("\n")
            .filter { it.contains("|") }
            .map { it.substringBefore("|") to it.substringAfter("|") }
    }

    suspend fun setActiveListId(id: String) {
        store.edit { prefs -> prefs[ACTIVE_LIST_KEY] = id }
    }

    suspend fun addNamedList(id: String, name: String) {
        store.edit { prefs ->
            val existing = prefs[LISTS_KEY] ?: ""
            val lines = existing.split("\n").filter { it.isNotBlank() }.toMutableList()
            if (lines.none { it.substringBefore("|") == id }) lines.add(id + "|" + name)
            prefs[LISTS_KEY] = lines.joinToString("\n")
        }
    }

    val welcomeSeen: Flow<Boolean> = safeData.map { prefs -> prefs[WELCOME_KEY] ?: false }

    suspend fun setWelcomeSeen() {
        store.edit { prefs -> prefs[WELCOME_KEY] = true }
    }

    /** Off by default: a lock that switches itself on is a lock nobody asked for. */
    val biometricLock: Flow<Boolean> = safeData.map { prefs -> prefs[LOCK_KEY] ?: false }

    /** The alert tone for notifications: "default", "silent", or a ringtone URI. */
    val notificationSound: Flow<String> =
        safeData.map { prefs -> prefs[SOUND_KEY] ?: "default" }

    suspend fun setBudget(value: Double) {
        store.edit { prefs -> prefs[BUDGET_KEY] = value }
    }

    suspend fun setMemberName(value: String) {
        store.edit { prefs -> prefs[MEMBER_KEY] = value }
    }

    suspend fun setHouseholdCode(value: String) {
        store.edit { prefs -> prefs[HOUSEHOLD_KEY] = value }
    }

    suspend fun setMobileNumber(value: String) {
        store.edit { prefs -> prefs[MOBILE_KEY] = value }
    }

    suspend fun setFilter(value: String) {
        store.edit { prefs -> prefs[FILTER_KEY] = value }
    }

    suspend fun setOwner(subject: String, identifier: String) {
        store.edit { prefs ->
            prefs[OWNER_SUBJECT_KEY] = subject
            prefs[OWNER_ID_KEY] = identifier
        }
    }

    suspend fun setThemeMode(value: String) {
        store.edit { prefs -> prefs[THEME_KEY] = value }
    }

    suspend fun setBiometricLock(enabled: Boolean) {
        store.edit { prefs -> prefs[LOCK_KEY] = enabled }
    }

    suspend fun setNotificationSound(value: String) {
        store.edit { prefs -> prefs[SOUND_KEY] = value }
    }

    suspend fun setSort(value: String) {
        store.edit { prefs -> prefs[SORT_KEY] = value }
    }

    /** Marks the feed seen up to [at]. Never backwards: a clock that jumps must not unread things. */
    suspend fun setNotificationsSeen(at: Long) {
        store.edit { prefs ->
            val current = prefs[NOTIF_SEEN_KEY] ?: 0L
            if (at > current) prefs[NOTIF_SEEN_KEY] = at
        }
    }

    private companion object {
        val BUDGET_KEY = doublePreferencesKey("monthly_budget")
        val MEMBER_KEY = stringPreferencesKey("member_name")
        val OWNER_SUBJECT_KEY = stringPreferencesKey("owner_subject")
        val OWNER_ID_KEY = stringPreferencesKey("owner_identifier")
        val THEME_KEY = stringPreferencesKey("theme_mode")
        val SOUND_KEY = stringPreferencesKey("notification_sound")
        val LOCK_KEY = booleanPreferencesKey("biometric_lock_enabled")
        val WELCOME_KEY = booleanPreferencesKey("welcome_seen")
        val ACTIVE_LIST_KEY = stringPreferencesKey("active_list_id")
        val LISTS_KEY = stringPreferencesKey("named_lists")
        val HOUSEHOLD_KEY = stringPreferencesKey("household_code")
        val MOBILE_KEY = stringPreferencesKey("mobile_number")
        val FILTER_KEY = stringPreferencesKey("item_filter")
        val SORT_KEY = stringPreferencesKey("item_sort")
        val NOTIF_SEEN_KEY = longPreferencesKey("notifications_seen_at")
    }
}
