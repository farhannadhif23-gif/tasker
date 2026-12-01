package com.taskforge.app.engine

import com.taskforge.app.data.model.HabitEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class HabitCheckInResult(
    val updated: HabitEntity,
    val justCompletedToday: Boolean
)

object HabitLogic {
    fun todayString(nowMs: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
    }

    fun yesterdayString(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun last7Dates(nowMs: Long = System.currentTimeMillis()): List<String> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return (6 downTo 0).map { daysAgo ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMs
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }
            fmt.format(cal.time)
        }
    }

    fun normalizeForDate(
        habit: HabitEntity,
        todayDate: String,
        yesterdayDate: String
    ): HabitEntity {
        val completedSet = parseCompletedDates(habit.completedDatesCsv)
        val countForToday = if (habit.lastCheckInDate == todayDate) habit.todayCount else 0
        val streakStillValid = todayDate in completedSet || yesterdayDate in completedSet
        val normalizedStreak = if (streakStillValid) habit.streakDays else 0
        return habit.copy(
            todayCount = countForToday,
            streakDays = normalizedStreak
        )
    }

    fun recordCheckIn(
        habit: HabitEntity,
        todayDate: String,
        yesterdayDate: String,
        delta: Int = 1
    ): HabitCheckInResult {
        val norm = normalizeForDate(habit, todayDate, yesterdayDate)
        val target = norm.targetPerDay.coerceAtLeast(1)
        val wasDone = norm.todayCount >= target
        val nextCount = (norm.todayCount + delta.coerceAtLeast(1)).coerceAtMost(target * 5)
        val nowDone = nextCount >= target
        val justCompletedToday = !wasDone && nowDone

        val existingDates = parseCompletedDates(norm.completedDatesCsv).toMutableSet()
        var nextStreak = norm.streakDays
        var nextBest = norm.bestStreakDays

        if (justCompletedToday) {
            nextStreak = if (yesterdayDate in existingDates) {
                norm.streakDays + 1
            } else {
                maxOf(1, norm.streakDays)
            }
            nextBest = maxOf(norm.bestStreakDays, nextStreak)
            existingDates.add(todayDate)
        }

        val trimmedCsv = existingDates
            .sorted()
            .takeLast(30)
            .joinToString(",")

        return HabitCheckInResult(
            updated = norm.copy(
                todayCount = nextCount,
                lastCheckInDate = todayDate,
                streakDays = nextStreak,
                bestStreakDays = nextBest,
                completedDatesCsv = trimmedCsv
            ),
            justCompletedToday = justCompletedToday
        )
    }

    fun resetToday(
        habit: HabitEntity,
        todayDate: String,
        yesterdayDate: String
    ): HabitEntity {
        val existingDates = parseCompletedDates(habit.completedDatesCsv).toMutableSet()
        val wasCompletedToday = existingDates.remove(todayDate)
        val nextStreak = if (wasCompletedToday) {
            if (yesterdayDate in existingDates) (habit.streakDays - 1).coerceAtLeast(0) else 0
        } else {
            habit.streakDays
        }
        return habit.copy(
            todayCount = 0,
            lastCheckInDate = todayDate,
            streakDays = nextStreak,
            completedDatesCsv = existingDates.sorted().takeLast(30).joinToString(",")
        )
    }

    fun last7DaysMatrix(completedDatesCsv: String, dates: List<String>): List<Boolean> {
        val set = parseCompletedDates(completedDatesCsv)
        return dates.map { it in set }
    }

    fun parseCompletedDates(csv: String): Set<String> {
        return csv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }
}
