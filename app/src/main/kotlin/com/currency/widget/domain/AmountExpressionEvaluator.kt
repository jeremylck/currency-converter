package com.currency.widget.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Pure BigDecimal evaluator for lightweight inline currency math:
 * supports addition, subtraction, multiplication, division, parentheses, and trailing %
 * (e.g. "45 + 15%" = 51.75, "200 - 20%" = 160).
 */
object AmountExpressionEvaluator {

    private val MATH_CTX = MathContext.DECIMAL64
    private const val MAX_LENGTH = 48

    fun sanitizeExpressionInput(raw: String): String {
        if (raw.isEmpty()) return ""
        val out = StringBuilder()
        var lastNonSpace: Char? = null

        for (ch in raw) {
            if (out.length >= MAX_LENGTH) break
            val normalized = when (ch) {
                ',' -> '.'
                '*' -> '×'
                '/' -> '÷'
                '−' -> '-'
                else -> ch
            }
            when {
                normalized.isDigit() -> {
                    out.append(normalized)
                    lastNonSpace = normalized
                }
                normalized == '.' -> {
                    if (!currentNumberHasDot(out)) {
                        if (lastNonSpace == null || !lastNonSpace.isDigit()) {
                            out.append('0')
                        }
                        out.append('.')
                        lastNonSpace = '.'
                    }
                }
                normalized in setOf('+', '-', '×', '÷') -> {
                    if (out.isEmpty()) {
                        // Ignore leading binary operators (amounts are non-negative)
                        continue
                    }
                    if (lastNonSpace in setOf('+', '-', '×', '÷')) {
                        // Replace previous operator cleanly
                        var idx = out.length - 1
                        while (idx >= 0 && out[idx] == ' ') idx--
                        if (idx >= 0 && out[idx] in setOf('+', '-', '×', '÷')) {
                            out.setCharAt(idx, normalized)
                            lastNonSpace = normalized
                        }
                    } else if (lastNonSpace == '.') {
                        out.deleteCharAt(out.length - 1)
                        out.append(normalized)
                        lastNonSpace = normalized
                    } else if (lastNonSpace != '(') {
                        out.append(normalized)
                        lastNonSpace = normalized
                    }
                }
                normalized == '%' -> {
                    if (lastNonSpace != null && (lastNonSpace.isDigit() || lastNonSpace == ')')) {
                        out.append('%')
                        lastNonSpace = '%'
                    }
                }
                normalized == '(' -> {
                    if (lastNonSpace == null || lastNonSpace in setOf('+', '-', '×', '÷', '(')) {
                        out.append('(')
                        lastNonSpace = '('
                    }
                }
                normalized == ')' -> {
                    val openCount = out.count { it == '(' }
                    val closeCount = out.count { it == ')' }
                    if (openCount > closeCount && lastNonSpace != null &&
                        (lastNonSpace.isDigit() || lastNonSpace == ')' || lastNonSpace == '%')
                    ) {
                        out.append(')')
                        lastNonSpace = ')'
                    }
                }
                normalized == ' ' -> {
                    if (out.isNotEmpty() && out.last() != ' ') {
                        out.append(' ')
                    }
                }
            }
        }
        return out.toString()
    }

    fun isExpression(raw: String): Boolean {
        return raw.any { it in setOf('+', '-', '×', '÷', '*', '/', '%', '(', ')') }
    }

    /**
     * Evaluates a numeric string or math expression.
     * Gracefully trims trailing incomplete operators (e.g. "50 + " -> 50) for smooth live typing.
     */
    fun evaluate(raw: String): BigDecimal? {
        val cleaned = sanitizeExpressionInput(raw).trim()
        if (cleaned.isEmpty()) return BigDecimal.ZERO

        // Fast path for plain numbers
        if (!isExpression(cleaned)) {
            return CurrencyFormatter.parseAmount(cleaned)
        }

        // Trim incomplete trailing operators or open parens so live conversion stays smooth
        var expr = cleaned
        while (expr.isNotEmpty() && expr.last() in setOf('+', '-', '×', '÷', '(', ' ')) {
            expr = expr.dropLast(1)
        }
        if (expr.isEmpty()) return BigDecimal.ZERO

        // Auto-close any unclosed parentheses for live preview
        val openCount = expr.count { it == '(' }
        val closeCount = expr.count { it == ')' }
        if (openCount > closeCount) {
            expr += ")".repeat(openCount - closeCount)
        }

        return runCatching {
            val tokens = tokenize(expr)
            if (tokens.isEmpty()) return@runCatching BigDecimal.ZERO
            val parser = Parser(tokens)
            val result = parser.parseExpression()
            if (parser.hasMore()) return@runCatching null
            if (result < BigDecimal.ZERO) BigDecimal.ZERO else result
        }.getOrNull()
    }

    /**
     * Appends an operator or percentage modifier (e.g. "+", "×", "+10%") cleanly to an input string.
     */
    fun appendToken(current: String, token: String): String {
        val trimmed = current.trimEnd()
        if (trimmed.isEmpty()) return ""
        return sanitizeExpressionInput(trimmed + token)
    }

    fun formatEvaluatedPlain(value: BigDecimal): String {
        if (value.compareTo(BigDecimal.ZERO) == 0) return "0"
        val rounded = value.setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
        return rounded.toPlainString()
    }

    private fun currentNumberHasDot(sb: StringBuilder): Boolean {
        for (i in sb.length - 1 downTo 0) {
            val c = sb[i]
            if (c == '.') return true
            if (!c.isDigit()) return false
        }
        return false
    }

    private sealed class Token {
        data class Number(val value: BigDecimal, val isPercent: Boolean = false) : Token()
        data class Op(val symbol: Char) : Token()
        data object LParen : Token()
        data object RParen : Token()
    }

    private fun tokenize(input: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                ch.isWhitespace() -> i++
                ch.isDigit() || ch == '.' -> {
                    val start = i
                    while (i < input.length && (input[i].isDigit() || input[i] == '.')) {
                        i++
                    }
                    val numStr = input.substring(start, i)
                    val value = numStr.toBigDecimalOrNull() ?: return emptyList()
                    val isPercent = if (i < input.length && input[i] == '%') {
                        i++
                        true
                    } else {
                        false
                    }
                    tokens.add(Token.Number(value, isPercent))
                }
                ch in setOf('+', '-', '×', '÷') -> {
                    tokens.add(Token.Op(ch))
                    i++
                }
                ch == '(' -> {
                    tokens.add(Token.LParen)
                    i++
                }
                ch == ')' -> {
                    tokens.add(Token.RParen)
                    i++
                }
                ch == '%' -> {
                    // Standalone % after ')' handled as /100
                    tokens.add(Token.Op('%'))
                    i++
                }
                else -> i++
            }
        }
        return tokens
    }

    private class Parser(private val tokens: List<Token>) {
        private var pos = 0

        fun hasMore(): Boolean = pos < tokens.size

        private fun peek(): Token? = tokens.getOrNull(pos)

        private fun consume(): Token = tokens[pos++]

        fun parseExpression(): BigDecimal {
            val firstTerm = parseTermWithPercentFlag()
            var left = if (firstTerm.second) {
                firstTerm.first.divide(BigDecimal(100), MATH_CTX)
            } else {
                firstTerm.first
            }
            while (true) {
                val next = peek()
                if (next is Token.Op && (next.symbol == '+' || next.symbol == '-')) {
                    consume()
                    val rightPair = parseTermWithPercentFlag()
                    val right = if (rightPair.second) {
                        // "A + B%" means A + (A * B / 100)
                        left.multiply(rightPair.first, MATH_CTX)
                            .divide(BigDecimal(100), MATH_CTX)
                    } else {
                        rightPair.first
                    }
                    left = if (next.symbol == '+') {
                        left.add(right, MATH_CTX)
                    } else {
                        left.subtract(right, MATH_CTX)
                    }
                } else {
                    break
                }
            }
            return left
        }

        private fun parseTerm(): BigDecimal = parseTermWithPercentFlag().first

        /**
         * Returns (value, isStandalonePercent) so addition/subtraction can interpret
         * `100 + 15%` as `115`, while multiplication/division interprets `100 × 15%` as `15`.
         */
        private fun parseTermWithPercentFlag(): Pair<BigDecimal, Boolean> {
            val first = parseFactor()
            val firstVal = first.first
            var isSimplePercent = first.second

            var left = if (isSimplePercent && peek().let { it is Token.Op && (it.symbol == '×' || it.symbol == '÷') }) {
                isSimplePercent = false
                firstVal.divide(BigDecimal(100), MATH_CTX)
            } else {
                firstVal
            }

            while (true) {
                val next = peek()
                if (next is Token.Op && (next.symbol == '×' || next.symbol == '÷')) {
                    isSimplePercent = false
                    consume()
                    val rightFactor = parseFactor()
                    val right = if (rightFactor.second) {
                        rightFactor.first.divide(BigDecimal(100), MATH_CTX)
                    } else {
                        rightFactor.first
                    }
                    left = if (next.symbol == '×') {
                        left.multiply(right, MATH_CTX)
                    } else {
                        if (right.compareTo(BigDecimal.ZERO) == 0) {
                            throw ArithmeticException("Division by zero")
                        }
                        left.divide(right, MATH_CTX)
                    }
                } else {
                    break
                }
            }
            return left to isSimplePercent
        }

        private fun parseFactor(): Pair<BigDecimal, Boolean> {
            val token = peek() ?: throw IllegalStateException("Unexpected end of expression")
            return when (token) {
                is Token.Number -> {
                    consume()
                    token.value to token.isPercent
                }
                is Token.LParen -> {
                    consume()
                    val value = parseExpression()
                    if (peek() is Token.RParen) {
                        consume()
                    }
                    val hasTrailingPercent = (peek() as? Token.Op)?.symbol == '%'
                    if (hasTrailingPercent) {
                        consume()
                        value to true
                    } else {
                        value to false
                    }
                }
                else -> throw IllegalStateException("Unexpected token: $token")
            }
        }
    }
}
