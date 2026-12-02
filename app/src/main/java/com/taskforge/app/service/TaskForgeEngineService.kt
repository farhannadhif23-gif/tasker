package com.taskforge.app.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.taskforge.app.MainActivity
import com.taskforge.app.R
import com.taskforge.app.TaskForgeApp
import com.taskforge.app.data.model.ProfileEntity
import com.taskforge.app.data.model.TriggerType
import com.taskforge.app.engine.AutomationEvent
import com.taskforge.app.engine.ConstraintEvaluator
import com.taskforge.app.engine.TriggerDecision
import com.taskforge.app.engine.TriggerMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

class TaskForgeEngineService : Service(), SensorEventListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val app by lazy { application as TaskForgeApp }

    private var eventCollectorJob: Job? = null
    private var profileWatcherJob: Job? = null
    private var receiverRegistered = false
    private var networkCallbackRegistered = false
    private var shakeRegistered = false
    private var locationRegistered = false
    private var lastShakeAt = 0L
    private var scheduledTimeIds = emptySet<String>()
    private var scheduledIntervalIds = emptySet<String>()

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            app.container.stateHolder.setLastLocation(location.latitude, location.longitude)
            app.container.eventBus.emit(
                AutomationEvent.LocationChanged(location.latitude, location.longitude)
            )
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    if (level >= 0 && scale > 0) {
                        val pct = ((level * 100f) / scale).toInt()
                        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                            status == BatteryManager.BATTERY_STATUS_FULL
                        app.container.eventBus.emit(AutomationEvent.BatteryChanged(pct, charging))
                    }
                }
                Intent.ACTION_POWER_CONNECTED ->
                    app.container.eventBus.emit(AutomationEvent.PowerChanged(true))
                Intent.ACTION_POWER_DISCONNECTED ->
                    app.container.eventBus.emit(AutomationEvent.PowerChanged(false))
                Intent.ACTION_SCREEN_ON ->
                    app.container.eventBus.emit(AutomationEvent.ScreenChanged("ON"))
                Intent.ACTION_SCREEN_OFF ->
                    app.container.eventBus.emit(AutomationEvent.ScreenChanged("OFF"))
                Intent.ACTION_USER_PRESENT ->
                    app.container.eventBus.emit(AutomationEvent.ScreenChanged("UNLOCKED"))
                Intent.ACTION_HEADSET_PLUG -> {
                    val plugged = intent.getIntExtra("state", 0) == 1
                    app.container.eventBus.emit(AutomationEvent.HeadsetChanged(plugged))
                }
                BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val connected = intent.action == BluetoothDevice.ACTION_ACL_CONNECTED
                    val hasBtPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                        PackageManager.PERMISSION_GRANTED
                    @Suppress("DEPRECATION")
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val devName = if (hasBtPerm) runCatching { device?.name }.getOrNull().orEmpty() else ""
                    val label = devName.ifBlank { "Bluetooth Device" }
                    app.container.stateHolder.setLastBtDevice(label)
                    app.container.eventBus.emit(AutomationEvent.BluetoothChanged(connected, label))
                }
                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val mode = when (intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)) {
                        AudioManager.RINGER_MODE_SILENT -> "SILENT"
                        AudioManager.RINGER_MODE_VIBRATE -> "VIBRATE"
                        else -> "NORMAL"
                    }
                    app.container.eventBus.emit(AutomationEvent.RingerModeChanged(mode))
                }
            }
        }
    }

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            emitWifiState()
        }

        override fun onLost(network: Network) {
            app.container.eventBus.emit(AutomationEvent.WifiChanged(connected = false, ssid = ""))
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                emitWifiState()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        startAsForeground(0)
        app.container.stateHolder.setServiceRunning(true)
        registerSystemReceivers()
        registerWifiMonitor()
        startEventLoop()
        watchProfilesForAlarmsAndSensors()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            app.container.repository.setEngineEnabled(false)
            app.container.stateHolder.setEngineDesiredEnabled(false)
            stopSelf()
            return START_NOT_STICKY
        }
        app.container.stateHolder.setEngineDesiredEnabled(true)
        return START_STICKY
    }

    override fun onDestroy() {
        app.container.stateHolder.setServiceRunning(false)
        unregisterSystemReceivers()
        unregisterWifiMonitor()
        unregisterShakeSensor()
        unregisterLocationUpdates()
        eventCollectorJob?.cancel()
        profileWatcherJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildEngineNotification(activeProfileCount: Int): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, TaskForgeEngineService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, TaskForgeApp.CHANNEL_ENGINE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("TaskForge v4.1 Aktif")
            .setContentText("Memantau $activeProfileCount profile aktif")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Matikan", stopIntent)
            .build()
    }

    private fun startAsForeground(activeProfileCount: Int) {
        val notification = buildEngineNotification(activeProfileCount)
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val hasLoc = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (hasLoc) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
    }

    private fun updateForegroundNotification(activeProfileCount: Int) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { nm.notify(NOTIFICATION_ID, buildEngineNotification(activeProfileCount)) }
    }

    private fun registerSystemReceivers() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_HEADSET_PLUG)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        }
        ContextCompat.registerReceiver(this, systemReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
    }

    private fun unregisterSystemReceivers() {
        if (!receiverRegistered) return
        runCatching { unregisterReceiver(systemReceiver) }
        receiverRegistered = false
    }

    private fun registerWifiMonitor() {
        if (networkCallbackRegistered) return
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        runCatching {
            cm.registerNetworkCallback(request, wifiCallback)
            networkCallbackRegistered = true
        }
    }

    private fun unregisterWifiMonitor() {
        if (!networkCallbackRegistered) return
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        runCatching { cm?.unregisterNetworkCallback(wifiCallback) }
        networkCallbackRegistered = false
    }

    private fun emitWifiState() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val connected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val ssid = if (connected) {
            @Suppress("DEPRECATION")
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            wm?.connectionInfo?.ssid?.trim('"')?.takeIf { it != "<unknown ssid>" } ?: "Wi-Fi"
        } else {
            ""
        }
        app.container.eventBus.emit(AutomationEvent.WifiChanged(connected, ssid))
    }

    private fun startEventLoop() {
        eventCollectorJob?.cancel()
        eventCollectorJob = serviceScope.launch {
            app.container.eventBus.events.collect { event ->
                processEvent(event)
            }
        }
    }

    private suspend fun processEvent(event: AutomationEvent) {
        val repo = app.container.repository
        val executor = app.container.taskExecutor
        val now = System.currentTimeMillis()

        val enabledProfiles = repo.getEnabledProfiles()

        // Always reschedule TIME alarm when a TimeTick arrives, even if skipped by day/cooldown/constraint
        if (event is AutomationEvent.TimeTick) {
            enabledProfiles.firstOrNull {
                it.id == event.profileId && it.triggerType == TriggerType.TIME.name
            }?.let { scheduleTimeAlarm(it) }
        }

        val extraLocals = buildEventLocals(event)
        val globalVars by lazy { mutableMapOf<String, String>() }
        var varsLoaded = false
        val systemVars by lazy { app.container.systemVariablesProvider.getSnapshot() }

        for (profile in enabledProfiles) {
            val decision = TriggerMatcher.evaluate(profile, event, now)
            if (decision == TriggerDecision.NONE) continue

            // Evaluate additional Multi-Constraints (AND/OR) on ENTER / FIRE_ONCE
            if (decision == TriggerDecision.ENTER || decision == TriggerDecision.FIRE_ONCE) {
                val constraints = ConstraintEvaluator.parseConstraints(profile.constraintsJson)
                if (constraints.isNotEmpty()) {
                    if (!varsLoaded) {
                        globalVars.putAll(repo.getAllVariables().associate { it.name to it.value })
                        varsLoaded = true
                    }
                    val ok = ConstraintEvaluator.evaluateAll(
                        constraints = constraints,
                        mode = profile.constraintMode,
                        globalVars = globalVars,
                        systemVars = systemVars
                    )
                    if (!ok) continue
                }
            }

            when (decision) {
                TriggerDecision.ENTER -> {
                    repo.updateProfileRuntimeState(profile.id, active = true, triggeredAt = now)
                    serviceScope.launch {
                        executor.executeTaskById(
                            taskId = profile.entryTaskId,
                            sourceType = "PROFILE_ENTER",
                            sourceName = profile.name,
                            initialLocalVars = extraLocals
                        )
                    }
                }
                TriggerDecision.EXIT -> {
                    repo.updateProfileRuntimeState(profile.id, active = false, triggeredAt = profile.lastTriggeredAt)
                    profile.exitTaskId?.takeIf { it.isNotBlank() }?.let { exitId ->
                        serviceScope.launch {
                            executor.executeTaskById(
                                taskId = exitId,
                                sourceType = "PROFILE_EXIT",
                                sourceName = "${profile.name} (Exit)",
                                initialLocalVars = extraLocals
                            )
                        }
                    }
                }
                TriggerDecision.FIRE_ONCE -> {
                    repo.updateProfileRuntimeState(profile.id, active = false, triggeredAt = now)
                    serviceScope.launch {
                        executor.executeTaskById(
                            taskId = profile.entryTaskId,
                            sourceType = "PROFILE",
                            sourceName = profile.name,
                            initialLocalVars = extraLocals
                        )
                    }
                }
                TriggerDecision.NONE -> Unit
            }
        }
    }

    private fun buildEventLocals(event: AutomationEvent): Map<String, String> = when (event) {
        is AutomationEvent.AppChanged -> mapOf("%app_pkg" to event.packageName)
        is AutomationEvent.BluetoothChanged -> mapOf("%bt_device" to event.deviceName)
        is AutomationEvent.NotificationPosted -> mapOf(
            "%notif_app" to event.packageName,
            "%notif_title" to event.title,
            "%notif_text" to event.text
        )
        is AutomationEvent.ExternalIntent ->
            event.extras.mapKeys { (k, _) -> "%intent_$k" }
        is AutomationEvent.WifiChanged -> mapOf("%wifi_ssid" to event.ssid)
        else -> emptyMap()
    }

    private data class ProfileScheduleKey(
        val id: String,
        val enabled: Boolean,
        val triggerType: String,
        val triggerConfigJson: String
    )

    private fun watchProfilesForAlarmsAndSensors() {
        profileWatcherJob?.cancel()
        profileWatcherJob = serviceScope.launch {
            app.container.repository.profilesFlow
                .map { list ->
                    list.map { ProfileScheduleKey(it.id, it.enabled, it.triggerType, it.triggerConfigJson) }
                }
                .distinctUntilChanged()
                .collectLatest { keys ->
                    val enabled = keys.filter { it.enabled }
                    updateForegroundNotification(enabled.size)

                    val needsShake = enabled.any { it.triggerType == TriggerType.SHAKE.name }
                    if (needsShake) registerShakeSensor() else unregisterShakeSensor()

                    val needsLocation = enabled.any { it.triggerType == TriggerType.LOCATION_GEOFENCE.name }
                    if (needsLocation) registerLocationUpdates() else unregisterLocationUpdates()

                    val wm = WorkManager.getInstance(applicationContext)

                    val activeTimeIds = enabled.filter { it.triggerType == TriggerType.TIME.name }.map { it.id }.toSet()
                    val activeIntervalIds = enabled.filter { it.triggerType == TriggerType.INTERVAL.name }.map { it.id }.toSet()

                    // Cancel alarms/workers for profiles that were deleted, disabled, or changed trigger type
                    (scheduledTimeIds - activeTimeIds).forEach { staleId -> cancelTimeAlarm(staleId) }
                    (scheduledIntervalIds - activeIntervalIds).forEach { staleId ->
                        wm.cancelUniqueWork(IntervalTriggerWorker.workName(staleId))
                    }
                    scheduledTimeIds = activeTimeIds
                    scheduledIntervalIds = activeIntervalIds

                    keys.forEach { profileKey ->
                        when (profileKey.triggerType) {
                            TriggerType.TIME.name -> {
                                if (profileKey.enabled) {
                                    app.container.repository.getProfileById(profileKey.id)?.let { scheduleTimeAlarm(it) }
                                } else {
                                    cancelTimeAlarm(profileKey.id)
                                }
                            }
                            TriggerType.INTERVAL.name -> {
                                val workName = IntervalTriggerWorker.workName(profileKey.id)
                                if (profileKey.enabled) {
                                    val cfg = TriggerMatcher.parseConfig(profileKey.triggerConfigJson)
                                    val mins = cfg.getInt("minutes", 30).coerceAtLeast(15).toLong()
                                    val req = PeriodicWorkRequestBuilder<IntervalTriggerWorker>(mins, TimeUnit.MINUTES)
                                        .setInputData(Data.Builder().putString(IntervalTriggerWorker.KEY_PROFILE_ID, profileKey.id).build())
                                        .build()
                                    wm.enqueueUniquePeriodicWork(workName, ExistingPeriodicWorkPolicy.UPDATE, req)
                                } else {
                                    wm.cancelUniqueWork(workName)
                                }
                            }
                        }
                    }
                }
        }
    }

    private fun scheduleTimeAlarm(profile: ProfileEntity) {
        val config = TriggerMatcher.parseConfig(profile.triggerConfigJson)
        val hour = config.getInt("hour", 7).coerceIn(0, 23)
        val minute = config.getInt("minute", 0).coerceIn(0, 59)
        val allowedDays = config.get("days", "1,2,3,4,5,6,7")
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()

        val nowMs = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMs + 1000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
            if (allowedDays.isNotEmpty()) {
                for (i in 0 until 7) {
                    val isoDay = when (get(Calendar.DAY_OF_WEEK)) {
                        Calendar.MONDAY -> 1
                        Calendar.TUESDAY -> 2
                        Calendar.WEDNESDAY -> 3
                        Calendar.THURSDAY -> 4
                        Calendar.FRIDAY -> 5
                        Calendar.SATURDAY -> 6
                        else -> 7
                    }
                    if (isoDay in allowedDays) break
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
        }

        val am = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            this,
            profile.id.hashCode(),
            Intent(this, AlarmTriggerReceiver::class.java).apply {
                putExtra(AlarmTriggerReceiver.EXTRA_PROFILE_ID, profile.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
    }

    private fun cancelTimeAlarm(profileId: String) {
        val am = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            this,
            profileId.hashCode(),
            Intent(this, AlarmTriggerReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) am.cancel(pi)
    }

    @SuppressLint("MissingPermission")
    private fun registerLocationUpdates() {
        if (locationRegistered) return
        val hasFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return

        val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        runCatching {
            val provider = when {
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                else -> LocationManager.PASSIVE_PROVIDER
            }
            lm.requestLocationUpdates(provider, 60_000L, 30f, locationListener, mainLooper)
            locationRegistered = true
        }
    }

    private fun unregisterLocationUpdates() {
        if (!locationRegistered) return
        val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        runCatching { lm?.removeUpdates(locationListener) }
        locationRegistered = false
    }

    private fun registerShakeSensor() {
        if (shakeRegistered) return
        val sm = getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        sm.registerListener(this, accel, SensorManager.SENSOR_DELAY_NORMAL)
        shakeRegistered = true
    }

    private fun unregisterShakeSensor() {
        if (!shakeRegistered) return
        val sm = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        sm?.unregisterListener(this)
        shakeRegistered = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val gForce = sqrt((x * x + y * y + z * z).toDouble()).toFloat()
        val delta = kotlin.math.abs(gForce - SensorManager.GRAVITY_EARTH)
        if (delta >= 11f) {
            val now = System.currentTimeMillis()
            if (now - lastShakeAt > 1200L) {
                lastShakeAt = now
                app.container.eventBus.emit(AutomationEvent.ShakeDetected(delta))
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        private const val NOTIFICATION_ID = 7001
        private const val ACTION_STOP = "com.taskforge.ACTION_STOP_ENGINE"
    }
}
