package com.currency.widget.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class AmountExpressionEvaluatorTest {

    @Test
    fun evaluate_plainNumbersAndBasicArithmetic() {
        assertEquals(0, BigDecimal("100").compareTo(AmountExpressionEvaluator.evaluate("100")))
        assertEquals(0, BigDecimal("36.75").compareTo(AmountExpressionEvaluator.evaluate("24.50 + 12.25")))
        assertEquals(0, BigDecimal("55").compareTo(AmountExpressionEvaluator.evaluate("50 × 1.1")))
        assertEquals(0, BigDecimal("40").compareTo(AmountExpressionEvaluator.evaluate("120 / 3")))
        // Operator precedence: 10 + 5 * 2 = 20
        assertEquals(0, BigDecimal("20").compareTo(AmountExpressionEvaluator.evaluate("10 + 5 * 2")))
        // Parentheses: (10 + 5) * 2 = 30
        assertEquals(0, BigDecimal("30").compareTo(AmountExpressionEvaluator.evaluate("(10 + 5) * 2")))
    }

    @Test
    fun evaluate_tipTaxAndDiscountPercentages() {
        assertEquals(0, BigDecimal("51.75").compareTo(AmountExpressionEvaluator.evaluate("45 + 15%")))
        assertEquals(0, BigDecimal("160").compareTo(AmountExpressionEvaluator.evaluate("200 - 20%")))
        assertEquals(0, BigDecimal("15").compareTo(AmountExpressionEvaluator.evaluate("100 × 15%")))
        assertEquals(0, BigDecimal("0.5").compareTo(AmountExpressionEvaluator.evaluate("50%")))
    }

    @Test
    fun evaluate_gracefullyHandlesTrailingOperatorsAndDivideByZero() {
        // While typing "50 + ", live preview stays at 50
        assertEquals(0, BigDecimal("50").compareTo(AmountExpressionEvaluator.evaluate("50 + ")))
        assertEquals(0, BigDecimal("50").compareTo(AmountExpressionEvaluator.evaluate("50 ×")))
        assertNull(AmountExpressionEvaluator.evaluate("100 ÷ 0"))
        // Negative result clamped to 0 for currency amounts
        assertEquals(0, BigDecimal.ZERO.compareTo(AmountExpressionEvaluator.evaluate("10 - 25")))
    }

    @Test
    fun sanitizeAndAppendToken_normalizesOperators() {
        assertEquals("50+10%", AmountExpressionEvaluator.appendToken("50", "+10%"))
        // Replacing duplicate operators cleanly
        assertEquals("50×", AmountExpressionEvaluator.sanitizeExpressionInput("50+*"))
        assertEquals("12.5÷2", AmountExpressionEvaluator.sanitizeExpressionInput("12,5/2"))
        assertFalse(AmountExpressionEvaluator.isExpression("123.45"))
        assertTrue(AmountExpressionEvaluator.isExpression("123+5"))
    }
}
