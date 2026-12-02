package com.taskforge.app

import com.taskforge.app.data.model.HabitEntity
import com.taskforge.app.engine.HabitLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitLogicTest {
    @Test
    fun `check-in increments count, completes target, and updates streak`() {
        val base = HabitEntity(
            id = "h1",
            title = "Minum Air",
            targetPerDay = 2,
            todayCount = 0,
            lastCheckInDate = "2026-11-28",
            streakDays = 2,
            bestStreakDays = 2,
            completedDatesCsv = "2026-11-28"
        )

        val step1 = HabitLogic.recordCheckIn(base, todayDate = "2026-11-29", yesterdayDate = "2026-11-28")
        assertFalse(step1.justCompletedToday)
        assertEquals(1, step1.updated.todayCount)
        assertEquals(2, step1.updated.streakDays)

        val step2 = HabitLogic.recordCheckIn(step1.updated, todayDate = "2026-11-29", yesterdayDate = "2026-11-28")
        assertTrue(step2.justCompletedToday)
        assertEquals(2, step2.updated.todayCount)
        assertEquals(3, step2.updated.streakDays)
        assertEquals(3, step2.updated.bestStreakDays)
        assertTrue(step2.updated.completedDatesCsv.contains("2026-11-29"))

        // Additional check-in on the same day doesn't double-increment streak
        val step3 = HabitLogic.recordCheckIn(step2.updated, todayDate = "2026-11-29", yesterdayDate = "2026-11-28")
        assertFalse(step3.justCompletedToday)
        assertEquals(3, step3.updated.streakDays)
    }

    @Test
    fun `normalizeForDate resets todayCount on new day and resets streak if day missed`() {
        val oldHabit = HabitEntity(
            id = "h2",
            title = "Olahraga",
            targetPerDay = 1,
            todayCount = 1,
            lastCheckInDate = "2026-11-26",
            streakDays = 4,
            bestStreakDays = 4,
            completedDatesCsv = "2026-11-26"
        )
        val normalized = HabitLogic.normalizeForDate(oldHabit, todayDate = "2026-11-29", yesterdayDate = "2026-11-28")
        assertEquals(0, normalized.todayCount)
        assertEquals(0, normalized.streakDays)
        assertEquals(4, normalized.bestStreakDays)
    }

    @Test
    fun `resetToday clears today count and removes today from completed dates`() {
        val done = HabitEntity(
            id = "h3",
            title = "Baca Buku",
            targetPerDay = 1,
            todayCount = 1,
            lastCheckInDate = "2026-11-29",
            streakDays = 3,
            bestStreakDays = 3,
            completedDatesCsv = "2026-11-27,2026-11-28,2026-11-29"
        )
        val reset = HabitLogic.resetToday(done, todayDate = "2026-11-29", yesterdayDate = "2026-11-28")
        assertEquals(0, reset.todayCount)
        assertFalse(reset.completedDatesCsv.contains("2026-11-29"))
        assertEquals(2, reset.streakDays)
    }
}
