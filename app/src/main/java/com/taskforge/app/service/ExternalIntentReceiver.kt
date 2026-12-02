package com.taskforge.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.taskforge.app.TaskForgeApp
import com.taskforge.app.engine.AutomationEvent

class ExternalIntentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? TaskForgeApp ?: return
        if (!app.container.repository.isEngineEnabled()) return
        app.startEngineService()
        val bundle = intent.extras
        val extrasMap = mutableMapOf<String, String>()
        bundle?.keySet()?.forEach { key ->
            @Suppress("DEPRECATION")
            val v = bundle.get(key)
            if (v != null) extrasMap[key] = v.toString()
        }
        app.container.eventBus.emit(
            AutomationEvent.ExternalIntent(
                action = intent.action ?: "com.taskforge.ACTION_TRIGGER",
                targetProfileName = intent.getStringExtra("profile"),
                targetTaskName = intent.getStringExtra("task"),
                extras = extrasMap
            )
        )
    }
}
