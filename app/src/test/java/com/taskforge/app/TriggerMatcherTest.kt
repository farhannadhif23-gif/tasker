package com.taskforge.app

import com.taskforge.app.data.model.ProfileEntity
import com.taskforge.app.data.model.TriggerConfig
import com.taskforge.app.data.model.TriggerType
import com.taskforge.app.data.repository.BackupManager
import com.taskforge.app.engine.AutomationEvent
import com.taskforge.app.engine.TriggerDecision
import com.taskforge.app.engine.TriggerMatcher
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Test

class TriggerMatcherTest {
    private fun makeProfile(
        type: TriggerType,
        params: Map<String, String>,
        isActive: Boolean = false,
        cooldownSeconds: Int = 0,
        lastTriggeredAt: Long = 0L
    ) = ProfileEntity(
        id = "p1",
        projectId = "default",
        name = "Test Profile",
        enabled = true,
        triggerType = type.name,
        triggerConfigJson = BackupManager.json.encodeToString(TriggerConfig(params)),
        entryTaskId = "t1",
        exitTaskId = "t2",
        cooldownSeconds = cooldownSeconds,
        lastTriggeredAt = lastTriggeredAt,
        isCurrentlyActive = isActive
    )

    @Test
    fun `battery trigger handles enter, active hold, exit, and cooldown`() {
        val inactiveProfile = makeProfile(
            TriggerType.BATTERY_LEVEL,
            mapOf("op" to "LESS_OR_EQUAL", "level" to "20"),
            isActive = false,
            cooldownSeconds = 60,
            lastTriggeredAt = 10_000L
        )
        // Within cooldown -> NONE
        assertEquals(
            TriggerDecision.NONE,
            TriggerMatcher.evaluate(inactiveProfile, AutomationEvent.BatteryChanged(15, false), nowMs = 30_000L)
        )
        // Past cooldown -> ENTER
        assertEquals(
            TriggerDecision.ENTER,
            TriggerMatcher.evaluate(inactiveProfile, AutomationEvent.BatteryChanged(15, false), nowMs = 80_000L)
        )
        // Already active and still <= 20 -> NONE
        val activeProfile = inactiveProfile.copy(isCurrentlyActive = true)
        assertEquals(
            TriggerDecision.NONE,
            TriggerMatcher.evaluate(activeProfile, AutomationEvent.BatteryChanged(18, false), nowMs = 90_000L)
        )
        // Rises above 20 -> EXIT
        assertEquals(
            TriggerDecision.EXIT,
            TriggerMatcher.evaluate(activeProfile, AutomationEvent.BatteryChanged(25, true), nowMs = 95_000L)
        )
    }

    @Test
    fun `wifi trigger filters by SSID`() {
        val profile = makeProfile(TriggerType.WIFI_STATE, mapOf("state" to "CONNECTED", "ssid" to "Rumah"))
        assertEquals(
            TriggerDecision.ENTER,
            TriggerMatcher.evaluate(profile, AutomationEvent.WifiChanged(true, "WiFi_Rumah_5G"))
        )
        assertEquals(
            TriggerDecision.NONE,
            TriggerMatcher.evaluate(profile, AutomationEvent.WifiChanged(true, "Kafe_Publik"))
        )
    }

    @Test
    fun `notification trigger matches package and text filters`() {
        val profile = makeProfile(
            TriggerType.NOTIFICATION_RECEIVED,
            mapOf("packageFilter" to "whatsapp", "textContains" to "otp")
        )
        assertEquals(
            TriggerDecision.FIRE_ONCE,
            TriggerMatcher.evaluate(profile, AutomationEvent.NotificationPosted("com.whatsapp", "Bank", "Kode OTP: 1234"))
        )
        assertEquals(
            TriggerDecision.NONE,
            TriggerMatcher.evaluate(profile, AutomationEvent.NotificationPosted("com.whatsapp", "Chat", "Halo apa kabar"))
        )
    }

    @Test
    fun `time trigger respects profile id and day of week`() {
        val profile = makeProfile(TriggerType.TIME, mapOf("hour" to "7", "minute" to "0", "days" to "1,3,5"))
        assertEquals(TriggerDecision.FIRE_ONCE, TriggerMatcher.evaluate(profile, AutomationEvent.TimeTick("p1", 3)))
        assertEquals(TriggerDecision.NONE, TriggerMatcher.evaluate(profile, AutomationEvent.TimeTick("p1", 2)))
        assertEquals(TriggerDecision.NONE, TriggerMatcher.evaluate(profile, AutomationEvent.TimeTick("other", 3)))
    }

    @Test
    fun `app opened, bluetooth, and interval triggers work accurately`() {
        val appProfile = makeProfile(TriggerType.APP_OPENED, mapOf("packageName" to "com.youtube, com.mobile.legends"))
        assertEquals(TriggerDecision.ENTER, TriggerMatcher.evaluate(appProfile, AutomationEvent.AppChanged("com.mobile.legends")))
        val activeAppProfile = appProfile.copy(isCurrentlyActive = true)
        assertEquals(TriggerDecision.EXIT, TriggerMatcher.evaluate(activeAppProfile, AutomationEvent.AppChanged("com.miui.home")))

        val btProfile = makeProfile(TriggerType.BLUETOOTH_DEVICE, mapOf("state" to "CONNECTED", "deviceName" to "Buds"))
        assertEquals(TriggerDecision.ENTER, TriggerMatcher.evaluate(btProfile, AutomationEvent.BluetoothChanged(true, "Redmi Buds 5")))
        assertEquals(TriggerDecision.NONE, TriggerMatcher.evaluate(btProfile, AutomationEvent.BluetoothChanged(true, "Car Audio")))

        val intervalProfile = makeProfile(TriggerType.INTERVAL, mapOf("minutes" to "30"))
        assertEquals(TriggerDecision.FIRE_ONCE, TriggerMatcher.evaluate(intervalProfile, AutomationEvent.IntervalTick("p1")))
        assertEquals(TriggerDecision.NONE, TriggerMatcher.evaluate(intervalProfile, AutomationEvent.IntervalTick("other")))
    }

    @Test
    fun `gps geofence trigger handles enter and exit accurately via haversine distance`() {
        // Monas Jakarta: -6.175392, 106.827153
        val geoProfile = makeProfile(
            TriggerType.LOCATION_GEOFENCE,
            mapOf("lat" to "-6.175392", "lng" to "106.827153", "radius" to "200", "mode" to "INSIDE")
        )
        // ~50m away -> ENTER
        assertEquals(
            TriggerDecision.ENTER,
            TriggerMatcher.evaluate(geoProfile, AutomationEvent.LocationChanged(-6.1750, 106.8272))
        )
        // ~5km away while active -> EXIT
        val activeGeo = geoProfile.copy(isCurrentlyActive = true)
        assertEquals(
            TriggerDecision.EXIT,
            TriggerMatcher.evaluate(activeGeo, AutomationEvent.LocationChanged(-6.2200, 106.8272))
        )
    }

    @Test
    fun `habit completed trigger matches habit title filter`() {
        val pAll = makeProfile(TriggerType.HABIT_COMPLETED, mapOf("habitTitle" to ""))
        val pWater = makeProfile(TriggerType.HABIT_COMPLETED, mapOf("habitTitle" to "Air"))
        val evt = AutomationEvent.HabitCompleted("h1", "Minum Air Putih", 3)

        assertEquals(TriggerDecision.FIRE_ONCE, TriggerMatcher.evaluate(pAll, evt))
        assertEquals(TriggerDecision.FIRE_ONCE, TriggerMatcher.evaluate(pWater, evt))
        assertEquals(
            TriggerDecision.NONE,
            TriggerMatcher.evaluate(pWater, AutomationEvent.HabitCompleted("h2", "Olahraga", 1))
        )
    }

    @Test
    fun `variable and bluetooth triggers ignore unrelated events instead of firing false EXIT`() {
        val activeVar = makeProfile(
            TriggerType.VARIABLE_VALUE,
            mapOf("varName" to "%Status", "op" to "EQUALS", "value" to "1"),
            isActive = true
        )
        // Changing an unrelated variable must NOT fire EXIT
        assertEquals(
            TriggerDecision.NONE,
            TriggerMatcher.evaluate(activeVar, AutomationEvent.VariableChanged("%RunCount", "99"))
        )
        // Changing the watched variable to a non-matching value fires EXIT
        assertEquals(
            TriggerDecision.EXIT,
            TriggerMatcher.evaluate(activeVar, AutomationEvent.VariableChanged("%Status", "0"))
        )

        val activeBt = makeProfile(
            TriggerType.BLUETOOTH_DEVICE,
            mapOf("state" to "CONNECTED", "deviceName" to "Buds"),
            isActive = true
        )
        // Another Bluetooth device connecting/disconnecting must NOT fire EXIT
        assertEquals(
            TriggerDecision.NONE,
            TriggerMatcher.evaluate(activeBt, AutomationEvent.BluetoothChanged(false, "Car Audio"))
        )
        // Matching Bluetooth device disconnecting fires EXIT
        assertEquals(
            TriggerDecision.EXIT,
            TriggerMatcher.evaluate(activeBt, AutomationEvent.BluetoothChanged(false, "Galaxy Buds"))
        )
    }

    @Test
    fun `power, screen, headset, ringer, shake, boot, intent, and outside geofence triggers work`() {
        val power = makeProfile(TriggerType.POWER_STATE, mapOf("state" to "CONNECTED"))
        assertEquals(TriggerDecision.ENTER, TriggerMatcher.evaluate(power, AutomationEvent.PowerChanged(true)))
        assertEquals(TriggerDecision.EXIT, TriggerMatcher.evaluate(power.copy(isCurrentlyActive = true), AutomationEvent.PowerChanged(false)))

        val screen = makeProfile(TriggerType.SCREEN_STATE, mapOf("state" to "UNLOCKED"))
        assertEquals(TriggerDecision.FIRE_ONCE, TriggerMatcher.evaluate(screen, AutomationEvent.ScreenChanged("UNLOCKED")))
        assertEquals(TriggerDecision.NONE, TriggerMatcher.evaluate(screen, AutomationEvent.ScreenChanged("OFF")))

        val headset = makeProfile(TriggerType.HEADSET_STATE, mapOf("state" to "CONNECTED"))
        assertEquals(TriggerDecision.ENTER, TriggerMatcher.evaluate(headset, AutomationEvent.HeadsetChanged(true)))

        val ringer = makeProfile(TriggerType.RINGER_MODE, mapOf("mode" to "SILENT"))
        assertEquals(TriggerDecision.ENTER, TriggerMatcher.evaluate(ringer, AutomationEvent.RingerModeChanged("SILENT")))
        assertEquals(TriggerDecision.EXIT, TriggerMatcher.evaluate(ringer.copy(isCurrentlyActive = true), AutomationEvent.RingerModeChanged("NORMAL")))

        val shake = makeProfile(TriggerType.SHAKE, mapOf("sensitivity" to "15"))
        assertEquals(TriggerDecision.NONE, TriggerMatcher.evaluate(shake, AutomationEvent.ShakeDetected(12f)))
        assertEquals(TriggerDecision.FIRE_ONCE, TriggerMatcher.evaluate(shake, AutomationEvent.ShakeDetected(16f)))

        val boot = makeProfile(TriggerType.DEVICE_BOOT, emptyMap())
        assertEquals(TriggerDecision.FIRE_ONCE, TriggerMatcher.evaluate(boot, AutomationEvent.DeviceBooted))

        val intentProfile = makeProfile(TriggerType.INTENT_RECEIVED, mapOf("profileKey" to "night"))
        assertEquals(
            TriggerDecision.FIRE_ONCE,
            TriggerMatcher.evaluate(intentProfile, AutomationEvent.ExternalIntent("com.taskforge.ACTION_TRIGGER", extras = mapOf("key" to "night")))
        )
        assertEquals(
            TriggerDecision.NONE,
            TriggerMatcher.evaluate(intentProfile, AutomationEvent.ExternalIntent("com.taskforge.ACTION_TRIGGER", extras = mapOf("key" to "other")))
        )

        val outsideGeo = makeProfile(
            TriggerType.LOCATION_GEOFENCE,
            mapOf("lat" to "-6.175392", "lng" to "106.827153", "radius" to "200", "mode" to "OUTSIDE")
        )
        assertEquals(TriggerDecision.ENTER, TriggerMatcher.evaluate(outsideGeo, AutomationEvent.LocationChanged(-6.2200, 106.8272)))
    }
}
