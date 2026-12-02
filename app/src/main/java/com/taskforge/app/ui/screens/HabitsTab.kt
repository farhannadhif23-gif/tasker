package com.taskforge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taskforge.app.data.model.HabitEntity
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.engine.HabitLogic
import com.taskforge.app.ui.theme.TaskForgeColors

@Composable
fun HabitsTab(
    habits: List<HabitEntity>,
    tasks: List<TaskEntity>,
    onCheckIn: (HabitEntity) -> Unit,
    onResetToday: (HabitEntity) -> Unit,
    onEdit: (HabitEntity) -> Unit,
    onDelete: (HabitEntity) -> Unit,
    onLoadDefaults: () -> Unit
) {
    var categoryFilter by remember { mutableStateOf("Semua") }
    val taskMap = remember(tasks) { tasks.associateBy { it.id } }
    val last7 = remember { HabitLogic.last7Dates() }

    if (habits.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = TaskForgeColors.Teal, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text("Daftar Habit kosong", color = TaskForgeColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Tambahkan Habit harian dengan tombol + atau muat 5 contoh Habit bawaan.",
                    color = TaskForgeColors.TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onLoadDefaults,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TaskForgeColors.Amber)
                ) {
                    Text("Muat 5 Habit Bawaan")
                }
            }
        }
        return
    }

    val doneTodayCount = habits.count { it.todayCount >= it.targetPerDay.coerceAtLeast(1) }
    val bestStreak = habits.maxOfOrNull { it.bestStreakDays } ?: 0
    val filtered = remember(habits, categoryFilter) {
        if (categoryFilter == "Semua") habits
        else habits.filter { it.category.equals(categoryFilter, ignoreCase = true) }
    }

    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = TaskForgeColors.Surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, TaskForgeColors.Teal.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text("Progress Habit Hari Ini", fontWeight = FontWeight.Bold, color = TaskForgeColors.TextPrimary, fontSize = 15.sp)
                            Text(
                                "$doneTodayCount dari ${habits.size} target tercapai",
                                fontSize = 12.sp,
                                color = TaskForgeColors.Teal
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(TaskForgeColors.AmberDark)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = TaskForgeColors.Amber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Rekor ${bestStreak}h", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TaskForgeColors.Amber)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { if (habits.isEmpty()) 0f else doneTodayCount.toFloat() / habits.size.toFloat() },
                        color = TaskForgeColors.Teal,
                        trackColor = TaskForgeColors.SurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Semua", "Produktif", "Kesehatan", "Belajar", "Istirahat").forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = cat },
                        label = { Text(cat, fontSize = 11.sp) }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { habit ->
            val target = habit.targetPerDay.coerceAtLeast(1)
            val isDoneToday = habit.todayCount >= target
            val progress = (habit.todayCount.toFloat() / target.toFloat()).coerceIn(0f, 1f)
            val weekDots = HabitLogic.last7DaysMatrix(habit.completedDatesCsv, last7)
            val linkedTaskName = habit.linkedTaskId?.let { taskMap[it]?.name }

            Card(
                colors = CardDefaults.cardColors(containerColor = TaskForgeColors.Surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (isDoneToday) TaskForgeColors.Green.copy(alpha = 0.7f) else TaskForgeColors.Border,
                        RoundedCornerShape(14.dp)
                    )
                    .clickable { onEdit(habit) }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = habit.category.uppercase(),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = TaskForgeColors.Teal,
                                    fontWeight = FontWeight.Bold
                                )
                                if (habit.streakDays > 0) {
                                    Text(
                                        text = "• Streak ${habit.streakDays} hari",
                                        fontSize = 11.sp,
                                        color = TaskForgeColors.Amber,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Text(habit.title, fontWeight = FontWeight.Bold, color = TaskForgeColors.TextPrimary, fontSize = 15.sp)
                            if (habit.description.isNotBlank()) {
                                Text(habit.description, fontSize = 12.sp, color = TaskForgeColors.TextSecondary)
                            }
                        }
                        Row {
                            if (habit.todayCount > 0) {
                                IconButton(onClick = { onResetToday(habit) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Reset Hari Ini", tint = TaskForgeColors.TextSecondary, modifier = Modifier.size(17.dp))
                                }
                            }
                            IconButton(onClick = { onDelete(habit) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus Habit", tint = TaskForgeColors.TextSecondary, modifier = Modifier.size(17.dp))
                            }
                        }
                    }

                    if (linkedTaskName != null) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = TaskForgeColors.Amber, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Otomatis jalankan Task: $linkedTaskName",
                                fontSize = 11.sp,
                                color = TaskForgeColors.Amber
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        color = if (isDoneToday) TaskForgeColors.Green else TaskForgeColors.Amber,
                        trackColor = TaskForgeColors.SurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            weekDots.forEach { completed ->
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (completed) TaskForgeColors.Green else TaskForgeColors.SurfaceElevated)
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${habit.todayCount}/$target",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = TaskForgeColors.TextPrimary
                            )
                        }

                        Button(
                            onClick = { onCheckIn(habit) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDoneToday) TaskForgeColors.TealDark else TaskForgeColors.Amber,
                                contentColor = if (isDoneToday) TaskForgeColors.TextPrimary else TaskForgeColors.Canvas
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (isDoneToday) Icons.Default.Check else Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isDoneToday) "Selesai" else "Check-in",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitEditorDialog(
    initial: HabitEntity?,
    tasks: List<TaskEntity>,
    onDismiss: () -> Unit,
    onSave: (title: String, desc: String, category: String, targetPerDay: Int, linkedTaskId: String?) -> Unit
) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title ?: "") }
    var desc by remember(initial?.id) { mutableStateOf(initial?.description ?: "") }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: "Produktif") }
    var targetStr by remember(initial?.id) { mutableStateOf((initial?.targetPerDay ?: 1).toString()) }
    var linkedTaskId by remember(initial?.id) { mutableStateOf(initial?.linkedTaskId) }
    var taskMenuExpanded by remember { mutableStateOf(false) }

    val selectedTaskName = tasks.firstOrNull { it.id == linkedTaskId }?.name ?: "Tidak ada"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TaskForgeColors.Surface,
        title = {
            Text(
                if (initial == null) "Buat Habit Baru" else "Edit Habit",
                color = TaskForgeColors.Amber,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Habit") },
                    placeholder = { Text("Misal: Minum Air 8 Gelas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Catatan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Produktif", "Kesehatan", "Belajar", "Istirahat").forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat, fontSize = 11.sp) })
                    }
                }
                OutlinedTextField(
                    value = targetStr,
                    onValueChange = { targetStr = it.filter(Char::isDigit).take(2) },
                    label = { Text("Target per Hari (1–20)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = taskMenuExpanded,
                    onExpandedChange = { taskMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedTaskName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Jalankan Task Saat Check-in (Opsional)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = taskMenuExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = taskMenuExpanded,
                        onDismissRequest = { taskMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Tidak ada") },
                            onClick = { linkedTaskId = null; taskMenuExpanded = false }
                        )
                        tasks.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.name) },
                                onClick = { linkedTaskId = t.id; taskMenuExpanded = false }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val target = targetStr.toIntOrNull()?.coerceIn(1, 20) ?: 1
                onSave(title, desc, category, target, linkedTaskId)
            }) {
                Text("Simpan", color = TaskForgeColors.Amber, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TaskForgeColors.TextSecondary)
            }
        }
    )
}
