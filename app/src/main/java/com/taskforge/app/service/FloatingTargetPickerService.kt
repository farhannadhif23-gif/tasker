package com.taskforge.app.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.taskforge.app.MainActivity
import com.taskforge.app.TaskForgeApp
import com.taskforge.app.engine.PickedCoordinates

class FloatingTargetPickerService : Service() {

    private lateinit var wm: WindowManager
    private var targetView: View? = null
    private var controlBar: View? = null
    private var coordLabel: TextView? = null
    private var saveButton: Button? = null

    private var isSwipeMode = false
    private var firstPoint: Pair<Int, Int>? = null
    private var targetX = 540
    private var targetY = 960
    private var targetSizePx = 110

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        removeOverlays()

        isSwipeMode = intent?.getBooleanExtra(EXTRA_SWIPE_MODE, false) ?: false
        firstPoint = null

        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = resources.displayMetrics
        targetSizePx = (48 * dm.density).toInt()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            targetX = bounds.width() / 2
            targetY = bounds.height() / 2
        } else {
            targetX = dm.widthPixels / 2
            targetY = dm.heightPixels / 2
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        // 1. Draggable Crosshair Target
        val targetParams = WindowManager.LayoutParams(
            targetSizePx,
            targetSizePx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = targetX - targetSizePx / 2
            y = targetY - targetSizePx / 2
        }

        val ring = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(70, 245, 158, 11))
                setStroke((3 * dm.density).toInt(), Color.parseColor("#F59E0B"))
            }
            val centerDot = View(this@FloatingTargetPickerService).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#EF4444"))
                }
            }
            val dotPx = (8 * dm.density).toInt()
            addView(centerDot, FrameLayout.LayoutParams(dotPx, dotPx, Gravity.CENTER))
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        ring.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = targetParams.x
                    initialY = targetParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    targetParams.x = initialX + (event.rawX - initialTouchX).toInt()
                    targetParams.y = initialY + (event.rawY - initialTouchY).toInt()
                    targetX = targetParams.x + targetSizePx / 2
                    targetY = targetParams.y + targetSizePx / 2
                    wm.updateViewLayout(ring, targetParams)
                    updateLabel()
                    true
                }
                else -> false
            }
        }

        // 2. Floating Control Bar at top
        val barParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (42 * dm.density).toInt()
        }

        val pad = (10 * dm.density).toInt()
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
            background = GradientDrawable().apply {
                cornerRadius = 14 * dm.density
                setColor(Color.parseColor("#EE182028"))
                setStroke((1.5f * dm.density).toInt(), Color.parseColor("#F59E0B"))
            }
        }

        val tv = TextView(this).apply {
            setTextColor(Color.parseColor("#F1F5F9"))
            textSize = 12f
            setPadding(0, 0, pad, 0)
        }
        coordLabel = tv

        val btnSave = Button(this).apply {
            setBackgroundColor(Color.parseColor("#F59E0B"))
            setTextColor(Color.parseColor("#0F1419"))
            textSize = 11f
            setOnClickListener { handleConfirmPoint() }
        }
        saveButton = btnSave

        val btnCancel = Button(this).apply {
            text = "Tutup"
            setBackgroundColor(Color.parseColor("#222C37"))
            setTextColor(Color.parseColor("#F1F5F9"))
            textSize = 11f
            setOnClickListener {
                stopSelf()
                bringAppToFront()
            }
        }

        bar.addView(tv)
        bar.addView(btnSave)
        bar.addView(btnCancel)

        targetView = ring
        controlBar = bar
        updateLabel()

        val added = runCatching {
            wm.addView(ring, targetParams)
            wm.addView(bar, barParams)
        }.isSuccess
        if (!added) {
            removeOverlays()
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun updateLabel() {
        val stepHint = when {
            !isSwipeMode -> "Titik:"
            firstPoint == null -> "Swipe AWAL:"
            else -> "Swipe AKHIR:"
        }
        coordLabel?.text = "$stepHint X=$targetX, Y=$targetY"
        saveButton?.text = when {
            !isSwipeMode -> "Simpan"
            firstPoint == null -> "Set Awal"
            else -> "Simpan"
        }
    }

    private fun handleConfirmPoint() {
        val app = application as? TaskForgeApp ?: return
        if (!isSwipeMode) {
            app.container.stateHolder.emitPickedCoordinates(PickedCoordinates(targetX, targetY))
            stopSelf()
            bringAppToFront()
        } else {
            val first = firstPoint
            if (first == null) {
                firstPoint = targetX to targetY
                updateLabel()
            } else {
                app.container.stateHolder.emitPickedCoordinates(
                    PickedCoordinates(first.first, first.second, targetX, targetY)
                )
                stopSelf()
                bringAppToFront()
            }
        }
    }

    private fun bringAppToFront() {
        val i = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        runCatching { startActivity(i) }
    }

    private fun removeOverlays() {
        targetView?.let { runCatching { wm.removeView(it) } }
        controlBar?.let { runCatching { wm.removeView(it) } }
        targetView = null
        controlBar = null
    }

    override fun onDestroy() {
        removeOverlays()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_SWIPE_MODE = "swipe_mode"

        fun start(context: Context, swipeMode: Boolean) {
            val intent = Intent(context, FloatingTargetPickerService::class.java).apply {
                putExtra(EXTRA_SWIPE_MODE, swipeMode)
            }
            context.startService(intent)
        }
    }
}
