package com.taskforge.app.engine

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap

data class PickedCoordinates(
    val x1: Int,
    val y1: Int,
    val x2: Int? = null,
    val y2: Int? = null,
    val timestamp: Long = System.currentTimeMillis()
)

data class EngineRuntimeState(
    val isServiceRunning: Boolean = false,
    val isEngineDesiredEnabled: Boolean = true,
    val isAccessibilityRunning: Boolean = false,
    val runningTaskId: String? = null,
    val runningTaskName: String? = null,
    val runningStepIndex: Int = -1,
    val currentApp: String = "",
    val lastBtDevice: String = "",
    val lastLat: String = "",
    val lastLng: String = "",
    val habitDoneToday: Int = 0,
    val habitBestStreak: Int = 0,
    val lastNotifApp: String = "",
    val lastNotifTitle: String = "",
    val lastNotifText: String = "",
    val lastHttpStatus: String = "",
    val lastHttpData: String = ""
)

data class RunningTaskInfo(
    val taskId: String,
    val taskName: String,
    val stepIndex: Int
)

class EngineStateHolder {
    private val _state = MutableStateFlow(EngineRuntimeState())
    val state: StateFlow<EngineRuntimeState> = _state.asStateFlow()

    private val runningRuns = LinkedHashMap<String, RunningTaskInfo>()
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _pickedCoords = MutableSharedFlow<PickedCoordinates>(extraBufferCapacity = 8)
    val pickedCoords: SharedFlow<PickedCoordinates> = _pickedCoords.asSharedFlow()

    fun emitPickedCoordinates(coords: PickedCoordinates) {
        _pickedCoords.tryEmit(coords)
    }

    fun setServiceRunning(running: Boolean) {
        _state.update { it.copy(isServiceRunning = running) }
    }

    fun setEngineDesiredEnabled(enabled: Boolean) {
        _state.update { it.copy(isEngineDesiredEnabled = enabled) }
    }

    fun setAccessibilityRunning(running: Boolean) {
        _state.update { it.copy(isAccessibilityRunning = running) }
    }

    fun setCurrentApp(pkg: String) {
        _state.update { it.copy(currentApp = pkg) }
    }

    fun setLastBtDevice(deviceName: String) {
        _state.update { it.copy(lastBtDevice = deviceName) }
    }

    fun setLastLocation(lat: Double, lng: Double) {
        _state.update {
            it.copy(
                lastLat = String.format(java.util.Locale.US, "%.6f", lat),
                lastLng = String.format(java.util.Locale.US, "%.6f", lng)
            )
        }
    }

    fun setRunningStep(taskId: String?, stepIndex: Int, taskName: String? = null) {
        if (taskId == null) {
            synchronized(runningRuns) { runningRuns.clear() }
            _state.update {
                it.copy(runningTaskId = null, runningTaskName = null, runningStepIndex = -1)
            }
            return
        }
        setRunningStep(runKey = taskId, taskId = taskId, stepIndex = stepIndex, taskName = taskName ?: taskId)
    }

    fun setRunningStep(runKey: String, taskId: String, stepIndex: Int, taskName: String) {
        val latest = synchronized(runningRuns) {
            runningRuns[runKey] = RunningTaskInfo(taskId, taskName, stepIndex)
            runningRuns.values.lastOrNull()
        }
        _state.update {
            it.copy(
                runningTaskId = latest?.taskId,
                runningTaskName = latest?.taskName,
                runningStepIndex = latest?.stepIndex ?: -1
            )
        }
    }

    fun clearRunningRun(runKey: String) {
        activeJobs.remove(runKey)
        val latest = synchronized(runningRuns) {
            runningRuns.remove(runKey)
            runningRuns.values.lastOrNull()
        }
        _state.update {
            it.copy(
                runningTaskId = latest?.taskId,
                runningTaskName = latest?.taskName,
                runningStepIndex = latest?.stepIndex ?: -1
            )
        }
    }

    fun registerJob(runKey: String, job: Job) {
        activeJobs[runKey] = job
        job.invokeOnCompletion { activeJobs.remove(runKey, job) }
    }

    fun cancelAllRunningJobs(): Boolean {
        val jobs = activeJobs.values.toList()
        activeJobs.clear()
        var cancelledAny = false
        jobs.forEach { job ->
            if (job.isActive) {
                job.cancel()
                cancelledAny = true
            }
        }
        synchronized(runningRuns) { runningRuns.clear() }
        _state.update { it.copy(runningTaskId = null, runningTaskName = null, runningStepIndex = -1) }
        return cancelledAny
    }

    fun setLastNotification(app: String, title: String, text: String) {
        _state.update {
            it.copy(lastNotifApp = app, lastNotifTitle = title, lastNotifText = text)
        }
    }

    fun setLastHttp(status: String, data: String) {
        _state.update {
            it.copy(lastHttpStatus = status, lastHttpData = data)
        }
    }

    fun setHabitStats(doneToday: Int, bestStreak: Int) {
        _state.update {
            it.copy(habitDoneToday = doneToday, habitBestStreak = bestStreak)
        }
    }
}

class AutomationEventBus {
    private val _events = MutableSharedFlow<AutomationEvent>(extraBufferCapacity = 64)
    private val pendingLock = Any()
    private val pendingEvents = ArrayDeque<AutomationEvent>()

    val events: Flow<AutomationEvent> = _events.onSubscription {
        val queued = synchronized(pendingLock) {
            if (pendingEvents.isEmpty()) emptyList()
            else pendingEvents.toList().also { pendingEvents.clear() }
        }
        queued.forEach { emit(it) }
    }

    fun emit(event: AutomationEvent) {
        synchronized(pendingLock) {
            if (_events.subscriptionCount.value > 0) {
                _events.tryEmit(event)
            } else {
                if (pendingEvents.size >= MAX_PENDING_EVENTS) {
                    pendingEvents.removeFirst()
                }
                pendingEvents.addLast(event)
            }
        }
    }

    companion object {
        private const val MAX_PENDING_EVENTS = 64
    }
}
