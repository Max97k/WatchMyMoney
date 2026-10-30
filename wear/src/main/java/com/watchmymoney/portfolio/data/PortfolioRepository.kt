package com.watchmymoney.portfolio.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.model.WearSyncConstants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.portfolioDataStore: DataStore<Preferences> by preferencesDataStore(name = "portfolio_cache")

class PortfolioRepository(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        private val KEY_SNAPSHOT = stringPreferencesKey(WearSyncConstants.PREFS_KEY_SNAPSHOT)
        private val json = Json {
            ignoreUnknownKeys = true
            allowSpecialFloatingPointValues = true
        }

        @Volatile
        private var INSTANCE: PortfolioRepository? = null

        fun getInstance(context: Context): PortfolioRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PortfolioRepository(context.applicationContext.portfolioDataStore).also {
                    INSTANCE = it
                }
            }
        }

        fun formatRelativeTime(snapshotTimestampMillis: Long, currentMillis: Long = System.currentTimeMillis()): String {
            val diffMillis = (currentMillis - snapshotTimestampMillis).coerceAtLeast(0L)
            val minutes = diffMillis / (60 * 1000)
            val hours = diffMillis / (60 * 60 * 1000)
            val days = diffMillis / (24 * 60 * 60 * 1000)

            return when {
                minutes < 1 -> "Just now"
                hours < 1 -> "${minutes}m ago"
                days < 1 -> "${hours}h ago"
                else -> "${days}d ago"
            }
        }
    }

    val snapshotFlow: Flow<PortfolioSnapshotDto?> = dataStore.data
        .map { preferences ->
            val jsonString = preferences[KEY_SNAPSHOT] ?: return@map null
            try {
                json.decodeFromString<PortfolioSnapshotDto>(jsonString)
            } catch (e: Exception) {
                null
            }
        }

    suspend fun getSnapshot(): PortfolioSnapshotDto? {
        return snapshotFlow.firstOrNull()
    }

    suspend fun saveSnapshot(snapshot: PortfolioSnapshotDto) {
        val jsonString = json.encodeToString(PortfolioSnapshotDto.serializer(), snapshot)
        saveSnapshotJson(jsonString)
    }

    suspend fun saveSnapshotJson(jsonString: String) {
        dataStore.edit { preferences ->
            preferences[KEY_SNAPSHOT] = jsonString
        }
    }

    suspend fun clear() {
        dataStore.edit { preferences ->
            preferences.remove(KEY_SNAPSHOT)
        }
    }

    fun formatRelativeTime(snapshotTimestampMillis: Long, currentMillis: Long = System.currentTimeMillis()): String {
        return Companion.formatRelativeTime(snapshotTimestampMillis, currentMillis)
    }
}
