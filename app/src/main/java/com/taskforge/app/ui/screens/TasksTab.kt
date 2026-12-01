package com.taskforge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.taskforge.app.data.model.ActionStep
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.ui.theme.TaskForgeColors

@Composable
fun TasksTab(
    tasks: List<TaskEntity>,
    decodeActions: (String) -> List<ActionStep>,
    runningTaskId: String?,
    onRun: (TaskEntity) -> Unit,
    onEdit: (TaskEntity) -> Unit,
    onToggleFavorite: (TaskEntity) -> Unit,
    onDuplicate: (TaskEntity) -> Unit,
    onDelete: (TaskEntity) -> Unit
) {
    if (tasks.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Icon(Icons.Default.Terminal, contentDescription = null, tint = TaskForgeColors.Amber, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(10.dp))
                Text("Belum ada Task di project ini", color = TaskForgeColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                Text("Tekan tombol + untuk membuat rangkaian aksi.", color = TaskForgeColors.TextSecondary, fontSize = 13.sp)
            }
        }
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(tasks, searchQuery) {
        if (searchQuery.isBlank()) tasks
        else tasks.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (tasks.size >= 3) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari task...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(filtered, key = { it.id }) { task ->
                val steps = decodeActions(task.actionsJson)
                val isRunning = runningTaskId == task.id
                Card(
                    colors = CardDefaults.cardColors(containerColor = TaskForgeColors.Surface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isRunning) TaskForgeColors.Amber else TaskForgeColors.Border,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onEdit(task) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(TaskForgeColors.AmberDark)
                                .clickable { onRun(task) }
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Jalankan", tint = TaskForgeColors.Amber)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(task.name, fontWeight = FontWeight.Bold, color = TaskForgeColors.TextPrimary, fontSize = 15.sp)
                            Text(
                                text = "${steps.size} aksi" +
                                    (if (task.isFavorite) " • ★ Favorit" else "") +
                                    (if (isRunning) " • BERJALAN..." else ""),
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (isRunning) TaskForgeColors.Amber else TaskForgeColors.TextSecondary
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(task) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = if (task.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "Favorit",
                                tint = if (task.isFavorite) TaskForgeColors.Amber else TaskForgeColors.TextSecondary
                            )
                        }
                        IconButton(onClick = { onDuplicate(task) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplikat", tint = TaskForgeColors.TextSecondary)
                        }
                        IconButton(onClick = { onDelete(task) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = TaskForgeColors.TextSecondary)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}
