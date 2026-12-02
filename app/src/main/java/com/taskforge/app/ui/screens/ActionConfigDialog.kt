package com.taskforge.app.ui.screens

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taskforge.app.TaskForgeApp
import com.taskforge.app.data.model.ActionCondition
import com.taskforge.app.data.model.ActionStep
import com.taskforge.app.data.model.ActionType
import com.taskforge.app.data.model.ComparisonOp
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.service.FloatingTargetPickerService
import com.taskforge.app.ui.theme.TaskForgeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionConfigDialog(
    step: ActionStep,
    allTasks: List<TaskEntity>,
    globalVariables: List<String>,
    onDismiss: () -> Unit,
    onSave: (ActionStep) -> Unit
) {
    val dialogContext = LocalContext.current
    val initialMetrics = dialogContext.resources.displayMetrics
    val params = remember(step.id) {
        mutableStateMapOf<String, String>().apply {
            putAll(defaultActionParams(step.type, initialMetrics.widthPixels, initialMetrics.heightPixels))
            putAll(step.params)
        }
    }
    var useCondition by remember(step.id) {
        mutableStateOf(step.type == ActionType.IF || step.condition != null)
    }
    var condLeft by remember(step.id) { mutableStateOf(step.condition?.left ?: "%BATT") }
    var condOp by remember(step.id) { mutableStateOf(step.condition?.operator ?: ComparisonOp.LESS_OR_EQUAL) }
    var condRight by remember(step.id) { mutableStateOf(step.condition?.right ?: "20") }
    var showAppPicker by remember { mutableStateOf(false) }

    val quickVars = remember(globalVariables) {
        (listOf("%BATT", "%TIME", "%WIFI", "%SSID", "%RINGER", "%CLIP", "%CURRENT_APP", "%LAST_BT_DEVICE", "%LAST_LAT", "%LAST_LNG", "%RAM_FREE_MB", "%STORAGE_FREE_GB", "%HABIT_DONE_TODAY", "%HABIT_BEST_STREAK", "%HTTP_STATUS", "%HTTP_DATA", "%LAST_NOTIF_TITLE", "%LAST_NOTIF_TEXT") + globalVariables)
            .distinct()
    }

    LaunchedEffect(step.id, step.type) {
        val app = dialogContext.applicationContext as? TaskForgeApp ?: return@LaunchedEffect
        app.container.stateHolder.pickedCoords.collect { picked ->
            if (step.type == ActionType.CLICK_XY) {
                params["x"] = picked.x1.toString()
                params["y"] = picked.y1.toString()
            } else if (step.type == ActionType.SWIPE) {
                params["x1"] = picked.x1.toString()
                params["y1"] = picked.y1.toString()
                if (picked.x2 != null && picked.y2 != null) {
                    params["x2"] = picked.x2.toString()
                    params["y2"] = picked.y2.toString()
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TaskForgeColors.Surface,
        title = { Text(step.type.displayName, color = TaskForgeColors.Amber, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (step.type) {
                    ActionType.IF -> {
                        Text("Blok aksi di bawahnya hanya dijalankan jika kondisi terpenuhi:", fontSize = 12.sp, color = TaskForgeColors.TextSecondary)
                    }

                    ActionType.FOR_LOOP -> {
                        OutlinedTextField(
                            value = params["varName"] ?: "%item",
                            onValueChange = { params["varName"] = it },
                            label = { Text("Variabel Loop (misal %i atau %item)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["items"] ?: "1:5",
                            onValueChange = { params["items"] = it },
                            label = { Text("Rentang / Daftar (misal 1:5 atau apel,jeruk)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.WAIT -> {
                        OutlinedTextField(
                            value = params["durationMs"] ?: "1000",
                            onValueChange = { params["durationMs"] = it },
                            label = { Text("Durasi Tunggu (milidetik)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.PERFORM_TASK -> {
                        var expanded by remember { mutableStateOf(false) }
                        val chosenName = allTasks.firstOrNull { it.id == params["targetTaskId"] }?.name
                            ?: params["targetTaskName"]
                            ?: "Pilih Task..."
                        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                            OutlinedTextField(
                                value = chosenName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Task Tujuan") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                allTasks.forEach { t ->
                                    DropdownMenuItem(
                                        text = { Text(t.name) },
                                        onClick = {
                                            params["targetTaskId"] = t.id
                                            params["targetTaskName"] = t.name
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    ActionType.VAR_SET -> {
                        OutlinedTextField(
                            value = params["name"] ?: "%hasil",
                            onValueChange = { params["name"] = it },
                            label = { Text("Nama Variabel (%kecil=lokal, %Besar=global)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["value"] ?: "",
                            onValueChange = { params["value"] = it },
                            label = { Text("Nilai / Ekspresi") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        VarHelperRow(quickVars) { v -> params["value"] = (params["value"] ?: "") + v }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = params["doMaths"] == "true", onCheckedChange = { params["doMaths"] = it.toString() })
                            Text("Hitung Matematika (Do Maths)", fontSize = 13.sp, color = TaskForgeColors.TextPrimary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = params["append"] == "true", onCheckedChange = { params["append"] = it.toString() })
                            Text("Sambung ke nilai sebelumnya (Append)", fontSize = 13.sp, color = TaskForgeColors.TextPrimary)
                        }
                    }

                    ActionType.VAR_CLEAR -> {
                        OutlinedTextField(
                            value = params["name"] ?: "%var",
                            onValueChange = { params["name"] = it },
                            label = { Text("Nama Variabel yang Dihapus") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.VAR_ADD -> {
                        OutlinedTextField(
                            value = params["name"] ?: "%Counter",
                            onValueChange = { params["name"] = it },
                            label = { Text("Nama Variabel Numerik") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["value"] ?: "1",
                            onValueChange = { params["value"] = it },
                            label = { Text("Penambahan (misal 1 atau -1)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["wrapAround"] ?: "0",
                            onValueChange = { params["wrapAround"] = it },
                            label = { Text("Wrap Around (0 = nonaktif)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.VAR_SPLIT -> {
                        OutlinedTextField(
                            value = params["name"] ?: "%teks",
                            onValueChange = { params["name"] = it },
                            label = { Text("Variabel Sumber") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["splitter"] ?: ",",
                            onValueChange = { params["splitter"] = it },
                            label = { Text("Pemisah (Splitter)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.JSON_PARSE -> {
                        OutlinedTextField(
                            value = params["json"] ?: "%HTTP_DATA",
                            onValueChange = { params["json"] = it },
                            label = { Text("Sumber JSON (misal %HTTP_DATA)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["path"] ?: "data.amount",
                            onValueChange = { params["path"] = it },
                            label = { Text("Path JSON (misal data.price atau items[0].name)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["outputVar"] ?: "%json_val",
                            onValueChange = { params["outputVar"] = it },
                            label = { Text("Simpan Hasil ke Variabel") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.REGEX_EXTRACT -> {
                        OutlinedTextField(
                            value = params["input"] ?: "%LAST_NOTIF_TEXT",
                            onValueChange = { params["input"] = it },
                            label = { Text("Teks Sumber (misal %LAST_NOTIF_TEXT)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["pattern"] ?: "\\b(\\d{4,8})\\b",
                            onValueChange = { params["pattern"] = it },
                            label = { Text("Pola Regex (default: OTP 4–8 digit)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["group"] ?: "1",
                            onValueChange = { params["group"] = it.filter(Char::isDigit) },
                            label = { Text("Indeks Group (0=seluruh cocok, 1=group pertama)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["outputVar"] ?: "%otp",
                            onValueChange = { params["outputVar"] = it },
                            label = { Text("Simpan Hasil ke Variabel") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.CLICK_TEXT -> {
                        OutlinedTextField(
                            value = params["text"] ?: "",
                            onValueChange = { params["text"] = it },
                            label = { Text("Teks / Deskripsi Tombol di Layar") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = params["exact"] == "true", onCheckedChange = { params["exact"] = it.toString() })
                            Text("Harus sama persis (Exact match)", fontSize = 12.sp, color = TaskForgeColors.TextPrimary)
                        }
                    }

                    ActionType.CLICK_XY -> {
                        val dm = LocalContext.current.resources.displayMetrics
                        val sw = dm.widthPixels
                        val sh = dm.heightPixels
                        Text(
                            "Resolusi layar HP ini: ${sw} x ${sh} px",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = TaskForgeColors.Teal
                        )
                        OutlinedButton(
                            onClick = {
                                if (Settings.canDrawOverlays(dialogContext)) {
                                    FloatingTargetPickerService.start(dialogContext, swipeMode = false)
                                } else {
                                    dialogContext.startActivity(
                                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${dialogContext.packageName}"))
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Pilih Titik Langsung di Layar (Overlay)", fontSize = 12.sp)
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SuggestionChip(onClick = { params["x"] = (sw / 2).toString(); params["y"] = (sh / 2).toString() }, label = { Text("Tengah", fontSize = 11.sp) })
                            SuggestionChip(onClick = { params["x"] = (sw / 2).toString(); params["y"] = (sh * 85 / 100).toString() }, label = { Text("Bawah", fontSize = 11.sp) })
                            SuggestionChip(onClick = { params["x"] = (sw * 90 / 100).toString(); params["y"] = (sh * 12 / 100).toString() }, label = { Text("Kanan Atas", fontSize = 11.sp) })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = params["x"] ?: (sw / 2).toString(),
                                onValueChange = { params["x"] = it.filter(Char::isDigit) },
                                label = { Text("Koordinat X") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = params["y"] ?: (sh / 2).toString(),
                                onValueChange = { params["y"] = it.filter(Char::isDigit) },
                                label = { Text("Koordinat Y") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = params["durationMs"] ?: "80",
                            onValueChange = { params["durationMs"] = it.filter(Char::isDigit) },
                            label = { Text("Durasi Sentuh (ms)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.SWIPE -> {
                        val dm = LocalContext.current.resources.displayMetrics
                        val sw = dm.widthPixels
                        val sh = dm.heightPixels
                        Text(
                            "Layar HP ini: ${sw} x ${sh} px — pilih preset otomatis:",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = TaskForgeColors.Teal
                        )
                        OutlinedButton(
                            onClick = {
                                if (Settings.canDrawOverlays(dialogContext)) {
                                    FloatingTargetPickerService.start(dialogContext, swipeMode = true)
                                } else {
                                    dialogContext.startActivity(
                                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${dialogContext.packageName}"))
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Pilih Titik Awal & Akhir di Layar (Overlay)", fontSize = 12.sp)
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SuggestionChip(
                                onClick = {
                                    params["x1"] = (sw / 2).toString(); params["y1"] = (sh * 75 / 100).toString()
                                    params["x2"] = (sw / 2).toString(); params["y2"] = (sh * 25 / 100).toString()
                                },
                                label = { Text("Scroll Atas", fontSize = 11.sp) }
                            )
                            SuggestionChip(
                                onClick = {
                                    params["x1"] = (sw / 2).toString(); params["y1"] = (sh * 25 / 100).toString()
                                    params["x2"] = (sw / 2).toString(); params["y2"] = (sh * 75 / 100).toString()
                                },
                                label = { Text("Scroll Bawah", fontSize = 11.sp) }
                            )
                            SuggestionChip(
                                onClick = {
                                    params["x1"] = (sw * 85 / 100).toString(); params["y1"] = (sh / 2).toString()
                                    params["x2"] = (sw * 15 / 100).toString(); params["y2"] = (sh / 2).toString()
                                },
                                label = { Text("Geser Kiri", fontSize = 11.sp) }
                            )
                            SuggestionChip(
                                onClick = {
                                    params["x1"] = (sw * 15 / 100).toString(); params["y1"] = (sh / 2).toString()
                                    params["x2"] = (sw * 85 / 100).toString(); params["y2"] = (sh / 2).toString()
                                },
                                label = { Text("Geser Kanan", fontSize = 11.sp) }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = params["x1"] ?: (sw / 2).toString(),
                                onValueChange = { params["x1"] = it.filter(Char::isDigit) },
                                label = { Text("X1 (Awal)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = params["y1"] ?: (sh * 75 / 100).toString(),
                                onValueChange = { params["y1"] = it.filter(Char::isDigit) },
                                label = { Text("Y1 (Awal)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = params["x2"] ?: (sw / 2).toString(),
                                onValueChange = { params["x2"] = it.filter(Char::isDigit) },
                                label = { Text("X2 (Akhir)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = params["y2"] ?: (sh * 25 / 100).toString(),
                                onValueChange = { params["y2"] = it.filter(Char::isDigit) },
                                label = { Text("Y2 (Akhir)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = params["durationMs"] ?: "350",
                            onValueChange = { params["durationMs"] = it.filter(Char::isDigit) },
                            label = { Text("Durasi Geser (ms)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.INPUT_TEXT -> {
                        OutlinedTextField(
                            value = params["text"] ?: "",
                            onValueChange = { params["text"] = it },
                            label = { Text("Teks yang Diketik Otomatis") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        VarHelperRow(quickVars) { v -> params["text"] = (params["text"] ?: "") + v }
                    }

                    ActionType.GLOBAL_ACTION -> {
                        val act = params["action"] ?: "BACK"
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("BACK", "HOME", "RECENTS", "NOTIFICATIONS", "QUICK_SETTINGS", "LOCK_SCREEN", "TAKE_SCREENSHOT").forEach { a ->
                                FilterChip(selected = act == a, onClick = { params["action"] = a }, label = { Text(a, fontSize = 11.sp) })
                            }
                        }
                    }

                    ActionType.PROMPT_INPUT -> {
                        OutlinedTextField(
                            value = params["title"] ?: "Masukkan Nilai",
                            onValueChange = { params["title"] = it },
                            label = { Text("Judul Popup") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["message"] ?: "",
                            onValueChange = { params["message"] = it },
                            label = { Text("Keterangan / Pertanyaan") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["defaultValue"] ?: "",
                            onValueChange = { params["defaultValue"] = it },
                            label = { Text("Nilai Bawaan (opsional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["outputVar"] ?: "%input",
                            onValueChange = { params["outputVar"] = it },
                            label = { Text("Simpan Jawaban ke Variabel") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.PROMPT_MENU -> {
                        OutlinedTextField(
                            value = params["title"] ?: "Pilih Aksi",
                            onValueChange = { params["title"] = it },
                            label = { Text("Judul Menu Popup") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["options"] ?: "Mode Kerja,Mode Gaming,Mode Tidur",
                            onValueChange = { params["options"] = it },
                            label = { Text("Daftar Pilihan (pisahkan dengan koma)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["outputVar"] ?: "%pilihan",
                            onValueChange = { params["outputVar"] = it },
                            label = { Text("Simpan Pilihan ke Variabel") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.REPLY_NOTIFICATION -> {
                        OutlinedTextField(
                            value = params["packageFilter"] ?: "com.whatsapp",
                            onValueChange = { params["packageFilter"] = it },
                            label = { Text("Filter Package App (kosong = notif chat terakhir)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["replyText"] ?: "Maaf sedang sibuk, nanti saya balas ya!",
                            onValueChange = { params["replyText"] = it },
                            label = { Text("Isi Balasan Otomatis") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        VarHelperRow(quickVars) { v -> params["replyText"] = (params["replyText"] ?: "") + v }
                    }

                    ActionType.DISMISS_NOTIFICATION -> {
                        OutlinedTextField(
                            value = params["packageFilter"] ?: "",
                            onValueChange = { params["packageFilter"] = it },
                            label = { Text("Filter Package App (kosong = semua)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["textContains"] ?: "",
                            onValueChange = { params["textContains"] = it },
                            label = { Text("Hapus Notif yang Mengandung Teks (opsional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.MEDIA_CONTROL -> {
                        val cmd = params["command"] ?: "PLAY_PAUSE"
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("PLAY_PAUSE", "PLAY", "PAUSE", "NEXT", "PREVIOUS", "STOP").forEach { c ->
                                FilterChip(selected = cmd == c, onClick = { params["command"] = c }, label = { Text(c, fontSize = 11.sp) })
                            }
                        }
                    }

                    ActionType.TEXT_TRANSFORM -> {
                        val op = params["operation"] ?: "TRIM"
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("TRIM", "UPPERCASE", "LOWERCASE", "REPLACE", "LENGTH").forEach { m ->
                                FilterChip(selected = op == m, onClick = { params["operation"] = m }, label = { Text(m, fontSize = 11.sp) })
                            }
                        }
                        OutlinedTextField(
                            value = params["input"] ?: "",
                            onValueChange = { params["input"] = it },
                            label = { Text("Teks / Variabel Sumber") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (op == "REPLACE") {
                            OutlinedTextField(
                                value = params["find"] ?: "",
                                onValueChange = { params["find"] = it },
                                label = { Text("Cari Teks") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = params["replaceWith"] ?: "",
                                onValueChange = { params["replaceWith"] = it },
                                label = { Text("Ganti Dengan") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        OutlinedTextField(
                            value = params["outputVar"] ?: "%teks_hasil",
                            onValueChange = { params["outputVar"] = it },
                            label = { Text("Simpan Hasil ke Variabel") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.RANDOM_NUMBER -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = params["min"] ?: "1000",
                                onValueChange = { params["min"] = it },
                                label = { Text("Minimum") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = params["max"] ?: "5000",
                                onValueChange = { params["max"] = it },
                                label = { Text("Maksimum") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = params["outputVar"] ?: "%rand",
                            onValueChange = { params["outputVar"] = it },
                            label = { Text("Simpan ke Variabel (bisa dipakai di Wait %rand)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.HABIT_CHECKIN -> {
                        OutlinedTextField(
                            value = params["title"] ?: "",
                            onValueChange = { params["title"] = it },
                            label = { Text("Nama Habit (atau sebagian kata, kosong = Habit pertama)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["delta"] ?: "1",
                            onValueChange = { params["delta"] = it.filter(Char::isDigit) },
                            label = { Text("Tambah Jumlah Check-in") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.WHATSAPP_SEND -> {
                        OutlinedTextField(
                            value = params["phone"] ?: "628",
                            onValueChange = { params["phone"] = it },
                            label = { Text("Nomor WhatsApp (misal 6281234567890)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["message"] ?: "",
                            onValueChange = { params["message"] = it },
                            label = { Text("Pesan WhatsApp") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        VarHelperRow(quickVars) { v -> params["message"] = (params["message"] ?: "") + v }
                        Text(
                            "Tips: Tambahkan aksi Wait 2000ms lalu Auto-Klik 'Kirim' di bawahnya untuk kirim WA 100% otomatis!",
                            fontSize = 11.sp,
                            color = TaskForgeColors.TextSecondary
                        )
                    }

                    ActionType.TELEGRAM_SEND -> {
                        OutlinedTextField(
                            value = params["botToken"] ?: "",
                            onValueChange = { params["botToken"] = it },
                            label = { Text("Bot Token (dari @BotFather)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["chatId"] ?: "",
                            onValueChange = { params["chatId"] = it },
                            label = { Text("Chat ID Tujuan") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["message"] ?: "",
                            onValueChange = { params["message"] = it },
                            label = { Text("Pesan Telegram") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        VarHelperRow(quickVars) { v -> params["message"] = (params["message"] ?: "") + v }
                    }

                    ActionType.NOTIFY -> {
                        OutlinedTextField(
                            value = params["title"] ?: "TaskForge",
                            onValueChange = { params["title"] = it },
                            label = { Text("Judul Notifikasi") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["text"] ?: "",
                            onValueChange = { params["text"] = it },
                            label = { Text("Isi Pesan") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        VarHelperRow(quickVars) { v -> params["text"] = (params["text"] ?: "") + v }
                    }

                    ActionType.FLASH, ActionType.LOG_MESSAGE -> {
                        OutlinedTextField(
                            value = params["message"] ?: "",
                            onValueChange = { params["message"] = it },
                            label = { Text("Pesan") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        VarHelperRow(quickVars) { v -> params["message"] = (params["message"] ?: "") + v }
                    }

                    ActionType.VIBRATE -> {
                        OutlinedTextField(
                            value = params["durationMs"] ?: "200",
                            onValueChange = { params["durationMs"] = it },
                            label = { Text("Durasi ms atau pola (misal 200,100,200)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.SAY_TTS -> {
                        OutlinedTextField(
                            value = params["text"] ?: "",
                            onValueChange = { params["text"] = it },
                            label = { Text("Teks yang Diucapkan") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["lang"] ?: "id-ID",
                            onValueChange = { params["lang"] = it },
                            label = { Text("Bahasa (id-ID / en-US)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        VarHelperRow(quickVars) { v -> params["text"] = (params["text"] ?: "") + v }
                    }

                    ActionType.BEEP -> {
                        OutlinedTextField(
                            value = params["durationMs"] ?: "200",
                            onValueChange = { params["durationMs"] = it },
                            label = { Text("Durasi Beep (ms)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.SET_VOLUME -> {
                        val stream = params["stream"] ?: "MUSIC"
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("MUSIC", "RING", "ALARM", "NOTIFICATION").forEach { s ->
                                FilterChip(selected = stream == s, onClick = { params["stream"] = s }, label = { Text(s) })
                            }
                        }
                        OutlinedTextField(
                            value = params["percent"] ?: "50",
                            onValueChange = { params["percent"] = it },
                            label = { Text("Persentase Volume (0–100)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.SET_RINGER_MODE -> {
                        val mode = params["mode"] ?: "VIBRATE"
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("NORMAL", "VIBRATE", "SILENT").forEach { m ->
                                FilterChip(selected = mode == m, onClick = { params["mode"] = m }, label = { Text(m) })
                            }
                        }
                    }

                    ActionType.SET_BRIGHTNESS -> {
                        val mode = params["mode"] ?: "MANUAL"
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = mode == "MANUAL", onClick = { params["mode"] = "MANUAL" }, label = { Text("Manual") })
                            FilterChip(selected = mode == "AUTO", onClick = { params["mode"] = "AUTO" }, label = { Text("Otomatis") })
                        }
                        if (mode == "MANUAL") {
                            OutlinedTextField(
                                value = params["level"] ?: "128",
                                onValueChange = { params["level"] = it },
                                label = { Text("Tingkat Kecerahan (1–255)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    ActionType.FLASHLIGHT -> {
                        val mode = params["mode"] ?: "TOGGLE"
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("TOGGLE", "ON", "OFF").forEach { m ->
                                FilterChip(selected = mode == m, onClick = { params["mode"] = m }, label = { Text(m) })
                            }
                        }
                    }

                    ActionType.LAUNCH_APP -> {
                        OutlinedTextField(
                            value = params["packageName"] ?: "",
                            onValueChange = { params["packageName"] = it },
                            label = { Text("Package Name Aplikasi") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(onClick = { showAppPicker = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Pilih dari Aplikasi Terpasang")
                        }
                    }

                    ActionType.OPEN_URL -> {
                        OutlinedTextField(
                            value = params["url"] ?: "https://",
                            onValueChange = { params["url"] = it },
                            label = { Text("URL Tujuan") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.SHARE_TEXT -> {
                        OutlinedTextField(
                            value = params["title"] ?: "Bagikan via",
                            onValueChange = { params["title"] = it },
                            label = { Text("Judul Menu Share") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["text"] ?: "",
                            onValueChange = { params["text"] = it },
                            label = { Text("Teks yang Dibagikan") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        VarHelperRow(quickVars) { v -> params["text"] = (params["text"] ?: "") + v }
                    }

                    ActionType.SET_CLIPBOARD -> {
                        OutlinedTextField(
                            value = params["text"] ?: "",
                            onValueChange = { params["text"] = it },
                            label = { Text("Teks untuk Disalin") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.HTTP_REQUEST -> {
                        val method = params["method"] ?: "GET"
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("GET", "POST", "PUT", "DELETE").forEach { m ->
                                FilterChip(selected = method == m, onClick = { params["method"] = m }, label = { Text(m) })
                            }
                        }
                        OutlinedTextField(
                            value = params["url"] ?: "https://",
                            onValueChange = { params["url"] = it },
                            label = { Text("URL Endpoint") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["headers"] ?: "",
                            onValueChange = { params["headers"] = it },
                            label = { Text("Headers (Key: Value per baris)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (method in setOf("POST", "PUT")) {
                            OutlinedTextField(
                                value = params["body"] ?: "",
                                onValueChange = { params["body"] = it },
                                label = { Text("Request Body (JSON/Teks)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        OutlinedTextField(
                            value = params["outputVar"] ?: "%HttpResult",
                            onValueChange = { params["outputVar"] = it },
                            label = { Text("Simpan Respon ke Variabel") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.WRITE_FILE -> {
                        OutlinedTextField(
                            value = params["fileName"] ?: "catatan.txt",
                            onValueChange = { params["fileName"] = it },
                            label = { Text("Nama File (di folder automation/)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["content"] ?: "",
                            onValueChange = { params["content"] = it },
                            label = { Text("Isi Teks") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = params["append"] == "true", onCheckedChange = { params["append"] = it.toString() })
                            Text("Tambahkan di akhir file (Append)", fontSize = 13.sp, color = TaskForgeColors.TextPrimary)
                        }
                    }

                    ActionType.READ_FILE -> {
                        OutlinedTextField(
                            value = params["fileName"] ?: "catatan.txt",
                            onValueChange = { params["fileName"] = it },
                            label = { Text("Nama File") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["outputVar"] ?: "%file_data",
                            onValueChange = { params["outputVar"] = it },
                            label = { Text("Simpan Isi ke Variabel") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ActionType.SEND_INTENT -> {
                        OutlinedTextField(
                            value = params["action"] ?: "com.taskforge.CUSTOM_EVENT",
                            onValueChange = { params["action"] = it },
                            label = { Text("Action Broadcast") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["extraKey"] ?: "",
                            onValueChange = { params["extraKey"] = it },
                            label = { Text("Extra Key (opsional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = params["extraValue"] ?: "",
                            onValueChange = { params["extraValue"] = it },
                            label = { Text("Extra Value (opsional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    else -> Unit
                }

                // Per-step condition section
                if (step.type !in setOf(ActionType.ELSE, ActionType.END_IF, ActionType.END_FOR)) {
                    if (step.type != ActionType.IF) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = useCondition, onCheckedChange = { useCondition = it })
                            Text("Jalankan hanya JIKA kondisi terpenuhi", fontSize = 12.sp, color = TaskForgeColors.Teal)
                        }
                    }
                    if (useCondition) {
                        OutlinedTextField(
                            value = condLeft,
                            onValueChange = { condLeft = it },
                            label = { Text("Nilai Kiri (misal %BATT)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ComparisonOp.entries.forEach { op ->
                                FilterChip(
                                    selected = condOp == op,
                                    onClick = { condOp = op },
                                    label = { Text(op.symbol, fontFamily = FontFamily.Monospace) }
                                )
                            }
                        }
                        if (condOp != ComparisonOp.IS_SET && condOp != ComparisonOp.IS_NOT_SET) {
                            OutlinedTextField(
                                value = condRight,
                                onValueChange = { condRight = it },
                                label = { Text("Nilai Kanan Pembanding") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val condition = if (useCondition && step.type !in setOf(ActionType.ELSE, ActionType.END_IF, ActionType.END_FOR)) {
                    ActionCondition(left = condLeft.trim(), operator = condOp, right = condRight)
                } else {
                    null
                }
                onSave(step.copy(params = params.toMap(), condition = condition))
            }) {
                Text("Simpan", color = TaskForgeColors.Amber)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TaskForgeColors.TextSecondary)
            }
        }
    )

    if (showAppPicker) {
        InstalledAppPickerDialog(
            onDismiss = { showAppPicker = false },
            onSelect = { pkg ->
                params["packageName"] = pkg
                showAppPicker = false
            }
        )
    }
}

@Composable
private fun VarHelperRow(vars: List<String>, onPick: (String) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        vars.forEach { v ->
            SuggestionChip(
                onClick = { onPick(v) },
                label = { Text(v, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
            )
        }
    }
}

private fun defaultActionParams(type: ActionType, screenW: Int, screenH: Int): Map<String, String> = when (type) {
    ActionType.FOR_LOOP -> mapOf("varName" to "%item", "items" to "1:5")
    ActionType.WAIT -> mapOf("durationMs" to "1000")
    ActionType.VAR_SET -> mapOf("name" to "%hasil", "value" to "")
    ActionType.VAR_CLEAR -> mapOf("name" to "%var")
    ActionType.VAR_ADD -> mapOf("name" to "%Counter", "value" to "1", "wrapAround" to "0")
    ActionType.VAR_SPLIT -> mapOf("name" to "%teks", "splitter" to ",")
    ActionType.JSON_PARSE -> mapOf("json" to "%HTTP_DATA", "path" to "data.amount", "outputVar" to "%json_val")
    ActionType.REGEX_EXTRACT -> mapOf("input" to "%LAST_NOTIF_TEXT", "pattern" to "\\b(\\d{4,8})\\b", "group" to "1", "outputVar" to "%otp")
    ActionType.TEXT_TRANSFORM -> mapOf("operation" to "TRIM", "outputVar" to "%teks_hasil")
    ActionType.RANDOM_NUMBER -> mapOf("min" to "1000", "max" to "5000", "outputVar" to "%rand")
    ActionType.HABIT_CHECKIN -> mapOf("delta" to "1")
    ActionType.CLICK_XY -> mapOf("x" to (screenW / 2).toString(), "y" to (screenH / 2).toString(), "durationMs" to "80")
    ActionType.SWIPE -> mapOf(
        "x1" to (screenW / 2).toString(),
        "y1" to (screenH * 75 / 100).toString(),
        "x2" to (screenW / 2).toString(),
        "y2" to (screenH * 25 / 100).toString(),
        "durationMs" to "350"
    )
    ActionType.GLOBAL_ACTION -> mapOf("action" to "BACK")
    ActionType.NOTIFY -> mapOf("title" to "TaskForge")
    ActionType.PROMPT_INPUT -> mapOf("title" to "Masukkan Nilai", "outputVar" to "%input")
    ActionType.PROMPT_MENU -> mapOf("title" to "Pilih Aksi", "options" to "Mode Kerja,Mode Gaming,Mode Tidur", "outputVar" to "%pilihan")
    ActionType.REPLY_NOTIFICATION -> mapOf("packageFilter" to "com.whatsapp", "replyText" to "Maaf sedang sibuk, nanti saya balas ya!")
    ActionType.VIBRATE -> mapOf("durationMs" to "200")
    ActionType.SAY_TTS -> mapOf("lang" to "id-ID")
    ActionType.BEEP -> mapOf("durationMs" to "200")
    ActionType.SET_VOLUME -> mapOf("stream" to "MUSIC", "percent" to "50")
    ActionType.MEDIA_CONTROL -> mapOf("command" to "PLAY_PAUSE")
    ActionType.SET_RINGER_MODE -> mapOf("mode" to "VIBRATE")
    ActionType.SET_BRIGHTNESS -> mapOf("mode" to "MANUAL", "level" to "128")
    ActionType.FLASHLIGHT -> mapOf("mode" to "TOGGLE")
    ActionType.OPEN_URL -> mapOf("url" to "https://")
    ActionType.SHARE_TEXT -> mapOf("title" to "Bagikan via")
    ActionType.WHATSAPP_SEND -> mapOf("phone" to "628")
    ActionType.HTTP_REQUEST -> mapOf("method" to "GET", "url" to "https://", "outputVar" to "%HttpResult")
    ActionType.WRITE_FILE -> mapOf("fileName" to "catatan.txt")
    ActionType.READ_FILE -> mapOf("fileName" to "catatan.txt", "outputVar" to "%file_data")
    ActionType.SEND_INTENT -> mapOf("action" to "com.taskforge.CUSTOM_EVENT")
    else -> emptyMap()
}

@Composable
fun InstalledAppPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                .map { resolve ->
                    val label = resolve.loadLabel(pm).toString()
                    val pkg = resolve.activityInfo.packageName
                    label to pkg
                }
                .distinctBy { it.second }
                .sortedBy { it.first.lowercase() }
        }
        loading = false
    }
    val filtered = apps.filter {
        search.isBlank() || it.first.contains(search, ignoreCase = true) || it.second.contains(search, ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TaskForgeColors.Surface,
        title = { Text("Pilih Aplikasi", color = TaskForgeColors.TextPrimary) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Cari nama atau package") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                if (loading) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(color = TaskForgeColors.Amber)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { it.second }) { (label, pkg) ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(TaskForgeColors.SurfaceElevated)
                                    .clickable { onSelect(pkg) }
                                    .padding(10.dp)
                            ) {
                                Text(label, fontWeight = FontWeight.SemiBold, color = TaskForgeColors.TextPrimary, fontSize = 13.sp)
                                Text(pkg, fontFamily = FontFamily.Monospace, color = TaskForgeColors.TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
