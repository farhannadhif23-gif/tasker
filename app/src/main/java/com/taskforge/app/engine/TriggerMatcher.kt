package com.taskforge.app.engine

import com.taskforge.app.data.model.ComparisonOp
import com.taskforge.app.data.model.ProfileEntity
import com.taskforge.app.data.model.TriggerConfig
import com.taskforge.app.data.model.TriggerType
import kotlinx.serialization.json.Json
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object GeoMath {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }
}

sealed interface AutomationEvent {
    data class AppChanged(val packageName: String) : AutomationEvent
    data class HabitCompleted(val habitId: String, val habitTitle: String, val streakDays: Int) : AutomationEvent
    data class LocationChanged(val lat: Double, val lng: Double) : AutomationEvent
    data class BatteryChanged(val percent: Int, val isCharging: Boolean) : AutomationEvent
    data class PowerChanged(val connected: Boolean) : AutomationEvent
    data class WifiChanged(val connected: Boolean, val ssid: String) : AutomationEvent
    data class BluetoothChanged(val connected: Boolean, val deviceName: String) : AutomationEvent
    data class ScreenChanged(val state: String) : AutomationEvent
    data class HeadsetChanged(val connected: Boolean) : AutomationEvent
    data class NotificationPosted(val packageName: String, val title: String, val text: String) : AutomationEvent
    data object DeviceBooted : AutomationEvent
    data class RingerModeChanged(val mode: String) : AutomationEvent
    data class VariableChanged(val name: String, val value: String) : AutomationEvent
    data class ShakeDetected(val magnitude: Float) : AutomationEvent
    data class TimeTick(val profileId: String, val dayOfWeek: Int) : AutomationEvent
    data class IntervalTick(val profileId: String) : AutomationEvent
    data class ExternalIntent(
        val action: String,
        val targetProfileName: String? = null,
        val targetTaskName: String? = null,
        val extras: Map<String, String> = emptyMap()
    ) : AutomationEvent
}

enum class TriggerDecision {
    ENTER,
    EXIT,
    FIRE_ONCE,
    NONE
}

object TriggerMatcher {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseConfig(configJson: String): TriggerConfig {
        return runCatching {
            json.decodeFromString<TriggerConfig>(configJson)
        }.getOrDefault(TriggerConfig())
    }

    fun evaluate(
        profile: ProfileEntity,
        event: AutomationEvent,
        nowMs: Long = System.currentTimeMillis()
    ): TriggerDecision {
        if (!profile.enabled) return TriggerDecision.NONE
        val triggerType = runCatching { TriggerType.valueOf(profile.triggerType) }.getOrNull()
            ?: return TriggerDecision.NONE
        val config = parseConfig(profile.triggerConfigJson)

        if (!isRelevantEvent(triggerType, event)) return TriggerDecision.NONE
        if (!isTargetedEvent(triggerType, config, event)) return TriggerDecision.NONE

        val cooldownMs = profile.cooldownSeconds.coerceAtLeast(0) * 1000L
        val inCooldown = cooldownMs > 0L && (nowMs - profile.lastTriggeredAt) < cooldownMs

        return if (triggerType.supportsExitTask) {
            val matches = matchesStateCondition(triggerType, config, event)
            when {
                matches && !profile.isCurrentlyActive -> {
                    if (inCooldown) TriggerDecision.NONE else TriggerDecision.ENTER
                }
                !matches && profile.isCurrentlyActive -> TriggerDecision.EXIT
                else -> TriggerDecision.NONE
            }
        } else {
            if (inCooldown) return TriggerDecision.NONE
            if (matchesEventCondition(profile, triggerType, config, event)) {
                TriggerDecision.FIRE_ONCE
            } else {
                TriggerDecision.NONE
            }
        }
    }

    private fun isRelevantEvent(type: TriggerType, event: AutomationEvent): Boolean = when (type) {
        TriggerType.APP_OPENED -> event is AutomationEvent.AppChanged
        TriggerType.HABIT_COMPLETED -> event is AutomationEvent.HabitCompleted
        TriggerType.LOCATION_GEOFENCE -> event is AutomationEvent.LocationChanged
        TriggerType.TIME -> event is AutomationEvent.TimeTick
        TriggerType.INTERVAL -> event is AutomationEvent.IntervalTick
        TriggerType.BATTERY_LEVEL -> event is AutomationEvent.BatteryChanged
        TriggerType.POWER_STATE -> event is AutomationEvent.PowerChanged
        TriggerType.WIFI_STATE -> event is AutomationEvent.WifiChanged
        TriggerType.BLUETOOTH_DEVICE -> event is AutomationEvent.BluetoothChanged
        TriggerType.SCREEN_STATE -> event is AutomationEvent.ScreenChanged
        TriggerType.HEADSET_STATE -> event is AutomationEvent.HeadsetChanged
        TriggerType.NOTIFICATION_RECEIVED -> event is AutomationEvent.NotificationPosted
        TriggerType.DEVICE_BOOT -> event is AutomationEvent.DeviceBooted
        TriggerType.RINGER_MODE -> event is AutomationEvent.RingerModeChanged
        TriggerType.VARIABLE_VALUE -> event is AutomationEvent.VariableChanged
        TriggerType.SHAKE -> event is AutomationEvent.ShakeDetected
        TriggerType.INTENT_RECEIVED -> event is AutomationEvent.ExternalIntent
    }

    private fun isTargetedEvent(type: TriggerType, config: TriggerConfig, event: AutomationEvent): Boolean =
        when (type) {
            TriggerType.VARIABLE_VALUE -> {
                val varEvent = event as? AutomationEvent.VariableChanged ?: return false
                val targetName = VariableResolver.normalizeName(config.get("varName", ""))
                targetName != "%" && targetName.equals(varEvent.name, ignoreCase = true)
            }
            TriggerType.BLUETOOTH_DEVICE -> {
                val bt = event as? AutomationEvent.BluetoothChanged ?: return false
                val nameFilter = config.get("deviceName", "").trim()
                nameFilter.isEmpty() || bt.deviceName.contains(nameFilter, ignoreCase = true)
            }
            else -> true
        }

    private fun matchesStateCondition(
        type: TriggerType,
        config: TriggerConfig,
        event: AutomationEvent
    ): Boolean {
        return when (type) {
            TriggerType.APP_OPENED -> {
                val appEvt = event as AutomationEvent.AppChanged
                val targets = config.get("packageName", "")
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                if (targets.isEmpty()) return false
                targets.any { target ->
                    appEvt.packageName.equals(target, ignoreCase = true) ||
                        appEvt.packageName.contains(target, ignoreCase = true)
                }
            }
            TriggerType.LOCATION_GEOFENCE -> {
                val loc = event as AutomationEvent.LocationChanged
                val targetLat = config.get("lat", "").toDoubleOrNull() ?: return false
                val targetLng = config.get("lng", "").toDoubleOrNull() ?: return false
                val radius = config.get("radius", "150").toDoubleOrNull()?.coerceAtLeast(20.0) ?: 150.0
                val dist = GeoMath.distanceMeters(loc.lat, loc.lng, targetLat, targetLng)
                val expectInside = config.get("mode", "INSIDE") == "INSIDE"
                if (expectInside) dist <= radius else dist > radius
            }
            TriggerType.BATTERY_LEVEL -> {
                val batt = event as AutomationEvent.BatteryChanged
                val target = config.getInt("level", 20)
                val op = runCatching {
                    ComparisonOp.valueOf(config.get("op", ComparisonOp.LESS_OR_EQUAL.name))
                }.getOrDefault(ComparisonOp.LESS_OR_EQUAL)
                ConditionEvaluator.evaluateValues(
                    rawLeft = batt.percent.toString(),
                    left = batt.percent.toString(),
                    operator = op,
                    right = target.toString()
                )
            }
            TriggerType.POWER_STATE -> {
                val power = event as AutomationEvent.PowerChanged
                val expectedConnected = config.get("state", "CONNECTED") == "CONNECTED"
                power.connected == expectedConnected
            }
            TriggerType.WIFI_STATE -> {
                val wifi = event as AutomationEvent.WifiChanged
                val expectedConnected = config.get("state", "CONNECTED") == "CONNECTED"
                if (wifi.connected != expectedConnected) return false
                val ssidFilter = config.get("ssid", "").trim()
                if (!expectedConnected || ssidFilter.isEmpty()) return true
                wifi.ssid.equals(ssidFilter, ignoreCase = true) ||
                    wifi.ssid.contains(ssidFilter, ignoreCase = true)
            }
            TriggerType.BLUETOOTH_DEVICE -> {
                val bt = event as AutomationEvent.BluetoothChanged
                val expectedConnected = config.get("state", "CONNECTED") == "CONNECTED"
                if (bt.connected != expectedConnected) return false
                val nameFilter = config.get("deviceName", "").trim()
                if (nameFilter.isEmpty()) return true
                bt.deviceName.contains(nameFilter, ignoreCase = true)
            }
            TriggerType.HEADSET_STATE -> {
                val headset = event as AutomationEvent.HeadsetChanged
                val expectedConnected = config.get("state", "CONNECTED") == "CONNECTED"
                headset.connected == expectedConnected
            }
            TriggerType.RINGER_MODE -> {
                val ringer = event as AutomationEvent.RingerModeChanged
                val expected = config.get("mode", "SILENT")
                ringer.mode.equals(expected, ignoreCase = true)
            }
            TriggerType.VARIABLE_VALUE -> {
                val varEvent = event as AutomationEvent.VariableChanged
                val targetName = VariableResolver.normalizeName(config.get("varName", ""))
                if (targetName == "%" || !targetName.equals(varEvent.name, ignoreCase = true)) {
                    return false
                }
                val op = runCatching {
                    ComparisonOp.valueOf(config.get("op", ComparisonOp.EQUALS.name))
                }.getOrDefault(ComparisonOp.EQUALS)
                val targetVal = config.get("value", "")
                ConditionEvaluator.evaluateValues(
                    rawLeft = varEvent.name,
                    left = varEvent.value,
                    operator = op,
                    right = targetVal
                )
            }
            else -> false
        }
    }

    private fun matchesEventCondition(
        profile: ProfileEntity,
        type: TriggerType,
        config: TriggerConfig,
        event: AutomationEvent
    ): Boolean {
        return when (type) {
            TriggerType.HABIT_COMPLETED -> {
                val h = event as AutomationEvent.HabitCompleted
                val filter = config.get("habitTitle", "").trim()
                filter.isEmpty() || h.habitTitle.contains(filter, ignoreCase = true)
            }
            TriggerType.TIME -> {
                val tick = event as AutomationEvent.TimeTick
                if (tick.profileId != profile.id) return false
                val daysStr = config.get("days", "1,2,3,4,5,6,7")
                val allowedDays = daysStr.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
                allowedDays.isEmpty() || allowedDays.contains(tick.dayOfWeek)
            }
            TriggerType.INTERVAL -> {
                val tick = event as AutomationEvent.IntervalTick
                tick.profileId == profile.id
            }
            TriggerType.SCREEN_STATE -> {
                val screen = event as AutomationEvent.ScreenChanged
                val expected = config.get("state", "UNLOCKED")
                screen.state.equals(expected, ignoreCase = true)
            }
            TriggerType.NOTIFICATION_RECEIVED -> {
                val notif = event as AutomationEvent.NotificationPosted
                val pkgFilter = config.get("packageFilter", "").trim()
                val titleFilter = config.get("titleContains", "").trim()
                val textFilter = config.get("textContains", "").trim()
                val pkgOk = pkgFilter.isEmpty() || notif.packageName.contains(pkgFilter, ignoreCase = true)
                val titleOk = titleFilter.isEmpty() || notif.title.contains(titleFilter, ignoreCase = true)
                val textOk = textFilter.isEmpty() || notif.text.contains(textFilter, ignoreCase = true)
                pkgOk && titleOk && textOk
            }
            TriggerType.DEVICE_BOOT -> event is AutomationEvent.DeviceBooted
            TriggerType.SHAKE -> {
                val shake = event as AutomationEvent.ShakeDetected
                val threshold = config.get("sensitivity", "14").toFloatOrNull() ?: 14f
                shake.magnitude >= threshold
            }
            TriggerType.INTENT_RECEIVED -> {
                val intentEvent = event as AutomationEvent.ExternalIntent
                val configuredProfile = config.get("profileKey", "").trim()
                val profileNameMatch = intentEvent.targetProfileName?.equals(profile.name, ignoreCase = true) == true
                val keyMatch = configuredProfile.isNotEmpty() &&
                    intentEvent.extras["key"]?.equals(configuredProfile, ignoreCase = true) == true
                profileNameMatch || keyMatch || (configuredProfile.isEmpty() && intentEvent.targetProfileName == null && intentEvent.targetTaskName == null)
            }
            else -> false
        }
    }

    fun formatSummary(type: TriggerType, config: TriggerConfig): String {
        return when (type) {
            TriggerType.APP_OPENED -> {
                val pkg = config.get("packageName", "").trim()
                if (pkg.isBlank()) "Aplikasi Dibuka (belum dipilih)" else "App: $pkg"
            }
            TriggerType.HABIT_COMPLETED -> {
                val title = config.get("habitTitle", "").trim()
                if (title.isBlank()) "Habit Selesai (Semua)" else "Habit Selesai: $title"
            }
            TriggerType.LOCATION_GEOFENCE -> {
                val lat = config.get("lat", "")
                val lng = config.get("lng", "")
                val rad = config.get("radius", "150")
                val modeLabel = if (config.get("mode", "INSIDE") == "INSIDE") "Masuk" else "Keluar"
                if (lat.isBlank() || lng.isBlank()) "GPS Geofence (belum diatur)"
                else "$modeLabel radius ${rad}m ($lat, $lng)"
            }
            TriggerType.TIME -> {
                val h = config.getInt("hour", 7).toString().padStart(2, '0')
                val m = config.getInt("minute", 0).toString().padStart(2, '0')
                val days = config.get("days", "1,2,3,4,5,6,7")
                val dayLabel = if (days == "1,2,3,4,5,6,7") "Setiap hari" else "Hari ($days)"
                "$h:$m • $dayLabel"
            }
            TriggerType.INTERVAL -> {
                val mins = config.getInt("minutes", 30).coerceAtLeast(15)
                "Setiap $mins menit"
            }
            TriggerType.BATTERY_LEVEL -> {
                val op = runCatching {
                    ComparisonOp.valueOf(config.get("op", ComparisonOp.LESS_OR_EQUAL.name)).symbol
                }.getOrDefault("<=")
                val lvl = config.getInt("level", 20)
                "Baterai $op $lvl%"
            }
            TriggerType.POWER_STATE -> {
                if (config.get("state", "CONNECTED") == "CONNECTED") "Charger Terpasang" else "Charger Dilepas"
            }
            TriggerType.WIFI_STATE -> {
                val connected = config.get("state", "CONNECTED") == "CONNECTED"
                val ssid = config.get("ssid", "").trim()
                when {
                    connected && ssid.isNotEmpty() -> "Wi-Fi Terhubung ($ssid)"
                    connected -> "Wi-Fi Terhubung (Semua)"
                    else -> "Wi-Fi Terputus"
                }
            }
            TriggerType.BLUETOOTH_DEVICE -> {
                val connected = config.get("state", "CONNECTED") == "CONNECTED"
                val dev = config.get("deviceName", "").trim()
                when {
                    connected && dev.isNotEmpty() -> "Bluetooth Terhubung ($dev)"
                    connected -> "Bluetooth Terhubung (Semua)"
                    dev.isNotEmpty() -> "Bluetooth Terputus ($dev)"
                    else -> "Bluetooth Terputus"
                }
            }
            TriggerType.SCREEN_STATE -> when (config.get("state", "UNLOCKED")) {
                "ON" -> "Layar Menyala"
                "OFF" -> "Layar Mati"
                else -> "Layar Dibuka Kuncinya"
            }
            TriggerType.HEADSET_STATE -> {
                if (config.get("state", "CONNECTED") == "CONNECTED") "Headset Terpasang" else "Headset Dilepas"
            }
            TriggerType.NOTIFICATION_RECEIVED -> {
                val pkg = config.get("packageFilter", "")
                val text = config.get("textContains", "")
                listOfNotNull(
                    pkg.takeIf { it.isNotBlank() }?.let { "App: $it" },
                    text.takeIf { it.isNotBlank() }?.let { "Teks: \"$it\"" }
                ).ifEmpty { listOf("Semua Notifikasi") }.joinToString(" • ")
            }
            TriggerType.DEVICE_BOOT -> "Saat HP Menyala (Boot)"
            TriggerType.RINGER_MODE -> "Mode Dering: ${config.get("mode", "SILENT")}"
            TriggerType.VARIABLE_VALUE -> {
                val varName = config.get("varName", "%Var")
                val op = runCatching {
                    ComparisonOp.valueOf(config.get("op", ComparisonOp.EQUALS.name)).symbol
                }.getOrDefault("==")
                val v = config.get("value", "")
                "$varName $op $v"
            }
            TriggerType.SHAKE -> "Goyang HP (Sensitivitas ${config.get("sensitivity", "14")})"
            TriggerType.INTENT_RECEIVED -> {
                val k = config.get("profileKey", "")
                if (k.isBlank()) "Broadcast com.taskforge.ACTION_TRIGGER" else "Intent key=$k"
            }
        }
    }
}
