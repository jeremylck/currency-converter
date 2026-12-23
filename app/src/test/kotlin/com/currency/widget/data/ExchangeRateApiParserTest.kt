package com.currency.widget.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExchangeRateApiParserTest {

    @Test
    fun parseOpenErApi_parsesValidPayloadAndFiltersUnknownKeys() {
        val payload = """
            {
              "result": "success",
              "base_code": "USD",
              "rates": {
                "USD": 1,
                "EUR": 0.921,
                "JPY": 153.8,
                "SGD": 1.342,
                "BTC": 0.000011,
                "INVALID": -5
              }
            }
        """.trimIndent()

        val parsed = ExchangeRateApi.parseOpenErApi(payload, nowMillis = 123456L)
        assertEquals("open.er-api.com", parsed.sourceName)
        assertEquals(123456L, parsed.updatedAtMillis)
        assertEquals(1.0, parsed.rates["USD"]!!, 0.0001)
        assertEquals(0.921, parsed.rates["EUR"]!!, 0.0001)
        assertEquals(153.8, parsed.rates["JPY"]!!, 0.0001)
        assertFalse(parsed.rates.containsKey("BTC"))
        assertFalse(parsed.rates.containsKey("INVALID"))
    }

    @Test(expected = IllegalStateException::class)
    fun parseOpenErApi_throwsOnErrorResult() {
        val payload = """{"result": "error", "error-type": "unsupported-code"}"""
        ExchangeRateApi.parseOpenErApi(payload, nowMillis = 100L)
    }

    @Test
    fun parseFawazApi_uppercasesFiatCodesAndFiltersCrypto() {
        val payload = """
            {
              "date": "2026-12-09",
              "usd": {
                "eur": 0.919,
                "twd": 32.45,
                "myr": 4.42,
                "btc": 0.00001,
                "eth": 0.0003
              }
            }
        """.trimIndent()

        val parsed = ExchangeRateApi.parseFawazApi(payload, nowMillis = 999L)
        assertEquals("currency-api", parsed.sourceName)
        assertEquals(1.0, parsed.rates["USD"]!!, 0.0001)
        assertEquals(0.919, parsed.rates["EUR"]!!, 0.0001)
        assertEquals(32.45, parsed.rates["TWD"]!!, 0.0001)
        assertEquals(4.42, parsed.rates["MYR"]!!, 0.0001)
        assertTrue(parsed.rates.containsKey("MYR"))
        assertFalse(parsed.rates.containsKey("BTC"))
        assertFalse(parsed.rates.containsKey("ETH"))
    }

    @Test
    fun readBoundedUtf8_readsValidPayloadWithinLimit() {
        val text = """{"result":"success","rates":{"USD":1}}"""
        val result = ExchangeRateApi.readBoundedUtf8(text.byteInputStream(), maxBytes = 1024)
        assertEquals(text, result)
    }

    @Test(expected = IllegalStateException::class)
    fun readBoundedUtf8_throwsWhenPayloadExceedsCap() {
        val oversized = ByteArray(2048) { 'a'.code.toByte() }
        ExchangeRateApi.readBoundedUtf8(oversized.inputStream(), maxBytes = 512)
    }
}
