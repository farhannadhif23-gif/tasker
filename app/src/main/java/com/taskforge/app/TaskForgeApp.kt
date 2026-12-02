package com.taskforge.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import com.taskforge.app.data.db.TaskForgeDatabase
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.data.repository.AutomationRepository
import com.taskforge.app.engine.AndroidActionRunner
import com.taskforge.app.engine.AndroidSystemVariablesProvider
import com.taskforge.app.engine.AutomationEvent
import com.taskforge.app.engine.AutomationEventBus
import com.taskforge.app.engine.EngineStateHolder
import com.taskforge.app.engine.HabitLogic
import com.taskforge.app.engine.HabitStore
import com.taskforge.app.engine.LogSink
import com.taskforge.app.engine.TaskExecutor
import com.taskforge.app.engine.TaskStore
import com.taskforge.app.engine.VariableStore
import com.taskforge.app.service.TaskForgeEngineService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    val database: TaskForgeDatabase = TaskForgeDatabase.getInstance(context)
    val repository: AutomationRepository = AutomationRepository(context, database)
    val stateHolder: EngineStateHolder = EngineStateHolder()
    val eventBus: AutomationEventBus = AutomationEventBus()
    val systemVariablesProvider: AndroidSystemVariablesProvider =
        AndroidSystemVariablesProvider(context, stateHolder)
    val actionRunner: AndroidActionRunner = AndroidActionRunner(context, stateHolder)

    private val taskStore = object : TaskStore {
        override suspend fun getTaskById(id: String): TaskEntity? = repository.getTaskById(id)
        override suspend fun getTaskByName(name: String): TaskEntity? = repository.getTaskByName(name)
    }

    private val variableStore = object : VariableStore {
        override suspend fun getAllGlobalVariables(): Map<String, String> =
            repository.getAllVariables().associate { it.name to it.value }

        override suspend fun setGlobalVariable(name: String, value: String) {
            repository.setVariable(name, value)
        }

        override suspend fun deleteGlobalVariable(name: String) {
            repository.deleteVariable(name)
        }
    }

    private val logSink = object : LogSink {
        override suspend fun recordLog(
            sourceType: String,
            sourceName: String,
            status: String,
            message: String,
            durationMs: Long
        ) {
            repository.appendLog(sourceType, sourceName, status, message, durationMs)
        }
    }

    private val habitStore = object : HabitStore {
        override suspend fun checkInByTitle(title: String, delta: Int): String? {
            val all = repository.getAllHabits()
            val target = if (title.isBlank()) all.firstOrNull()
            else all.firstOrNull { it.title.contains(title, ignoreCase = true) }
            target ?: return null
            val res = repository.checkInHabit(target.id, delta) ?: return null
            if (res.justCompletedToday) {
                eventBus.emit(AutomationEvent.HabitCompleted(res.updated.id, res.updated.title, res.updated.streakDays))
            }
            return "Habit '${res.updated.title}': ${res.updated.todayCount}/${res.updated.targetPerDay}"
        }
    }

    val taskExecutor: TaskExecutor = TaskExecutor(
        taskStore = taskStore,
        variableStore = variableStore,
        systemVariables = systemVariablesProvider,
        actionRunner = actionRunner,
        logSink = logSink,
        stateHolder = stateHolder,
        onGlobalVariableChanged = { name, value ->
            eventBus.emit(AutomationEvent.VariableChanged(name, value))
        },
        habitStore = habitStore
    )
}

class TaskForgeApp : Application() {
    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        container = AppContainer(this)

        appScope.launch {
            container.repository.ensureSeeded()
            if (container.repository.isEngineEnabled()) {
                startEngineService()
            }
        }

        appScope.launch {
            container.repository.habitsFlow.collect { rawHabits ->
                val today = HabitLogic.todayString()
                val yesterday = HabitLogic.yesterdayString()
                val normalized = rawHabits.map { HabitLogic.normalizeForDate(it, today, yesterday) }
                val doneToday = normalized.count { it.todayCount >= it.targetPerDay.coerceAtLeast(1) }
                val bestStreak = normalized.maxOfOrNull { it.bestStreakDays } ?: 0
                container.stateHolder.setHabitStats(doneToday, bestStreak)
            }
        }
    }

    fun startEngineService() {
        val intent = Intent(this, TaskForgeEngineService::class.java)
        runCatching {
            ContextCompat.startForegroundService(this, intent)
        }.onFailure { err ->
            appScope.launch {
                runCatching {
                    container.repository.appendLog(
                        sourceType = "ENGINE",
                        sourceName = "ForegroundService",
                        status = "ERROR",
                        message = "Gagal menjalankan layanan mesin: ${err.message ?: err::class.simpleName}",
                        durationMs = 0L
                    )
                }
            }
        }
    }

    fun stopEngineService() {
        val intent = Intent(this, TaskForgeEngineService::class.java)
        stopService(intent)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val engineChannel = NotificationChannel(
            CHANNEL_ENGINE,
            "Layanan Mesin TaskForge",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Notifikasi status latar belakang agar trigger tetap berjalan"
            setShowBadge(false)
        }
        val alertsChannel = NotificationChannel(
            AndroidActionRunner.CHANNEL_ALERTS,
            "Notifikasi Aksi TaskForge",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifikasi yang dibuat oleh Task automasi Anda"
        }
        nm.createNotificationChannel(engineChannel)
        nm.createNotificationChannel(alertsChannel)
    }

    companion object {
        const val CHANNEL_ENGINE = "taskforge_engine"
    }
}
