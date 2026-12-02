package com.taskforge.app.engine

import android.app.ActivityManager
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

interface SystemVariablesSource {
    fun getSnapshot(): Map<String, String>
}

class AndroidSystemVariablesProvider(
    private val context: Context,
    private val stateHolder: EngineStateHolder
) : SystemVariablesSource {

    override fun getSnapshot(): Map<String, String> {
        val now = Date()
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val cal = Calendar.getInstance()
        val dayIso = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "1"
            Calendar.TUESDAY -> "2"
            Calendar.WEDNESDAY -> "3"
            Calendar.THURSDAY -> "4"
            Calendar.FRIDAY -> "5"
            Calendar.SATURDAY -> "6"
            else -> "7"
        }

        val batteryIntent: Intent? = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val battPercent = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val volMedia = audio?.let {
            val max = it.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            (it.getStreamVolume(AudioManager.STREAM_MUSIC) * 100) / max
        } ?: 0
        val volRing = audio?.let {
            val max = it.getStreamMaxVolume(AudioManager.STREAM_RING).coerceAtLeast(1)
            (it.getStreamVolume(AudioManager.STREAM_RING) * 100) / max
        } ?: 0
        val ringerMode = when (audio?.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> "SILENT"
            AudioManager.RINGER_MODE_VIBRATE -> "VIBRATE"
            else -> "NORMAL"
        }
        val clipText = runCatching {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = cb?.primaryClip
            if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
            else ""
        }.getOrDefault("")

        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val screenState = if (power?.isInteractive == true) "ON" else "OFF"

        val brightness = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(128)

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val wifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val ssid = if (wifiConnected) {
            @Suppress("DEPRECATION")
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            wm?.connectionInfo?.ssid?.trim('"')?.takeIf { it != "<unknown ssid>" } ?: "Wi-Fi"
        } else {
            ""
        }

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        val ramFreeMb = if (am != null) {
            am.getMemoryInfo(memInfo)
            (memInfo.availMem / (1024L * 1024L)).toString()
        } else "0"
        val ramUsedPct = if (am != null && memInfo.totalMem > 0L) {
            (((memInfo.totalMem - memInfo.availMem) * 100L) / memInfo.totalMem).toString()
        } else "0"
        val storageFreeGb = runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            val freeBytes = stat.availableBlocksLong * stat.blockSizeLong
            String.format(Locale.US, "%.1f", freeBytes / (1024.0 * 1024.0 * 1024.0))
        }.getOrDefault("0.0")

        val runtime = stateHolder.state.value
        return linkedMapOf(
            "%BATT" to battPercent.toString(),
            "%BATT_CHARGING" to charging.toString(),
            "%WIFI" to if (wifiConnected) "ON" else "OFF",
            "%SSID" to ssid,
            "%TIME" to timeFmt.format(now),
            "%DATE" to dateFmt.format(now),
            "%DAYW" to dayIso,
            "%TIMEMS" to System.currentTimeMillis().toString(),
            "%VOLM" to volMedia.toString(),
            "%VOLR" to volRing.toString(),
            "%RINGER" to ringerMode,
            "%CLIP" to clipText,
            "%SCREEN" to screenState,
            "%BRIGHT" to brightness.toString(),
            "%RAM_FREE_MB" to ramFreeMb,
            "%RAM_USED_PCT" to ramUsedPct,
            "%STORAGE_FREE_GB" to storageFreeGb,
            "%HABIT_DONE_TODAY" to runtime.habitDoneToday.toString(),
            "%HABIT_BEST_STREAK" to runtime.habitBestStreak.toString(),
            "%CURRENT_APP" to runtime.currentApp,
            "%LAST_BT_DEVICE" to runtime.lastBtDevice,
            "%LAST_LAT" to runtime.lastLat,
            "%LAST_LNG" to runtime.lastLng,
            "%LAST_NOTIF_APP" to runtime.lastNotifApp,
            "%LAST_NOTIF_TITLE" to runtime.lastNotifTitle,
            "%LAST_NOTIF_TEXT" to runtime.lastNotifText,
            "%HTTP_STATUS" to runtime.lastHttpStatus,
            "%HTTP_DATA" to runtime.lastHttpData
        )
    }
}
