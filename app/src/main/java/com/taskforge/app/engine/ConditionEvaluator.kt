package com.taskforge.app.engine

import com.taskforge.app.data.model.ActionCondition
import com.taskforge.app.data.model.ComparisonOp

object ConditionEvaluator {
    fun evaluate(
        condition: ActionCondition,
        localVars: Map<String, String>,
        globalVars: Map<String, String>,
        systemVars: Map<String, String>
    ): Boolean {
        val leftResolved = VariableResolver.resolve(condition.left, localVars, globalVars, systemVars)
        val rightResolved = VariableResolver.resolve(condition.right, localVars, globalVars, systemVars)
        return evaluateValues(condition.left, leftResolved, condition.operator, rightResolved)
    }

    fun evaluateValues(
        rawLeft: String,
        left: String,
        operator: ComparisonOp,
        right: String
    ): Boolean {
        return when (operator) {
            ComparisonOp.IS_SET -> VariableResolver.isResolvedValueSet(rawLeft, left)
            ComparisonOp.IS_NOT_SET -> !VariableResolver.isResolvedValueSet(rawLeft, left)
            ComparisonOp.EQUALS -> {
                val ln = left.toDoubleOrNull()
                val rn = right.toDoubleOrNull()
                if (ln != null && rn != null) ln == rn else left == right
            }
            ComparisonOp.NOT_EQUALS -> {
                val ln = left.toDoubleOrNull()
                val rn = right.toDoubleOrNull()
                if (ln != null && rn != null) ln != rn else left != right
            }
            ComparisonOp.GREATER_THAN -> compareNumericOrText(left, right) > 0
            ComparisonOp.LESS_THAN -> compareNumericOrText(left, right) < 0
            ComparisonOp.GREATER_OR_EQUAL -> compareNumericOrText(left, right) >= 0
            ComparisonOp.LESS_OR_EQUAL -> compareNumericOrText(left, right) <= 0
            ComparisonOp.CONTAINS -> left.contains(right, ignoreCase = true)
            ComparisonOp.NOT_CONTAINS -> !left.contains(right, ignoreCase = true)
            ComparisonOp.MATCHES_REGEX -> runCatching {
                Regex(right).containsMatchIn(left)
            }.getOrDefault(false)
        }
    }

    private fun compareNumericOrText(left: String, right: String): Int {
        val ln = left.toDoubleOrNull()
        val rn = right.toDoubleOrNull()
        return if (ln != null && rn != null) {
            ln.compareTo(rn)
        } else {
            left.compareTo(right)
        }
    }
}
