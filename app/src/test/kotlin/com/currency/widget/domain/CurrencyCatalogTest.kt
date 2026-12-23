package com.currency.widget.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class CurrencyCatalogTest {

    @Test
    fun catalog_containsRichGlobalFiatCoverageAndNoDuplicates() {
        val codes = CurrencyCatalog.all.map { it.code }
        assertEquals(codes.size, codes.toSet().size)
        assertTrue("Expected >= 155 currencies, found ${codes.size}", codes.size >= 155)
        assertTrue(CurrencyCatalog.find("JPY").zeroDecimal)
        assertTrue(CurrencyCatalog.find("KRW").zeroDecimal)
        assertTrue(CurrencyCatalog.find("VND").zeroDecimal)
        assertTrue(!CurrencyCatalog.find("USD").zeroDecimal)
    }

    @Test
    fun defaultPairForLocale_usesLocalCurrencyOrUsdEurFallback() {
        assertEquals("SGD" to "USD", CurrencyCatalog.defaultPairForLocale(Locale("en", "SG")))
        assertEquals("JPY" to "USD", CurrencyCatalog.defaultPairForLocale(Locale.JAPAN))
        assertEquals("USD" to "EUR", CurrencyCatalog.defaultPairForLocale(Locale.US))
    }

    @Test
    fun search_prioritizesExactCodeAndMatchesNameOrSymbol() {
        val jpySearch = CurrencyCatalog.search("JPY")
        assertEquals("JPY", jpySearch.first().code)

        val ringgitSearch = CurrencyCatalog.search("ringgit")
        assertTrue(ringgitSearch.any { it.code == "MYR" })

        val pesoSearch = CurrencyCatalog.search("₱")
        assertTrue(pesoSearch.any { it.code == "PHP" })
    }
}
