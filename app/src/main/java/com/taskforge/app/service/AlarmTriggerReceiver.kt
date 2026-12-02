package com.taskforge.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.taskforge.app.TaskForgeApp
import com.taskforge.app.engine.AutomationEvent
import java.util.Calendar

class AlarmTriggerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val profileId = intent.getStringExtra(EXTRA_PROFILE_ID) ?: return
        val app = context.applicationContext as? TaskForgeApp ?: return
        if (app.container.repository.isEngineEnabled()) {
            app.startEngineService()
        }
        val cal = Calendar.getInstance()
        val dayIso = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
        app.container.eventBus.emit(AutomationEvent.TimeTick(profileId, dayIso))
    }

    companion object {
        const val EXTRA_PROFILE_ID = "profile_id"
    }
}
