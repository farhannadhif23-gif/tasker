package com.taskforge.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.taskforge.app.data.db.TaskForgeDatabase
import com.taskforge.app.data.model.ActionCondition
import com.taskforge.app.data.model.ActionStep
import com.taskforge.app.data.model.ActionType
import com.taskforge.app.data.model.ComparisonOp
import com.taskforge.app.data.model.HabitEntity
import com.taskforge.app.data.model.ProfileConstraint
import com.taskforge.app.data.model.ProfileEntity
import com.taskforge.app.data.model.ProjectEntity
import com.taskforge.app.data.model.RunLogEntity
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.data.model.TriggerConfig
import com.taskforge.app.data.model.TriggerType
import com.taskforge.app.data.model.VariableEntity
import com.taskforge.app.engine.HabitCheckInResult
import com.taskforge.app.engine.HabitLogic
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import java.util.UUID

class AutomationRepository(
    context: Context,
    private val db: TaskForgeDatabase
) {
    private val prefs = context.getSharedPreferences("taskforge_prefs", Context.MODE_PRIVATE)
    private val projectDao = db.projectDao()
    private val profileDao = db.profileDao()
    private val taskDao = db.taskDao()
    private val variableDao = db.variableDao()
    private val runLogDao = db.runLogDao()
    private val habitDao = db.habitDao()

    val projectsFlow: Flow<List<ProjectEntity>> = projectDao.observeAll()
    val profilesFlow: Flow<List<ProfileEntity>> = profileDao.observeAll()
    val tasksFlow: Flow<List<TaskEntity>> = taskDao.observeAll()
    val variablesFlow: Flow<List<VariableEntity>> = variableDao.observeAll()
    val logsFlow: Flow<List<RunLogEntity>> = runLogDao.observeRecent()
    val habitsFlow: Flow<List<HabitEntity>> = habitDao.observeAll()

    fun isEngineEnabled(): Boolean = prefs.getBoolean(KEY_ENGINE_ENABLED, true)

    fun setEngineEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENGINE_ENABLED, enabled).apply()
    }

    suspend fun ensureSeeded() {
        val projects = projectDao.getAll()
        if (projects.isEmpty()) {
            projectDao.upsert(ProjectEntity(id = DEFAULT_PROJECT_ID, name = "Utama", icon = "bolt"))
        }
        if (!prefs.getBoolean(KEY_SEEDED, false)) {
            val existingTasks = taskDao.getAll()
            val existingProfiles = profileDao.getAll()
            if (existingTasks.isEmpty() && existingProfiles.isEmpty()) {
                val demoTaskId = UUID.randomUUID().toString()
                val demoActions = listOf(
                    ActionStep(
                        type = ActionType.VAR_SET,
                        params = mapOf("name" to "%pesan", "value" to "Halo dari TaskForge! Baterai: %BATT%")
                    ),
                    ActionStep(
                        type = ActionType.IF,
                        condition = ActionCondition("%BATT", ComparisonOp.LESS_OR_EQUAL, "25")
                    ),
                    ActionStep(
                        type = ActionType.NOTIFY,
                        params = mapOf("title" to "Baterai Mulai Rendah", "text" to "%pesan")
                    ),
                    ActionStep(type = ActionType.ELSE),
                    ActionStep(
                        type = ActionType.FLASH,
                        params = mapOf("message" to "%pesan")
                    ),
                    ActionStep(type = ActionType.END_IF),
                    ActionStep(
                        type = ActionType.LOG_MESSAGE,
                        params = mapOf("message" to "Demo Task selesai dieksekusi pukul %TIME.")
                    )
                )
                val now = System.currentTimeMillis()
                taskDao.upsert(
                    TaskEntity(
                        id = demoTaskId,
                        projectId = DEFAULT_PROJECT_ID,
                        name = "Demo Cek Baterai",
                        actionsJson = encodeActions(demoActions),
                        isFavorite = true,
                        createdAt = now,
                        updatedAt = now
                    )
                )

                val preset = PresetTemplates.instantiate("battery_saver", DEFAULT_PROJECT_ID)
                preset.tasks.forEach { taskDao.upsert(it) }
                profileDao.upsert(preset.profile.copy(enabled = false))

                variableDao.upsert(
                    VariableEntity(
                        name = "%RunCount",
                        value = "0",
                        projectId = DEFAULT_PROJECT_ID,
                        updatedAt = now
                    )
                )
            }
            prefs.edit().putBoolean(KEY_SEEDED, true).apply()
        }

        if (!prefs.getBoolean(KEY_SEEDED_HABITS_V4, false)) {
            if (habitDao.getAll().isEmpty()) {
                seedDefaultHabitsInternal()
            }
            prefs.edit().putBoolean(KEY_SEEDED_HABITS_V4, true).apply()
        }
    }

    suspend fun seedDefaultHabits() {
        seedDefaultHabitsInternal()
    }

    private suspend fun seedDefaultHabitsInternal() {
        val now = System.currentTimeMillis()
        val today = HabitLogic.todayString(now)
        val yesterday = HabitLogic.yesterdayString(now)

        val existingFocus = taskDao.getByName("Mode Fokus Kerja")
        val focusTaskId = existingFocus?.id ?: UUID.randomUUID().toString()
        if (existingFocus == null) {
            val focusActions = listOf(
                ActionStep(type = ActionType.SET_RINGER_MODE, params = mapOf("mode" to "VIBRATE")),
                ActionStep(type = ActionType.SET_VOLUME, params = mapOf("stream" to "MUSIC", "percent" to "35")),
                ActionStep(type = ActionType.FLASH, params = mapOf("message" to "Mode Fokus Aktif! Semangat kerjanya."))
            )
            taskDao.upsert(
                TaskEntity(
                    id = focusTaskId,
                    projectId = DEFAULT_PROJECT_ID,
                    name = "Mode Fokus Kerja",
                    actionsJson = encodeActions(focusActions),
                    isFavorite = true,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        val existingSleep = taskDao.getByName("Mode Detox Tidur")
        val sleepTaskId = existingSleep?.id ?: UUID.randomUUID().toString()
        if (existingSleep == null) {
            val sleepActions = listOf(
                ActionStep(type = ActionType.SET_RINGER_MODE, params = mapOf("mode" to "VIBRATE")),
                ActionStep(type = ActionType.SET_BRIGHTNESS, params = mapOf("mode" to "MANUAL", "level" to "30")),
                ActionStep(type = ActionType.NOTIFY, params = mapOf("title" to "Waktunya Istirahat", "text" to "Detox gadget tercatat — selamat beristirahat!"))
            )
            taskDao.upsert(
                TaskEntity(
                    id = sleepTaskId,
                    projectId = DEFAULT_PROJECT_ID,
                    name = "Mode Detox Tidur",
                    actionsJson = encodeActions(sleepActions),
                    createdAt = now,
                    updatedAt = now + 1
                )
            )
        }

        val existingReward = taskDao.getByName("Apresiasi Habit Selesai")
        val rewardTaskId = existingReward?.id ?: UUID.randomUUID().toString()
        if (existingReward == null) {
            val rewardActions = listOf(
                ActionStep(type = ActionType.VIBRATE, params = mapOf("durationMs" to "150,80,150")),
                ActionStep(type = ActionType.NOTIFY, params = mapOf("title" to "Target Habit Tercapai!", "text" to "Keren! Streak harian Anda bertambah."))
            )
            taskDao.upsert(
                TaskEntity(
                    id = rewardTaskId,
                    projectId = DEFAULT_PROJECT_ID,
                    name = "Apresiasi Habit Selesai",
                    actionsJson = encodeActions(rewardActions),
                    createdAt = now,
                    updatedAt = now + 2
                )
            )
        }

        val hasHabitProfile = profileDao.getAll().any {
            it.name.equals("Notifikasi Selamat Saat Habit Selesai", ignoreCase = true)
        }
        if (!hasHabitProfile) {
            profileDao.upsert(
                ProfileEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = DEFAULT_PROJECT_ID,
                    name = "Notifikasi Selamat Saat Habit Selesai",
                    enabled = true,
                    triggerType = TriggerType.HABIT_COMPLETED.name,
                    triggerConfigJson = encodeTriggerConfig(TriggerConfig(mapOf("habitTitle" to ""))),
                    entryTaskId = rewardTaskId,
                    cooldownSeconds = 2,
                    priority = 6
                )
            )
        }

        val defaults = listOf(
            HabitEntity(
                id = UUID.randomUUID().toString(),
                projectId = DEFAULT_PROJECT_ID,
                title = "Minum Air Putih 8 Gelas",
                description = "Jaga hidrasi sepanjang hari (target 8 gelas).",
                category = "Kesehatan",
                targetPerDay = 8,
                todayCount = 2,
                lastCheckInDate = today,
                streakDays = 3,
                bestStreakDays = 5,
                completedDatesCsv = yesterday,
                createdAt = now
            ),
            HabitEntity(
                id = UUID.randomUUID().toString(),
                projectId = DEFAULT_PROJECT_ID,
                title = "Fokus Kerja / Belajar (Deep Work)",
                description = "Otomatis jalankan 'Mode Fokus Kerja' saat check-in.",
                category = "Produktif",
                targetPerDay = 2,
                todayCount = 0,
                lastCheckInDate = today,
                streakDays = 1,
                bestStreakDays = 3,
                completedDatesCsv = yesterday,
                linkedTaskId = focusTaskId,
                createdAt = now + 1
            ),
            HabitEntity(
                id = UUID.randomUUID().toString(),
                projectId = DEFAULT_PROJECT_ID,
                title = "Olahraga / Stretching 15 Menit",
                description = "Peregangan ringan atau jalan kaki harian.",
                category = "Kesehatan",
                targetPerDay = 1,
                todayCount = 0,
                lastCheckInDate = today,
                streakDays = 2,
                bestStreakDays = 4,
                completedDatesCsv = yesterday,
                createdAt = now + 2
            ),
            HabitEntity(
                id = UUID.randomUUID().toString(),
                projectId = DEFAULT_PROJECT_ID,
                title = "Baca Buku / Artikel 20 Menit",
                description = "Bisa otomatis check-in lewat aksi Check-in Habit.",
                category = "Belajar",
                targetPerDay = 1,
                todayCount = 0,
                lastCheckInDate = today,
                streakDays = 0,
                bestStreakDays = 2,
                createdAt = now + 3
            ),
            HabitEntity(
                id = UUID.randomUUID().toString(),
                projectId = DEFAULT_PROJECT_ID,
                title = "Detox Gadget Sebelum Tidur",
                description = "Otomatis redupkan layar & aktifkan mode Getar.",
                category = "Istirahat",
                targetPerDay = 1,
                todayCount = 0,
                lastCheckInDate = today,
                streakDays = 0,
                bestStreakDays = 1,
                linkedTaskId = sleepTaskId,
                createdAt = now + 4
            )
        )
        habitDao.upsertAll(defaults)
    }

    // Habits
    suspend fun getAllHabits(): List<HabitEntity> = habitDao.getAll()
    suspend fun getHabitById(id: String): HabitEntity? = habitDao.getById(id)
    suspend fun getHabitByTitle(title: String): HabitEntity? = habitDao.getByTitle(title)
    suspend fun saveHabit(habit: HabitEntity) = habitDao.upsert(habit)
    suspend fun deleteHabit(id: String) = habitDao.deleteById(id)

    suspend fun checkInHabit(habitId: String, delta: Int = 1): HabitCheckInResult? {
        val current = habitDao.getById(habitId) ?: return null
        val today = HabitLogic.todayString()
        val yesterday = HabitLogic.yesterdayString()
        val res = HabitLogic.recordCheckIn(current, today, yesterday, delta)
        habitDao.upsert(res.updated)
        return res
    }

    suspend fun resetHabitToday(habitId: String): HabitEntity? {
        val current = habitDao.getById(habitId) ?: return null
        val updated = HabitLogic.resetToday(current, HabitLogic.todayString(), HabitLogic.yesterdayString())
        habitDao.upsert(updated)
        return updated
    }

    // Projects
    suspend fun getProjects(): List<ProjectEntity> = projectDao.getAll()

    suspend fun createProject(name: String): ProjectEntity {
        val project = ProjectEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { "Proyek Baru" }
        )
        projectDao.upsert(project)
        return project
    }

    suspend fun renameProject(project: ProjectEntity, newName: String) {
        projectDao.upsert(project.copy(name = newName.trim().ifEmpty { project.name }))
    }

    suspend fun deleteProject(projectId: String) {
        if (projectId == DEFAULT_PROJECT_ID) return
        db.withTransaction {
            profileDao.deleteByProject(projectId)
            taskDao.deleteByProject(projectId)
            variableDao.deleteByProject(projectId)
            habitDao.deleteByProject(projectId)
            projectDao.deleteById(projectId)
        }
    }

    // Profiles
    suspend fun getAllProfiles(): List<ProfileEntity> = profileDao.getAll()
    suspend fun getEnabledProfiles(): List<ProfileEntity> = profileDao.getEnabled()
    suspend fun getProfileById(id: String): ProfileEntity? = profileDao.getById(id)
    suspend fun saveProfile(profile: ProfileEntity) = profileDao.upsert(profile)
    suspend fun setProfileEnabled(id: String, enabled: Boolean) = profileDao.setEnabled(id, enabled)
    suspend fun updateProfileRuntimeState(id: String, active: Boolean, triggeredAt: Long) =
        profileDao.updateRuntimeState(id, active, triggeredAt)

    suspend fun deleteProfile(id: String) = profileDao.deleteById(id)

    // Tasks
    suspend fun getAllTasks(): List<TaskEntity> = taskDao.getAll()
    suspend fun getTaskById(id: String): TaskEntity? = taskDao.getById(id)
    suspend fun getTaskByName(name: String): TaskEntity? = taskDao.getByName(name)
    suspend fun saveTask(task: TaskEntity) = taskDao.upsert(task.copy(updatedAt = System.currentTimeMillis()))
    suspend fun setTaskFavorite(id: String, favorite: Boolean) = taskDao.setFavorite(id, favorite)

    suspend fun duplicateTask(source: TaskEntity): TaskEntity {
        val now = System.currentTimeMillis()
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            name = "${source.name} (Salinan)",
            createdAt = now,
            updatedAt = now
        )
        taskDao.upsert(copy)
        return copy
    }

    suspend fun deleteTask(id: String) = taskDao.deleteById(id)

    // Variables
    suspend fun getAllVariables(): List<VariableEntity> = variableDao.getAll()
    suspend fun getVariable(name: String): VariableEntity? = variableDao.getByName(name)

    suspend fun setVariable(name: String, value: String, projectId: String = DEFAULT_PROJECT_ID) {
        val normalized = normalizeVarName(name)
        variableDao.upsert(
            VariableEntity(
                name = normalized,
                value = value,
                projectId = projectId,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteVariable(name: String) = variableDao.deleteByName(normalizeVarName(name))

    // Logs
    suspend fun appendLog(
        sourceType: String,
        sourceName: String,
        status: String,
        message: String,
        durationMs: Long = 0L
    ) {
        runLogDao.insert(
            RunLogEntity(
                timestamp = System.currentTimeMillis(),
                sourceType = sourceType,
                sourceName = sourceName,
                status = status,
                message = message,
                durationMs = durationMs
            )
        )
        runLogDao.pruneOld()
    }

    suspend fun clearLogs() = runLogDao.clearAll()

    // Templates
    suspend fun importTemplate(templateId: String, projectId: String): ProfileEntity {
        val bundle = PresetTemplates.instantiate(templateId, projectId)
        bundle.tasks.forEach { taskDao.upsert(it) }
        profileDao.upsert(bundle.profile)
        return bundle.profile
    }

    // Backup
    suspend fun exportBackupJson(): String {
        return BackupManager.encodeBackup(
            projects = projectDao.getAll(),
            profiles = profileDao.getAll(),
            tasks = taskDao.getAll(),
            variables = variableDao.getAll(),
            habits = habitDao.getAll()
        )
    }

    suspend fun importBackupJson(rawJson: String, replaceExisting: Boolean): Result<TaskForgeBackup> {
        val decoded = BackupManager.decodeBackup(rawJson)
        return decoded.onSuccess { backup ->
            db.withTransaction {
                if (replaceExisting) {
                    profileDao.clearAll()
                    taskDao.clearAll()
                    variableDao.clearAll()
                    habitDao.clearAll()
                    projectDao.clearAll()
                }
                if (backup.projects.isNotEmpty()) {
                    projectDao.upsertAll(backup.projects)
                } else if (projectDao.getAll().isEmpty()) {
                    projectDao.upsert(ProjectEntity(id = DEFAULT_PROJECT_ID, name = "Utama"))
                }
                taskDao.upsertAll(backup.tasks)
                profileDao.upsertAll(backup.profiles)
                variableDao.upsertAll(backup.variables)
                if (backup.habits.isNotEmpty()) {
                    habitDao.upsertAll(backup.habits)
                }
            }
        }
    }

    fun decodeActions(actionsJson: String): List<ActionStep> {
        return runCatching {
            BackupManager.json.decodeFromString<List<ActionStep>>(actionsJson)
        }.getOrDefault(emptyList())
    }

    fun encodeActions(actions: List<ActionStep>): String =
        BackupManager.json.encodeToString(actions)

    fun decodeTriggerConfig(jsonStr: String): TriggerConfig {
        return runCatching {
            BackupManager.json.decodeFromString<TriggerConfig>(jsonStr)
        }.getOrDefault(TriggerConfig())
    }

    fun encodeTriggerConfig(config: TriggerConfig): String =
        BackupManager.json.encodeToString(config)

    fun decodeConstraints(jsonStr: String): List<ProfileConstraint> {
        return runCatching {
            BackupManager.json.decodeFromString<List<ProfileConstraint>>(jsonStr)
        }.getOrDefault(emptyList())
    }

    fun encodeConstraints(constraints: List<ProfileConstraint>): String =
        BackupManager.json.encodeToString(constraints)

    companion object {
        const val DEFAULT_PROJECT_ID = "default"
        private const val KEY_SEEDED = "seeded_v1"
        private const val KEY_SEEDED_HABITS_V4 = "seeded_habits_v4"
        private const val KEY_ENGINE_ENABLED = "engine_enabled"

        fun normalizeVarName(raw: String): String {
            val trimmed = raw.trim().replace(" ", "_")
            return if (trimmed.startsWith("%")) trimmed else "%$trimmed"
        }
    }
}
