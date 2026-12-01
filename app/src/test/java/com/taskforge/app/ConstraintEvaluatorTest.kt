package com.taskforge.app

import com.taskforge.app.data.model.ActionCondition
import com.taskforge.app.data.model.ComparisonOp
import com.taskforge.app.data.model.ConstraintType
import com.taskforge.app.data.model.ProfileConstraint
import com.taskforge.app.engine.ConstraintEvaluator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConstraintEvaluatorTest {
    @Test
    fun `handles normal and midnight-wrapping time ranges`() {
        val nightConstraint = ProfileConstraint(
            type = ConstraintType.TIME_RANGE,
            startTime = "22:00",
            endTime = "06:00"
        )
        // 23:30 = 1410 min -> inside
        assertTrue(ConstraintEvaluator.evaluateSingle(nightConstraint, emptyMap(), emptyMap(), 23 * 60 + 30, 1))
        // 02:15 = 135 min -> inside
        assertTrue(ConstraintEvaluator.evaluateSingle(nightConstraint, emptyMap(), emptyMap(), 2 * 60 + 15, 1))
        // 14:00 = 840 min -> outside
        assertFalse(ConstraintEvaluator.evaluateSingle(nightConstraint, emptyMap(), emptyMap(), 14 * 60, 1))
    }

    @Test
    fun `evaluates ALL (AND) and ANY (OR) multi-constraints with days and variables`() {
        val constraints = listOf(
            ProfileConstraint(type = ConstraintType.DAYS_OF_WEEK, days = "1,2,3,4,5"),
            ProfileConstraint(
                type = ConstraintType.CONDITION,
                condition = ActionCondition("%WIFI", ComparisonOp.EQUALS, "ON")
            )
        )
        val sysOn = mapOf("%WIFI" to "ON")
        val sysOff = mapOf("%WIFI" to "OFF")

        // Weekday + WiFi ON -> ALL true
        assertTrue(ConstraintEvaluator.evaluateAll(constraints, "ALL", emptyMap(), sysOn, 600, 3))
        // Weekday + WiFi OFF -> ALL false, ANY true
        assertFalse(ConstraintEvaluator.evaluateAll(constraints, "ALL", emptyMap(), sysOff, 600, 3))
        assertTrue(ConstraintEvaluator.evaluateAll(constraints, "ANY", emptyMap(), sysOff, 600, 3))
        // Sunday + WiFi OFF -> ANY false
        assertFalse(ConstraintEvaluator.evaluateAll(constraints, "ANY", emptyMap(), sysOff, 600, 7))
    }
}
