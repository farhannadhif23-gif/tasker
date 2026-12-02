package com.taskforge.app.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.taskforge.app.service.TaskForgeAccessibilityService
import com.taskforge.app.service.TaskForgeNotificationListener
import com.taskforge.app.ui.theme.TaskForgeColors

private data class PermissionRowModel(
    val title: String,
    val description: String,
    val granted: Boolean,
    val onAction: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshTick++
    }

    val safeStartActivity: (Intent) -> Unit = { intent ->
        runCatching { context.startActivity(intent) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    val btLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    val locLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    val bgLocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    val items = remember(refreshTick) {
        val overlayGranted = Settings.canDrawOverlays(context)
        val locGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val bgLocGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED

        val notifGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

        val btGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

        val listenerComponent = ComponentName(context, TaskForgeNotificationListener::class.java).flattenToString()
        val enabledListeners = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        val notifListenerGranted = enabledListeners.contains(listenerComponent)

        val a11yComponent = ComponentName(context, TaskForgeAccessibilityService::class.java).flattenToString()
        val enabledA11y = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        val a11yGranted = TaskForgeAccessibilityService.instance != null || enabledA11y.contains(a11yComponent)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dndGranted = nm?.isNotificationPolicyAccessGranted ?: true

        val writeSettingsGranted = Settings.System.canWrite(context)

        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val exactAlarmGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            (am?.canScheduleExactAlarms() ?: true)

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryIgnored = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false

        listOf(
            PermissionRowModel(
                title = "Layanan Aksesibilitas (Auto-Klik & App)",
                description = "Wajib untuk Trigger 'Aplikasi Dibuka', Auto-Klik, Auto-Swipe, Input Teks, dan Kunci Layar.",
                granted = a11yGranted,
                onAction = {
                    safeStartActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            ),
            PermissionRowModel(
                title = "Tampil di Atas Aplikasi Lain (Overlay Target)",
                description = "Dibutuhkan untuk memilih titik koordinat X,Y / Swipe langsung di atas layar game atau app lain.",
                granted = overlayGranted,
                onAction = {
                    safeStartActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                    )
                }
            ),
            PermissionRowModel(
                title = "Akses Lokasi GPS (Geofence)",
                description = "Dibutuhkan untuk Trigger Lokasi GPS (masuk/keluar area kantor, rumah, masjid).",
                granted = locGranted,
                onAction = {
                    locLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
            ),
            PermissionRowModel(
                title = "Lokasi Latar Belakang (Geofence Selalu Aktif)",
                description = "Agar Trigger Lokasi GPS tetap mendeteksi masuk/keluar area saat layar mati atau app di latar belakang.",
                granted = locGranted && bgLocGranted,
                onAction = {
                    if (!locGranted) {
                        locLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        bgLocLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }
                }
            ),
            PermissionRowModel(
                title = "Akses Pendengar Notifikasi (Auto-Reply)",
                description = "Wajib untuk Trigger 'Notifikasi Masuk', Auto-Balas WA/Chat, Ekstrak OTP, & Hapus Notif.",
                granted = notifListenerGranted,
                onAction = {
                    safeStartActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            ),
            PermissionRowModel(
                title = "Tampilkan Notifikasi",
                description = "Diperlukan untuk layanan latar belakang & aksi Notifikasi.",
                granted = notifGranted,
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            ),
            PermissionRowModel(
                title = "Perangkat Terdekat (Bluetooth)",
                description = "Diperlukan untuk membaca nama TWS/Speaker pada Trigger Bluetooth.",
                granted = btGranted,
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        btLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    }
                }
            ),
            PermissionRowModel(
                title = "Akses Jangan Ganggu (DND)",
                description = "Diperlukan untuk mengubah Mode Dering ke Senyap.",
                granted = dndGranted,
                onAction = {
                    safeStartActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                }
            ),
            PermissionRowModel(
                title = "Ubah Pengaturan Sistem",
                description = "Diperlukan untuk mengubah Kecerahan Layar secara otomatis.",
                granted = writeSettingsGranted,
                onAction = {
                    safeStartActivity(
                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
                    )
                }
            ),
            PermissionRowModel(
                title = "Alarm Tepat Waktu",
                description = "Agar trigger Jadwal Waktu berjalan tepat pada menit yang ditentukan.",
                granted = exactAlarmGranted,
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        safeStartActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                        )
                    }
                }
            ),
            PermissionRowModel(
                title = "Bebas Optimasi Baterai",
                description = "Mencegah sistem mematikan layanan automasi di latar belakang.",
                granted = batteryIgnored,
                onAction = {
                    safeStartActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                    )
                }
            )
        )
    }

    Scaffold(
        containerColor = TaskForgeColors.Canvas,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TaskForgeColors.Surface),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TaskForgeColors.TextPrimary)
                    }
                },
                title = { Text("Izin & Keandalan Sistem", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(TaskForgeColors.AmberDark.copy(alpha = 0.45f))
                    .border(1.dp, TaskForgeColors.Amber.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text("Tips Android 14/15 & HyperOS (Poco/Xiaomi):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TaskForgeColors.Amber)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Jika saklar Aksesibilitas atau Pendengar Notifikasi abu-abu ('Pengaturan terbatas'), buka Info Aplikasi TaskForge → ketuk 'Izinkan pengaturan terbatas' terlebih dahulu.",
                    fontSize = 11.sp,
                    color = TaskForgeColors.TextPrimary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        )
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TaskForgeColors.Amber)
                ) {
                    Text("Buka Info Aplikasi TaskForge", fontSize = 12.sp)
                }
            }

            OutlinedButton(onClick = { refreshTick++ }, modifier = Modifier.fillMaxWidth()) {
                Text("Muat Ulang Status Izin")
            }

            items.forEach { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(TaskForgeColors.Surface)
                        .border(1.dp, TaskForgeColors.Border, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, fontWeight = FontWeight.Bold, color = TaskForgeColors.TextPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text(item.description, fontSize = 12.sp, color = TaskForgeColors.TextSecondary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (item.granted) "DIIZINKAN" else "BELUM DIIZINKAN",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (item.granted) TaskForgeColors.Green else TaskForgeColors.Amber
                        )
                    }
                    if (!item.granted) {
                        OutlinedButton(
                            onClick = item.onAction,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TaskForgeColors.Amber)
                        ) {
                            Text("Buka")
                        }
                    }
                }
            }
        }
    }
}
