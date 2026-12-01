package com.taskforge.app.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.taskforge.app.TaskForgeApp
import com.taskforge.app.engine.AutomationEvent

class IntervalTriggerWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val profileId = inputData.getString(KEY_PROFILE_ID) ?: return Result.failure()
        val app = applicationContext as? TaskForgeApp ?: return Result.failure()
        if (!app.container.repository.isEngineEnabled()) return Result.success()

        // Emit on event bus if service is running; otherwise directly execute profile's entry task
        if (app.container.stateHolder.state.value.isServiceRunning) {
            app.container.eventBus.emit(AutomationEvent.IntervalTick(profileId))
        } else {
            val profile = app.container.repository.getProfileById(profileId)
            if (profile != null && profile.enabled) {
                app.container.taskExecutor.executeTaskById(
                    taskId = profile.entryTaskId,
                    sourceType = "INTERVAL",
                    sourceName = profile.name
                )
            }
        }
        return Result.success()
    }

    companion object {
        const val KEY_PROFILE_ID = "profile_id"
        fun workName(profileId: String): String = "taskforge_interval_$profileId"
    }
}
