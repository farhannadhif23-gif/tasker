package com.taskforge.app.engine

import com.taskforge.app.data.model.ConstraintType
import com.taskforge.app.data.model.ProfileConstraint
import kotlinx.serialization.json.Json
import java.util.Calendar

object ConstraintEvaluator {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseConstraints(constraintsJson: String): List<ProfileConstraint> {
        return runCatching {
            json.decodeFromString<List<ProfileConstraint>>(constraintsJson)
        }.getOrDefault(emptyList())
    }

    fun evaluateAll(
        constraints: List<ProfileConstraint>,
        mode: String,
        globalVars: Map<String, String>,
        systemVars: Map<String, String>,
        currentMinuteOfDay: Int = currentMinuteOfDayNow(),
        currentDayOfWeek: Int = currentIsoDayNow()
    ): Boolean {
        if (constraints.isEmpty()) return true
        val results = constraints.map { c ->
            evaluateSingle(c, globalVars, systemVars, currentMinuteOfDay, currentDayOfWeek)
        }
        return if (mode.equals("ANY", ignoreCase = true)) {
            results.any { it }
        } else {
            results.all { it }
        }
    }

    fun evaluateSingle(
        constraint: ProfileConstraint,
        globalVars: Map<String, String>,
        systemVars: Map<String, String>,
        currentMinuteOfDay: Int,
        currentDayOfWeek: Int
    ): Boolean {
        return when (constraint.type) {
            ConstraintType.TIME_RANGE -> {
                val startMin = parseTimeToMinutes(constraint.startTime) ?: return true
                val endMin = parseTimeToMinutes(constraint.endTime) ?: return true
                if (startMin <= endMin) {
                    currentMinuteOfDay in startMin..endMin
                } else {
                    // Wraps across midnight, e.g. 22:00 to 06:00
                    currentMinuteOfDay >= startMin || currentMinuteOfDay <= endMin
                }
            }
            ConstraintType.DAYS_OF_WEEK -> {
                val allowed = constraint.days.split(",")
                    .mapNotNull { it.trim().toIntOrNull() }
                    .toSet()
                allowed.isEmpty() || allowed.contains(currentDayOfWeek)
            }
            ConstraintType.CONDITION -> {
                val cond = constraint.condition ?: return true
                ConditionEvaluator.evaluate(cond, emptyMap(), globalVars, systemVars)
            }
        }
    }

    fun parseTimeToMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
        val m = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
        return h * 60 + m
    }

    fun currentMinuteOfDayNow(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun currentIsoDayNow(): Int {
        val cal = Calendar.getInstance()
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
    }
}
