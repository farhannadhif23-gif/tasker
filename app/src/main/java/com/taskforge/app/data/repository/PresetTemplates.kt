package com.taskforge.app.data.repository

import com.taskforge.app.data.model.ActionCondition
import com.taskforge.app.data.model.ActionStep
import com.taskforge.app.data.model.ActionType
import com.taskforge.app.data.model.ComparisonOp
import com.taskforge.app.data.model.ProfileEntity
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.data.model.TriggerConfig
import com.taskforge.app.data.model.TriggerType
import kotlinx.serialization.encodeToString
import java.util.UUID

data class PresetTemplate(
    val id: String,
    val title: String,
    val description: String,
    val categoryBadge: String,
    val triggerSummary: String
)

data class GeneratedPresetBundle(
    val profile: ProfileEntity,
    val tasks: List<TaskEntity>
)

object PresetTemplates {
    val templates: List<PresetTemplate> = listOf(
        PresetTemplate(
            id = "scene_quick_mode",
            title = "Menu Cepat Interaktif (Scene Popup)",
            description = "Tampilkan popup pilihan Mode Kerja / Gaming / Tidur lalu atur dering, volume, & kecerahan sesuai pilihan Anda!",
            categoryBadge = "Scene Popup",
            triggerSummary = "Jalankan Manual / Quick Tile"
        ),
        PresetTemplate(
            id = "gps_silent_zone",
            title = "Mode Sunyi Otomatis di Lokasi (GPS)",
            description = "Masuk radius 150m lokasi kantor/masjid → otomatis Mode Getar/Senyap; keluar radius → pulih ke Normal.",
            categoryBadge = "GPS Geofence",
            triggerSummary = "Masuk Area GPS (150m)"
        ),
        PresetTemplate(
            id = "wa_scheduled",
            title = "Kirim WhatsApp Terjadwal Otomatis",
            description = "Buka chat WA ke nomor tujuan pukul 08:00 dengan pesan siap kirim, tunggu 2 detik, lalu klik tombol Kirim (Aksesibilitas).",
            categoryBadge = "WhatsApp",
            triggerSummary = "Setiap hari 08:00"
        ),
        PresetTemplate(
            id = "wa_autoreply",
            title = "Auto-Reply WhatsApp Saat Sibuk",
            description = "Balas pesan WhatsApp masuk otomatis memakai RemoteInput lalu catat pengirimnya ke Run Log.",
            categoryBadge = "Auto-Reply",
            triggerSummary = "Notifikasi WhatsApp"
        ),
        PresetTemplate(
            id = "gaming_mode",
            title = "Mode Gaming Otomatis (App Dibuka)",
            description = "Saat buka aplikasi pilihan: aktifkan mode Getar, naikkan volume 80% & kecerahan 85%. Otomatis pulih saat keluar app!",
            categoryBadge = "Aksesibilitas",
            triggerSummary = "Aplikasi Dibuka"
        ),
        PresetTemplate(
            id = "otp_telegram",
            title = "Ekstrak OTP & Kirim ke Telegram",
            description = "Baca kode OTP (4–8 digit) dari notifikasi masuk dengan Regex, salin ke Clipboard, lalu teruskan ke Bot Telegram.",
            categoryBadge = "Bot & Regex",
            triggerSummary = "Notifikasi berisi OTP"
        ),
        PresetTemplate(
            id = "auto_scroll",
            title = "Auto-Scroll Layar (5x Swipe)",
            description = "Geser layar ke atas otomatis 5 kali dengan jeda 3 detik — cocok untuk baca/scroll otomatis (butuh Aksesibilitas).",
            categoryBadge = "Auto-UI",
            triggerSummary = "Intent / Jalankan Manual"
        ),
        PresetTemplate(
            id = "bt_tws_music",
            title = "Auto-Musik Saat TWS / Bluetooth Nyambung",
            description = "Atur volume media ke 70%, mulai putar musik otomatis saat headset Bluetooth tersambung, dan pause saat putus.",
            categoryBadge = "Bluetooth",
            triggerSummary = "Bluetooth Tersambung"
        ),
        PresetTemplate(
            id = "battery_saver",
            title = "Penghemat Baterai (< 20%)",
            description = "Redupkan layar ke 35%, turunkan volume media ke 20%, tampilkan notifikasi & getar. Pulih saat baterai naik > 20%.",
            categoryBadge = "Daya",
            triggerSummary = "Baterai <= 20%"
        ),
        PresetTemplate(
            id = "battery_full",
            title = "Peringatan Baterai Penuh (95%+)",
            description = "Bunyikan beep, ucapkan suara TTS 'Baterai sudah penuh, cabut charger', dan kirim notifikasi.",
            categoryBadge = "Daya",
            triggerSummary = "Baterai >= 95%"
        ),
        PresetTemplate(
            id = "night_mode",
            title = "Mode Malam Otomatis (22:00)",
            description = "Aktifkan mode Getar, redupkan kecerahan ke 15%, dan catat ke Run Log setiap pukul 22:00.",
            categoryBadge = "Jadwal",
            triggerSummary = "Setiap hari 22:00"
        ),
        PresetTemplate(
            id = "home_wifi",
            title = "Koneksi Wi-Fi Rumah",
            description = "Naikkan volume dering ke 80% dan tampilkan Toast nama SSID saat terhubung ke Wi-Fi, kembalikan ke 50% saat terputus.",
            categoryBadge = "Jaringan",
            triggerSummary = "Wi-Fi Terhubung"
        ),
        PresetTemplate(
            id = "api_json_monitor",
            title = "Monitor API + JSON Parser (Interval)",
            description = "Ambil data JSON dari API publik tiap 30 menit, ekstrak field menggunakan JSON Parse, lalu tampilkan notifikasi.",
            categoryBadge = "API & JSON",
            triggerSummary = "Tiap 30 menit"
        ),
        PresetTemplate(
            id = "shake_flashlight",
            title = "Senter Cepat (Goyang HP)",
            description = "Toggle senter kamera dan beri getaran singkat 100ms saat HP digoyang.",
            categoryBadge = "Sensor",
            triggerSummary = "Goyang HP"
        )
    )

    fun instantiate(templateId: String, projectId: String): GeneratedPresetBundle {
        val now = System.currentTimeMillis()
        return when (templateId) {
            "scene_quick_mode" -> {
                val entryId = UUID.randomUUID().toString()
                val actions = listOf(
                    ActionStep(
                        type = ActionType.PROMPT_MENU,
                        params = mapOf(
                            "title" to "Pilih Mode HP",
                            "options" to "Mode Kerja,Mode Gaming,Mode Tidur",
                            "outputVar" to "%mode_pilihan"
                        )
                    ),
                    ActionStep(type = ActionType.IF, condition = ActionCondition("%mode_pilihan", ComparisonOp.EQUALS, "Mode Kerja")),
                    ActionStep(type = ActionType.SET_RINGER_MODE, params = mapOf("mode" to "VIBRATE")),
                    ActionStep(type = ActionType.SET_VOLUME, params = mapOf("stream" to "MUSIC", "percent" to "30")),
                    ActionStep(type = ActionType.FLASH, params = mapOf("message" to "Mode Kerja Aktif")),
                    ActionStep(type = ActionType.END_IF),
                    ActionStep(type = ActionType.IF, condition = ActionCondition("%mode_pilihan", ComparisonOp.EQUALS, "Mode Gaming")),
                    ActionStep(type = ActionType.SET_VOLUME, params = mapOf("stream" to "MUSIC", "percent" to "85")),
                    ActionStep(type = ActionType.SET_BRIGHTNESS, params = mapOf("mode" to "MANUAL", "level" to "220")),
                    ActionStep(type = ActionType.FLASH, params = mapOf("message" to "Mode Gaming Aktif")),
                    ActionStep(type = ActionType.END_IF),
                    ActionStep(type = ActionType.IF, condition = ActionCondition("%mode_pilihan", ComparisonOp.EQUALS, "Mode Tidur")),
                    ActionStep(type = ActionType.SET_RINGER_MODE, params = mapOf("mode" to "SILENT")),
                    ActionStep(type = ActionType.SET_BRIGHTNESS, params = mapOf("mode" to "MANUAL", "level" to "25")),
                    ActionStep(type = ActionType.FLASH, params = mapOf("message" to "Mode Tidur Aktif")),
                    ActionStep(type = ActionType.END_IF)
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Menu Cepat Interaktif",
                        enabled = false,
                        triggerType = TriggerType.INTENT_RECEIVED.name,
                        triggerConfigJson = encodeTrigger(TriggerConfig(mapOf("profileKey" to "quick_mode"))),
                        entryTaskId = entryId,
                        cooldownSeconds = 2,
                        priority = 6
                    ),
                    tasks = listOf(
                        TaskEntity(
                            id = entryId,
                            projectId = projectId,
                            name = "Menu Mode HP (Scene)",
                            actionsJson = BackupManager.json.encodeToString(actions),
                            isFavorite = true,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                )
            }

            "gps_silent_zone" -> {
                val entryId = UUID.randomUUID().toString()
                val exitId = UUID.randomUUID().toString()
                val entryActions = listOf(
                    ActionStep(type = ActionType.SET_RINGER_MODE, params = mapOf("mode" to "VIBRATE")),
                    ActionStep(type = ActionType.NOTIFY, params = mapOf("title" to "Masuk Zona Sunyi", "text" to "Mode Getar aktif otomatis di lokasi Anda."))
                )
                val exitActions = listOf(
                    ActionStep(type = ActionType.SET_RINGER_MODE, params = mapOf("mode" to "NORMAL")),
                    ActionStep(type = ActionType.FLASH, params = mapOf("message" to "Keluar zona sunyi — Mode Normal aktif"))
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Zona Sunyi GPS (150m)",
                        enabled = false,
                        triggerType = TriggerType.LOCATION_GEOFENCE.name,
                        triggerConfigJson = encodeTrigger(
                            TriggerConfig(mapOf("lat" to "-6.2088", "lng" to "106.8456", "radius" to "150", "mode" to "INSIDE"))
                        ),
                        entryTaskId = entryId,
                        exitTaskId = exitId,
                        cooldownSeconds = 60,
                        priority = 7
                    ),
                    tasks = listOf(
                        TaskEntity(id = entryId, projectId = projectId, name = "Aktifkan Zona Sunyi", actionsJson = BackupManager.json.encodeToString(entryActions), createdAt = now, updatedAt = now),
                        TaskEntity(id = exitId, projectId = projectId, name = "Pulihkan Mode Normal", actionsJson = BackupManager.json.encodeToString(exitActions), createdAt = now, updatedAt = now)
                    )
                )
            }

            "wa_scheduled" -> {
                val entryId = UUID.randomUUID().toString()
                val actions = listOf(
                    ActionStep(
                        type = ActionType.WHATSAPP_SEND,
                        params = mapOf(
                            "phone" to "6281234567890",
                            "message" to "Selamat pagi! Ini pesan terjadwal dari TaskForge (%DATE %TIME)."
                        )
                    ),
                    ActionStep(type = ActionType.WAIT, params = mapOf("durationMs" to "2500")),
                    ActionStep(type = ActionType.CLICK_TEXT, params = mapOf("text" to "Kirim", "exact" to "false")),
                    ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "WA terjadwal dijalankan pukul %TIME"))
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Kirim WhatsApp Terjadwal",
                        enabled = false,
                        triggerType = TriggerType.TIME.name,
                        triggerConfigJson = encodeTrigger(
                            TriggerConfig(mapOf("hour" to "8", "minute" to "0", "days" to "1,2,3,4,5"))
                        ),
                        entryTaskId = entryId,
                        cooldownSeconds = 60,
                        priority = 6
                    ),
                    tasks = listOf(
                        TaskEntity(
                            id = entryId,
                            projectId = projectId,
                            name = "Kirim WA Pagi",
                            actionsJson = BackupManager.json.encodeToString(actions),
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                )
            }

            "wa_autoreply" -> {
                val entryId = UUID.randomUUID().toString()
                val actions = listOf(
                    ActionStep(
                        type = ActionType.REPLY_NOTIFICATION,
                        params = mapOf(
                            "packageFilter" to "com.whatsapp",
                            "replyText" to "Halo %LAST_NOTIF_TITLE, saya sedang sibuk (dibalas otomatis oleh TaskForge)."
                        )
                    ),
                    ActionStep(
                        type = ActionType.LOG_MESSAGE,
                        params = mapOf("message" to "Auto-reply WA terkirim ke %LAST_NOTIF_TITLE")
                    )
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Auto-Reply WA Saat Sibuk",
                        enabled = false,
                        triggerType = TriggerType.NOTIFICATION_RECEIVED.name,
                        triggerConfigJson = encodeTrigger(
                            TriggerConfig(mapOf("packageFilter" to "com.whatsapp", "titleContains" to "", "textContains" to ""))
                        ),
                        entryTaskId = entryId,
                        cooldownSeconds = 30,
                        priority = 7
                    ),
                    tasks = listOf(
                        TaskEntity(
                            id = entryId,
                            projectId = projectId,
                            name = "Balas Otomatis WA",
                            actionsJson = BackupManager.json.encodeToString(actions),
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                )
            }

            "gaming_mode" -> {
                val entryId = UUID.randomUUID().toString()
                val exitId = UUID.randomUUID().toString()
                val entryActions = listOf(
                    ActionStep(type = ActionType.SET_RINGER_MODE, params = mapOf("mode" to "VIBRATE")),
                    ActionStep(type = ActionType.SET_VOLUME, params = mapOf("stream" to "MUSIC", "percent" to "80")),
                    ActionStep(type = ActionType.SET_BRIGHTNESS, params = mapOf("mode" to "MANUAL", "level" to "215")),
                    ActionStep(type = ActionType.FLASH, params = mapOf("message" to "Mode Gaming Aktif (%CURRENT_APP)"))
                )
                val exitActions = listOf(
                    ActionStep(type = ActionType.SET_RINGER_MODE, params = mapOf("mode" to "NORMAL")),
                    ActionStep(type = ActionType.SET_VOLUME, params = mapOf("stream" to "MUSIC", "percent" to "50")),
                    ActionStep(type = ActionType.SET_BRIGHTNESS, params = mapOf("mode" to "AUTO", "level" to "128"))
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Mode Gaming Otomatis",
                        enabled = false,
                        triggerType = TriggerType.APP_OPENED.name,
                        triggerConfigJson = encodeTrigger(
                            TriggerConfig(mapOf("packageName" to "com.mobile.legends"))
                        ),
                        entryTaskId = entryId,
                        exitTaskId = exitId,
                        cooldownSeconds = 5,
                        priority = 8
                    ),
                    tasks = listOf(
                        TaskEntity(id = entryId, projectId = projectId, name = "Aktifkan Mode Gaming", actionsJson = BackupManager.json.encodeToString(entryActions), createdAt = now, updatedAt = now),
                        TaskEntity(id = exitId, projectId = projectId, name = "Matikan Mode Gaming", actionsJson = BackupManager.json.encodeToString(exitActions), createdAt = now, updatedAt = now)
                    )
                )
            }

            "otp_telegram" -> {
                val entryId = UUID.randomUUID().toString()
                val actions = listOf(
                    ActionStep(
                        type = ActionType.REGEX_EXTRACT,
                        params = mapOf(
                            "input" to "%LAST_NOTIF_TEXT",
                            "pattern" to "\\b(\\d{4,8})\\b",
                            "group" to "1",
                            "outputVar" to "%otp"
                        )
                    ),
                    ActionStep(type = ActionType.IF, condition = ActionCondition("%otp", ComparisonOp.IS_SET)),
                    ActionStep(type = ActionType.SET_CLIPBOARD, params = mapOf("text" to "%otp")),
                    ActionStep(
                        type = ActionType.TELEGRAM_SEND,
                        params = mapOf(
                            "botToken" to "ISI_BOT_TOKEN_ANDA",
                            "chatId" to "ISI_CHAT_ID_ANDA",
                            "message" to "OTP dari %LAST_NOTIF_TITLE: %otp"
                        )
                    ),
                    ActionStep(type = ActionType.FLASH, params = mapOf("message" to "OTP %otp disalin ke Clipboard")),
                    ActionStep(type = ActionType.END_IF)
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Auto-Salin & Teruskan OTP",
                        enabled = false,
                        triggerType = TriggerType.NOTIFICATION_RECEIVED.name,
                        triggerConfigJson = encodeTrigger(
                            TriggerConfig(mapOf("packageFilter" to "", "textContains" to "OTP"))
                        ),
                        entryTaskId = entryId,
                        cooldownSeconds = 3,
                        priority = 9
                    ),
                    tasks = listOf(
                        TaskEntity(id = entryId, projectId = projectId, name = "Ekstrak OTP & Kirim Telegram", actionsJson = BackupManager.json.encodeToString(actions), createdAt = now, updatedAt = now)
                    )
                )
            }

            "auto_scroll" -> {
                val entryId = UUID.randomUUID().toString()
                val actions = listOf(
                    ActionStep(type = ActionType.FLASH, params = mapOf("message" to "Auto-Scroll dimulai (5x)...")),
                    ActionStep(type = ActionType.WAIT, params = mapOf("durationMs" to "2000")),
                    ActionStep(type = ActionType.FOR_LOOP, params = mapOf("varName" to "%i", "items" to "1:5")),
                    ActionStep(
                        type = ActionType.SWIPE,
                        params = mapOf("x1" to "540", "y1" to "1600", "x2" to "540", "y2" to "500", "durationMs" to "350")
                    ),
                    ActionStep(type = ActionType.WAIT, params = mapOf("durationMs" to "3000")),
                    ActionStep(type = ActionType.END_FOR),
                    ActionStep(type = ActionType.VIBRATE, params = mapOf("durationMs" to "120"))
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Auto-Scroll Layar",
                        enabled = false,
                        triggerType = TriggerType.INTENT_RECEIVED.name,
                        triggerConfigJson = encodeTrigger(TriggerConfig(mapOf("profileKey" to "autoscroll"))),
                        entryTaskId = entryId,
                        cooldownSeconds = 5,
                        priority = 5
                    ),
                    tasks = listOf(
                        TaskEntity(
                            id = entryId,
                            projectId = projectId,
                            name = "Auto-Scroll 5x",
                            actionsJson = BackupManager.json.encodeToString(actions),
                            isFavorite = true,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                )
            }

            "bt_tws_music" -> {
                val entryId = UUID.randomUUID().toString()
                val exitId = UUID.randomUUID().toString()
                val entryActions = listOf(
                    ActionStep(type = ActionType.SET_VOLUME, params = mapOf("stream" to "MUSIC", "percent" to "70")),
                    ActionStep(type = ActionType.MEDIA_CONTROL, params = mapOf("command" to "PLAY_PAUSE")),
                    ActionStep(type = ActionType.FLASH, params = mapOf("message" to "Bluetooth terhubung: %LAST_BT_DEVICE"))
                )
                val exitActions = listOf(
                    ActionStep(type = ActionType.MEDIA_CONTROL, params = mapOf("command" to "PAUSE")),
                    ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "Bluetooth terputus, musik dijeda"))
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Auto-Musik Bluetooth TWS",
                        enabled = true,
                        triggerType = TriggerType.BLUETOOTH_DEVICE.name,
                        triggerConfigJson = encodeTrigger(TriggerConfig(mapOf("state" to "CONNECTED", "deviceName" to ""))),
                        entryTaskId = entryId,
                        exitTaskId = exitId,
                        cooldownSeconds = 5,
                        priority = 6
                    ),
                    tasks = listOf(
                        TaskEntity(id = entryId, projectId = projectId, name = "Mulai Musik Bluetooth", actionsJson = BackupManager.json.encodeToString(entryActions), createdAt = now, updatedAt = now),
                        TaskEntity(id = exitId, projectId = projectId, name = "Jeda Musik Bluetooth", actionsJson = BackupManager.json.encodeToString(exitActions), createdAt = now, updatedAt = now)
                    )
                )
            }

            "api_json_monitor" -> {
                val entryId = UUID.randomUUID().toString()
                val actions = listOf(
                    ActionStep(
                        type = ActionType.HTTP_REQUEST,
                        params = mapOf(
                            "method" to "GET",
                            "url" to "https://api.coinbase.com/v2/prices/BTC-USD/spot",
                            "outputVar" to "%BtcJson"
                        )
                    ),
                    ActionStep(
                        type = ActionType.JSON_PARSE,
                        params = mapOf(
                            "json" to "%BtcJson",
                            "path" to "data.amount",
                            "outputVar" to "%BtcPrice"
                        )
                    ),
                    ActionStep(
                        type = ActionType.NOTIFY,
                        params = mapOf("title" to "Update Harga BTC", "text" to "BTC/USD sekarang: $%BtcPrice (%TIME)")
                    )
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Monitor Harga BTC (API+JSON)",
                        enabled = false,
                        triggerType = TriggerType.INTERVAL.name,
                        triggerConfigJson = encodeTrigger(TriggerConfig(mapOf("minutes" to "30"))),
                        entryTaskId = entryId,
                        cooldownSeconds = 60,
                        priority = 5
                    ),
                    tasks = listOf(
                        TaskEntity(
                            id = entryId,
                            projectId = projectId,
                            name = "Cek Harga BTC (JSON)",
                            actionsJson = BackupManager.json.encodeToString(actions),
                            isFavorite = true,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                )
            }

            "battery_saver" -> {
                val entryTaskId = UUID.randomUUID().toString()
                val exitTaskId = UUID.randomUUID().toString()
                val entryActions = listOf(
                    ActionStep(type = ActionType.SET_BRIGHTNESS, params = mapOf("mode" to "MANUAL", "level" to "90")),
                    ActionStep(type = ActionType.SET_VOLUME, params = mapOf("stream" to "MUSIC", "percent" to "20")),
                    ActionStep(type = ActionType.VIBRATE, params = mapOf("durationMs" to "200")),
                    ActionStep(type = ActionType.NOTIFY, params = mapOf("title" to "Penghemat Baterai Aktif", "text" to "Baterai %BATT% — kecerahan & volume diturunkan."))
                )
                val exitActions = listOf(
                    ActionStep(type = ActionType.SET_BRIGHTNESS, params = mapOf("mode" to "AUTO", "level" to "128")),
                    ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "Baterai pulih (%BATT%), mode hemat dimatikan."))
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Penghemat Baterai (< 20%)",
                        enabled = true,
                        triggerType = TriggerType.BATTERY_LEVEL.name,
                        triggerConfigJson = encodeTrigger(TriggerConfig(mapOf("op" to ComparisonOp.LESS_OR_EQUAL.name, "level" to "20"))),
                        entryTaskId = entryTaskId,
                        exitTaskId = exitTaskId,
                        cooldownSeconds = 60,
                        priority = 7
                    ),
                    tasks = listOf(
                        TaskEntity(id = entryTaskId, projectId = projectId, name = "Aktifkan Hemat Baterai", actionsJson = BackupManager.json.encodeToString(entryActions), createdAt = now, updatedAt = now),
                        TaskEntity(id = exitTaskId, projectId = projectId, name = "Pulihkan Kecerahan", actionsJson = BackupManager.json.encodeToString(exitActions), createdAt = now, updatedAt = now)
                    )
                )
            }

            "battery_full" -> {
                val entryTaskId = UUID.randomUUID().toString()
                val actions = listOf(
                    ActionStep(type = ActionType.BEEP, params = mapOf("durationMs" to "250")),
                    ActionStep(type = ActionType.NOTIFY, params = mapOf("title" to "Baterai Penuh (%BATT%)", "text" to "Silakan cabut pengisi daya untuk menjaga kesehatan baterai.")),
                    ActionStep(
                        type = ActionType.SAY_TTS,
                        params = mapOf("text" to "Baterai sudah penuh, silakan cabut charger.", "lang" to "id-ID"),
                        condition = ActionCondition("%BATT_CHARGING", ComparisonOp.EQUALS, "true")
                    )
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Notifikasi Baterai Penuh",
                        enabled = true,
                        triggerType = TriggerType.BATTERY_LEVEL.name,
                        triggerConfigJson = encodeTrigger(TriggerConfig(mapOf("op" to ComparisonOp.GREATER_OR_EQUAL.name, "level" to "95"))),
                        entryTaskId = entryTaskId,
                        cooldownSeconds = 600,
                        priority = 6
                    ),
                    tasks = listOf(
                        TaskEntity(id = entryTaskId, projectId = projectId, name = "Alert Baterai Penuh", actionsJson = BackupManager.json.encodeToString(actions), createdAt = now, updatedAt = now)
                    )
                )
            }

            "night_mode" -> {
                val entryTaskId = UUID.randomUUID().toString()
                val actions = listOf(
                    ActionStep(type = ActionType.SET_RINGER_MODE, params = mapOf("mode" to "VIBRATE")),
                    ActionStep(type = ActionType.SET_BRIGHTNESS, params = mapOf("mode" to "MANUAL", "level" to "38")),
                    ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "Mode Malam diaktifkan pada %TIME"))
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Mode Malam Otomatis",
                        enabled = true,
                        triggerType = TriggerType.TIME.name,
                        triggerConfigJson = encodeTrigger(TriggerConfig(mapOf("hour" to "22", "minute" to "0", "days" to "1,2,3,4,5,6,7"))),
                        entryTaskId = entryTaskId,
                        cooldownSeconds = 60,
                        priority = 5
                    ),
                    tasks = listOf(
                        TaskEntity(id = entryTaskId, projectId = projectId, name = "Setelan Mode Malam", actionsJson = BackupManager.json.encodeToString(actions), createdAt = now, updatedAt = now)
                    )
                )
            }

            "home_wifi" -> {
                val entryTaskId = UUID.randomUUID().toString()
                val exitTaskId = UUID.randomUUID().toString()
                val entryActions = listOf(
                    ActionStep(type = ActionType.SET_VOLUME, params = mapOf("stream" to "RING", "percent" to "80")),
                    ActionStep(type = ActionType.FLASH, params = mapOf("message" to "Terhubung ke Wi-Fi %SSID")),
                    ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "Wi-Fi terhubung (%SSID) pukul %TIME"))
                )
                val exitActions = listOf(
                    ActionStep(type = ActionType.SET_VOLUME, params = mapOf("stream" to "RING", "percent" to "50")),
                    ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "Wi-Fi terputus pukul %TIME"))
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Koneksi Wi-Fi Rumah",
                        enabled = true,
                        triggerType = TriggerType.WIFI_STATE.name,
                        triggerConfigJson = encodeTrigger(TriggerConfig(mapOf("state" to "CONNECTED", "ssid" to ""))),
                        entryTaskId = entryTaskId,
                        exitTaskId = exitTaskId,
                        cooldownSeconds = 10,
                        priority = 5
                    ),
                    tasks = listOf(
                        TaskEntity(id = entryTaskId, projectId = projectId, name = "Masuk Wi-Fi Rumah", actionsJson = BackupManager.json.encodeToString(entryActions), createdAt = now, updatedAt = now),
                        TaskEntity(id = exitTaskId, projectId = projectId, name = "Keluar Wi-Fi Rumah", actionsJson = BackupManager.json.encodeToString(exitActions), createdAt = now, updatedAt = now)
                    )
                )
            }

            else -> {
                val entryTaskId = UUID.randomUUID().toString()
                val actions = listOf(
                    ActionStep(type = ActionType.FLASHLIGHT, params = mapOf("mode" to "TOGGLE")),
                    ActionStep(type = ActionType.VIBRATE, params = mapOf("durationMs" to "100"))
                )
                GeneratedPresetBundle(
                    profile = ProfileEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        name = "Senter Cepat (Goyang HP)",
                        enabled = true,
                        triggerType = TriggerType.SHAKE.name,
                        triggerConfigJson = encodeTrigger(TriggerConfig(mapOf("sensitivity" to "14"))),
                        entryTaskId = entryTaskId,
                        cooldownSeconds = 2,
                        priority = 8
                    ),
                    tasks = listOf(
                        TaskEntity(id = entryTaskId, projectId = projectId, name = "Toggle Senter Cepat", actionsJson = BackupManager.json.encodeToString(actions), isFavorite = true, createdAt = now, updatedAt = now)
                    )
                )
            }
        }
    }

    private fun encodeTrigger(config: TriggerConfig): String =
        BackupManager.json.encodeToString(config)
}
