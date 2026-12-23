package com.currency.widget.data

import com.currency.widget.domain.CurrencyCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale

data class FetchedRates(
    val rates: Map<String, Double>,
    val updatedAtMillis: Long,
    val sourceName: String,
)

object ExchangeRateApi {
    private const val PRIMARY_URL = "https://open.er-api.com/v6/latest/USD"
    private const val FALLBACK_URL_1 =
        "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.json"
    private const val FALLBACK_URL_2 =
        "https://latest.currency-api.pages.dev/v1/currencies/usd.json"

    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 8_000
    internal const val MAX_RESPONSE_BYTES = 512 * 1024 // 512 KB cap protects against captive portals

    suspend fun fetchLatestRates(): Result<FetchedRates> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        var lastError: Throwable? = null

        val attempts: List<Pair<String, (String) -> FetchedRates>> = listOf(
            PRIMARY_URL to { body -> parseOpenErApi(body, now) },
            FALLBACK_URL_1 to { body -> parseFawazApi(body, now) },
            FALLBACK_URL_2 to { body -> parseFawazApi(body, now) },
        )

        for ((url, parser) in attempts) {
            try {
                val body = httpGet(url)
                val parsed = parser(body)
                if (parsed.rates.size >= 10) {
                    return@withContext Result.success(parsed)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                lastError = e
            }
        }

        Result.failure(lastError ?: IllegalStateException("Unable to fetch exchange rates"))
    }

    internal fun parseOpenErApi(json: String, nowMillis: Long): FetchedRates {
        val root = JSONObject(json)
        val status = root.optString("result", "")
        if (!status.equals("success", ignoreCase = true)) {
            throw IllegalStateException("open.er-api returned non-success result: $status")
        }
        val ratesObj = root.getJSONObject("rates")
        val map = extractSupportedRates(ratesObj)
        return FetchedRates(
            rates = map,
            updatedAtMillis = nowMillis,
            sourceName = "open.er-api.com",
        )
    }

    internal fun parseFawazApi(json: String, nowMillis: Long): FetchedRates {
        val root = JSONObject(json)
        val ratesObj = root.getJSONObject("usd")
        val map = extractSupportedRates(ratesObj)
        return FetchedRates(
            rates = map,
            updatedAtMillis = nowMillis,
            sourceName = "currency-api",
        )
    }

    internal fun readBoundedUtf8(stream: InputStream, maxBytes: Int = MAX_RESPONSE_BYTES): String {
        val buffer = ByteArray(8 * 1024)
        val out = ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IllegalStateException("Response exceeded $maxBytes bytes limit")
            }
            out.write(buffer, 0, read)
        }
        return out.toString(StandardCharsets.UTF_8.name())
    }

    private fun extractSupportedRates(obj: JSONObject): Map<String, Double> {
        val supported = CurrencyCatalog.supportedCodes
        val result = LinkedHashMap<String, Double>(supported.size)
        val keys = obj.keys()
        while (keys.hasNext()) {
            val rawKey = keys.next()
            val code = rawKey.trim().uppercase(Locale.US)
            if (code !in supported) continue
            val value = obj.optDouble(rawKey, Double.NaN)
            if (!value.isNaN() && !value.isInfinite() && value > 0.0) {
                result[code] = value
            }
        }
        result["USD"] = 1.0
        return result
    }

    private fun httpGet(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "CurrencyWidgetAndroid/1.3")
        }
        return try {
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                throw IllegalStateException("HTTP $statusCode from $urlString")
            }
            if (!connection.url.protocol.equals("https", ignoreCase = true)) {
                throw IllegalStateException("Refusing non-HTTPS response from ${connection.url}")
            }
            connection.inputStream.use { input -> readBoundedUtf8(input) }
        } finally {
            connection.disconnect()
        }
    }
}
