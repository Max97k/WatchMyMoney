package com.watchmymoney.phone.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.phone.sync.PortfolioSyncWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.phonePortfolioDataStore: DataStore<Preferences> by preferencesDataStore(name = "phone_portfolio_prefs")

data class PortfolioSettings(
    val baseCurrency: String = "USD",
    val colorConvention: String = WearSyncConstants.COLOR_CONVENTION_TW,
    val preferredMetric: String = WearSyncConstants.METRIC_TOTAL
)

class PhonePortfolioRepository(
    private val context: Context,
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        val KEY_BASE_CURRENCY = stringPreferencesKey("base_currency")
        val KEY_COLOR_CONVENTION = stringPreferencesKey("color_convention")
        val KEY_PREFERRED_METRIC = stringPreferencesKey("preferred_metric")
        val KEY_CACHED_SNAPSHOT = stringPreferencesKey("cached_snapshot")

        private val json = Json {
            ignoreUnknownKeys = true
            allowSpecialFloatingPointValues = true
        }

        @Volatile
        private var INSTANCE: PhonePortfolioRepository? = null

        fun getInstance(context: Context): PhonePortfolioRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PhonePortfolioRepository(
                    context.applicationContext,
                    context.applicationContext.phonePortfolioDataStore
                ).also {
                    INSTANCE = it
                }
            }
        }
    }

    val settingsFlow: Flow<PortfolioSettings> = dataStore.data.map { prefs ->
        PortfolioSettings(
            baseCurrency = prefs[KEY_BASE_CURRENCY] ?: "USD",
            colorConvention = prefs[KEY_COLOR_CONVENTION] ?: WearSyncConstants.COLOR_CONVENTION_TW,
            preferredMetric = prefs[KEY_PREFERRED_METRIC] ?: WearSyncConstants.METRIC_TOTAL
        )
    }

    suspend fun getSettings(): PortfolioSettings {
        return settingsFlow.first()
    }

    suspend fun updateSettings(baseCurrency: String, colorConvention: String, preferredMetric: String) {
        dataStore.edit { prefs ->
            prefs[KEY_BASE_CURRENCY] = baseCurrency
            prefs[KEY_COLOR_CONVENTION] = colorConvention
            prefs[KEY_PREFERRED_METRIC] = preferredMetric
        }
    }

    val snapshotFlow: Flow<PortfolioSnapshotDto?> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_CACHED_SNAPSHOT] ?: return@map null
        try {
            json.decodeFromString<PortfolioSnapshotDto>(raw)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveSnapshot(snapshot: PortfolioSnapshotDto) {
        dataStore.edit { prefs ->
            prefs[KEY_CACHED_SNAPSHOT] = json.encodeToString(snapshot)
        }
    }

    fun triggerImmediateSync() {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val syncRequest = OneTimeWorkRequestBuilder<PortfolioSyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueue(syncRequest)
        } catch (_: Exception) {
        }
    }
}
