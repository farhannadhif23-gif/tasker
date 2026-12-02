package com.taskforge.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.taskforge.app.TaskForgeApp
import com.taskforge.app.data.model.ActionStep
import com.taskforge.app.data.model.HabitEntity
import com.taskforge.app.data.model.ProfileConstraint
import com.taskforge.app.data.model.ProfileEntity
import com.taskforge.app.data.model.ProjectEntity
import com.taskforge.app.data.model.RunLogEntity
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.data.model.TriggerConfig
import com.taskforge.app.data.model.TriggerType
import com.taskforge.app.data.model.VariableEntity
import com.taskforge.app.data.repository.AutomationRepository
import com.taskforge.app.engine.AutomationEvent
import com.taskforge.app.engine.EngineRuntimeState
import com.taskforge.app.engine.HabitLogic
import com.taskforge.app.engine.TriggerDecision
import com.taskforge.app.engine.TriggerMatcher
import com.taskforge.app.service.TaskWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class HomeUiState(
    val projects: List<ProjectEntity> = emptyList(),
    val selectedProjectId: String = AutomationRepository.DEFAULT_PROJECT_ID,
    val profiles: List<ProfileEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val allTasks: List<TaskEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    val variables: List<VariableEntity> = emptyList(),
    val logs: List<RunLogEntity> = emptyList(),
    val systemVars: Map<String, String> = emptyMap(),
    val runtime: EngineRuntimeState = EngineRuntimeState(),
    val engineEnabled: Boolean = true
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as TaskForgeApp
    private val repo = app.container.repository
    private val executor = app.container.taskExecutor
    private val systemProvider = app.container.systemVariablesProvider

    private val _selectedProjectId = MutableStateFlow(AutomationRepository.DEFAULT_PROJECT_ID)
    private val _systemVars = MutableStateFlow(systemProvider.getSnapshot())
    private var activeManualJob: Job? = null

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        repo.projectsFlow,
        _selectedProjectId,
        repo.profilesFlow,
        repo.tasksFlow,
        repo.habitsFlow,
        repo.variablesFlow,
        repo.logsFlow,
        _systemVars,
        app.container.stateHolder.state
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val projects = values[0] as List<ProjectEntity>
        val selectedId = values[1] as String
        @Suppress("UNCHECKED_CAST")
        val allProfiles = values[2] as List<ProfileEntity>
        @Suppress("UNCHECKED_CAST")
        val allTasks = values[3] as List<TaskEntity>
        @Suppress("UNCHECKED_CAST")
        val rawHabits = values[4] as List<HabitEntity>
        @Suppress("UNCHECKED_CAST")
        val vars = values[5] as List<VariableEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = values[6] as List<RunLogEntity>
        @Suppress("UNCHECKED_CAST")
        val sysVars = values[7] as Map<String, String>
        val runtime = values[8] as EngineRuntimeState

        val today = HabitLogic.todayString()
        val yesterday = HabitLogic.yesterdayString()
        val habits = rawHabits.map { HabitLogic.normalizeForDate(it, today, yesterday) }

        val validSelected = if (projects.any { it.id == selectedId }) selectedId
        else projects.firstOrNull()?.id ?: AutomationRepository.DEFAULT_PROJECT_ID

        HomeUiState(
            projects = projects,
            selectedProjectId = validSelected,
            profiles = allProfiles.filter { it.projectId == validSelected },
            tasks = allTasks.filter { it.projectId == validSelected },
            allTasks = allTasks,
            habits = habits,
            variables = vars,
            logs = logs,
            systemVars = sysVars,
            runtime = runtime,
            engineEnabled = runtime.isEngineDesiredEnabled
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    init {
        app.container.stateHolder.setEngineDesiredEnabled(repo.isEngineEnabled())
        viewModelScope.launch {
            repo.ensureSeeded()
            refreshSystemVars()
        }
    }

    fun selectProject(id: String) {
        _selectedProjectId.value = id
    }

    fun createProject(name: String) {
        viewModelScope.launch {
            val created = repo.createProject(name)
            _selectedProjectId.value = created.id
            _messages.tryEmit("Project '${created.name}' dibuat")
        }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            if (id == AutomationRepository.DEFAULT_PROJECT_ID) {
                _messages.tryEmit("Project Utama tidak bisa dihapus")
                return@launch
            }
            repo.deleteProject(id)
            _selectedProjectId.value = AutomationRepository.DEFAULT_PROJECT_ID
            _messages.tryEmit("Project dihapus")
        }
    }

    fun toggleEngine(enabled: Boolean) {
        app.container.stateHolder.setEngineDesiredEnabled(enabled)
        repo.setEngineEnabled(enabled)
        if (enabled) {
            app.startEngineService()
            _messages.tryEmit("Mesin TaskForge diaktifkan")
        } else {
            app.stopEngineService()
            _messages.tryEmit("Mesin TaskForge dimatikan")
        }
    }

    fun stopRunningTask() {
        val job = activeManualJob
        var stopped = false
        if (job != null && job.isActive) {
            job.cancel()
            activeManualJob = null
            stopped = true
        }
        if (app.container.stateHolder.cancelAllRunningJobs()) {
            stopped = true
        }
        if (stopped) {
            _messages.tryEmit("Task yang sedang berjalan dihentikan")
        } else {
            app.container.stateHolder.setRunningStep(null, -1, null)
            _messages.tryEmit("Status eksekusi direset")
        }
    }

    fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    fun simulateEvent(event: AutomationEvent, label: String) {
        viewModelScope.launch {
            val enabled = repo.getEnabledProfiles()
            val matched = enabled.mapNotNull { p ->
                val d = TriggerMatcher.evaluate(p, event, System.currentTimeMillis())
                if (d != TriggerDecision.NONE) "${p.name} ($d)" else null
            }
            if (event is AutomationEvent.NotificationPosted) {
                app.container.stateHolder.setLastNotification(event.packageName, event.title, event.text)
            } else if (event is AutomationEvent.AppChanged) {
                app.container.stateHolder.setCurrentApp(event.packageName)
            } else if (event is AutomationEvent.BluetoothChanged) {
                app.container.stateHolder.setLastBtDevice(event.deviceName)
            }
            app.container.eventBus.emit(event)
            refreshSystemVars()
            if (matched.isEmpty()) {
                _messages.tryEmit("Simulasi '$label': belum ada profile aktif yang cocok")
            } else {
                _messages.tryEmit("Simulasi '$label' memicu: ${matched.joinToString(", ")}")
            }
        }
    }

    fun refreshSystemVars() {
        _systemVars.value = systemProvider.getSnapshot()
    }

    // Profiles
    suspend fun getProfile(id: String): ProfileEntity? = repo.getProfileById(id)

    fun saveProfile(profile: ProfileEntity) {
        viewModelScope.launch {
            repo.saveProfile(profile)
            _messages.tryEmit("Profile '${profile.name}' disimpan")
        }
    }

    fun setProfileEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repo.setProfileEnabled(id, enabled)
        }
    }

    fun deleteProfile(id: String) {
        viewModelScope.launch {
            repo.deleteProfile(id)
            _messages.tryEmit("Profile dihapus")
        }
    }

    fun testRunProfile(profile: ProfileEntity) {
        viewModelScope.launch {
            val res = executor.executeTaskById(
                taskId = profile.entryTaskId,
                sourceType = "TEST_PROFILE",
                sourceName = profile.name
            )
            refreshSystemVars()
            _messages.tryEmit("Uji '${profile.name}': ${res.summary}")
        }
    }

    // Tasks
    suspend fun getTask(id: String): TaskEntity? = repo.getTaskById(id)

    suspend fun createEmptyTask(name: String): TaskEntity {
        val task = TaskEntity(
            id = UUID.randomUUID().toString(),
            projectId = uiState.value.selectedProjectId,
            name = name.trim().ifEmpty { "Task Baru" },
            actionsJson = "[]"
        )
        repo.saveTask(task)
        TaskWidgetProvider.requestRefresh(app)
        return task
    }

    fun saveTask(task: TaskEntity) {
        viewModelScope.launch {
            repo.saveTask(task)
            TaskWidgetProvider.requestRefresh(app)
            _messages.tryEmit("Task '${task.name}' disimpan")
        }
    }

    fun duplicateTask(task: TaskEntity) {
        viewModelScope.launch {
            repo.duplicateTask(task)
            _messages.tryEmit("Task '${task.name}' diduplikasi")
        }
    }

    fun toggleTaskFavorite(task: TaskEntity) {
        viewModelScope.launch {
            val next = !task.isFavorite
            repo.setTaskFavorite(task.id, next)
            TaskWidgetProvider.requestRefresh(app)
            _messages.tryEmit(if (next) "'${task.name}' disematkan ke Favorit & Quick Tile" else "'${task.name}' dilepas dari Favorit")
        }
    }

    fun deleteTask(id: String) {
        viewModelScope.launch {
            repo.deleteTask(id)
            TaskWidgetProvider.requestRefresh(app)
            _messages.tryEmit("Task dihapus")
        }
    }

    fun runTask(task: TaskEntity) {
        activeManualJob?.cancel()
        activeManualJob = viewModelScope.launch {
            try {
                val result = executor.executeTask(task, sourceType = "MANUAL", sourceName = task.name)
                refreshSystemVars()
                _messages.tryEmit(if (result.success) "Berhasil: ${result.summary}" else "Error: ${result.summary}")
            } catch (_: CancellationException) {
                refreshSystemVars()
            }
        }
    }

    fun runTaskActionsPreview(taskName: String, taskId: String, steps: List<ActionStep>) {
        activeManualJob?.cancel()
        activeManualJob = viewModelScope.launch {
            try {
                val existing = repo.getTaskById(taskId)
                val tempTask = existing?.copy(
                    name = taskName,
                    actionsJson = repo.encodeActions(steps)
                ) ?: TaskEntity(
                    id = taskId,
                    projectId = uiState.value.selectedProjectId,
                    name = taskName,
                    actionsJson = repo.encodeActions(steps)
                )
                repo.saveTask(tempTask)
                val result = executor.executeTask(tempTask, sourceType = "EDITOR", sourceName = taskName)
                refreshSystemVars()
                _messages.tryEmit(if (result.success) "Selesai: ${result.summary}" else "Error: ${result.summary}")
            } catch (_: CancellationException) {
                refreshSystemVars()
            }
        }
    }

    // Habits
    fun checkInHabit(habit: HabitEntity) {
        viewModelScope.launch {
            val res = repo.checkInHabit(habit.id, delta = 1) ?: return@launch
            if (res.justCompletedToday) {
                app.container.eventBus.emit(
                    AutomationEvent.HabitCompleted(res.updated.id, res.updated.title, res.updated.streakDays)
                )
            }
            val linkedId = res.updated.linkedTaskId
            if (!linkedId.isNullOrBlank()) {
                executor.executeTaskById(
                    taskId = linkedId,
                    sourceType = "HABIT",
                    sourceName = res.updated.title
                )
            }
            refreshSystemVars()
            _messages.tryEmit(
                if (res.justCompletedToday) "Target '${res.updated.title}' tercapai! Streak ${res.updated.streakDays} hari"
                else "Check-in '${res.updated.title}' (${res.updated.todayCount}/${res.updated.targetPerDay})"
            )
        }
    }

    fun resetHabitToday(habit: HabitEntity) {
        viewModelScope.launch {
            repo.resetHabitToday(habit.id)
            refreshSystemVars()
            _messages.tryEmit("Progress hari ini '${habit.title}' direset")
        }
    }

    fun saveHabit(
        existing: HabitEntity?,
        title: String,
        description: String,
        category: String,
        targetPerDay: Int,
        linkedTaskId: String?
    ) {
        viewModelScope.launch {
            val cleanTitle = title.trim().ifEmpty { "Habit Baru" }
            val entity = existing?.copy(
                title = cleanTitle,
                description = description.trim(),
                category = category,
                targetPerDay = targetPerDay.coerceIn(1, 20),
                linkedTaskId = linkedTaskId
            ) ?: HabitEntity(
                id = UUID.randomUUID().toString(),
                projectId = uiState.value.selectedProjectId,
                title = cleanTitle,
                description = description.trim(),
                category = category,
                targetPerDay = targetPerDay.coerceIn(1, 20),
                linkedTaskId = linkedTaskId,
                lastCheckInDate = HabitLogic.todayString()
            )
            repo.saveHabit(entity)
            _messages.tryEmit("Habit '${entity.title}' disimpan")
        }
    }

    fun deleteHabit(id: String) {
        viewModelScope.launch {
            repo.deleteHabit(id)
            _messages.tryEmit("Habit dihapus")
        }
    }

    fun seedDefaultHabits() {
        viewModelScope.launch {
            repo.seedDefaultHabits()
            _messages.tryEmit("5 Habit bawaan berhasil dimuat")
        }
    }

    // Variables
    fun setVariable(name: String, value: String) {
        viewModelScope.launch {
            val normalized = AutomationRepository.normalizeVarName(name)
            repo.setVariable(normalized, value, uiState.value.selectedProjectId)
            app.container.eventBus.emit(AutomationEvent.VariableChanged(normalized, value))
            _messages.tryEmit("Variabel $normalized disimpan")
        }
    }

    fun deleteVariable(name: String) {
        viewModelScope.launch {
            repo.deleteVariable(name)
            _messages.tryEmit("Variabel dihapus")
        }
    }

    // Logs
    fun clearLogs() {
        viewModelScope.launch {
            repo.clearLogs()
            _messages.tryEmit("Run Log dibersihkan")
        }
    }

    // Templates & Backup
    fun importTemplate(templateId: String) {
        viewModelScope.launch {
            val imported = repo.importTemplate(templateId, uiState.value.selectedProjectId)
            TaskWidgetProvider.requestRefresh(app)
            _messages.tryEmit("Template '${imported.name}' ditambahkan")
        }
    }

    suspend fun exportBackupJson(): String = repo.exportBackupJson()

    fun importBackupJson(rawJson: String, replaceExisting: Boolean) {
        viewModelScope.launch {
            val res = repo.importBackupJson(rawJson, replaceExisting)
            res.onSuccess { backup ->
                TaskWidgetProvider.requestRefresh(app)
                _messages.tryEmit(
                    "Backup diimpor: ${backup.profiles.size} profile, ${backup.tasks.size} task"
                )
            }.onFailure { err ->
                _messages.tryEmit("Gagal impor: ${err.message}")
            }
        }
    }

    fun decodeActions(json: String): List<ActionStep> = repo.decodeActions(json)
    fun encodeActions(steps: List<ActionStep>): String = repo.encodeActions(steps)
    fun decodeTriggerConfig(json: String): TriggerConfig = repo.decodeTriggerConfig(json)
    fun encodeTriggerConfig(cfg: TriggerConfig): String = repo.encodeTriggerConfig(cfg)
    fun decodeConstraints(json: String): List<ProfileConstraint> = repo.decodeConstraints(json)
    fun encodeConstraints(list: List<ProfileConstraint>): String = repo.encodeConstraints(list)
    fun defaultTriggerConfig(type: TriggerType): TriggerConfig = when (type) {
        TriggerType.APP_OPENED -> TriggerConfig(mapOf("packageName" to ""))
        TriggerType.HABIT_COMPLETED -> TriggerConfig(mapOf("habitTitle" to ""))
        TriggerType.LOCATION_GEOFENCE -> TriggerConfig(mapOf("lat" to "-6.2088", "lng" to "106.8456", "radius" to "150", "mode" to "INSIDE"))
        TriggerType.TIME -> TriggerConfig(mapOf("hour" to "7", "minute" to "0", "days" to "1,2,3,4,5,6,7"))
        TriggerType.INTERVAL -> TriggerConfig(mapOf("minutes" to "30"))
        TriggerType.BATTERY_LEVEL -> TriggerConfig(mapOf("op" to "LESS_OR_EQUAL", "level" to "20"))
        TriggerType.POWER_STATE -> TriggerConfig(mapOf("state" to "CONNECTED"))
        TriggerType.WIFI_STATE -> TriggerConfig(mapOf("state" to "CONNECTED", "ssid" to ""))
        TriggerType.BLUETOOTH_DEVICE -> TriggerConfig(mapOf("state" to "CONNECTED", "deviceName" to ""))
        TriggerType.SCREEN_STATE -> TriggerConfig(mapOf("state" to "UNLOCKED"))
        TriggerType.HEADSET_STATE -> TriggerConfig(mapOf("state" to "CONNECTED"))
        TriggerType.NOTIFICATION_RECEIVED -> TriggerConfig(mapOf("packageFilter" to "", "titleContains" to "", "textContains" to ""))
        TriggerType.DEVICE_BOOT -> TriggerConfig()
        TriggerType.RINGER_MODE -> TriggerConfig(mapOf("mode" to "SILENT"))
        TriggerType.VARIABLE_VALUE -> TriggerConfig(mapOf("varName" to "%Status", "op" to "EQUALS", "value" to "1"))
        TriggerType.SHAKE -> TriggerConfig(mapOf("sensitivity" to "14"))
        TriggerType.INTENT_RECEIVED -> TriggerConfig(mapOf("profileKey" to ""))
    }
}
