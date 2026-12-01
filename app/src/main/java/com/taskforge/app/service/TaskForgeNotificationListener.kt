package com.taskforge.app.service

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.taskforge.app.TaskForgeApp
import com.taskforge.app.engine.AutomationEvent
import java.util.concurrent.ConcurrentHashMap

class TaskForgeNotificationListener : NotificationListenerService() {

    private data class CachedNotif(
        val key: String,
        val packageName: String,
        val title: String,
        val text: String,
        val replyAction: Notification.Action?,
        val remoteInput: RemoteInput?,
        val postedAt: Long
    )

    private val recentNotifs = ConcurrentHashMap<String, CachedNotif>()

    @Volatile
    private var lastKey: String? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: ""

        val (replyAction, remoteInput) = findReplyAction(sbn.notification)
        recentNotifs[sbn.key] = CachedNotif(
            key = sbn.key,
            packageName = sbn.packageName,
            title = title,
            text = text,
            replyAction = replyAction,
            remoteInput = remoteInput,
            postedAt = System.currentTimeMillis()
        )
        lastKey = sbn.key
        if (recentNotifs.size > 40) {
            val oldest = recentNotifs.values.minByOrNull { it.postedAt }?.key
            if (oldest != null) recentNotifs.remove(oldest)
        }

        val app = application as? TaskForgeApp ?: return
        app.container.stateHolder.setLastNotification(sbn.packageName, title, text)
        app.container.eventBus.emit(
            AutomationEvent.NotificationPosted(
                packageName = sbn.packageName,
                title = title,
                text = text
            )
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.key?.let { recentNotifs.remove(it) }
    }

    fun replyToLatest(packageFilter: String, replyText: String): Result<String> {
        val filter = packageFilter.trim()
        val target = recentNotifs.values
            .filter { it.replyAction != null && it.remoteInput != null }
            .filter { filter.isEmpty() || it.packageName.contains(filter, ignoreCase = true) }
            .maxByOrNull { it.postedAt }
            ?: return Result.failure(IllegalStateException("Tidak ada notifikasi yang mendukung Balas Langsung (RemoteInput)"))

        return runCatching {
            val fillIntent = Intent()
            val results = Bundle().apply {
                putCharSequence(target.remoteInput!!.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(arrayOf(target.remoteInput), fillIntent, results)
            target.replyAction!!.actionIntent.send(applicationContext, 0, fillIntent)
            "Balasan terkirim ke ${target.title.ifBlank { target.packageName }}"
        }
    }

    fun dismissMatching(packageFilter: String, textContains: String): Int {
        val pkgF = packageFilter.trim()
        val txtF = textContains.trim()
        var count = 0
        val current = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        for (sbn in current) {
            if (sbn.packageName == packageName) continue
            val extras = sbn.notification?.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            val pkgOk = pkgF.isEmpty() || sbn.packageName.contains(pkgF, ignoreCase = true)
            val txtOk = txtF.isEmpty() || title.contains(txtF, ignoreCase = true) || text.contains(txtF, ignoreCase = true)
            if (pkgOk && txtOk) {
                cancelNotification(sbn.key)
                recentNotifs.remove(sbn.key)
                count++
            }
        }
        return count
    }

    private fun findReplyAction(notification: Notification?): Pair<Notification.Action?, RemoteInput?> {
        val actions = notification?.actions ?: return null to null
        for (action in actions) {
            val inputs = action.remoteInputs ?: continue
            val ri = inputs.firstOrNull { it.allowFreeFormInput } ?: inputs.firstOrNull()
            if (ri != null) return action to ri
        }
        return null to null
    }

    companion object {
        @Volatile
        var instance: TaskForgeNotificationListener? = null
            private set
    }
}
