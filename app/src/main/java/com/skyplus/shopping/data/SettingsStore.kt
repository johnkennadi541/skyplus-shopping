package com.skyplus.shopping.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "skyplus_settings")

/** Small key-value store: monthly budget and the mobile number. */
class SettingsStore(context: Context) {

    private val store = context.applicationContext.settingsDataStore

    val budget: Flow<Double> = store.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { prefs -> prefs[BUDGET_KEY] ?: 0.0 }

    val mobileNumber: Flow<String> = store.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { prefs -> prefs[MOBILE_KEY] ?: "" }

    suspend fun setBudget(value: Double) {
        store.edit { prefs -> prefs[BUDGET_KEY] = value }
    }

    suspend fun setMobileNumber(value: String) {
        store.edit { prefs -> prefs[MOBILE_KEY] = value }
    }

    private companion object {
        val BUDGET_KEY = doublePreferencesKey("monthly_budget")
        val MOBILE_KEY = stringPreferencesKey("mobile_number")
    }
}
