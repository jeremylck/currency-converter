package com.currency.widget.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class ConversionLogicTest {

    private val sampleRates = mapOf(
        "USD" to 1.0,
        "EUR" to 0.92,
        "JPY" to 154.2,
        "SGD" to 1.34,
        "BAD" to 0.0,
    )

    @Test
    fun convert_usdToEurAndCrossRate() {
        val usdToEur = CurrencyFormatter.convert(BigDecimal("100"), "USD", "EUR", sampleRates)
        assertNotNull(usdToEur)
        assertEquals(0, BigDecimal("92.0").compareTo(usdToEur))

        // 100 EUR -> JPY = 100 * (154.2 / 0.92) = 16760.8695...
        val eurToJpy = CurrencyFormatter.convert(BigDecimal("100"), "EUR", "JPY", sampleRates)
        assertNotNull(eurToJpy)
        val formatted = CurrencyFormatter.formatConverted(eurToJpy!!, CurrencyCatalog.find("JPY"))
        assertEquals("¥16,761", formatted)
    }

    @Test
    fun convert_sameCurrencyReturnsIdentityEvenWithoutRates() {
        val result = CurrencyFormatter.convert(BigDecimal("42.5"), "XYZ", "XYZ", emptyMap())
        assertEquals(BigDecimal("42.5"), result)
    }

    @Test
    fun convert_returnsNullOnMissingOrInvalidRate() {
        assertNull(CurrencyFormatter.convert(BigDecimal("10"), "USD", "MISSING", sampleRates))
        assertNull(CurrencyFormatter.convert(BigDecimal("10"), "USD", "BAD", sampleRates))
    }

    @Test
    fun formatUnitRate_producesReadableLabel() {
        val rateText = CurrencyFormatter.formatUnitRate("USD", "JPY", sampleRates)
        assertEquals("1 USD = 154 JPY", rateText)

        val usdToEur = CurrencyFormatter.formatUnitRate("USD", "EUR", sampleRates)
        assertEquals("1 USD = 0.92 EUR", usdToEur)
    }

    @Test
    fun convertWithMarkup_appliesFxFeeOnlyAcrossDifferentCurrencies() {
        val withFee = CurrencyFormatter.convertWithMarkup(
            amount = BigDecimal("100"),
            fromCode = "USD",
            toCode = "EUR",
            usdRates = sampleRates,
            markupPercent = 3.0,
        )
        assertNotNull(withFee)
        // 92 * 1.03 = 94.76
        assertEquals(0, BigDecimal("94.76").compareTo(withFee))

        val sameCurrency = CurrencyFormatter.convertWithMarkup(
            amount = BigDecimal("100"),
            fromCode = "USD",
            toCode = "USD",
            usdRates = sampleRates,
            markupPercent = 3.0,
        )
        assertEquals(0, BigDecimal("100").compareTo(sameCurrency))
    }

    @Test
    fun cheatSheetDenominations_scalesByCurrencyMagnitude() {
        val usdDenoms = CurrencyFormatter.cheatSheetDenominations(CurrencyCatalog.find("USD"), sampleRates)
        assertEquals(BigDecimal.ONE, usdDenoms.first())
        assertEquals(8, usdDenoms.size)

        val jpyDenoms = CurrencyFormatter.cheatSheetDenominations(CurrencyCatalog.find("JPY"), sampleRates)
        assertEquals(BigDecimal("100"), jpyDenoms.first())
        assertEquals(8, jpyDenoms.size)
    }

    @Test
    fun formatEditableNumber_stripsSymbolsAndCommas() {
        assertEquals("1234.56", CurrencyFormatter.formatEditableNumber(BigDecimal("1234.56"), CurrencyCatalog.find("USD")))
        assertEquals("15420", CurrencyFormatter.formatEditableNumber(BigDecimal("15420.4"), CurrencyCatalog.find("JPY")))
    }
}
