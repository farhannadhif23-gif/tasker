package com.taskforge.app.data.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class TriggerType(
    val displayName: String,
    val description: String,
    val supportsExitTask: Boolean = false
) {
    APP_OPENED("Aplikasi Dibuka", "Saat aplikasi tertentu dibuka/ditutup (butuh Aksesibilitas)", supportsExitTask = true),
    HABIT_COMPLETED("Habit Selesai", "Saat target harian suatu Habit tercapai", supportsExitTask = false),
    LOCATION_GEOFENCE("Lokasi GPS / Geofence", "Saat masuk atau keluar dari radius koordinat GPS tertentu", supportsExitTask = true),
    TIME("Jadwal Waktu", "Jalankan pada jam dan hari tertentu", supportsExitTask = false),
    INTERVAL("Interval Berulang", "Jalankan otomatis setiap N menit (minimal 15 menit)", supportsExitTask = false),
    BATTERY_LEVEL("Level Baterai", "Saat persentase baterai memenuhi kondisi", supportsExitTask = true),
    POWER_STATE("Status Pengisian", "Saat charger/USB terpasang atau dilepas", supportsExitTask = true),
    WIFI_STATE("Status Wi-Fi", "Saat terhubung atau terputus dari Wi-Fi", supportsExitTask = true),
    BLUETOOTH_DEVICE("Perangkat Bluetooth", "Saat TWS/Speaker/Mobil Bluetooth tersambung atau putus", supportsExitTask = true),
    SCREEN_STATE("Status Layar", "Saat layar menyala, mati, atau dibuka kuncinya", supportsExitTask = false),
    HEADSET_STATE("Headset Kabel", "Saat headset kabel terpasang atau dilepas", supportsExitTask = true),
    NOTIFICATION_RECEIVED("Notifikasi Masuk", "Saat notifikasi dari aplikasi tertentu muncul", supportsExitTask = false),
    DEVICE_BOOT("Perangkat Menyala", "Saat HP selesai booting ulang", supportsExitTask = false),
    RINGER_MODE("Mode Dering", "Saat mode Normal, Getar, atau Senyap aktif", supportsExitTask = true),
    VARIABLE_VALUE("Nilai Variabel", "Saat variabel global memenuhi syarat tertentu", supportsExitTask = true),
    SHAKE("Goyang Perangkat", "Saat HP digoyang dengan intensitas tertentu", supportsExitTask = false),
    INTENT_RECEIVED("Intent Eksternal", "Dipicu oleh broadcast com.taskforge.ACTION_TRIGGER", supportsExitTask = false)
}

@Serializable
enum class ComparisonOp(val symbol: String, val label: String) {
    EQUALS("==", "Sama dengan"),
    NOT_EQUALS("!=", "Tidak sama dengan"),
    GREATER_THAN(">", "Lebih besar dari"),
    LESS_THAN("<", "Lebih kecil dari"),
    GREATER_OR_EQUAL(">=", "Lebih besar / sama"),
    LESS_OR_EQUAL("<=", "Lebih kecil / sama"),
    CONTAINS("~", "Mengandung teks"),
    NOT_CONTAINS("!~", "Tidak mengandung"),
    MATCHES_REGEX("=~", "Cocok Regex"),
    IS_SET("SET", "Sudah terisi"),
    IS_NOT_SET("!SET", "Kosong / belum diisi")
}

@Serializable
enum class ActionCategory(val title: String) {
    FLOW("Kontrol Alur"),
    VARIABLE("Variabel & Data"),
    AUTO_UI("Auto-Klik & Layar (Aksesibilitas)"),
    ALERT("Notifikasi & Auto-Reply"),
    DEVICE("Perangkat, Audio & Media"),
    NET_FILE("API, Telegram & File")
}

@Serializable
enum class ActionType(
    val displayName: String,
    val category: ActionCategory,
    val summaryHint: String
) {
    // Flow
    IF("Jika (If)", ActionCategory.FLOW, "Mulai blok kondisi"),
    ELSE("Lainnya (Else)", ActionCategory.FLOW, "Cabang jika kondisi salah"),
    END_IF("Akhiri Jika (End If)", ActionCategory.FLOW, "Tutup blok If"),
    FOR_LOOP("Perulangan (For)", ActionCategory.FLOW, "Ulangi rentang atau daftar item"),
    END_FOR("Akhiri For (End For)", ActionCategory.FLOW, "Tutup blok perulangan"),
    WAIT("Tunggu (Wait)", ActionCategory.FLOW, "Jeda eksekusi beberapa milidetik/detik"),
    STOP("Hentikan Task", ActionCategory.FLOW, "Hentikan eksekusi task saat ini"),
    PERFORM_TASK("Jalankan Task Lain", ActionCategory.FLOW, "Panggil sub-task lain"),

    // Variables & Data
    VAR_SET("Atur Variabel", ActionCategory.VARIABLE, "Isi nilai variabel (mendukung Do Maths)"),
    VAR_CLEAR("Hapus Variabel", ActionCategory.VARIABLE, "Kosongkan variabel"),
    VAR_ADD("Tambah Nilai Variabel", ActionCategory.VARIABLE, "Tambah angka ke variabel numerik"),
    VAR_SPLIT("Pecah Teks (Split)", ActionCategory.VARIABLE, "Pecah teks menjadi %var1, %var2, ..."),
    JSON_PARSE("Ambil Data JSON", ActionCategory.VARIABLE, "Ekstrak field JSON (misal data.price atau items.0.name)"),
    REGEX_EXTRACT("Ekstrak Regex (OTP/Pola)", ActionCategory.VARIABLE, "Ambil angka OTP atau pola teks tertentu ke variabel"),
    TEXT_TRANSFORM("Olah Teks (Replace/Upper/Trim)", ActionCategory.VARIABLE, "Ubah huruf besar/kecil, ganti teks, trim, atau hitung panjang"),
    RANDOM_NUMBER("Angka Acak (Random)", ActionCategory.VARIABLE, "Buat angka acak (min–max) untuk jeda alami atau undian"),
    HABIT_CHECKIN("Check-in Habit Otomatis", ActionCategory.VARIABLE, "Tambah progres atau selesaikan Habit secara otomatis"),

    // Auto-UI / Accessibility
    CLICK_TEXT("Auto-Klik Teks / Tombol", ActionCategory.AUTO_UI, "Cari tombol/teks di layar dan klik otomatis"),
    CLICK_XY("Auto-Klik Koordinat (X,Y)", ActionCategory.AUTO_UI, "Ketuk layar di posisi X, Y tertentu"),
    SWIPE("Auto-Swipe / Scroll", ActionCategory.AUTO_UI, "Geser layar dari (X1,Y1) ke (X2,Y2)"),
    INPUT_TEXT("Ketik Teks Otomatis", ActionCategory.AUTO_UI, "Isi kolom input yang sedang aktif di layar"),
    GLOBAL_ACTION("Tombol Sistem (Back/Home/Lock)", ActionCategory.AUTO_UI, "Tekan Back, Home, Recents, Kunci Layar, atau Screenshot"),

    // Alerts & Auto-Reply
    NOTIFY("Tampilkan Notifikasi", ActionCategory.ALERT, "Buat notifikasi di bilah status"),
    PROMPT_INPUT("Popup Input Teks (Scene)", ActionCategory.ALERT, "Tampilkan kotak input teks interaktif lalu simpan ke variabel"),
    PROMPT_MENU("Popup Pilihan Menu (Scene)", ActionCategory.ALERT, "Tampilkan menu pilihan tombol lalu simpan pilihan ke variabel"),
    REPLY_NOTIFICATION("Auto-Balas Notifikasi (WA/Chat)", ActionCategory.ALERT, "Balas pesan masuk otomatis lewat RemoteInput"),
    DISMISS_NOTIFICATION("Hapus Notifikasi Masuk", ActionCategory.ALERT, "Bersihkan notifikasi spam otomatis"),
    FLASH("Tampilkan Toast", ActionCategory.ALERT, "Pesan singkat mengambang di layar"),
    VIBRATE("Getarkan HP", ActionCategory.ALERT, "Getar durasi tunggal atau pola"),
    SAY_TTS("Ucapkan Teks (TTS)", ActionCategory.ALERT, "Bacakan teks dengan suara"),
    BEEP("Bunyikan Beep", ActionCategory.ALERT, "Nada beep singkat"),

    // Device, Audio & Media
    SET_VOLUME("Atur Volume", ActionCategory.DEVICE, "Ubah volume Media, Dering, atau Alarm"),
    MEDIA_CONTROL("Kontrol Musik / Media", ActionCategory.DEVICE, "Play/Pause, Next, Previous, Stop pemutar musik"),
    SET_RINGER_MODE("Mode Dering", ActionCategory.DEVICE, "Normal, Getar, atau Senyap"),
    SET_BRIGHTNESS("Kecerahan Layar", ActionCategory.DEVICE, "Atur tingkat kecerahan 0–255 atau Otomatis"),
    FLASHLIGHT("Senter", ActionCategory.DEVICE, "Nyalakan, matikan, atau toggle senter"),
    LAUNCH_APP("Buka Aplikasi", ActionCategory.DEVICE, "Luncurkan aplikasi terpasang"),
    OPEN_URL("Buka Tautan URL", ActionCategory.DEVICE, "Buka URL di browser"),
    SHARE_TEXT("Bagikan Teks (Share Sheet)", ActionCategory.DEVICE, "Buka menu Bagikan Android ke aplikasi lain"),
    SET_CLIPBOARD("Salin ke Clipboard", ActionCategory.DEVICE, "Salin teks ke papan klip"),

    // API, Telegram & Files
    WHATSAPP_SEND("Kirim Pesan WhatsApp", ActionCategory.NET_FILE, "Buka chat WA ke nomor tujuan dengan pesan otomatis"),
    TELEGRAM_SEND("Kirim Pesan Bot Telegram", ActionCategory.NET_FILE, "Kirim pesan langsung ke Telegram Bot tanpa ribet JSON"),
    HTTP_REQUEST("Permintaan HTTP / API", ActionCategory.NET_FILE, "GET/POST/PUT/DELETE ke API, AI, atau Webhook"),
    WRITE_FILE("Tulis File", ActionCategory.NET_FILE, "Simpan atau tambah teks ke file lokal"),
    READ_FILE("Baca File", ActionCategory.NET_FILE, "Baca isi file ke dalam variabel"),
    LOG_MESSAGE("Catat ke Log", ActionCategory.NET_FILE, "Tulis pesan custom ke Run Log"),
    SEND_INTENT("Kirim Broadcast Intent", ActionCategory.NET_FILE, "Kirim broadcast Android")
}

@Serializable
data class ActionCondition(
    val left: String = "",
    val operator: ComparisonOp = ComparisonOp.EQUALS,
    val right: String = ""
) {
    fun formatSummary(): String = when (operator) {
        ComparisonOp.IS_SET -> "$left terisi"
        ComparisonOp.IS_NOT_SET -> "$left kosong"
        else -> "$left ${operator.symbol} $right"
    }
}

@Serializable
data class ActionStep(
    val id: String = UUID.randomUUID().toString(),
    val type: ActionType,
    val params: Map<String, String> = emptyMap(),
    val condition: ActionCondition? = null,
    val enabled: Boolean = true,
    val label: String = ""
)

@Serializable
enum class ConstraintType(val displayName: String) {
    TIME_RANGE("Rentang Jam (misal 22:00–06:00)"),
    DAYS_OF_WEEK("Hari Tertentu"),
    CONDITION("Kondisi Variabel / Sistem")
}

@Serializable
data class ProfileConstraint(
    val id: String = UUID.randomUUID().toString(),
    val type: ConstraintType,
    val startTime: String = "22:00",
    val endTime: String = "06:00",
    val days: String = "1,2,3,4,5",
    val condition: ActionCondition? = null
) {
    fun formatSummary(): String = when (type) {
        ConstraintType.TIME_RANGE -> "Jam $startTime – $endTime"
        ConstraintType.DAYS_OF_WEEK -> "Hari ($days)"
        ConstraintType.CONDITION -> condition?.formatSummary() ?: "Kondisi"
    }
}

@Serializable
data class TriggerConfig(
    val params: Map<String, String> = emptyMap()
) {
    fun get(key: String, default: String = ""): String = params[key] ?: default
    fun getInt(key: String, default: Int = 0): Int = params[key]?.toIntOrNull() ?: default
    fun getBoolean(key: String, default: Boolean = false): Boolean =
        params[key]?.toBooleanStrictOrNull() ?: default
}
