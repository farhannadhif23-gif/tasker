package com.taskforge.app.engine

import android.Manifest
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.KeyEvent
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.taskforge.app.R
import com.taskforge.app.data.model.ActionStep
import com.taskforge.app.data.model.ActionType
import com.taskforge.app.service.TaskForgeAccessibilityService
import com.taskforge.app.service.TaskForgeNotificationListener
import com.taskforge.app.ui.TaskPromptActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume

class AndroidActionRunner(
    private val context: Context,
    private val stateHolder: EngineStateHolder
) : ActionRunner {

    @Volatile
    private var torchEnabled: Boolean = false

    override suspend fun execute(
        step: ActionStep,
        resolvedParams: Map<String, String>,
        localVars: Map<String, String>,
        globalVars: Map<String, String>
    ): ActionResult {
        return when (step.type) {
            ActionType.CLICK_TEXT -> handleClickText(resolvedParams)
            ActionType.CLICK_XY -> handleClickXY(resolvedParams)
            ActionType.SWIPE -> handleSwipe(resolvedParams)
            ActionType.INPUT_TEXT -> handleInputText(resolvedParams)
            ActionType.GLOBAL_ACTION -> handleGlobalAction(resolvedParams)
            ActionType.NOTIFY -> handleNotify(resolvedParams)
            ActionType.PROMPT_INPUT -> handlePrompt(resolvedParams, isMenu = false)
            ActionType.PROMPT_MENU -> handlePrompt(resolvedParams, isMenu = true)
            ActionType.REPLY_NOTIFICATION -> handleReplyNotification(resolvedParams)
            ActionType.DISMISS_NOTIFICATION -> handleDismissNotification(resolvedParams)
            ActionType.FLASH -> handleFlash(resolvedParams)
            ActionType.VIBRATE -> handleVibrate(resolvedParams)
            ActionType.SAY_TTS -> handleTts(resolvedParams)
            ActionType.BEEP -> handleBeep(resolvedParams)
            ActionType.SET_VOLUME -> handleSetVolume(resolvedParams)
            ActionType.MEDIA_CONTROL -> handleMediaControl(resolvedParams)
            ActionType.SET_RINGER_MODE -> handleSetRingerMode(resolvedParams)
            ActionType.SET_BRIGHTNESS -> handleSetBrightness(resolvedParams)
            ActionType.FLASHLIGHT -> handleFlashlight(resolvedParams)
            ActionType.LAUNCH_APP -> handleLaunchApp(resolvedParams)
            ActionType.OPEN_URL -> handleOpenUrl(resolvedParams)
            ActionType.SHARE_TEXT -> handleShareText(resolvedParams)
            ActionType.SET_CLIPBOARD -> handleClipboard(resolvedParams)
            ActionType.WHATSAPP_SEND -> handleWhatsAppSend(resolvedParams)
            ActionType.TELEGRAM_SEND -> handleTelegramSend(resolvedParams)
            ActionType.HTTP_REQUEST -> handleHttpRequest(resolvedParams)
            ActionType.WRITE_FILE -> handleWriteFile(resolvedParams)
            ActionType.READ_FILE -> handleReadFile(resolvedParams)
            ActionType.LOG_MESSAGE -> ActionResult(
                ok = true,
                message = resolvedParams["message"].orEmpty().ifBlank { "(Log kosong)" }
            )
            ActionType.SEND_INTENT -> handleSendIntent(resolvedParams)
            else -> ActionResult(ok = true, message = "${step.type.displayName} selesai")
        }
    }

    private suspend fun handleClickText(params: Map<String, String>): ActionResult {
        val svc = TaskForgeAccessibilityService.instance
            ?: return ActionResult(false, "Layanan Aksesibilitas TaskForge belum diaktifkan")
        val text = params["text"].orEmpty().trim()
        if (text.isBlank()) return ActionResult(false, "Teks target klik kosong")
        val exact = params["exact"] == "true"
        val ok = svc.clickByTextWithFallback(text, exact)
        return if (ok) ActionResult(true, "Berhasil klik '$text'")
        else ActionResult(false, "Teks/tombol '$text' tidak ditemukan di layar")
    }

    private suspend fun handleClickXY(params: Map<String, String>): ActionResult {
        val svc = TaskForgeAccessibilityService.instance
            ?: return ActionResult(false, "Layanan Aksesibilitas TaskForge belum diaktifkan")
        val x = params["x"]?.toFloatOrNull() ?: return ActionResult(false, "Koordinat X tidak valid")
        val y = params["y"]?.toFloatOrNull() ?: return ActionResult(false, "Koordinat Y tidak valid")
        val dur = params["durationMs"]?.toLongOrNull() ?: 80L
        val ok = svc.tapXY(x, y, dur)
        return ActionResult(ok, if (ok) "Tap di (${x.toInt()}, ${y.toInt()})" else "Gagal melakukan tap")
    }

    private suspend fun handleSwipe(params: Map<String, String>): ActionResult {
        val svc = TaskForgeAccessibilityService.instance
            ?: return ActionResult(false, "Layanan Aksesibilitas TaskForge belum diaktifkan")
        val x1 = params["x1"]?.toFloatOrNull() ?: 540f
        val y1 = params["y1"]?.toFloatOrNull() ?: 1600f
        val x2 = params["x2"]?.toFloatOrNull() ?: 540f
        val y2 = params["y2"]?.toFloatOrNull() ?: 500f
        val dur = params["durationMs"]?.toLongOrNull() ?: 350L
        val ok = svc.swipe(x1, y1, x2, y2, dur)
        return ActionResult(ok, if (ok) "Swipe (${x1.toInt()},${y1.toInt()})->(${x2.toInt()},${y2.toInt()})" else "Gagal swipe")
    }

    private fun handleInputText(params: Map<String, String>): ActionResult {
        val svc = TaskForgeAccessibilityService.instance
            ?: return ActionResult(false, "Layanan Aksesibilitas TaskForge belum diaktifkan")
        val text = params["text"].orEmpty()
        val ok = svc.inputFocusedText(text)
        return ActionResult(ok, if (ok) "Teks diisikan (${text.length} karakter)" else "Tidak ada kolom input aktif di layar")
    }

    private fun handleGlobalAction(params: Map<String, String>): ActionResult {
        val svc = TaskForgeAccessibilityService.instance
            ?: return ActionResult(false, "Layanan Aksesibilitas TaskForge belum diaktifkan")
        val action = params["action"].orEmpty().ifBlank { "BACK" }
        val ok = svc.performSystemAction(action)
        return ActionResult(ok, if (ok) "Aksi sistem: $action" else "Gagal menjalankan aksi sistem: $action")
    }

    private suspend fun handlePrompt(params: Map<String, String>, isMenu: Boolean): ActionResult {
        val reqId = UUID.randomUUID().toString()
        val title = params["title"].orEmpty().ifBlank { if (isMenu) "Pilih Opsi" else "Input TaskForge" }
        val message = params["message"].orEmpty()
        val defaultVal = params["defaultValue"].orEmpty()
        val options = params["options"].orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (isMenu && options.isEmpty()) {
            return ActionResult(false, "Daftar pilihan menu kosong (pisahkan dengan koma)")
        }
        val outVar = VariableResolver.normalizeName(
            params["outputVar"].orEmpty().ifBlank { if (isMenu) "%pilihan" else "%input" }
        )
        val deferred = TaskPromptBridge.register(
            PromptRequest(
                id = reqId,
                isMenu = isMenu,
                title = title,
                message = message,
                defaultValue = defaultVal,
                options = options
            )
        )
        val intent = Intent(context, TaskPromptActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(TaskPromptActivity.EXTRA_REQUEST_ID, reqId)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            TaskPromptBridge.cancel(reqId)
            return ActionResult(false, "Gagal membuka popup Scene: ${it.message}")
        }
        val answer = withTimeoutOrNull(60_000L) { deferred.await() }
        if (answer == null) {
            TaskPromptBridge.cancel(reqId)
            return ActionResult(true, "Popup dibatalkan / timeout", outputVars = mapOf(outVar to ""))
        }
        return ActionResult(true, "Jawaban '$answer' -> $outVar", outputVars = mapOf(outVar to answer))
    }

    private fun handleReplyNotification(params: Map<String, String>): ActionResult {
        val listener = TaskForgeNotificationListener.instance
            ?: return ActionResult(false, "Akses Pendengar Notifikasi belum aktif")
        val pkg = params["packageFilter"].orEmpty()
        val text = params["replyText"].orEmpty()
        if (text.isBlank()) return ActionResult(false, "Teks balasan kosong")
        val res = listener.replyToLatest(pkg, text)
        return res.fold(
            onSuccess = { ActionResult(true, it) },
            onFailure = { ActionResult(false, it.message ?: "Gagal membalas notifikasi") }
        )
    }

    private fun handleDismissNotification(params: Map<String, String>): ActionResult {
        val listener = TaskForgeNotificationListener.instance
            ?: return ActionResult(false, "Akses Pendengar Notifikasi belum aktif")
        val pkg = params["packageFilter"].orEmpty()
        val text = params["textContains"].orEmpty()
        val count = listener.dismissMatching(pkg, text)
        return ActionResult(true, "Menghapus $count notifikasi")
    }

    private fun handleMediaControl(params: Map<String, String>): ActionResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ActionResult(false, "AudioManager tidak tersedia")
        val cmd = params["command"].orEmpty().ifBlank { "PLAY_PAUSE" }.uppercase()
        val keyCode = when (cmd) {
            "PLAY" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "PAUSE" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "NEXT" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "PREVIOUS" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "STOP" -> KeyEvent.KEYCODE_MEDIA_STOP
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        return ActionResult(true, "Kontrol Media: $cmd")
    }

    private fun handleWhatsAppSend(params: Map<String, String>): ActionResult {
        val rawPhone = params["phone"].orEmpty().filter { it.isDigit() }
        if (rawPhone.isBlank()) return ActionResult(false, "Nomor WhatsApp kosong (format 628xxx)")
        val normalizedPhone = if (rawPhone.startsWith("0")) "62" + rawPhone.drop(1) else rawPhone
        val message = params["message"].orEmpty()
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$normalizedPhone&text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ActionResult(true, "Membuka chat WA ke +$normalizedPhone")
        }.getOrElse {
            ActionResult(false, "Gagal membuka WhatsApp: ${it.message}")
        }
    }

    private suspend fun handleTelegramSend(params: Map<String, String>): ActionResult {
        val token = params["botToken"].orEmpty().trim()
        val chatId = params["chatId"].orEmpty().trim()
        val message = params["message"].orEmpty()
        if (token.isBlank() || chatId.isBlank() || message.isBlank()) {
            return ActionResult(false, "Bot Token, Chat ID, dan Pesan Telegram wajib diisi")
        }
        val payload = JSONObject().apply {
            put("chat_id", chatId)
            put("text", message)
        }.toString()
        return handleHttpRequest(
            mapOf(
                "method" to "POST",
                "url" to "https://api.telegram.org/bot$token/sendMessage",
                "headers" to "Content-Type: application/json",
                "body" to payload
            )
        )
    }

    private fun handleNotify(params: Map<String, String>): ActionResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return ActionResult(false, "Izin POST_NOTIFICATIONS belum diberikan")
        }
        val title = params["title"].orEmpty().ifBlank { "TaskForge" }
        val text = params["text"].orEmpty()
        val notifId = params["notifId"]?.toIntOrNull() ?: (System.currentTimeMillis() % 100000).toInt()

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
        return ActionResult(true, "Notifikasi: $title")
    }

    private suspend fun handleFlash(params: Map<String, String>): ActionResult {
        val message = params["message"].orEmpty().ifBlank { "TaskForge" }
        val longDuration = params["long"] == "true"
        withContext(Dispatchers.Main) {
            Toast.makeText(
                context,
                message,
                if (longDuration) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            ).show()
        }
        return ActionResult(true, "Toast: $message")
    }

    private fun handleVibrate(params: Map<String, String>): ActionResult {
        val raw = params["durationMs"].orEmpty().ifBlank { "200" }
        val parts = raw.split(",").mapNotNull { it.trim().toLongOrNull()?.coerceAtLeast(10L) }
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) {
            return ActionResult(false, "Perangkat tidak memiliki vibrator")
        }
        if (parts.size <= 1) {
            val ms = parts.firstOrNull() ?: 200L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
            }
            return ActionResult(true, "Getar ${ms}ms")
        } else {
            val timings = longArrayOf(0L) + parts.toLongArray()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
            return ActionResult(true, "Pola getar: $raw")
        }
    }

    private suspend fun handleTts(params: Map<String, String>): ActionResult {
        val text = params["text"].orEmpty()
        if (text.isBlank()) return ActionResult(false, "Teks TTS kosong")
        val langTag = params["lang"].orEmpty().ifBlank { "id-ID" }

        val spoken = withTimeoutOrNull(12_000L) {
            suspendCancellableCoroutine<Boolean> { cont ->
                val ttsRef = AtomicReference<TextToSpeech?>(null)
                val utteranceId = UUID.randomUUID().toString()
                val instance = TextToSpeech(context.applicationContext) { status ->
                    val engine = ttsRef.get()
                    if (status != TextToSpeech.SUCCESS || engine == null) {
                        engine?.shutdown()
                        if (cont.isActive) cont.resume(false)
                        return@TextToSpeech
                    }
                    engine.language = Locale.forLanguageTag(langTag)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(uid: String?) {}
                        override fun onDone(uid: String?) {
                            engine.shutdown()
                            if (cont.isActive) cont.resume(true)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(uid: String?) {
                            engine.shutdown()
                            if (cont.isActive) cont.resume(false)
                        }

                        override fun onError(uid: String?, errorCode: Int) {
                            engine.shutdown()
                            if (cont.isActive) cont.resume(false)
                        }
                    })
                    val speakResult = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                    if (speakResult == TextToSpeech.ERROR) {
                        engine.shutdown()
                        if (cont.isActive) cont.resume(false)
                    }
                }
                ttsRef.set(instance)
                cont.invokeOnCancellation { ttsRef.getAndSet(null)?.shutdown() }
            }
        } ?: false

        return if (spoken) ActionResult(true, "TTS selesai: $text")
        else ActionResult(false, "Gagal/timeout memutar TTS")
    }

    private suspend fun handleBeep(params: Map<String, String>): ActionResult {
        val duration = params["durationMs"]?.toIntOrNull()?.coerceIn(50, 2000) ?: 200
        val tg = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80) }
            .getOrElse { return ActionResult(false, "Gagal inisialisasi Beep: ${it.message}") }
        return try {
            tg.startTone(ToneGenerator.TONE_PROP_BEEP, duration)
            delay(duration + 60L)
            ActionResult(true, "Beep ${duration}ms")
        } catch (e: Exception) {
            ActionResult(false, "Gagal memutar Beep: ${e.message}")
        } finally {
            runCatching { tg.release() }
        }
    }

    private fun handleSetVolume(params: Map<String, String>): ActionResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ActionResult(false, "AudioManager tidak tersedia")
        val stream = when (params["stream"]?.uppercase()) {
            "RING" -> AudioManager.STREAM_RING
            "ALARM" -> AudioManager.STREAM_ALARM
            "NOTIFICATION" -> AudioManager.STREAM_NOTIFICATION
            else -> AudioManager.STREAM_MUSIC
        }
        val percent = params["percent"]?.toIntOrNull()?.coerceIn(0, 100) ?: 50
        val maxVol = audio.getStreamMaxVolume(stream)
        val target = ((maxVol * percent) / 100f).toInt().coerceIn(0, maxVol)
        return runCatching {
            audio.setStreamVolume(stream, target, 0)
            ActionResult(true, "Volume ${params["stream"] ?: "MUSIC"} -> $percent% ($target/$maxVol)")
        }.getOrElse {
            ActionResult(false, "Gagal ubah volume (cek izin DND): ${it.message}")
        }
    }

    private fun handleSetRingerMode(params: Map<String, String>): ActionResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ActionResult(false, "AudioManager tidak tersedia")
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val target = when (params["mode"]?.uppercase()) {
            "SILENT" -> AudioManager.RINGER_MODE_SILENT
            "VIBRATE" -> AudioManager.RINGER_MODE_VIBRATE
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        if (target == AudioManager.RINGER_MODE_SILENT &&
            nm != null && !nm.isNotificationPolicyAccessGranted
        ) {
            return ActionResult(false, "Izin Akses Jangan Ganggu (DND) belum diberikan")
        }
        return runCatching {
            audio.ringerMode = target
            ActionResult(true, "Mode dering -> ${params["mode"] ?: "NORMAL"}")
        }.getOrElse {
            ActionResult(false, "Gagal ubah mode dering (izin DND diperlukan): ${it.message}")
        }
    }

    private fun handleSetBrightness(params: Map<String, String>): ActionResult {
        if (!Settings.System.canWrite(context)) {
            return ActionResult(false, "Izin Ubah Pengaturan Sistem (WRITE_SETTINGS) belum diberikan")
        }
        val mode = params["mode"]?.uppercase() ?: "MANUAL"
        return if (mode == "AUTO") {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            )
            ActionResult(true, "Kecerahan diatur ke Otomatis")
        } else {
            val level = params["level"]?.toIntOrNull()?.coerceIn(1, 255) ?: 128
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, level)
            ActionResult(true, "Kecerahan diatur ke $level/255")
        }
    }

    private fun handleFlashlight(params: Map<String, String>): ActionResult {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return ActionResult(false, "CameraManager tidak tersedia")
        val cameraId = cm.cameraIdList.firstOrNull { id ->
            val chars = cm.getCameraCharacteristics(id)
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
            hasFlash && lensFacing == CameraCharacteristics.LENS_FACING_BACK
        } ?: cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return ActionResult(false, "Kamera tidak memiliki lampu flash")

        val nextState = when (params["mode"]?.uppercase()) {
            "ON" -> true
            "OFF" -> false
            else -> !torchEnabled
        }
        return runCatching {
            cm.setTorchMode(cameraId, nextState)
            torchEnabled = nextState
            ActionResult(true, if (nextState) "Senter NYALA" else "Senter MATI")
        }.getOrElse {
            ActionResult(false, "Gagal mengatur senter: ${it.message}")
        }
    }

    private fun handleLaunchApp(params: Map<String, String>): ActionResult {
        val pkg = params["packageName"].orEmpty().trim()
        if (pkg.isBlank()) return ActionResult(false, "Nama package aplikasi kosong")
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?: return ActionResult(false, "Aplikasi tidak ditemukan: $pkg")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            ActionResult(true, "Membuka $pkg")
        }.getOrElse {
            ActionResult(false, "Gagal membuka $pkg: ${it.message}")
        }
    }

    private fun handleOpenUrl(params: Map<String, String>): ActionResult {
        val rawUrl = params["url"].orEmpty().trim()
        if (rawUrl.isBlank()) return ActionResult(false, "URL kosong")
        val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ActionResult(true, "Membuka $normalized")
        }.getOrElse {
            ActionResult(false, "Gagal membuka URL: ${it.message}")
        }
    }

    private fun handleShareText(params: Map<String, String>): ActionResult {
        val text = params["text"].orEmpty()
        if (text.isBlank()) return ActionResult(false, "Teks untuk dibagikan kosong")
        val title = params["title"].orEmpty().ifBlank { "Bagikan via" }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooser)
            ActionResult(true, "Membuka dialog Bagikan (${text.length} karakter)")
        }.getOrElse {
            ActionResult(false, "Gagal membuka dialog Bagikan: ${it.message}")
        }
    }

    private suspend fun handleClipboard(params: Map<String, String>): ActionResult {
        val text = params["text"].orEmpty()
        withContext(Dispatchers.Main) {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cb?.setPrimaryClip(ClipData.newPlainText("TaskForge", text))
        }
        return ActionResult(true, "Disalin ke clipboard (${text.length} karakter)")
    }

    private suspend fun handleHttpRequest(params: Map<String, String>): ActionResult =
        withContext(Dispatchers.IO) {
            val urlStr = params["url"].orEmpty().trim()
            if (urlStr.isBlank()) return@withContext ActionResult(false, "URL HTTP kosong")
            val method = params["method"].orEmpty().ifBlank { "GET" }.uppercase()
            val headersRaw = params["headers"].orEmpty()
            val body = params["body"].orEmpty()
            val outputVar = params["outputVar"].orEmpty().trim()

            var conn: HttpURLConnection? = null
            try {
                val connection = URL(urlStr).openConnection() as? HttpURLConnection
                    ?: return@withContext ActionResult(false, "Skema URL harus http:// atau https://")
                conn = connection.apply {
                    requestMethod = method
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    doInput = true
                }
                headersRaw.lines().forEach { line ->
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        val k = line.substring(0, idx).trim()
                        val v = line.substring(idx + 1).trim()
                        if (k.isNotEmpty()) conn.setRequestProperty(k, v)
                    }
                }
                if (method in setOf("POST", "PUT", "PATCH") && body.isNotEmpty()) {
                    conn.doOutput = true
                    conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val responseText = stream?.use { readBoundedUtf8(it, MAX_IO_BYTES) }.orEmpty()
                stateHolder.setLastHttp(code.toString(), responseText)

                val out = mutableMapOf(
                    "%HTTP_STATUS" to code.toString(),
                    "%HTTP_DATA" to responseText
                )
                if (outputVar.isNotBlank()) {
                    out[VariableResolver.normalizeName(outputVar)] = responseText
                }
                ActionResult(
                    ok = code in 200..399,
                    message = "HTTP $method -> $code (${responseText.length} bytes)",
                    outputVars = out
                )
            } catch (e: Exception) {
                ActionResult(false, "HTTP error: ${e.message ?: e::class.simpleName}")
            } finally {
                conn?.disconnect()
            }
        }

    private suspend fun handleWriteFile(params: Map<String, String>): ActionResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val fileName = sanitizeFileName(params["fileName"].orEmpty().ifBlank { "output.txt" })
                val content = params["content"].orEmpty()
                val append = params["append"] == "true"
                val dir = File(context.filesDir, "automation").apply { mkdirs() }
                val file = File(dir, fileName)
                if (append) file.appendText(content) else file.writeText(content)
                ActionResult(true, "Menulis ke automation/$fileName (${content.length} karakter)")
            }.getOrElse {
                ActionResult(false, "Gagal menulis file: ${it.message}")
            }
        }

    private suspend fun handleReadFile(params: Map<String, String>): ActionResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val fileName = sanitizeFileName(params["fileName"].orEmpty().ifBlank { "output.txt" })
                val outputVar = VariableResolver.normalizeName(params["outputVar"].orEmpty().ifBlank { "%file_data" })
                val file = File(File(context.filesDir, "automation"), fileName)
                if (!file.exists()) {
                    return@runCatching ActionResult(false, "File tidak ditemukan: automation/$fileName")
                }
                val text = file.inputStream().use { readBoundedUtf8(it, MAX_IO_BYTES) }
                ActionResult(
                    ok = true,
                    message = "Membaca automation/$fileName (${text.length} karakter)",
                    outputVars = mapOf(outputVar to text)
                )
            }.getOrElse {
                ActionResult(false, "Gagal membaca file: ${it.message}")
            }
        }

    private fun handleSendIntent(params: Map<String, String>): ActionResult {
        val action = params["action"].orEmpty().trim()
        if (action.isBlank()) return ActionResult(false, "Action Intent kosong")
        val intent = Intent(action)
        val extraKey = params["extraKey"].orEmpty().trim()
        val extraVal = params["extraValue"].orEmpty()
        if (extraKey.isNotEmpty()) {
            intent.putExtra(extraKey, extraVal)
        }
        return runCatching {
            context.sendBroadcast(intent)
            ActionResult(true, "Broadcast terkirim: $action")
        }.getOrElse {
            ActionResult(false, "Gagal kirim broadcast: ${it.message}")
        }
    }

    private fun readBoundedUtf8(input: InputStream, maxBytes: Int): String {
        val buf = ByteArray(4096)
        val out = java.io.ByteArrayOutputStream()
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(buf.size, maxBytes - total)
            val n = input.read(buf, 0, toRead)
            if (n <= 0) break
            out.write(buf, 0, n)
            total += n
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace("\\", "/").substringAfterLast('/').replace("..", "_")
            .ifBlank { "output.txt" }
    }

    companion object {
        const val CHANNEL_ALERTS = "taskforge_alerts"
        private const val MAX_IO_BYTES = 512 * 1024
    }
}
