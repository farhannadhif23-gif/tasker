package com.taskforge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taskforge.app.data.model.VariableEntity
import com.taskforge.app.ui.theme.TaskForgeColors

@Composable
fun VariablesTab(
    variables: List<VariableEntity>,
    systemVars: Map<String, String>,
    onRefreshSystem: () -> Unit,
    onSaveVar: (String, String) -> Unit,
    onDeleteVar: (String) -> Unit
) {
    var editingVar by remember { mutableStateOf<VariableEntity?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "VARIABEL GLOBAL PENGGUNA (${variables.size})",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TaskForgeColors.Amber
            )
        }
        if (variables.isEmpty()) {
            item {
                Text(
                    "Belum ada variabel global. Tekan + untuk menambah (gunakan huruf besar di nama agar global, misal %Counter).",
                    fontSize = 12.sp,
                    color = TaskForgeColors.TextSecondary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        } else {
            items(variables, key = { it.name }) { v ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(TaskForgeColors.Surface)
                        .border(1.dp, TaskForgeColors.Border, RoundedCornerShape(10.dp))
                        .clickable { editingVar = v }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(v.name, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = TaskForgeColors.Teal)
                        Text(v.value, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = TaskForgeColors.TextPrimary)
                    }
                    IconButton(onClick = { onDeleteVar(v.name) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = TaskForgeColors.TextSecondary)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "VARIABEL SISTEM (LIVE)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TaskForgeColors.Teal
                )
                IconButton(onClick = onRefreshSystem) {
                    Icon(Icons.Default.Refresh, contentDescription = "Muat Ulang", tint = TaskForgeColors.Teal)
                }
            }
        }

        items(systemVars.entries.toList(), key = { it.key }) { (k, v) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(TaskForgeColors.Surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(k, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = TaskForgeColors.Amber)
                Text(
                    text = v.ifEmpty { "(kosong)" },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = if (v.isEmpty()) TaskForgeColors.TextSecondary else TaskForgeColors.TextPrimary
                )
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }

    editingVar?.let { target ->
        VariableEditDialog(
            initialName = target.name,
            initialValue = target.value,
            isNew = false,
            onDismiss = { editingVar = null },
            onConfirm = { n, v ->
                onSaveVar(n, v)
                editingVar = null
            }
        )
    }
}

@Composable
fun VariableEditDialog(
    initialName: String,
    initialValue: String,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var value by remember { mutableStateOf(initialValue) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TaskForgeColors.Surface,
        title = { Text(if (isNew) "Tambah Variabel Global" else "Edit Variabel", color = TaskForgeColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    enabled = isNew,
                    label = { Text("Nama (contoh: %Status)") },
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { msg -> { Text(msg, color = TaskForgeColors.Coral, fontSize = 11.sp) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("Nilai") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val clean = name.trim().removePrefix("%").trim()
                when {
                    clean.isEmpty() -> errorMsg = "Nama variabel tidak boleh kosong"
                    isNew && !clean.any { it.isUpperCase() } -> errorMsg = "Gunakan minimal 1 huruf besar (contoh: %Status) untuk variabel global"
                    else -> onConfirm(name.trim(), value)
                }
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
}
