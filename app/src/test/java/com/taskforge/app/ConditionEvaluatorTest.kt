package com.taskforge.app

import com.taskforge.app.data.model.ActionCondition
import com.taskforge.app.data.model.ComparisonOp
import com.taskforge.app.engine.ConditionEvaluator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConditionEvaluatorTest {
    private val locals = mapOf("%msg" to "Halo TaskForge 42", "%empty" to "")
    private val globals = mapOf("%Level" to "10")
    private val system = mapOf("%BATT" to "20")

    @Test
    fun `evaluates numeric and equality operators`() {
        assertTrue(ConditionEvaluator.evaluate(ActionCondition("%BATT", ComparisonOp.EQUALS, "20"), locals, globals, system))
        assertTrue(ConditionEvaluator.evaluate(ActionCondition("%BATT", ComparisonOp.NOT_EQUALS, "25"), locals, globals, system))
        assertTrue(ConditionEvaluator.evaluate(ActionCondition("%BATT", ComparisonOp.GREATER_THAN, "9"), locals, globals, system))
        assertTrue(ConditionEvaluator.evaluate(ActionCondition("%Level", ComparisonOp.LESS_THAN, "20"), locals, globals, system))
        assertTrue(ConditionEvaluator.evaluate(ActionCondition("%BATT", ComparisonOp.GREATER_OR_EQUAL, "20"), locals, globals, system))
        assertTrue(ConditionEvaluator.evaluate(ActionCondition("%BATT", ComparisonOp.LESS_OR_EQUAL, "20"), locals, globals, system))
    }

    @Test
    fun `evaluates string, regex, and set checks`() {
        assertTrue(ConditionEvaluator.evaluate(ActionCondition("%msg", ComparisonOp.CONTAINS, "taskforge"), locals, globals, system))
        assertTrue(ConditionEvaluator.evaluate(ActionCondition("%msg", ComparisonOp.NOT_CONTAINS, "error"), locals, globals, system))
        assertTrue(ConditionEvaluator.evaluate(ActionCondition("%msg", ComparisonOp.MATCHES_REGEX, "\\d{2}$"), locals, globals, system))
        assertFalse(ConditionEvaluator.evaluate(ActionCondition("%msg", ComparisonOp.MATCHES_REGEX, "[invalid("), locals, globals, system))

        assertTrue(ConditionEvaluator.evaluate(ActionCondition("%msg", ComparisonOp.IS_SET), locals, globals, system))
        assertTrue(ConditionEvaluator.evaluate(ActionCondition("%unknown", ComparisonOp.IS_NOT_SET), locals, globals, system))
        assertTrue(ConditionEvaluator.evaluate(ActionCondition("%empty", ComparisonOp.IS_NOT_SET), locals, globals, system))
    }
}
