package com.currency.widget.domain

import java.util.Currency
import java.util.Locale

data class CurrencyInfo(
    val code: String,
    val name: String,
    val symbol: String,
    val flag: String,
    val zeroDecimal: Boolean = false,
)

object CurrencyCatalog {
    val all: List<CurrencyInfo> = listOf(
        // Major & commonly traded currencies first, followed by global ISO 4217 fiat currencies
        CurrencyInfo("USD", "US Dollar", "$", "\uD83C\uDDFA\uD83C\uDDF8"),
        CurrencyInfo("EUR", "Euro", "€", "\uD83C\uDDEA\uD83C\uDDFA"),
        CurrencyInfo("GBP", "British Pound", "£", "\uD83C\uDDEC\uD83C\uDDE7"),
        CurrencyInfo("JPY", "Japanese Yen", "¥", "\uD83C\uDDEF\uD83C\uDDF5", zeroDecimal = true),
        CurrencyInfo("SGD", "Singapore Dollar", "S$", "\uD83C\uDDF8\uD83C\uDDEC"),
        CurrencyInfo("MYR", "Malaysian Ringgit", "RM", "\uD83C\uDDF2\uD83C\uDDFE"),
        CurrencyInfo("TWD", "New Taiwan Dollar", "NT$", "\uD83C\uDDF9\uD83C\uDDFC"),
        CurrencyInfo("HKD", "Hong Kong Dollar", "HK$", "\uD83C\uDDED\uD83C\uDDF0"),
        CurrencyInfo("CNY", "Chinese Yuan", "¥", "\uD83C\uDDE8\uD83C\uDDF3"),
        CurrencyInfo("KRW", "South Korean Won", "₩", "\uD83C\uDDF0\uD83C\uDDF7", zeroDecimal = true),
        CurrencyInfo("AUD", "Australian Dollar", "A$", "\uD83C\uDDE6\uD83C\uDDFA"),
        CurrencyInfo("CAD", "Canadian Dollar", "C$", "\uD83C\uDDE8\uD83C\uDDE6"),
        CurrencyInfo("CHF", "Swiss Franc", "CHF", "\uD83C\uDDE8\uD83C\uDDED"),
        CurrencyInfo("NZD", "New Zealand Dollar", "NZ$", "\uD83C\uDDF3\uD83C\uDDFF"),
        CurrencyInfo("INR", "Indian Rupee", "₹", "\uD83C\uDDEE\uD83C\uDDF3"),
        CurrencyInfo("THB", "Thai Baht", "฿", "\uD83C\uDDF9\uD83C\uDDED"),
        CurrencyInfo("VND", "Vietnamese Dong", "₫", "\uD83C\uDDFB\uD83C\uDDF3", zeroDecimal = true),
        CurrencyInfo("PHP", "Philippine Peso", "₱", "\uD83C\uDDF5\uD83C\uDDED"),
        CurrencyInfo("IDR", "Indonesian Rupiah", "Rp", "\uD83C\uDDEE\uD83C\uDDE9", zeroDecimal = true),
        CurrencyInfo("AED", "UAE Dirham", "د.إ", "\uD83C\uDDE6\uD83C\uDDEA"),
        CurrencyInfo("SAR", "Saudi Riyal", "﷼", "\uD83C\uDDF8\uD83C\uDDE6"),
        CurrencyInfo("SEK", "Swedish Krona", "kr", "\uD83C\uDDF8\uD83C\uDDEA"),
        CurrencyInfo("NOK", "Norwegian Krone", "kr", "\uD83C\uDDF3\uD83C\uDDF4"),
        CurrencyInfo("DKK", "Danish Krone", "kr", "\uD83C\uDDE9\uD83C\uDDF0"),
        CurrencyInfo("PLN", "Polish Zloty", "zł", "\uD83C\uDDF5\uD83C\uDDF1"),
        CurrencyInfo("MXN", "Mexican Peso", "MX$", "\uD83C\uDDF2\uD83C\uDDFD"),
        CurrencyInfo("BRL", "Brazilian Real", "R$", "\uD83C\uDDE7\uD83C\uDDF7"),
        CurrencyInfo("ZAR", "South African Rand", "R", "\uD83C\uDDFF\uD83C\uDDE6"),
        CurrencyInfo("TRY", "Turkish Lira", "₺", "\uD83C\uDDF9\uD83C\uDDF7"),

        // Rest of the world (alphabetical by ISO code)
        CurrencyInfo("AFN", "Afghan Afghani", "؋", "\uD83C\uDDE6\uD83C\uDDEB"),
        CurrencyInfo("ALL", "Albanian Lek", "L", "\uD83C\uDDE6\uD83C\uDDF1"),
        CurrencyInfo("AMD", "Armenian Dram", "֏", "\uD83C\uDDE6\uD83C\uDDF2"),
        CurrencyInfo("ANG", "Netherlands Antillean Guilder", "ƒ", "\uD83C\uDDE8\uD83C\uDDFC"),
        CurrencyInfo("AOA", "Angolan Kwanza", "Kz", "\uD83C\uDDE6\uD83C\uDDF4"),
        CurrencyInfo("ARS", "Argentine Peso", "AR$", "\uD83C\uDDE6\uD83C\uDDF7"),
        CurrencyInfo("AWG", "Aruban Florin", "ƒ", "\uD83C\uDDE6\uD83C\uDDFC"),
        CurrencyInfo("AZN", "Azerbaijani Manat", "₼", "\uD83C\uDDE6\uD83C\uDDFF"),
        CurrencyInfo("BAM", "Bosnia-Herzegovina Convertible Mark", "KM", "\uD83C\uDDE7\uD83C\uDDE6"),
        CurrencyInfo("BBD", "Barbadian Dollar", "Bds$", "\uD83C\uDDE7\uD83C\uDDE7"),
        CurrencyInfo("BDT", "Bangladeshi Taka", "৳", "\uD83C\uDDE7\uD83C\uDDE9"),
        CurrencyInfo("BGN", "Bulgarian Lev", "лв", "\uD83C\uDDE7\uD83C\uDDEC"),
        CurrencyInfo("BHD", "Bahraini Dinar", ".د.ب", "\uD83C\uDDE7\uD83C\uDDED"),
        CurrencyInfo("BIF", "Burundian Franc", "FBu", "\uD83C\uDDE7\uD83C\uDDEE", zeroDecimal = true),
        CurrencyInfo("BMD", "Bermudian Dollar", "$", "\uD83C\uDDE7\uD83C\uDDF2"),
        CurrencyInfo("BND", "Brunei Dollar", "B$", "\uD83C\uDDE7\uD83C\uDDF3"),
        CurrencyInfo("BOB", "Bolivian Boliviano", "Bs.", "\uD83C\uDDE7\uD83C\uDDF4"),
        CurrencyInfo("BSD", "Bahamian Dollar", "B$", "\uD83C\uDDE7\uD83C\uDDF8"),
        CurrencyInfo("BTN", "Bhutanese Ngultrum", "Nu.", "\uD83C\uDDE7\uD83C\uDDF9"),
        CurrencyInfo("BWP", "Botswanan Pula", "P", "\uD83C\uDDE7\uD83C\uDDFC"),
        CurrencyInfo("BYN", "Belarusian Ruble", "Br", "\uD83C\uDDE7\uD83C\uDDFE"),
        CurrencyInfo("BZD", "Belize Dollar", "BZ$", "\uD83C\uDDE7\uD83C\uDDFF"),
        CurrencyInfo("CDF", "Congolese Franc", "FC", "\uD83C\uDDE8\uD83C\uDDE9"),
        CurrencyInfo("CLP", "Chilean Peso", "CLP$", "\uD83C\uDDE8\uD83C\uDDF1", zeroDecimal = true),
        CurrencyInfo("COP", "Colombian Peso", "COL$", "\uD83C\uDDE8\uD83C\uDDF4"),
        CurrencyInfo("CRC", "Costa Rican Colón", "₡", "\uD83C\uDDE8\uD83C\uDDF7"),
        CurrencyInfo("CUP", "Cuban Peso", "₱", "\uD83C\uDDE8\uD83C\uDDFA"),
        CurrencyInfo("CVE", "Cape Verdean Escudo", "$", "\uD83C\uDDE8\uD83C\uDDFB"),
        CurrencyInfo("CZK", "Czech Koruna", "Kč", "\uD83C\uDDE8\uD83C\uDDFF"),
        CurrencyInfo("DJF", "Djiboutian Franc", "Fdj", "\uD83C\uDDE9\uD83C\uDDEF", zeroDecimal = true),
        CurrencyInfo("DOP", "Dominican Peso", "RD$", "\uD83C\uDDE9\uD83C\uDDF4"),
        CurrencyInfo("DZD", "Algerian Dinar", "د.ج", "\uD83C\uDDE9\uD83C\uDDFF"),
        CurrencyInfo("EGP", "Egyptian Pound", "E£", "\uD83C\uDDEA\uD83C\uDDEC"),
        CurrencyInfo("ERN", "Eritrean Nakfa", "Nfk", "\uD83C\uDDEA\uD83C\uDDF7"),
        CurrencyInfo("ETB", "Ethiopian Birr", "Br", "\uD83C\uDDEA\uD83C\uDDF9"),
        CurrencyInfo("FJD", "Fijian Dollar", "FJ$", "\uD83C\uDDEB\uD83C\uDDEF"),
        CurrencyInfo("FKP", "Falkland Islands Pound", "£", "\uD83C\uDDEB\uD83C\uDDF0"),
        CurrencyInfo("FOK", "Faroese Króna", "kr", "\uD83C\uDDEB\uD83C\uDDF4"),
        CurrencyInfo("GEL", "Georgian Lari", "₾", "\uD83C\uDDEC\uD83C\uDDEA"),
        CurrencyInfo("GGP", "Guernsey Pound", "£", "\uD83C\uDDEC\uD83C\uDDEC"),
        CurrencyInfo("GHS", "Ghanaian Cedi", "₵", "\uD83C\uDDEC\uD83C\uDDED"),
        CurrencyInfo("GIP", "Gibraltar Pound", "£", "\uD83C\uDDEC\uD83C\uDDEE"),
        CurrencyInfo("GMD", "Gambian Dalasi", "D", "\uD83C\uDDEC\uD83C\uDDF2"),
        CurrencyInfo("GNF", "Guinean Franc", "FG", "\uD83C\uDDEC\uD83C\uDDF3", zeroDecimal = true),
        CurrencyInfo("GTQ", "Guatemalan Quetzal", "Q", "\uD83C\uDDEC\uD83C\uDDF9"),
        CurrencyInfo("GYD", "Guyanaese Dollar", "G$", "\uD83C\uDDEC\uD83C\uDDFE"),
        CurrencyInfo("HNL", "Honduran Lempira", "L", "\uD83C\uDDED\uD83C\uDDF3"),
        CurrencyInfo("HRK", "Croatian Kuna", "kn", "\uD83C\uDDED\uD83C\uDDF7"),
        CurrencyInfo("HTG", "Haitian Gourde", "G", "\uD83C\uDDED\uD83C\uDDF9"),
        CurrencyInfo("HUF", "Hungarian Forint", "Ft", "\uD83C\uDDED\uD83C\uDDFA", zeroDecimal = true),
        CurrencyInfo("ILS", "Israeli New Shekel", "₪", "\uD83C\uDDEE\uD83C\uDDF1"),
        CurrencyInfo("IMP", "Manx Pound", "£", "\uD83C\uDDEE\uD83C\uDDF2"),
        CurrencyInfo("IQD", "Iraqi Dinar", "ع.د", "\uD83C\uDDEE\uD83C\uDDF6"),
        CurrencyInfo("IRR", "Iranian Rial", "﷼", "\uD83C\uDDEE\uD83C\uDDF7"),
        CurrencyInfo("ISK", "Icelandic Króna", "kr", "\uD83C\uDDEE\uD83C\uDDF8", zeroDecimal = true),
        CurrencyInfo("JEP", "Jersey Pound", "£", "\uD83C\uDDEF\uD83C\uDDEA"),
        CurrencyInfo("JMD", "Jamaican Dollar", "J$", "\uD83C\uDDEF\uD83C\uDDF2"),
        CurrencyInfo("JOD", "Jordanian Dinar", "د.ا", "\uD83C\uDDEF\uD83C\uDDF4"),
        CurrencyInfo("KES", "Kenyan Shilling", "KSh", "\uD83C\uDDF0\uD83C\uDDEA"),
        CurrencyInfo("KGS", "Kyrgystani Som", "с", "\uD83C\uDDF0\uD83C\uDDEC"),
        CurrencyInfo("KHR", "Cambodian Riel", "៛", "\uD83C\uDDF0\uD83C\uDDED", zeroDecimal = true),
        CurrencyInfo("KID", "Kiribati Dollar", "$", "\uD83C\uDDF0\uD83C\uDDEE"),
        CurrencyInfo("KMF", "Comorian Franc", "CF", "\uD83C\uDDF0\uD83C\uDDF2", zeroDecimal = true),
        CurrencyInfo("KWD", "Kuwaiti Dinar", "د.ك", "\uD83C\uDDF0\uD83C\uDDFC"),
        CurrencyInfo("KYD", "Cayman Islands Dollar", "CI$", "\uD83C\uDDF0\uD83C\uDDFE"),
        CurrencyInfo("KZT", "Kazakhstani Tenge", "₸", "\uD83C\uDDF0\uD83C\uDDFF"),
        CurrencyInfo("LAK", "Laotian Kip", "₭", "\uD83C\uDDF1\uD83C\uDDE6", zeroDecimal = true),
        CurrencyInfo("LBP", "Lebanese Pound", "ل.ل", "\uD83C\uDDF1\uD83C\uDDE7"),
        CurrencyInfo("LKR", "Sri Lankan Rupee", "Rs", "\uD83C\uDDF1\uD83C\uDDF0"),
        CurrencyInfo("LRD", "Liberian Dollar", "L$", "\uD83C\uDDF1\uD83C\uDDF7"),
        CurrencyInfo("LSL", "Lesotho Loti", "L", "\uD83C\uDDF1\uD83C\uDDF8"),
        CurrencyInfo("LYD", "Libyan Dinar", "ل.د", "\uD83C\uDDF1\uD83C\uDDFE"),
        CurrencyInfo("MAD", "Moroccan Dirham", "د.م.", "\uD83C\uDDF2\uD83C\uDDE6"),
        CurrencyInfo("MDL", "Moldovan Leu", "L", "\uD83C\uDDF2\uD83C\uDDE9"),
        CurrencyInfo("MGA", "Malagasy Ariary", "Ar", "\uD83C\uDDF2\uD83C\uDDEC", zeroDecimal = true),
        CurrencyInfo("MKD", "Macedonian Denar", "ден", "\uD83C\uDDF2\uD83C\uDDF0"),
        CurrencyInfo("MMK", "Myanmar Kyat", "K", "\uD83C\uDDF2\uD83C\uDDF2", zeroDecimal = true),
        CurrencyInfo("MNT", "Mongolian Tugrik", "₮", "\uD83C\uDDF2\uD83C\uDDF3"),
        CurrencyInfo("MOP", "Macanese Pataca", "MOP$", "\uD83C\uDDF2\uD83C\uDDF4"),
        CurrencyInfo("MRU", "Mauritanian Ouguiya", "UM", "\uD83C\uDDF2\uD83C\uDDF7"),
        CurrencyInfo("MUR", "Mauritian Rupee", "₨", "\uD83C\uDDF2\uD83C\uDDFA"),
        CurrencyInfo("MVR", "Maldivian Rufiyaa", "Rf", "\uD83C\uDDF2\uD83C\uDDFB"),
        CurrencyInfo("MWK", "Malawian Kwacha", "MK", "\uD83C\uDDF2\uD83C\uDDFC"),
        CurrencyInfo("MZN", "Mozambican Metical", "MT", "\uD83C\uDDF2\uD83C\uDDFF"),
        CurrencyInfo("NAD", "Namibian Dollar", "N$", "\uD83C\uDDF3\uD83C\uDDE6"),
        CurrencyInfo("NGN", "Nigerian Naira", "₦", "\uD83C\uDDF3\uD83C\uDDEC"),
        CurrencyInfo("NIO", "Nicaraguan Córdoba", "C$", "\uD83C\uDDF3\uD83C\uDDEE"),
        CurrencyInfo("NPR", "Nepalese Rupee", "₨", "\uD83C\uDDF3\uD83C\uDDF5"),
        CurrencyInfo("OMR", "Omani Rial", "ر.ع.", "\uD83C\uDDF4\uD83C\uDDF2"),
        CurrencyInfo("PAB", "Panamanian Balboa", "B/.", "\uD83C\uDDF5\uD83C\uDDE6"),
        CurrencyInfo("PEN", "Peruvian Sol", "S/", "\uD83C\uDDF5\uD83C\uDDEA"),
        CurrencyInfo("PGK", "Papua New Guinean Kina", "K", "\uD83C\uDDF5\uD83C\uDDEC"),
        CurrencyInfo("PKR", "Pakistani Rupee", "₨", "\uD83C\uDDF5\uD83C\uDDF0"),
        CurrencyInfo("PYG", "Paraguayan Guarani", "₲", "\uD83C\uDDF5\uD83C\uDDFE", zeroDecimal = true),
        CurrencyInfo("QAR", "Qatari Rial", "ر.ق", "\uD83C\uDDF6\uD83C\uDDE6"),
        CurrencyInfo("RON", "Romanian Leu", "lei", "\uD83C\uDDF7\uD83C\uDDF4"),
        CurrencyInfo("RSD", "Serbian Dinar", "дин.", "\uD83C\uDDF7\uD83C\uDDF8"),
        CurrencyInfo("RUB", "Russian Ruble", "₽", "\uD83C\uDDF7\uD83C\uDDFA"),
        CurrencyInfo("RWF", "Rwandan Franc", "RF", "\uD83C\uDDF7\uD83C\uDDFC", zeroDecimal = true),
        CurrencyInfo("SBD", "Solomon Islands Dollar", "SI$", "\uD83C\uDDF8\uD83C\uDDE7"),
        CurrencyInfo("SCR", "Seychellois Rupee", "₨", "\uD83C\uDDF8\uD83C\uDDE8"),
        CurrencyInfo("SDG", "Sudanese Pound", "£", "\uD83C\uDDF8\uD83C\uDDE9"),
        CurrencyInfo("SHP", "Saint Helena Pound", "£", "\uD83C\uDDF8\uD83C\uDDED"),
        CurrencyInfo("SLE", "Sierra Leonean Leone", "Le", "\uD83C\uDDF8\uD83C\uDDF1"),
        CurrencyInfo("SOS", "Somali Shilling", "Sh", "\uD83C\uDDF8\uD83C\uDDF4"),
        CurrencyInfo("SRD", "Surinamese Dollar", "$", "\uD83C\uDDF8\uD83C\uDDF7"),
        CurrencyInfo("SSP", "South Sudanese Pound", "£", "\uD83C\uDDF8\uD83C\uDDF8"),
        CurrencyInfo("STN", "São Tomé & Príncipe Dobra", "Db", "\uD83C\uDDF8\uD83C\uDDF9"),
        CurrencyInfo("SYP", "Syrian Pound", "£", "\uD83C\uDDF8\uD83C\uDDFE"),
        CurrencyInfo("SZL", "Swazi Lilangeni", "E", "\uD83C\uDDF8\uD83C\uDDFF"),
        CurrencyInfo("TJS", "Tajikistani Somoni", "SM", "\uD83C\uDDF9\uD83C\uDDEF"),
        CurrencyInfo("TMT", "Turkmenistani Manat", "T", "\uD83C\uDDF9\uD83C\uDDF2"),
        CurrencyInfo("TND", "Tunisian Dinar", "د.ت", "\uD83C\uDDF9\uD83C\uDDF3"),
        CurrencyInfo("TOP", "Tongan Paʻanga", "T$", "\uD83C\uDDF9\uD83C\uDDF4"),
        CurrencyInfo("TTD", "Trinidad & Tobago Dollar", "TT$", "\uD83C\uDDF9\uD83C\uDDF9"),
        CurrencyInfo("TVD", "Tuvaluan Dollar", "$", "\uD83C\uDDF9\uD83C\uDDFB"),
        CurrencyInfo("TZS", "Tanzanian Shilling", "TSh", "\uD83C\uDDF9\uD83C\uDDFF"),
        CurrencyInfo("UAH", "Ukrainian Hryvnia", "₴", "\uD83C\uDDFA\uD83C\uDDE6"),
        CurrencyInfo("UGX", "Ugandan Shilling", "USh", "\uD83C\uDDFA\uD83C\uDDEC", zeroDecimal = true),
        CurrencyInfo("UYU", "Uruguayan Peso", "${'$'}U", "\uD83C\uDDFA\uD83C\uDDFE"),
        CurrencyInfo("UZS", "Uzbekistani Som", "so'm", "\uD83C\uDDFA\uD83C\uDDFF"),
        CurrencyInfo("VES", "Venezuelan Bolívar", "Bs.", "\uD83C\uDDFB\uD83C\uDDEA"),
        CurrencyInfo("VUV", "Vanuatu Vatu", "VT", "\uD83C\uDDFB\uD83C\uDDFA", zeroDecimal = true),
        CurrencyInfo("WST", "Samoan Tala", "WS$", "\uD83C\uDDFC\uD83C\uDDF8"),
        CurrencyInfo("XAF", "Central African CFA Franc", "FCFA", "\uD83C\uDDE8\uD83C\uDDF2", zeroDecimal = true),
        CurrencyInfo("XCD", "East Caribbean Dollar", "EC$", "\uD83C\uDDE6\uD83C\uDDEC"),
        CurrencyInfo("XOF", "West African CFA Franc", "CFA", "\uD83C\uDDF8\uD83C\uDDF3", zeroDecimal = true),
        CurrencyInfo("XPF", "CFP Franc", "₣", "\uD83C\uDDF5\uD83C\uDDEB", zeroDecimal = true),
        CurrencyInfo("YER", "Yemeni Rial", "﷼", "\uD83C\uDDFE\uD83C\uDDEA"),
        CurrencyInfo("ZMW", "Zambian Kwacha", "ZK", "\uD83C\uDDFF\uD83C\uDDF2"),
        CurrencyInfo("ZWL", "Zimbabwean Dollar", "Z$", "\uD83C\uDDFF\uD83C\uDDFC"),
    )

    private val byCode: Map<String, CurrencyInfo> = all.associateBy { it.code }

    val supportedCodes: Set<String> = byCode.keys

    fun find(code: String): CurrencyInfo {
        val normalized = code.trim().uppercase(Locale.US)
        byCode[normalized]?.let { return it }

        val jvmCurrency = runCatching { Currency.getInstance(normalized) }.getOrNull()
        return CurrencyInfo(
            code = normalized,
            name = jvmCurrency?.displayName ?: normalized,
            symbol = jvmCurrency?.symbol ?: normalized,
            flag = "\uD83C\uDFF3\uFE0F",
            zeroDecimal = (jvmCurrency?.defaultFractionDigits == 0),
        )
    }

    fun search(query: String): List<CurrencyInfo> {
        val q = query.trim()
        if (q.isEmpty()) return all
        val lower = q.lowercase(Locale.US)
        val exactCode = mutableListOf<CurrencyInfo>()
        val prefixCode = mutableListOf<CurrencyInfo>()
        val otherMatches = mutableListOf<CurrencyInfo>()

        for (item in all) {
            val codeLower = item.code.lowercase(Locale.US)
            val nameLower = item.name.lowercase(Locale.US)
            val symbolLower = item.symbol.lowercase(Locale.US)
            when {
                codeLower == lower -> exactCode.add(item)
                codeLower.startsWith(lower) -> prefixCode.add(item)
                codeLower.contains(lower) || nameLower.contains(lower) || symbolLower.contains(lower) -> {
                    otherMatches.add(item)
                }
            }
        }
        return exactCode + prefixCode + otherMatches
    }

    fun defaultPairForLocale(locale: Locale = Locale.getDefault()): Pair<String, String> {
        val localCode = runCatching { Currency.getInstance(locale)?.currencyCode }
            .getOrNull()
            ?.uppercase(Locale.US)

        return if (localCode != null && localCode in supportedCodes && localCode != "USD") {
            localCode to "USD"
        } else {
            "USD" to "EUR"
        }
    }
}
