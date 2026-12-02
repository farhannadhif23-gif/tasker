package com.taskforge.app.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.taskforge.app.TaskForgeApp
import com.taskforge.app.engine.AutomationEvent
import com.taskforge.app.engine.ConstraintEvaluator
import com.taskforge.app.engine.TriggerDecision
import com.taskforge.app.engine.TriggerMatcher

class IntervalTriggerWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val profileId = inputData.getString(KEY_PROFILE_ID) ?: return Result.failure()
        val app = applicationContext as? TaskForgeApp ?: return Result.failure()
        if (!app.container.repository.isEngineEnabled()) return Result.success()

        // Emit on event bus if service is running; otherwise evaluate constraints & cooldown before executing
        if (app.container.stateHolder.state.value.isServiceRunning) {
            app.container.eventBus.emit(AutomationEvent.IntervalTick(profileId))
        } else {
            val repo = app.container.repository
            val profile = repo.getProfileById(profileId) ?: return Result.success()
            val now = System.currentTimeMillis()
            val decision = TriggerMatcher.evaluate(profile, AutomationEvent.IntervalTick(profileId), now)
            if (decision != TriggerDecision.FIRE_ONCE) return Result.success()

            val constraints = ConstraintEvaluator.parseConstraints(profile.constraintsJson)
            if (constraints.isNotEmpty()) {
                val globalVars = repo.getAllVariables().associate { it.name to it.value }
                val systemVars = app.container.systemVariablesProvider.getSnapshot()
                val ok = ConstraintEvaluator.evaluateAll(
                    constraints = constraints,
                    mode = profile.constraintMode,
                    globalVars = globalVars,
                    systemVars = systemVars
                )
                if (!ok) return Result.success()
            }

            repo.updateProfileRuntimeState(profile.id, active = false, triggeredAt = now)
            app.container.taskExecutor.executeTaskById(
                taskId = profile.entryTaskId,
                sourceType = "INTERVAL",
                sourceName = profile.name
            )
        }
        return Result.success()
    }

    companion object {
        const val KEY_PROFILE_ID = "profile_id"
        fun workName(profileId: String): String = "taskforge_interval_$profileId"
    }
}
