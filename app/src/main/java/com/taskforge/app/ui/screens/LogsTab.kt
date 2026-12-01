package com.taskforge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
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
import com.taskforge.app.data.model.RunLogEntity
import com.taskforge.app.ui.theme.TaskForgeColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogsTab(
    logs: List<RunLogEntity>,
    onClear: () -> Unit
) {
    var filter by remember { mutableStateOf("ALL") }
    var search by remember { mutableStateOf("") }
    val timeFmt = remember { SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault()) }

    val filtered = remember(logs, filter, search) {
        logs.filter { log ->
            val tabOk = when (filter) {
                "OK" -> log.status == "OK"
                "ERROR" -> log.status == "ERROR"
                "PROFILE" -> log.sourceType.startsWith("PROFILE")
                else -> true
            }
            val queryOk = search.isBlank() ||
                log.sourceName.contains(search, ignoreCase = true) ||
                log.message.contains(search, ignoreCase = true) ||
                log.sourceType.contains(search, ignoreCase = true)
            tabOk && queryOk
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL" to "Semua", "OK" to "OK", "ERROR" to "Error", "PROFILE" to "Trigger").forEach { (k, lbl) ->
                    FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(lbl, fontSize = 11.sp) })
                }
            }
            IconButton(onClick = onClear) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Bersihkan Log", tint = TaskForgeColors.TextSecondary)
            }
        }

        if (logs.isNotEmpty()) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Cari riwayat log...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Belum ada riwayat eksekusi.", color = TaskForgeColors.TextSecondary)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.id }) { log ->
                    val statusColor = if (log.status == "ERROR") TaskForgeColors.Coral else TaskForgeColors.Green
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(TaskForgeColors.Surface)
                            .border(1.dp, TaskForgeColors.Border, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = log.status,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = statusColor
                                )
                                Text(
                                    text = "[${log.sourceType}] ${log.sourceName}",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = TaskForgeColors.TextPrimary
                                )
                            }
                            Text(
                                text = "${log.durationMs}ms",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = TaskForgeColors.TextSecondary
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(log.message, fontSize = 12.sp, color = TaskForgeColors.TextSecondary)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = timeFmt.format(Date(log.timestamp)),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = TaskForgeColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}
