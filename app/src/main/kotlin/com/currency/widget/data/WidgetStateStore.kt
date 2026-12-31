package com.currency.widget.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.currency.widget.domain.AmountExpressionEvaluator
import com.currency.widget.domain.CurrencyCatalog
import com.currency.widget.domain.CurrencyFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.widgetStateDataStore: DataStore<Preferences> by preferencesDataStore(name = "widget_state")

enum class ActiveSide {
    LEFT,
    RIGHT,
}

data class PairState(
    val fromCode: String,
    val toCode: String,
    val rawAmount: String,
    val activeSide: ActiveSide = ActiveSide.LEFT,
)

data class ActiveWidgetEntry(
    val widgetId: Int,
    val pair: PairState,
)

data class FavoritePair(
    val fromCode: String,
    val toCode: String,
)

data class AppConverterState(
    val currencies: List<String>,
    val activeCurrencyCode: String,
    val rawInput: String,
    val favoritePairs: List<FavoritePair>,
    val fxMarkupPercent: Double = 0.0,
    val recentCurrencies: List<String> = emptyList(),
)

class WidgetStateStore private constructor(private val appContext: Context) {

    fun observeWidgetState(widgetId: Int): Flow<PairState> =
        observeByPrefix(prefixForWidget(widgetId))

    suspend fun getWidgetState(widgetId: Int): PairState =
        observeWidgetState(widgetId).first()

    fun observeActiveWidgets(widgetIds: List<Int>): Flow<List<ActiveWidgetEntry>> =
        appContext.widgetStateDataStore.data
            .map { prefs ->
                widgetIds.map { id ->
                    ActiveWidgetEntry(
                        widgetId = id,
                        pair = readPair(prefs, prefixForWidget(id)),
                    )
                }
            }
            .distinctUntilChanged()

    fun observeAppState(): Flow<PairState> =
        observeByPrefix(APP_PREFIX)

    suspend fun getAppState(): PairState =
        observeAppState().first()

    fun observeAppConverterState(): Flow<AppConverterState> =
        appContext.widgetStateDataStore.data
            .map { prefs -> readAppConverterState(prefs) }
            .distinctUntilChanged()

    fun observeRecentCurrencies(): Flow<List<String>> =
        appContext.widgetStateDataStore.data
            .map { prefs -> readRecentCurrencies(prefs) }
            .distinctUntilChanged()

    suspend fun setAmount(
        widgetId: Int?,
        rawAmount: String,
        activeSide: ActiveSide? = null,
    ) {
        val prefix = prefixFor(widgetId)
        val sanitized = CurrencyFormatter.sanitizeAmountInput(rawAmount)
        appContext.widgetStateDataStore.edit { prefs ->
            prefs[amountKey(prefix)] = sanitized
            if (activeSide != null) {
                prefs[sideKey(prefix)] = activeSide.name
            }
        }
    }

    suspend fun setFromCurrency(widgetId: Int?, code: String) {
        val prefix = prefixFor(widgetId)
        val normalized = code.trim().uppercase(Locale.US)
        appContext.widgetStateDataStore.edit { prefs ->
            val current = readPair(prefs, prefix)
            if (normalized == current.toCode) {
                prefs[fromKey(prefix)] = current.toCode
                prefs[toKey(prefix)] = current.fromCode
                prefs[sideKey(prefix)] = flipSide(current.activeSide).name
            } else {
                prefs[fromKey(prefix)] = normalized
                prefs[toKey(prefix)] = current.toCode
            }
            if (!prefs.contains(amountKey(prefix))) {
                prefs[amountKey(prefix)] = current.rawAmount
            }
            recordRecentInPrefs(prefs, normalized)
        }
    }

    suspend fun setToCurrency(widgetId: Int?, code: String) {
        val prefix = prefixFor(widgetId)
        val normalized = code.trim().uppercase(Locale.US)
        appContext.widgetStateDataStore.edit { prefs ->
            val current = readPair(prefs, prefix)
            if (normalized == current.fromCode) {
                prefs[fromKey(prefix)] = current.toCode
                prefs[toKey(prefix)] = current.fromCode
                prefs[sideKey(prefix)] = flipSide(current.activeSide).name
            } else {
                prefs[fromKey(prefix)] = current.fromCode
                prefs[toKey(prefix)] = normalized
            }
            if (!prefs.contains(amountKey(prefix))) {
                prefs[amountKey(prefix)] = current.rawAmount
            }
            recordRecentInPrefs(prefs, normalized)
        }
    }

    suspend fun swap(widgetId: Int?) {
        val prefix = prefixFor(widgetId)
        appContext.widgetStateDataStore.edit { prefs ->
            val current = readPair(prefs, prefix)
            prefs[fromKey(prefix)] = current.toCode
            prefs[toKey(prefix)] = current.fromCode
            if (!prefs.contains(amountKey(prefix))) {
                prefs[amountKey(prefix)] = current.rawAmount
            }
        }
    }

    suspend fun deleteWidget(widgetId: Int) {
        val prefix = prefixForWidget(widgetId)
        appContext.widgetStateDataStore.edit { prefs ->
            prefs.remove(fromKey(prefix))
            prefs.remove(toKey(prefix))
            prefs.remove(amountKey(prefix))
            prefs.remove(sideKey(prefix))
        }
    }

    // ---- Companion App extended state ----

    suspend fun setAppInput(currencyCode: String, rawInput: String) {
        val normalizedCode = currencyCode.trim().uppercase(Locale.US)
        val sanitized = AmountExpressionEvaluator.sanitizeExpressionInput(rawInput)
        appContext.widgetStateDataStore.edit { prefs ->
            val current = readAppConverterState(prefs)
            if (normalizedCode in current.currencies) {
                prefs[APP_ACTIVE_CODE_KEY] = normalizedCode
            }
            prefs[APP_RAW_INPUT_KEY] = sanitized
        }
    }

    suspend fun replaceAppCurrency(index: Int, newCode: String) {
        val normalized = newCode.trim().uppercase(Locale.US)
        appContext.widgetStateDataStore.edit { prefs ->
            val current = readAppConverterState(prefs)
            if (index !in current.currencies.indices) return@edit
            val list = current.currencies.toMutableList()
            val oldCode = list[index]
            val existingIdx = list.indexOf(normalized)
            if (existingIdx != -1 && existingIdx != index) {
                // Swap slots if already present
                list[existingIdx] = oldCode
                list[index] = normalized
            } else {
                list[index] = normalized
                if (current.activeCurrencyCode == oldCode) {
                    prefs[APP_ACTIVE_CODE_KEY] = normalized
                }
            }
            writeAppCurrencies(prefs, list)
            recordRecentInPrefs(prefs, normalized)
        }
    }

    suspend fun addAppCurrency(code: String) {
        val normalized = code.trim().uppercase(Locale.US)
        appContext.widgetStateDataStore.edit { prefs ->
            val current = readAppConverterState(prefs)
            if (current.currencies.size >= MAX_APP_CURRENCIES) return@edit
            if (normalized in current.currencies) return@edit
            val next = current.currencies + normalized
            writeAppCurrencies(prefs, next)
            recordRecentInPrefs(prefs, normalized)
        }
    }

    suspend fun removeAppCurrency(index: Int) {
        appContext.widgetStateDataStore.edit { prefs ->
            val current = readAppConverterState(prefs)
            if (current.currencies.size <= 2 || index !in current.currencies.indices) return@edit
            val removed = current.currencies[index]
            val next = current.currencies.filterIndexed { i, _ -> i != index }
            writeAppCurrencies(prefs, next)
            if (current.activeCurrencyCode == removed) {
                prefs[APP_ACTIVE_CODE_KEY] = next.first()
            }
        }
    }

    suspend fun swapAppTopTwo(pendingRawInput: String? = null) {
        appContext.widgetStateDataStore.edit { prefs ->
            val current = readAppConverterState(prefs)
            if (current.currencies.size < 2) return@edit
            if (pendingRawInput != null) {
                prefs[APP_RAW_INPUT_KEY] = AmountExpressionEvaluator.sanitizeExpressionInput(pendingRawInput)
            }
            val first = current.currencies[0]
            val second = current.currencies[1]
            val swapped = listOf(second, first) + current.currencies.drop(2)
            writeAppCurrencies(prefs, swapped)
            // Keep the active currency anchored on the same slot position (e.g. top slot flips USD -> EUR with same number)
            if (current.activeCurrencyCode == first) {
                prefs[APP_ACTIVE_CODE_KEY] = second
            } else if (current.activeCurrencyCode == second) {
                prefs[APP_ACTIVE_CODE_KEY] = first
            }
        }
    }

    suspend fun applyFavoritePair(fromCode: String, toCode: String) {
        val from = fromCode.trim().uppercase(Locale.US)
        val to = toCode.trim().uppercase(Locale.US)
        if (from == to) return
        appContext.widgetStateDataStore.edit { prefs ->
            val current = readAppConverterState(prefs)
            val extras = current.currencies.drop(2).filter { it != from && it != to }
            val next = listOf(from, to) + extras
            writeAppCurrencies(prefs, next)
            prefs[APP_ACTIVE_CODE_KEY] = from
        }
    }

    suspend fun toggleFavoritePair(fromCode: String, toCode: String) {
        val from = fromCode.trim().uppercase(Locale.US)
        val to = toCode.trim().uppercase(Locale.US)
        if (from == to) return
        appContext.widgetStateDataStore.edit { prefs ->
            val current = readAppConverterState(prefs).favoritePairs
            val matchIndex = current.indexOfFirst {
                (it.fromCode == from && it.toCode == to) ||
                    (it.fromCode == to && it.toCode == from)
            }
            val next = if (matchIndex != -1) {
                current.filterIndexed { i, _ -> i != matchIndex }
            } else {
                (listOf(FavoritePair(from, to)) + current).take(MAX_FAVORITE_PAIRS)
            }
            prefs[APP_FAVORITES_KEY] = serializeFavorites(next)
        }
    }

    suspend fun setAppFxMarkup(percent: Double) {
        val clamped = percent.coerceIn(0.0, 20.0)
        appContext.widgetStateDataStore.edit { prefs ->
            prefs[APP_FX_MARKUP_KEY] = clamped
        }
    }

    private fun observeByPrefix(prefix: String): Flow<PairState> =
        appContext.widgetStateDataStore.data
            .map { prefs -> readPair(prefs, prefix) }
            .distinctUntilChanged()

    private fun readPair(prefs: Preferences, prefix: String): PairState {
        val (defaultFrom, defaultTo) = CurrencyCatalog.defaultPairForLocale()
        val from = prefs[fromKey(prefix)] ?: defaultFrom
        val to = prefs[toKey(prefix)] ?: defaultTo
        val amount = prefs[amountKey(prefix)] ?: DEFAULT_AMOUNT
        val side = when (prefs[sideKey(prefix)]) {
            ActiveSide.RIGHT.name -> ActiveSide.RIGHT
            else -> ActiveSide.LEFT
        }
        return PairState(
            fromCode = from,
            toCode = to,
            rawAmount = amount,
            activeSide = side,
        )
    }

    private fun readAppConverterState(prefs: Preferences): AppConverterState {
        val (defaultFrom, defaultTo) = CurrencyCatalog.defaultPairForLocale()
        val rawCurrencies = prefs[APP_CURRENCIES_KEY]
        val currencies = if (!rawCurrencies.isNullOrBlank()) {
            rawCurrencies.split(',')
                .map { it.trim().uppercase(Locale.US) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(MAX_APP_CURRENCIES)
                .let { if (it.size >= 2) it else listOf(defaultFrom, defaultTo) }
        } else {
            val from = prefs[fromKey(APP_PREFIX)] ?: defaultFrom
            val to = prefs[toKey(APP_PREFIX)] ?: defaultTo
            if (from == to) listOf(defaultFrom, defaultTo) else listOf(from, to)
        }

        val activeCode = prefs[APP_ACTIVE_CODE_KEY]
            ?.takeIf { it in currencies }
            ?: currencies.first()

        val rawInput = prefs[APP_RAW_INPUT_KEY]
            ?: prefs[amountKey(APP_PREFIX)]
            ?: DEFAULT_AMOUNT

        val favorites = if (prefs.contains(APP_FAVORITES_KEY)) {
            parseFavorites(prefs[APP_FAVORITES_KEY].orEmpty())
        } else {
            defaultFavoritePairs(defaultFrom, defaultTo)
        }

        val fxMarkup = prefs[APP_FX_MARKUP_KEY] ?: 0.0
        val recents = readRecentCurrencies(prefs)

        return AppConverterState(
            currencies = currencies,
            activeCurrencyCode = activeCode,
            rawInput = rawInput,
            favoritePairs = favorites,
            fxMarkupPercent = fxMarkup,
            recentCurrencies = recents,
        )
    }

    private fun readRecentCurrencies(prefs: Preferences): List<String> {
        val raw = prefs[APP_RECENT_CURRENCIES_KEY].orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(',')
            .map { it.trim().uppercase(Locale.US) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_RECENT_CURRENCIES)
    }

    private fun recordRecentInPrefs(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        code: String,
    ) {
        if (code.isBlank()) return
        val existing = readRecentCurrencies(prefs)
        val updated = (listOf(code) + existing.filterNot { it == code }).take(MAX_RECENT_CURRENCIES)
        prefs[APP_RECENT_CURRENCIES_KEY] = updated.joinToString(",")
    }

    private fun writeAppCurrencies(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        list: List<String>,
    ) {
        prefs[APP_CURRENCIES_KEY] = list.joinToString(",")
        if (list.size >= 2) {
            prefs[fromKey(APP_PREFIX)] = list[0]
            prefs[toKey(APP_PREFIX)] = list[1]
        }
    }

    private fun defaultFavoritePairs(defaultFrom: String, defaultTo: String): List<FavoritePair> {
        val candidates = listOf(
            FavoritePair(defaultFrom, defaultTo),
            FavoritePair("USD", "EUR"),
            FavoritePair("USD", "JPY"),
            FavoritePair("USD", "GBP"),
        )
        val seen = mutableSetOf<Set<String>>()
        return candidates.filter { pair ->
            pair.fromCode != pair.toCode && seen.add(setOf(pair.fromCode, pair.toCode))
        }.take(4)
    }

    private fun serializeFavorites(list: List<FavoritePair>): String =
        list.joinToString(",") { "${it.fromCode}:${it.toCode}" }

    private fun parseFavorites(raw: String): List<FavoritePair> {
        if (raw.isBlank()) return emptyList()
        return raw.split(',').mapNotNull { entry ->
            val parts = entry.split(':')
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                FavoritePair(parts[0].trim().uppercase(Locale.US), parts[1].trim().uppercase(Locale.US))
            } else {
                null
            }
        }
    }

    private fun flipSide(side: ActiveSide): ActiveSide =
        if (side == ActiveSide.LEFT) ActiveSide.RIGHT else ActiveSide.LEFT

    private fun prefixFor(widgetId: Int?): String =
        if (widgetId == null || widgetId <= 0) APP_PREFIX else prefixForWidget(widgetId)

    private fun prefixForWidget(widgetId: Int): String = "w_${widgetId}_"

    private fun fromKey(prefix: String) = stringPreferencesKey("${prefix}from")
    private fun toKey(prefix: String) = stringPreferencesKey("${prefix}to")
    private fun amountKey(prefix: String) = stringPreferencesKey("${prefix}amt")
    private fun sideKey(prefix: String) = stringPreferencesKey("${prefix}side")

    companion object {
        private const val APP_PREFIX = "app_"
        private const val DEFAULT_AMOUNT = "100"
        const val MAX_APP_CURRENCIES = 6
        private const val MAX_FAVORITE_PAIRS = 8
        private const val MAX_RECENT_CURRENCIES = 4

        private val APP_CURRENCIES_KEY = stringPreferencesKey("app_currencies")
        private val APP_ACTIVE_CODE_KEY = stringPreferencesKey("app_active_code")
        private val APP_RAW_INPUT_KEY = stringPreferencesKey("app_raw_input")
        private val APP_FAVORITES_KEY = stringPreferencesKey("app_favorites")
        private val APP_FX_MARKUP_KEY = doublePreferencesKey("app_fx_markup")
        private val APP_RECENT_CURRENCIES_KEY = stringPreferencesKey("app_recent_currencies")

        @Volatile
        private var instance: WidgetStateStore? = null

        fun getInstance(context: Context): WidgetStateStore {
            return instance ?: synchronized(this) {
                instance ?: WidgetStateStore(context.applicationContext).also { instance = it }
            }
        }
    }
}
