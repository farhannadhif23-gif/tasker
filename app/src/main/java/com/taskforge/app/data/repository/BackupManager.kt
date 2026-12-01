package com.taskforge.app.data.repository

import com.taskforge.app.data.model.HabitEntity
import com.taskforge.app.data.model.ProfileEntity
import com.taskforge.app.data.model.ProjectEntity
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.data.model.VariableEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class TaskForgeBackup(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val projects: List<ProjectEntity> = emptyList(),
    val profiles: List<ProfileEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val variables: List<VariableEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList()
)

object BackupManager {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun encodeBackup(
        projects: List<ProjectEntity>,
        profiles: List<ProfileEntity>,
        tasks: List<TaskEntity>,
        variables: List<VariableEntity>,
        habits: List<HabitEntity> = emptyList(),
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val bundle = TaskForgeBackup(
            version = 2,
            exportedAt = exportedAt,
            projects = projects,
            profiles = profiles,
            tasks = tasks,
            variables = variables,
            habits = habits
        )
        return json.encodeToString(bundle)
    }

    fun decodeBackup(rawJson: String): Result<TaskForgeBackup> {
        return runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.startsWith("{")) { "Format JSON tidak valid: harus berupa objek JSON." }
            val parsed = json.decodeFromString<TaskForgeBackup>(trimmed)
            require(parsed.version >= 1) { "Versi backup tidak didukung: ${parsed.version}" }
            parsed
        }
    }
}
