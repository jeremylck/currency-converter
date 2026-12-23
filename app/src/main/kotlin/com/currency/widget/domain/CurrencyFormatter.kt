package com.currency.widget.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CurrencyFormatter {
    private val decimalSymbols = DecimalFormatSymbols(Locale.US)
    private val integerFormatter: ThreadLocal<DecimalFormat> =
        ThreadLocal.withInitial { DecimalFormat("#,##0", decimalSymbols) }
    private val timeOnlyFormat: ThreadLocal<SimpleDateFormat> =
        ThreadLocal.withInitial { SimpleDateFormat("HH:mm", Locale.US) }
    private val dateTimeFormat: ThreadLocal<SimpleDateFormat> =
        ThreadLocal.withInitial { SimpleDateFormat("MMM d, HH:mm", Locale.US) }
    private val dateShortFormat: ThreadLocal<SimpleDateFormat> =
        ThreadLocal.withInitial { SimpleDateFormat("MMM d", Locale.US) }

    fun sanitizeAmountInput(raw: String): String {
        if (raw.isEmpty()) return ""
        val builder = StringBuilder()
        var seenDot = false
        var intDigits = 0
        var fracDigits = 0

        for (ch in raw) {
            when {
                ch.isDigit() -> {
                    if (!seenDot) {
                        if (intDigits < 12) {
                            builder.append(ch)
                            intDigits++
                        }
                    } else {
                        if (fracDigits < 6) {
                            builder.append(ch)
                            fracDigits++
                        }
                    }
                }
                (ch == '.' || ch == ',') && !seenDot -> {
                    if (builder.isEmpty()) {
                        builder.append("0.")
                        intDigits = 1
                    } else {
                        builder.append('.')
                    }
                    seenDot = true
                }
            }
        }

        val cleaned = builder.toString()
        if (cleaned.isEmpty()) return ""

        val dotIndex = cleaned.indexOf('.')
        return if (dotIndex == -1) {
            val trimmed = cleaned.trimStart('0')
            trimmed.ifEmpty { "0" }
        } else {
            val intPart = cleaned.substring(0, dotIndex).trimStart('0').ifEmpty { "0" }
            val fracPart = cleaned.substring(dotIndex)
            intPart + fracPart
        }
    }

    fun parseAmount(raw: String): BigDecimal {
        val sanitized = sanitizeAmountInput(raw)
        if (sanitized.isEmpty() || sanitized == ".") return BigDecimal.ZERO
        return sanitized.toBigDecimalOrNull() ?: BigDecimal.ZERO
    }

    fun convert(
        amount: BigDecimal,
        fromCode: String,
        toCode: String,
        usdRates: Map<String, Double>,
    ): BigDecimal? {
        if (fromCode.equals(toCode, ignoreCase = true)) {
            return amount
        }
        val fromRate = usdRates[fromCode.uppercase(Locale.US)] ?: return null
        val toRate = usdRates[toCode.uppercase(Locale.US)] ?: return null
        if (fromRate <= 0.0 || toRate <= 0.0 || fromRate.isNaN() || toRate.isNaN()) {
            return null
        }
        val factor = BigDecimal.valueOf(toRate)
            .divide(BigDecimal.valueOf(fromRate), MathContext.DECIMAL64)
        return amount.multiply(factor, MathContext.DECIMAL64)
    }

    fun convertWithMarkup(
        amount: BigDecimal,
        fromCode: String,
        toCode: String,
        usdRates: Map<String, Double>,
        markupPercent: Double = 0.0,
    ): BigDecimal? {
        val base = convert(amount, fromCode, toCode, usdRates) ?: return null
        if (markupPercent == 0.0 || fromCode.equals(toCode, ignoreCase = true)) {
            return base
        }
        val multiplier = BigDecimal.ONE.add(
            BigDecimal.valueOf(markupPercent).divide(BigDecimal(100), MathContext.DECIMAL64),
            MathContext.DECIMAL64,
        )
        return base.multiply(multiplier, MathContext.DECIMAL64)
    }

    /**
     * Plain editable number (no currency symbol or thousands separators) for seeding an edit field.
     */
    fun formatEditableNumber(value: BigDecimal, currency: CurrencyInfo): String {
        if (value.compareTo(BigDecimal.ZERO) == 0) return "0"
        val abs = value.abs()
        val rounded = when {
            currency.zeroDecimal && abs >= BigDecimal.ONE -> abs.setScale(0, RoundingMode.HALF_UP)
            currency.zeroDecimal -> abs.setScale(4, RoundingMode.HALF_UP).stripTrailingZeros()
            abs >= BigDecimal("0.01") -> abs.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
            else -> abs.setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
        }
        return rounded.toPlainString()
    }

    /**
     * Picks 8 intuitive travel-friendly denominations scaled to the currency's magnitude.
     */
    fun cheatSheetDenominations(
        currency: CurrencyInfo,
        usdRates: Map<String, Double>,
    ): List<BigDecimal> {
        val ratePerUsd = usdRates[currency.code.uppercase(Locale.US)] ?: 1.0
        val ints = when {
            ratePerUsd >= 5_000.0 -> listOf(10_000, 20_000, 50_000, 100_000, 200_000, 500_000, 1_000_000, 2_000_000)
            ratePerUsd >= 500.0 -> listOf(1_000, 2_000, 5_000, 10_000, 20_000, 50_000, 100_000, 500_000)
            ratePerUsd >= 50.0 -> listOf(100, 200, 500, 1_000, 2_000, 5_000, 10_000, 50_000)
            ratePerUsd >= 10.0 -> listOf(10, 20, 50, 100, 200, 500, 1_000, 5_000)
            else -> listOf(1, 5, 10, 20, 50, 100, 500, 1_000)
        }
        return ints.map { BigDecimal.valueOf(it.toLong()) }
    }

    fun formatConverted(
        value: BigDecimal,
        currency: CurrencyInfo,
        compact: Boolean = false,
        compactThreshold: BigDecimal = BigDecimal("1000000"),
    ): String {
        val prefix = formatSymbolPrefix(currency.symbol)
        if (value.compareTo(BigDecimal.ZERO) == 0) {
            val zeroStr = if (currency.zeroDecimal) "0" else "0.00"
            return "$prefix$zeroStr"
        }

        val abs = value.abs()
        val sign = if (value.signum() < 0) "-" else ""

        if (compact && abs >= compactThreshold) {
            return "$sign$prefix${formatCompactMagnitude(abs)}"
        }

        val numberStr = formatSmartNumber(abs, currency.zeroDecimal)
        return "$sign$prefix$numberStr"
    }

    fun formatInputForWidget(
        rawAmount: String,
        currency: CurrencyInfo,
        compact: Boolean = false,
        compactThreshold: BigDecimal = BigDecimal("1000000"),
    ): String {
        val prefix = formatSymbolPrefix(currency.symbol)
        val sanitized = sanitizeAmountInput(rawAmount)
        if (sanitized.isEmpty()) {
            val zeroStr = if (currency.zeroDecimal) "0" else "0"
            return "$prefix$zeroStr"
        }

        val parsed = parseAmount(sanitized)
        if (compact && parsed >= compactThreshold) {
            return "$prefix${formatCompactMagnitude(parsed)}"
        }

        val dotIdx = sanitized.indexOf('.')
        val intFmt = integerFormatter.get() ?: DecimalFormat("#,##0", decimalSymbols)
        return if (dotIdx == -1) {
            val intVal = sanitized.toBigIntegerOrNull()?.let { intFmt.format(it) } ?: sanitized
            "$prefix$intVal"
        } else {
            val intPart = sanitized.substring(0, dotIdx)
            val fracPart = sanitized.substring(dotIdx + 1)
            val formattedInt = intPart.toBigIntegerOrNull()?.let { intFmt.format(it) } ?: intPart
            if (fracPart.isEmpty()) "$prefix$formattedInt." else "$prefix$formattedInt.$fracPart"
        }
    }

    fun adaptiveFontSp(
        textLength: Int,
        maxSp: Float,
        minSp: Float,
        shrinkStartChars: Int,
        stepChars: Int = 2,
        stepSp: Float = 2f,
    ): Float {
        if (textLength <= shrinkStartChars || stepChars <= 0) return maxSp
        val extra = textLength - shrinkStartChars
        val steps = (extra + stepChars - 1) / stepChars
        return (maxSp - steps * stepSp).coerceAtLeast(minSp)
    }

    fun fitFontSp(
        text: String,
        availableWidthDp: Float,
        maxSp: Float,
        minSp: Float,
        fontScale: Float = 1f,
    ): Float {
        if (text.isEmpty() || availableWidthDp <= 0f) return maxSp
        var weightedUnits = 0f
        for (ch in text) {
            weightedUnits += when (ch) {
                ',', '.', ' ' -> 0.38f
                else -> 1.0f
            }
        }
        val safeUnits = weightedUnits.coerceAtLeast(1f)
        val safeFontScale = fontScale.coerceAtLeast(0.85f)
        val idealSp = availableWidthDp / (safeUnits * 0.70f * safeFontScale)
        return idealSp.coerceIn(minSp, maxSp)
    }

    fun formatUnitRate(
        fromCode: String,
        toCode: String,
        usdRates: Map<String, Double>,
        markupPercent: Double = 0.0,
    ): String? {
        val from = fromCode.uppercase(Locale.US)
        val to = toCode.uppercase(Locale.US)
        val rate = convertWithMarkup(BigDecimal.ONE, from, to, usdRates, markupPercent) ?: return null
        val toInfo = CurrencyCatalog.find(to)
        val formatted = if (rate >= BigDecimal("0.01")) {
            val decimals = if (toInfo.zeroDecimal && rate >= BigDecimal("10")) 0 else 4
            val pattern = if (decimals == 0) "#,##0" else "#,##0.${"#".repeat(decimals)}"
            DecimalFormat(pattern, decimalSymbols).apply {
                minimumFractionDigits = if (decimals == 0) 0 else 2
            }.format(rate.setScale(decimals, RoundingMode.HALF_UP))
        } else {
            formatSmartNumber(rate, zeroDecimal = false)
        }
        return "1 $from = $formatted $to"
    }

    fun formatRelativeTime(
        updatedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        isFallback: Boolean = false,
        short: Boolean = false,
    ): String {
        if (isFallback || updatedAtMillis <= 0L) {
            return if (short) "Offline" else "Offline · Tap to refresh"
        }
        val diffMillis = (nowMillis - updatedAtMillis).coerceAtLeast(0L)
        val minutes = diffMillis / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L

        return when {
            minutes < 1L -> if (short) "Now" else "Updated just now"
            minutes < 60L -> if (short) "${minutes}m" else "Updated ${minutes}m ago"
            hours < 24L -> if (short) "${hours}h" else "Updated ${hours}h ago"
            else -> if (short) "${days}d" else "Updated ${days}d ago"
        }
    }

    /**
     * Static clock/date sync label for home screen widgets so they never display stale "5m ago" text.
     */
    fun formatSyncTime(
        updatedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        isFallback: Boolean = false,
        short: Boolean = false,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        if (isFallback || updatedAtMillis <= 0L) {
            return if (short) "Offline" else "Offline · Tap to refresh"
        }
        val updatedCal = Calendar.getInstance(timeZone).apply { timeInMillis = updatedAtMillis }
        val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val sameDay = updatedCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            updatedCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)

        val date = Date(updatedAtMillis)
        return if (sameDay) {
            val fmt = (timeOnlyFormat.get() ?: SimpleDateFormat("HH:mm", Locale.US)).apply {
                this.timeZone = timeZone
            }
            val timeStr = fmt.format(date)
            if (short) timeStr else "Synced $timeStr"
        } else if (short) {
            val fmt = (dateShortFormat.get() ?: SimpleDateFormat("MMM d", Locale.US)).apply {
                this.timeZone = timeZone
            }
            fmt.format(date)
        } else {
            val fmt = (dateTimeFormat.get() ?: SimpleDateFormat("MMM d, HH:mm", Locale.US)).apply {
                this.timeZone = timeZone
            }
            "Synced ${fmt.format(date)}"
        }
    }

    private fun formatSmartNumber(abs: BigDecimal, zeroDecimal: Boolean): String {
        if (zeroDecimal) {
            val intFmt = integerFormatter.get() ?: DecimalFormat("#,##0", decimalSymbols)
            return if (abs >= BigDecimal.ONE) {
                intFmt.format(abs.setScale(0, RoundingMode.HALF_UP))
            } else {
                val pattern = DecimalFormat("0.####", decimalSymbols)
                pattern.format(abs.setScale(4, RoundingMode.HALF_UP).stripTrailingZeros())
            }
        }

        if (abs >= BigDecimal("0.01")) {
            val fmt = DecimalFormat("#,##0.00", decimalSymbols)
            return fmt.format(abs.setScale(2, RoundingMode.HALF_UP))
        }

        // Very small positive amount: preserve up to 6 decimals so it doesn't round to 0.00
        val scaled = abs.setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
        val fmt = DecimalFormat("0.######", decimalSymbols).apply {
            minimumFractionDigits = 2
        }
        return fmt.format(scaled)
    }

    private fun formatCompactMagnitude(abs: BigDecimal): String {
        val (divisor, suffix) = when {
            abs >= BigDecimal("1000000000000") -> BigDecimal("1000000000000") to "T"
            abs >= BigDecimal("1000000000") -> BigDecimal("1000000000") to "B"
            else -> BigDecimal("1000000") to "M"
        }
        val scaled = abs.divide(divisor, 2, RoundingMode.HALF_UP).stripTrailingZeros()
        val fmt = DecimalFormat("0.##", decimalSymbols)
        return fmt.format(scaled) + suffix
    }

    private fun formatSymbolPrefix(symbol: String): String {
        return if (symbol.length >= 3 && symbol.all { it.isLetter() || it == '.' }) {
            "$symbol "
        } else {
            symbol
        }
    }
}
