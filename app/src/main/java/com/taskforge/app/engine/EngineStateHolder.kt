package com.taskforge.app.engine

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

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

class EngineStateHolder {
    private val _state = MutableStateFlow(EngineRuntimeState())
    val state: StateFlow<EngineRuntimeState> = _state.asStateFlow()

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
        _state.update {
            it.copy(
                runningTaskId = taskId,
                runningTaskName = if (taskId == null) null else (taskName ?: it.runningTaskName),
                runningStepIndex = stepIndex
            )
        }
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
    val events: SharedFlow<AutomationEvent> = _events.asSharedFlow()

    fun emit(event: AutomationEvent) {
        _events.tryEmit(event)
    }
}
