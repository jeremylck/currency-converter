package com.currency.widget.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

private val Context.ratesDataStore: DataStore<Preferences> by preferencesDataStore(name = "currency_rates")

data class RatesSnapshot(
    val rates: Map<String, Double>,
    val updatedAtMillis: Long,
    val sourceName: String,
    val isFallback: Boolean,
)

sealed interface RefreshOutcome {
    data class Updated(val snapshot: RatesSnapshot) : RefreshOutcome
    data class SkippedFresh(val snapshot: RatesSnapshot) : RefreshOutcome
    data class Failed(val reason: String, val snapshot: RatesSnapshot) : RefreshOutcome
}

class RatesRepository private constructor(private val appContext: Context) {
    private val refreshMutex = Mutex()

    @Volatile
    private var lastDecodedRawJson: String? = null

    @Volatile
    private var lastDecodedMap: Map<String, Double> = emptyMap()

    val snapshotFlow: Flow<RatesSnapshot> = appContext.ratesDataStore.data
        .map { prefs -> decodeSnapshot(prefs) }
        .distinctUntilChanged()

    suspend fun getSnapshot(): RatesSnapshot = snapshotFlow.first()

    suspend fun refresh(
        force: Boolean = false,
        maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS,
    ): RefreshOutcome = refreshMutex.withLock {
        val current = getSnapshot()
        val now = System.currentTimeMillis()
        val isFresh = !current.isFallback &&
            current.updatedAtMillis > 0L &&
            (now - current.updatedAtMillis) < maxAgeMillis

        if (!force && isFresh) {
            return@withLock RefreshOutcome.SkippedFresh(current)
        }

        val fetchedResult = ExchangeRateApi.fetchLatestRates()
        val fetched = fetchedResult.getOrNull()
        if (fetched != null) {
            val serialized = serializeRates(fetched.rates)
            appContext.ratesDataStore.edit { prefs ->
                prefs[KEY_RATES_JSON] = serialized
                prefs[KEY_UPDATED_AT] = fetched.updatedAtMillis
                prefs[KEY_SOURCE_NAME] = fetched.sourceName
            }
            val updatedSnapshot = RatesSnapshot(
                rates = fetched.rates,
                updatedAtMillis = fetched.updatedAtMillis,
                sourceName = fetched.sourceName,
                isFallback = false,
            )
            return@withLock RefreshOutcome.Updated(updatedSnapshot)
        }

        val errorMsg = fetchedResult.exceptionOrNull()?.message ?: "Network unavailable"
        RefreshOutcome.Failed(errorMsg, current)
    }

    private fun decodeSnapshot(prefs: Preferences): RatesSnapshot {
        val json = prefs[KEY_RATES_JSON]
        val updatedAt = prefs[KEY_UPDATED_AT] ?: 0L
        val source = prefs[KEY_SOURCE_NAME] ?: "Cached"
        if (json.isNullOrBlank() || updatedAt <= 0L) {
            return fallbackSnapshot()
        }
        val parsed = if (json == lastDecodedRawJson && lastDecodedMap.isNotEmpty()) {
            lastDecodedMap
        } else {
            deserializeRates(json).also { decoded ->
                if (decoded.isNotEmpty()) {
                    lastDecodedRawJson = json
                    lastDecodedMap = decoded
                }
            }
        }
        if (parsed.isEmpty()) {
            return fallbackSnapshot()
        }
        return RatesSnapshot(
            rates = parsed,
            updatedAtMillis = updatedAt,
            sourceName = source,
            isFallback = false,
        )
    }

    private fun fallbackSnapshot(): RatesSnapshot = RatesSnapshot(
        rates = BundledFallbackRates.usdRates,
        updatedAtMillis = 0L,
        sourceName = "Offline defaults",
        isFallback = true,
    )

    private fun serializeRates(rates: Map<String, Double>): String {
        val json = JSONObject()
        for ((code, value) in rates) {
            json.put(code, value)
        }
        return json.toString()
    }

    private fun deserializeRates(raw: String): Map<String, Double> {
        return runCatching {
            val obj = JSONObject(raw)
            val map = LinkedHashMap<String, Double>(obj.length())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.optDouble(key, Double.NaN)
                if (!value.isNaN() && !value.isInfinite() && value > 0.0) {
                    map[key] = value
                }
            }
            map["USD"] = 1.0
            map
        }.getOrElse { emptyMap() }
    }

    companion object {
        const val DEFAULT_MAX_AGE_MILLIS = 12L * 60L * 60L * 1000L

        private val KEY_RATES_JSON = stringPreferencesKey("rates_json")
        private val KEY_UPDATED_AT = longPreferencesKey("updated_at_millis")
        private val KEY_SOURCE_NAME = stringPreferencesKey("source_name")

        @Volatile
        private var instance: RatesRepository? = null

        fun getInstance(context: Context): RatesRepository {
            return instance ?: synchronized(this) {
                instance ?: RatesRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
