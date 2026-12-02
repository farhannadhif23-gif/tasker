package com.taskforge.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import com.taskforge.app.TaskForgeApp
import com.taskforge.app.engine.AutomationEvent
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class TaskForgeAccessibilityService : AccessibilityService() {

    private var lastForegroundPkg: String = ""
    private var cachedImePackages: Set<String> = emptySet()
    private var imeCacheUpdatedAt: Long = 0L
    private val launchableCache = LinkedHashMap<String, Boolean>(64, 0.75f, true)

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        (application as? TaskForgeApp)?.container?.stateHolder?.setAccessibilityRunning(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString().orEmpty()
            val cls = event.className?.toString().orEmpty()
            if (shouldIgnorePackageOrOverlay(pkg, cls)) return

            if (pkg != lastForegroundPkg) {
                lastForegroundPkg = pkg
                val app = application as? TaskForgeApp ?: return
                app.container.stateHolder.setCurrentApp(pkg)
                app.container.eventBus.emit(AutomationEvent.AppChanged(pkg))
            }
        }
    }

    private fun shouldIgnorePackageOrOverlay(pkg: String, cls: String): Boolean {
        if (pkg.isBlank()) return true
        if (pkg == "android" || pkg == "com.android.systemui") return true
        if (cls.contains("Toast", ignoreCase = true) || cls.contains("PopupWindow", ignoreCase = true)) {
            return true
        }
        val now = System.currentTimeMillis()
        if (now - imeCacheUpdatedAt > 60_000L) {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            cachedImePackages = runCatching {
                imm?.enabledInputMethodList?.map { it.packageName }.orEmpty().toSet()
            }.getOrDefault(emptySet())
            imeCacheUpdatedAt = now
        }
        if (pkg in cachedImePackages) return true

        val isLaunchable = launchableCache[pkg] ?: runCatching {
            packageManager.getLaunchIntentForPackage(pkg) != null
        }.getOrDefault(false).also {
            if (launchableCache.size >= 128) {
                launchableCache.keys.firstOrNull()?.let { firstKey -> launchableCache.remove(firstKey) }
            }
            launchableCache[pkg] = it
        }
        val isLauncher = pkg.contains("launcher", ignoreCase = true) ||
            pkg.contains("home", ignoreCase = true) ||
            pkg == "com.miui.home"
        return !isLaunchable && !isLauncher
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        (application as? TaskForgeApp)?.container?.stateHolder?.setAccessibilityRunning(false)
        super.onDestroy()
    }

    suspend fun clickByTextWithFallback(query: String, exact: Boolean = false): Boolean {
        val root = rootInActiveWindow ?: return false
        val targetNode = findNodeByText(root, query, exact) ?: return false
        var clickable: AccessibilityNodeInfo? = targetNode
        while (clickable != null && !clickable.isClickable) {
            clickable = clickable.parent
        }
        val actionOk = if (clickable != null) {
            clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } else {
            targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        if (actionOk) return true

        val rect = Rect()
        targetNode.getBoundsInScreen(rect)
        return if (!rect.isEmpty) {
            tapXY(rect.exactCenterX(), rect.exactCenterY(), 70L)
        } else {
            false
        }
    }

    fun inputFocusedText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: findFirstEditable(root)
            ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    suspend fun tapXY(x: Float, y: Float, durationMs: Long = 80L): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(20L, 1000L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGestureSuspend(gesture)
    }

    suspend fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long = 300L): Boolean {
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(50L, 2500L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGestureSuspend(gesture)
    }

    fun performSystemAction(actionName: String): Boolean {
        val code = when (actionName.uppercase()) {
            "BACK" -> GLOBAL_ACTION_BACK
            "HOME" -> GLOBAL_ACTION_HOME
            "RECENTS" -> GLOBAL_ACTION_RECENTS
            "NOTIFICATIONS" -> GLOBAL_ACTION_NOTIFICATIONS
            "QUICK_SETTINGS" -> GLOBAL_ACTION_QUICK_SETTINGS
            "LOCK_SCREEN" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) GLOBAL_ACTION_LOCK_SCREEN else return false
            "TAKE_SCREENSHOT" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) GLOBAL_ACTION_TAKE_SCREENSHOT else return false
            else -> return false
        }
        return performGlobalAction(code)
    }

    private suspend fun dispatchGestureSuspend(gesture: GestureDescription): Boolean =
        suspendCancellableCoroutine { cont ->
            val dispatched = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(false)
                    }
                },
                null
            )
            if (!dispatched && cont.isActive) {
                cont.resume(false)
            }
        }

    private fun findNodeByText(root: AccessibilityNodeInfo, query: String, exact: Boolean): AccessibilityNodeInfo? {
        val q = query.trim()
        if (q.isEmpty()) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val text = node.text?.toString().orEmpty()
            val desc = node.contentDescription?.toString().orEmpty()
            val matched = if (exact) {
                text.equals(q, ignoreCase = true) || desc.equals(q, ignoreCase = true)
            } else {
                text.contains(q, ignoreCase = true) || desc.contains(q, ignoreCase = true)
            }
            if (matched) return node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return null
    }

    private fun findFirstEditable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isEditable) return node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return null
    }

    companion object {
        @Volatile
        var instance: TaskForgeAccessibilityService? = null
            private set
    }
}
