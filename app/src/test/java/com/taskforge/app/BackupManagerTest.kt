package com.taskforge.app

import com.taskforge.app.data.model.ActionCondition
import com.taskforge.app.data.model.ActionStep
import com.taskforge.app.data.model.ActionType
import com.taskforge.app.data.model.ComparisonOp
import com.taskforge.app.data.model.HabitEntity
import com.taskforge.app.data.model.ProfileEntity
import com.taskforge.app.data.model.ProjectEntity
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.data.model.VariableEntity
import com.taskforge.app.data.repository.BackupManager
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {
    @Test
    fun `round trips projects profiles tasks and variables via JSON`() {
        val steps = listOf(
            ActionStep(
                id = "s1",
                type = ActionType.NOTIFY,
                params = mapOf("title" to "Halo", "text" to "%BATT%"),
                condition = ActionCondition("%BATT", ComparisonOp.LESS_OR_EQUAL, "20")
            )
        )
        val projects = listOf(ProjectEntity(id = "default", name = "Utama"))
        val tasks = listOf(
            TaskEntity(id = "t1", projectId = "default", name = "Cek", actionsJson = BackupManager.json.encodeToString(steps))
        )
        val profiles = listOf(
            ProfileEntity(
                id = "p1",
                projectId = "default",
                name = "Hemat",
                triggerType = "BATTERY_LEVEL",
                triggerConfigJson = """{"params":{"op":"LESS_OR_EQUAL","level":"20"}}""",
                entryTaskId = "t1"
            )
        )
        val vars = listOf(VariableEntity(name = "%Mode", value = "ECO"))

        val encoded = BackupManager.encodeBackup(projects, profiles, tasks, vars, exportedAt = 123456L)
        val decoded = BackupManager.decodeBackup(encoded)

        assertTrue(decoded.isSuccess)
        val bundle = decoded.getOrThrow()
        assertEquals(123456L, bundle.exportedAt)
        assertEquals(projects, bundle.projects)
        assertEquals(profiles, bundle.profiles)
        assertEquals(tasks, bundle.tasks)
        assertEquals(vars, bundle.variables)
    }

    @Test
    fun `rejects malformed backup JSON cleanly`() {
        val result = BackupManager.decodeBackup("bukan json")
        assertTrue(result.isFailure)
    }

    @Test
    fun `round trips v2 backup including habits`() {
        val habits = listOf(
            HabitEntity(id = "h1", title = "Minum Air", targetPerDay = 8, streakDays = 4, bestStreakDays = 7)
        )
        val encoded = BackupManager.encodeBackup(
            projects = listOf(ProjectEntity(id = "default", name = "Utama")),
            profiles = emptyList(),
            tasks = emptyList(),
            variables = emptyList(),
            habits = habits,
            exportedAt = 999L
        )
        val decoded = BackupManager.decodeBackup(encoded)
        assertTrue(decoded.isSuccess)
        assertEquals(habits, decoded.getOrThrow().habits)
    }
}
