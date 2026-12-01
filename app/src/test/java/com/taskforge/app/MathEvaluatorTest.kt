package com.taskforge.app

import com.taskforge.app.engine.MathEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MathEvaluatorTest {
    @Test
    fun `evaluates operator precedence and parentheses`() {
        assertEquals("14", MathEvaluator.evaluateFormatted("2 + 3 * 4"))
        assertEquals("20", MathEvaluator.evaluateFormatted("(2 + 3) * 4"))
        assertEquals("7", MathEvaluator.evaluateFormatted("10 - 6 / 2"))
        assertEquals("1", MathEvaluator.evaluateFormatted("10 % 3"))
    }

    @Test
    fun `handles unary minus and decimals`() {
        assertEquals("-5", MathEvaluator.evaluateFormatted("-2 - 3"))
        assertEquals("7.5", MathEvaluator.evaluateFormatted("15 / 2"))
        assertEquals("6.25", MathEvaluator.evaluateFormatted("2.5 * 2.5"))
    }

    @Test
    fun `evaluates built-in math functions`() {
        assertEquals("4", MathEvaluator.evaluateFormatted("round(3.6)"))
        assertEquals("3", MathEvaluator.evaluateFormatted("floor(3.9)"))
        assertEquals("4", MathEvaluator.evaluateFormatted("ceil(3.1)"))
        assertEquals("9", MathEvaluator.evaluateFormatted("abs(-9)"))
        assertEquals("5", MathEvaluator.evaluateFormatted("sqrt(25)"))
        assertEquals("3", MathEvaluator.evaluateFormatted("min(3, 8)"))
        assertEquals("8", MathEvaluator.evaluateFormatted("max(3, 8)"))
    }

    @Test
    fun `throws on division by zero and malformed syntax`() {
        assertThrows(IllegalArgumentException::class.java) {
            MathEvaluator.evaluate("10 / 0")
        }
        assertThrows(IllegalArgumentException::class.java) {
            MathEvaluator.evaluate("(2 + 3")
        }
    }
}
