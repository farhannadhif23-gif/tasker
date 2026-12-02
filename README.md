# TaskForge v4.1.0 — Aplikasi Automasi Android (Terinspirasi Tasker)

**TaskForge** (`com.taskforge.app`) adalah aplikasi automasi Android native berbasis **Kotlin + Jetpack Compose + Material 3 + Room + Coroutines + WorkManager** yang mengimplementasikan arsitektur inti Tasker: **Project → Profile (Trigger + Multi-Constraints AND/OR + Entry/Exit Task) → Task (Action Steps + Control Flow) → Habit Tracker → Variabel (%Lokal, %Global, %Sistem) → Run Log**.

## Fitur Utama (v4.1.0)

1. **5 Tab Utama**
   - **PROFILE**: Aturan pemicu automasi dengan *Multi-Constraints* (AND/OR), *Entry Task*, *Exit Task*, dan *Cooldown*.
   - **TASK**: Penyusun urutan aksi (*Action Steps*), uji jalan (*Run*), duplikasi, serta kondisi per langkah.
   - **HABIT**: Pelacak kebiasaan harian terintegrasi dengan engine automasi (5 Habit bawaan siap pakai, streak, best streak, matriks 7 hari, filter kategori, dan *Linked Task*).
   - **VAR**: Variabel global kustom (`%NamaVar`) dan variabel sistem *real-time*.
   - **LOG**: Riwayat eksekusi detail untuk *debugging*.

2. **17 Jenis Trigger Profile**
   - `Aplikasi Dibuka` (*App Opened*, dukungan **Entry & Exit Task** via Aksesibilitas)
   - `Habit Selesai` (*Habit Completed*, saat target harian Habit tercapai)
   - `Lokasi GPS / Geofence` (masuk/keluar radius koordinat, mendukung **Entry & Exit Task**)
   - `Jadwal Waktu` (jam, menit, hari berulang via `AlarmManager`)
   - `Interval Berulang` (minimal 15 menit via `WorkManager`)
   - `Level Baterai` (`<=`, `>=`, `==` dengan dukungan **Entry & Exit Task**)
   - `Status Pengisian` (Charger AC/USB terpasang atau dilepas, **Entry & Exit Task**)
   - `Status Wi-Fi` (Terhubung / terputus + filter SSID, **Entry & Exit Task**)
   - `Perangkat Bluetooth` (TWS/Speaker/Mobil tersambung atau putus, **Entry & Exit Task**)
   - `Status Layar` (Menyala, Mati, Dibuka kuncinya)
   - `Headset Kabel` (Terpasang / dilepas, **Entry & Exit Task**)
   - `Notifikasi Masuk` (via `NotificationListenerService`, filter app/judul/teks)
   - `Perangkat Menyala` (`BOOT_COMPLETED`)
   - `Mode Dering` (Normal, Getar, Senyap, **Entry & Exit Task**)
   - `Nilai Variabel` (Reaktif saat variabel global berubah, **Entry & Exit Task**)
   - `Goyang Perangkat` (Sensor akselerometer aktif otomatis hanya bila dibutuhkan)
   - `Intent Eksternal` (`com.taskforge.ACTION_TRIGGER`)

3. **47 Aksi dalam 6 Kategori**
   - **Kontrol Alur (8)**: `If` / `Else` / `End If` (bersarang), `For` / `End For`, `Wait`, `Stop`, `Perform Task`.
   - **Variabel & Olah Data (9)**: `Var Set` (Do Maths & Append), `Var Clear`, `Var Add`, `Var Split`, `JSON Parse`, `Regex Extract` (OTP/pola), `Text Transform`, `Random Number`, `Habit Check-in`.
   - **Auto-Klik & Layar / Aksesibilitas (5)**: `Click Text`, `Click XY`, `Swipe`, `Input Text`, `Global Action` (Back/Home/Recents/Lock/Screenshot).
   - **Notifikasi, Scene Popup & Auto-Reply (9)**: `Notify`, `Prompt Input`, `Prompt Menu`, `Reply Notification` (RemoteInput WA/Chat), `Dismiss Notification`, `Flash` (Toast), `Vibrate`, `Say TTS`, `Beep`.
   - **Perangkat, Audio & Media (9)**: `Set Volume`, `Media Control`, `Set Ringer Mode`, `Set Brightness`, `Flashlight`, `Launch App`, `Open URL`, `Share Text`, `Set Clipboard`.
   - **API, Pesan & File (7)**: `WhatsApp Send`, `Telegram Send`, `HTTP Request` (`GET`/`POST`/`PUT`/`DELETE`), `Write File`, `Read File`, `Log Message`, `Send Intent`.

4. **Alat Bantu & Fitur Tambahan**
   - **Floating Crosshair Target Picker** untuk membidik koordinat layar `(X, Y)` secara presisi.
   - **Variabel Sistem Live**: `%BATT`, `%BATT_CHARGING`, `%WIFI`, `%SSID`, `%TIME`, `%DATE`, `%DAYW`, `%TIMEMS`, `%VOLM`, `%VOLR`, `%RINGER`, `%CLIP`, `%SCREEN`, `%BRIGHT`, `%CURRENT_APP`, `%LAST_BT_DEVICE`, `%LAST_NOTIF_APP`, `%LAST_NOTIF_TITLE`, `%LAST_NOTIF_TEXT`, `%LAST_LAT`, `%LAST_LNG`, `%HTTP_STATUS`, `%HTTP_DATA`, `%RAM_FREE_MB`, `%RAM_USED_PCT`, `%STORAGE_FREE_GB`, `%HABIT_DONE_TODAY`, `%HABIT_BEST_STREAK`.
   - **14+ Template Siap Pakai** & **Simulator Event** untuk uji coba cepat.
   - **Pusat Izin HyperOS / Android 15** untuk aksesibilitas, notifikasi, overlay, lokasi, dan *Autostart*.
   - **Widget Home Screen**, **Quick Settings Tile**, serta **Ekspor / Impor Backup JSON v2**.

## Cara Build Ulang & Menjalankan Test

### 1. Menjalankan Unit Test & Debug Build
Pastikan JDK 17 dan Android SDK (`compileSdk 35`) sudah terpasang, lalu jalankan skrip PowerShell atau Gradle Wrapper:
```powershell
.\build.ps1
```
Atau langsung menggunakan Gradle:
```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

### 2. Build Release APK (Dengan Signing Opsional)
Untuk menandatangani release APK secara otomatis, atur environment variable atau Gradle property berikut sebelum menjalankan `assembleRelease`:
- `TASKFORGE_KEYSTORE_PATH`
- `TASKFORGE_KEYSTORE_PASS`
- `TASKFORGE_KEY_ALIAS`
- `TASKFORGE_KEY_PASS`

```powershell
.\gradlew.bat assembleRelease
```

### 3. Memasang ke Perangkat Android via ADB
```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
