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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taskforge.app.data.repository.PresetTemplates
import com.taskforge.app.data.model.ProfileEntity
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.data.model.TriggerConfig
import com.taskforge.app.data.model.TriggerType
import com.taskforge.app.engine.ConstraintEvaluator
import com.taskforge.app.engine.TriggerMatcher
import com.taskforge.app.ui.theme.TaskForgeColors

@Composable
fun ProfilesTab(
    profiles: List<ProfileEntity>,
    tasks: List<TaskEntity>,
    decodeTrigger: (String) -> TriggerConfig,
    onToggle: (String, Boolean) -> Unit,
    onEdit: (ProfileEntity) -> Unit,
    onTest: (ProfileEntity) -> Unit,
    onDelete: (ProfileEntity) -> Unit,
    onOpenTemplates: () -> Unit
) {
    if (profiles.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, tint = TaskForgeColors.Amber, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text("Belum ada Profile di project ini", color = TaskForgeColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Profile menghubungkan Trigger (kapan) ke Task (aksi yang dijalankan).",
                    color = TaskForgeColors.TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onOpenTemplates,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TaskForgeColors.Amber)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Jelajahi ${PresetTemplates.templates.size} Template Siap Pakai")
                }
            }
        }
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    val taskMap = remember(tasks) { tasks.associateBy { it.id } }
    val filtered = remember(profiles, searchQuery) {
        if (searchQuery.isBlank()) profiles
        else profiles.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.triggerType.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (profiles.size >= 3) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari profile...", fontSize = 13.sp) },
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
            items(filtered, key = { it.id }) { profile ->
                val triggerType = runCatching { TriggerType.valueOf(profile.triggerType) }
                    .getOrDefault(TriggerType.BATTERY_LEVEL)
                val triggerCfg = decodeTrigger(profile.triggerConfigJson)
                val summary = TriggerMatcher.formatSummary(triggerType, triggerCfg)
                val constraintsCount = ConstraintEvaluator.parseConstraints(profile.constraintsJson).size
                val entryName = taskMap[profile.entryTaskId]?.name ?: "(Task tidak ditemukan)"
                val exitName = profile.exitTaskId?.let { taskMap[it]?.name }

                Card(
                    colors = CardDefaults.cardColors(containerColor = TaskForgeColors.Surface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = if (profile.isCurrentlyActive) TaskForgeColors.Green else TaskForgeColors.Border,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onEdit(profile) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(TaskForgeColors.SurfaceElevated)
                            ) {
                                Icon(
                                    imageVector = triggerIcon(triggerType),
                                    contentDescription = null,
                                    tint = if (profile.enabled) TaskForgeColors.Amber else TaskForgeColors.TextSecondary
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (profile.isCurrentlyActive) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(TaskForgeColors.Green)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = profile.name,
                                        fontWeight = FontWeight.Bold,
                                        color = TaskForgeColors.TextPrimary,
                                        fontSize = 15.sp
                                    )
                                }
                                Text(
                                    text = if (constraintsCount > 0) {
                                        "$summary • +$constraintsCount syarat (${profile.constraintMode})"
                                    } else summary,
                                    color = TaskForgeColors.Teal,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Switch(
                                checked = profile.enabled,
                                onCheckedChange = { onToggle(profile.id, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = TaskForgeColors.Canvas,
                                    checkedTrackColor = TaskForgeColors.Amber
                                )
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "→ Masuk: $entryName",
                                    fontSize = 12.sp,
                                    color = TaskForgeColors.TextPrimary
                                )
                                if (exitName != null) {
                                    Text(
                                        text = "← Keluar: $exitName",
                                        fontSize = 12.sp,
                                        color = TaskForgeColors.TextSecondary
                                    )
                                }
                            }
                            Row {
                                IconButton(onClick = { onTest(profile) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Uji", tint = TaskForgeColors.Amber)
                                }
                                IconButton(onClick = { onDelete(profile) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = TaskForgeColors.TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

fun triggerIcon(type: TriggerType): ImageVector = when (type) {
    TriggerType.APP_OPENED -> Icons.Default.Apps
    TriggerType.HABIT_COMPLETED -> Icons.Default.CheckCircle
    TriggerType.LOCATION_GEOFENCE -> Icons.Default.LocationOn
    TriggerType.TIME -> Icons.Default.Schedule
    TriggerType.INTERVAL -> Icons.Default.Repeat
    TriggerType.BATTERY_LEVEL -> Icons.Default.BatteryAlert
    TriggerType.POWER_STATE -> Icons.Default.Power
    TriggerType.WIFI_STATE -> Icons.Default.Wifi
    TriggerType.BLUETOOTH_DEVICE -> Icons.Default.Bluetooth
    TriggerType.SCREEN_STATE -> Icons.Default.Smartphone
    TriggerType.HEADSET_STATE -> Icons.Default.Headphones
    TriggerType.NOTIFICATION_RECEIVED -> Icons.Default.Notifications
    TriggerType.SHAKE -> Icons.Default.Vibration
    else -> Icons.Default.Bolt
}
