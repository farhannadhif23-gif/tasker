package com.taskforge.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.taskforge.app.TaskForgeApp
import com.taskforge.app.engine.AutomationEvent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val app = context.applicationContext as? TaskForgeApp ?: return
            if (app.container.repository.isEngineEnabled()) {
                app.startEngineService()
            }
            app.container.eventBus.emit(AutomationEvent.DeviceBooted)
        }
    }
}
