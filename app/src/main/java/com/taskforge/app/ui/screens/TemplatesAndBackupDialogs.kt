package com.taskforge.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.taskforge.app.data.repository.PresetTemplates
import com.taskforge.app.ui.theme.TaskForgeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesSheet(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = TaskForgeColors.Surface
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                Text("Template Automasi Siap Pakai", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TaskForgeColors.Amber)
                Text("Ketuk template untuk menambahkan Profile + Task ke project aktif.", fontSize = 12.sp, color = TaskForgeColors.TextSecondary)
                Spacer(Modifier.height(4.dp))
            }
            items(PresetTemplates.templates, key = { it.id }) { tpl ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(TaskForgeColors.SurfaceElevated)
                        .border(1.dp, TaskForgeColors.Border, RoundedCornerShape(12.dp))
                        .clickable { onImport(tpl.id) }
                        .padding(14.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(tpl.title, fontWeight = FontWeight.Bold, color = TaskForgeColors.TextPrimary, fontSize = 15.sp)
                        Text(
                            text = tpl.categoryBadge,
                            fontSize = 11.sp,
                            color = TaskForgeColors.Amber,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(tpl.description, fontSize = 12.sp, color = TaskForgeColors.TextSecondary)
                    Spacer(Modifier.height(6.dp))
                    Text("Trigger: ${tpl.triggerSummary}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = TaskForgeColors.Teal)
                }
            }
        }
    }
}

@Composable
fun BackupDialog(
    initialJson: String,
    onDismiss: () -> Unit,
    onImportJson: (String, Boolean) -> Unit,
    onExportFile: () -> Unit,
    onImportFile: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var jsonText by remember(initialJson) { mutableStateOf(initialJson) }
    var replaceExisting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TaskForgeColors.Surface,
        title = { Text("Backup & Restore (JSON)", color = TaskForgeColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onExportFile,
                        colors = ButtonDefaults.buttonColors(containerColor = TaskForgeColors.Amber, contentColor = TaskForgeColors.Canvas),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Simpan File", fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = { onImportFile(replaceExisting) }, modifier = Modifier.weight(1f)) {
                        Text("Buka File", fontSize = 12.sp)
                    }
                }
                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it },
                    label = { Text("Data JSON Backup") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 220.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = replaceExisting, onCheckedChange = { replaceExisting = it })
                    Text("Timpa semua data yang ada saat impor", fontSize = 12.sp, color = TaskForgeColors.TextSecondary)
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cb?.setPrimaryClip(ClipData.newPlainText("TaskForge Backup", jsonText))
                }) {
                    Text("Salin", color = TaskForgeColors.Teal)
                }
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = { onImportJson(jsonText, replaceExisting) }) {
                    Text("Impor Teks", color = TaskForgeColors.Amber)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = TaskForgeColors.TextSecondary)
            }
        }
    )
}
