package com.currency.widget.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class CurrencyFormatterTest {

    @Test
    fun sanitizeAmountInput_handlesDotsZerosAndInvalidChars() {
        assertEquals("", CurrencyFormatter.sanitizeAmountInput(""))
        assertEquals("0.", CurrencyFormatter.sanitizeAmountInput("."))
        assertEquals("0.5", CurrencyFormatter.sanitizeAmountInput(".5"))
        assertEquals("0.5", CurrencyFormatter.sanitizeAmountInput(",5"))
        assertEquals("5", CurrencyFormatter.sanitizeAmountInput("005"))
        assertEquals("0", CurrencyFormatter.sanitizeAmountInput("000"))
        assertEquals("0.05", CurrencyFormatter.sanitizeAmountInput("00.05"))
        assertEquals("123.45", CurrencyFormatter.sanitizeAmountInput("12a3.4.5"))
        assertEquals("1.123456", CurrencyFormatter.sanitizeAmountInput("1.123456789"))
    }

    @Test
    fun formatConverted_formatsStandardAndZeroDecimalCurrencies() {
        val usd = CurrencyCatalog.find("USD")
        val jpy = CurrencyCatalog.find("JPY")
        val krw = CurrencyCatalog.find("KRW")

        assertEquals("$0.00", CurrencyFormatter.formatConverted(BigDecimal.ZERO, usd))
        assertEquals("$1,234.56", CurrencyFormatter.formatConverted(BigDecimal("1234.564"), usd))
        assertEquals("¥0", CurrencyFormatter.formatConverted(BigDecimal.ZERO, jpy))
        assertEquals("¥15,420", CurrencyFormatter.formatConverted(BigDecimal("15420.4"), jpy))
        assertEquals("₩1,395,000", CurrencyFormatter.formatConverted(BigDecimal("1395000"), krw))
    }

    @Test
    fun formatConverted_preservesPrecisionForTinyValues() {
        val usd = CurrencyCatalog.find("USD")
        assertEquals("$0.000039", CurrencyFormatter.formatConverted(BigDecimal("0.000039"), usd))
        assertEquals("$0.0012", CurrencyFormatter.formatConverted(BigDecimal("0.0012"), usd))
    }

    @Test
    fun formatConverted_compactFormatsMillionsAndBillions() {
        val usd = CurrencyCatalog.find("USD")
        val jpy = CurrencyCatalog.find("JPY")

        assertEquals("$1.54M", CurrencyFormatter.formatConverted(BigDecimal("1540000"), usd, compact = true))
        assertEquals("¥2.3B", CurrencyFormatter.formatConverted(BigDecimal("2300000000"), jpy, compact = true))
        assertEquals("$999,999.00", CurrencyFormatter.formatConverted(BigDecimal("999999"), usd, compact = true))
    }

    @Test
    fun formatWithHighCompactThreshold_keepsMillionsExactAndAbbreviatesAboveThreshold() {
        val jpy = CurrencyCatalog.find("JPY")
        val threshold100M = BigDecimal("100000000")

        assertEquals(
            "¥1,000,000",
            CurrencyFormatter.formatConverted(
                BigDecimal("1000000"),
                jpy,
                compact = true,
                compactThreshold = threshold100M,
            ),
        )
        assertEquals(
            "¥1,000,000",
            CurrencyFormatter.formatInputForWidget(
                "1000000",
                jpy,
                compact = true,
                compactThreshold = threshold100M,
            ),
        )
        assertEquals(
            "¥150M",
            CurrencyFormatter.formatConverted(
                BigDecimal("150000000"),
                jpy,
                compact = true,
                compactThreshold = threshold100M,
            ),
        )
    }

    @Test
    fun adaptiveFontSp_scalesDownAndClampsAtMinimum() {
        assertEquals(
            16f,
            CurrencyFormatter.adaptiveFontSp(
                textLength = 6,
                maxSp = 16f,
                minSp = 10f,
                shrinkStartChars = 6,
            ),
            0.01f,
        )
        // "¥1,000,000" is 10 chars -> 4 extra chars -> 2 steps of 2sp -> 12sp
        assertEquals(
            12f,
            CurrencyFormatter.adaptiveFontSp(
                textLength = "¥1,000,000".length,
                maxSp = 16f,
                minSp = 10f,
                shrinkStartChars = 6,
            ),
            0.01f,
        )
        // Clamped at minSp for very long values
        assertEquals(
            10f,
            CurrencyFormatter.adaptiveFontSp(
                textLength = 20,
                maxSp = 16f,
                minSp = 10f,
                shrinkStartChars = 6,
            ),
            0.01f,
        )
    }

    @Test
    fun fitFontSp_scalesToAvailableWidthAndRespectsFontScale() {
        val shortSize = CurrencyFormatter.fitFontSp(
            text = "$100",
            availableWidthDp = 90f,
            maxSp = 22f,
            minSp = 9.5f,
            fontScale = 1f,
        )
        assertEquals(22f, shortSize, 0.01f)

        val millionNormal = CurrencyFormatter.fitFontSp(
            text = "¥1,000,000",
            availableWidthDp = 90f,
            maxSp = 22f,
            minSp = 9.5f,
            fontScale = 1f,
        )
        // 8 full chars + 2 commas -> 8.76 units -> 90 / (8.76 * 0.70) ~= 14.68sp
        org.junit.Assert.assertTrue("Expected < 16sp, was $millionNormal", millionNormal < 16f)
        org.junit.Assert.assertTrue("Expected >= 12sp, was $millionNormal", millionNormal >= 12f)

        val millionLargeScale = CurrencyFormatter.fitFontSp(
            text = "¥1,000,000",
            availableWidthDp = 90f,
            maxSp = 22f,
            minSp = 9.5f,
            fontScale = 1.2f,
        )
        org.junit.Assert.assertTrue(
            "Larger system fontScale should yield smaller sp ($millionLargeScale < $millionNormal)",
            millionLargeScale < millionNormal,
        )

        val extremeClamped = CurrencyFormatter.fitFontSp(
            text = "¥999,999,999,999",
            availableWidthDp = 60f,
            maxSp = 22f,
            minSp = 9.5f,
            fontScale = 1f,
        )
        assertEquals(9.5f, extremeClamped, 0.01f)
    }

    @Test
    fun formatRelativeTime_handlesOfflineAndTimeRanges() {
        val now = 1_700_000_000_000L
        assertEquals("Offline · Tap to refresh", CurrencyFormatter.formatRelativeTime(0L, now, isFallback = true))
        assertEquals("Offline", CurrencyFormatter.formatRelativeTime(0L, now, isFallback = true, short = true))
        assertEquals("Updated just now", CurrencyFormatter.formatRelativeTime(now - 20_000L, now))
        assertEquals("Now", CurrencyFormatter.formatRelativeTime(now - 20_000L, now, short = true))
        assertEquals("Updated 15m ago", CurrencyFormatter.formatRelativeTime(now - 15 * 60_000L, now))
        assertEquals("15m", CurrencyFormatter.formatRelativeTime(now - 15 * 60_000L, now, short = true))
        assertEquals("Updated 3h ago", CurrencyFormatter.formatRelativeTime(now - 3 * 3_600_000L, now))
        assertEquals("3h", CurrencyFormatter.formatRelativeTime(now - 3 * 3_600_000L, now, short = true))
        assertEquals("Updated 2d ago", CurrencyFormatter.formatRelativeTime(now - 48 * 3_600_000L, now))
    }

    @Test
    fun formatSyncTime_formatsSameDayPriorDayAndOfflineDeterministically() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        // 2026-12-09T14:30:00Z
        val sameDaySync = 1_796_826_600_000L
        val sameDayNow = sameDaySync + 3_600_000L
        // 2026-12-08T09:15:00Z
        val priorDaySync = sameDaySync - (29 * 3_600_000L + 15 * 60_000L)

        assertEquals("Offline · Tap to refresh", CurrencyFormatter.formatSyncTime(0L, sameDayNow, isFallback = true, timeZone = utc))
        assertEquals("Offline", CurrencyFormatter.formatSyncTime(0L, sameDayNow, isFallback = true, short = true, timeZone = utc))
        assertEquals("Synced 14:30", CurrencyFormatter.formatSyncTime(sameDaySync, sameDayNow, timeZone = utc))
        assertEquals("14:30", CurrencyFormatter.formatSyncTime(sameDaySync, sameDayNow, short = true, timeZone = utc))
        assertEquals("Synced Dec 8, 09:15", CurrencyFormatter.formatSyncTime(priorDaySync, sameDayNow, timeZone = utc))
        assertEquals("Dec 8", CurrencyFormatter.formatSyncTime(priorDaySync, sameDayNow, short = true, timeZone = utc))
    }
}
