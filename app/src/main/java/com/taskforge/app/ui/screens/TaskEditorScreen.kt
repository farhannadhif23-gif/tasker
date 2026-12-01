package com.taskforge.app.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taskforge.app.data.model.ActionCategory
import com.taskforge.app.data.model.ActionStep
import com.taskforge.app.data.model.ActionType
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.engine.TaskExecutor
import com.taskforge.app.ui.theme.TaskForgeColors
import com.taskforge.app.ui.viewmodel.MainViewModel
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorScreen(
    taskId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var loadedTask by remember { mutableStateOf<TaskEntity?>(null) }
    var taskName by remember { mutableStateOf("") }
    val steps = remember { mutableStateListOf<ActionStep>() }

    var showActionPicker by remember { mutableStateOf(false) }
    var editingStepIndex by remember { mutableStateOf<Int?>(null) }
    var pendingNewStep by remember { mutableStateOf<ActionStep?>(null) }

    LaunchedEffect(taskId) {
        val t = viewModel.getTask(taskId)
        if (t != null) {
            loadedTask = t
            taskName = t.name
            steps.clear()
            steps.addAll(viewModel.decodeActions(t.actionsJson))
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    fun persistTask(navigateBack: Boolean = false) {
        val base = loadedTask ?: TaskEntity(
            id = taskId,
            projectId = state.selectedProjectId,
            name = taskName.ifBlank { "Task Baru" }
        )
        viewModel.saveTask(
            base.copy(
                name = taskName.trim().ifEmpty { "Task Tanpa Nama" },
                actionsJson = viewModel.encodeActions(steps.toList())
            )
        )
        if (navigateBack) onBack()
    }

    BackHandler {
        persistTask(navigateBack = true)
    }

    val isThisTaskRunning = state.runtime.runningTaskId == taskId

    Scaffold(
        containerColor = TaskForgeColors.Canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TaskForgeColors.Surface),
                navigationIcon = {
                    IconButton(onClick = { persistTask(navigateBack = true) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TaskForgeColors.TextPrimary)
                    }
                },
                title = { Text("Edit Task", fontWeight = FontWeight.Bold) },
                actions = {
                    if (isThisTaskRunning) {
                        IconButton(onClick = { viewModel.stopRunningTask() }) {
                            Icon(Icons.Default.Stop, contentDescription = "Hentikan Task", tint = TaskForgeColors.Coral)
                        }
                    } else {
                        IconButton(onClick = {
                            viewModel.runTaskActionsPreview(
                                taskName = taskName.ifBlank { "Task" },
                                taskId = taskId,
                                steps = steps.toList()
                            )
                        }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Jalankan Task", tint = TaskForgeColors.Teal)
                        }
                    }
                    IconButton(onClick = { persistTask(navigateBack = true) }) {
                        Icon(Icons.Default.Check, contentDescription = "Simpan", tint = TaskForgeColors.Amber)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showActionPicker = true },
                containerColor = TaskForgeColors.Amber,
                contentColor = TaskForgeColors.Canvas
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah Aksi")
            }
        }
    ) { innerPadding ->
        val indents = TaskExecutor.computeIndentLevels(steps)
        val runningIdx = if (state.runtime.runningTaskId == taskId) state.runtime.runningStepIndex else -1

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = taskName,
                onValueChange = { taskName = it },
                label = { Text("Nama Task") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )

            if (steps.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Belum ada aksi. Tekan + untuk menambah aksi.", color = TaskForgeColors.TextSecondary)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(steps, key = { _, s -> s.id }) { index, step ->
                        val indentDp = (indents.getOrElse(index) { 0 } * 14).dp
                        val isExecuting = index == runningIdx
                        val borderColor = when {
                            isExecuting -> TaskForgeColors.Amber
                            !step.enabled -> TaskForgeColors.Border
                            step.type.category == ActionCategory.FLOW -> TaskForgeColors.Teal.copy(alpha = 0.5f)
                            else -> TaskForgeColors.Border
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = indentDp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (step.enabled) TaskForgeColors.Surface else TaskForgeColors.Surface.copy(alpha = 0.5f))
                                .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                                .clickable { editingStepIndex = index }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "${index + 1}.",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = if (isExecuting) TaskForgeColors.Amber else TaskForgeColors.TextSecondary,
                                modifier = Modifier.width(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = step.type.displayName,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = if (step.enabled) TaskForgeColors.TextPrimary else TaskForgeColors.TextSecondary
                                )
                                val detail = summarizeStep(step)
                                if (detail.isNotEmpty()) {
                                    Text(
                                        text = detail,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = TaskForgeColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (step.condition != null && step.type != ActionType.IF) {
                                    Text(
                                        text = "JIKA ${step.condition.formatSummary()}",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = TaskForgeColors.Teal
                                    )
                                }
                            }
                            if (index > 0) {
                                IconButton(
                                    onClick = {
                                        val item = steps.removeAt(index)
                                        steps.add(index - 1, item)
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Naik", tint = TaskForgeColors.TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                            if (index < steps.lastIndex) {
                                IconButton(
                                    onClick = {
                                        val item = steps.removeAt(index)
                                        steps.add(index + 1, item)
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Turun", tint = TaskForgeColors.TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                            IconButton(
                                onClick = {
                                    steps.add(index + 1, step.copy(id = UUID.randomUUID().toString()))
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplikat Langkah", tint = TaskForgeColors.TextSecondary, modifier = Modifier.size(15.dp))
                            }
                            Switch(
                                checked = step.enabled,
                                onCheckedChange = { checked -> steps[index] = step.copy(enabled = checked) },
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )
                            IconButton(
                                onClick = { steps.removeAt(index) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = TaskForgeColors.Coral, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showActionPicker) {
        var actionSearch by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showActionPicker = false },
            containerColor = TaskForgeColors.Surface
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    Text("Pilih Aksi (${ActionType.entries.size})", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TaskForgeColors.Amber)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = actionSearch,
                        onValueChange = { actionSearch = it },
                        placeholder = { Text("Cari aksi (misal: klik, wa, telegram, json, volume)...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                ActionCategory.entries.forEach { category ->
                    val itemsForCat = ActionType.entries.filter {
                        it.category == category && (
                            actionSearch.isBlank() ||
                                it.displayName.contains(actionSearch, ignoreCase = true) ||
                                it.summaryHint.contains(actionSearch, ignoreCase = true) ||
                                it.name.contains(actionSearch, ignoreCase = true)
                            )
                    }
                    if (itemsForCat.isNotEmpty()) {
                        item {
                            Text(
                                text = category.title.uppercase(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TaskForgeColors.Teal,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                            )
                        }
                        itemsIndexed(itemsForCat) { _, actionType ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(TaskForgeColors.SurfaceElevated)
                                    .clickable {
                                        showActionPicker = false
                                        val fresh = ActionStep(id = UUID.randomUUID().toString(), type = actionType)
                                        if (actionType in setOf(ActionType.ELSE, ActionType.END_IF, ActionType.END_FOR, ActionType.STOP)) {
                                            steps.add(fresh)
                                        } else {
                                            pendingNewStep = fresh
                                        }
                                    }
                                    .padding(12.dp)
                            ) {
                                Text(actionType.displayName, fontWeight = FontWeight.SemiBold, color = TaskForgeColors.TextPrimary)
                                Text(actionType.summaryHint, fontSize = 11.sp, color = TaskForgeColors.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    val activeStepForDialog = editingStepIndex?.let { steps.getOrNull(it) } ?: pendingNewStep
    if (activeStepForDialog != null) {
        ActionConfigDialog(
            step = activeStepForDialog,
            allTasks = state.allTasks,
            globalVariables = state.variables.map { it.name },
            onDismiss = {
                editingStepIndex = null
                pendingNewStep = null
            },
            onSave = { updated ->
                val idx = editingStepIndex
                if (idx != null && idx in steps.indices) {
                    steps[idx] = updated
                } else {
                    steps.add(updated)
                }
                editingStepIndex = null
                pendingNewStep = null
            }
        )
    }
}

private fun summarizeStep(step: ActionStep): String = when (step.type) {
    ActionType.IF -> step.condition?.formatSummary() ?: "(Kondisi belum diatur)"
    ActionType.FOR_LOOP -> "${step.params["varName"] ?: "%item"} dalam ${step.params["items"] ?: ""}"
    ActionType.WAIT -> "${step.params["durationMs"] ?: "1000"} ms"
    ActionType.PERFORM_TASK -> step.params["targetTaskName"] ?: step.params["targetTaskId"] ?: ""
    ActionType.VAR_SET -> "${step.params["name"] ?: "%var"} = ${step.params["value"] ?: ""}"
    ActionType.VAR_CLEAR -> step.params["name"] ?: ""
    ActionType.VAR_ADD -> "${step.params["name"] ?: "%var"} + ${step.params["value"] ?: "1"}"
    ActionType.VAR_SPLIT -> "${step.params["name"] ?: "%var"} (pemisah '${step.params["splitter"] ?: ","}')"
    ActionType.JSON_PARSE -> "${step.params["path"] ?: ""} -> ${step.params["outputVar"] ?: "%json_val"}"
    ActionType.REGEX_EXTRACT -> "/${step.params["pattern"] ?: ""}/ -> ${step.params["outputVar"] ?: "%match"}"
    ActionType.TEXT_TRANSFORM -> "${step.params["operation"] ?: "TRIM"} -> ${step.params["outputVar"] ?: "%teks_hasil"}"
    ActionType.RANDOM_NUMBER -> "${step.params["min"] ?: "1"}..${step.params["max"] ?: "100"} -> ${step.params["outputVar"] ?: "%rand"}"
    ActionType.HABIT_CHECKIN -> "Check-in '${step.params["title"]?.ifBlank { "Habit pertama" } ?: "Habit pertama"}' (+${step.params["delta"] ?: "1"})"
    ActionType.CLICK_TEXT -> "Klik '${step.params["text"] ?: ""}'"
    ActionType.CLICK_XY -> "Tap (${step.params["x"] ?: "540"}, ${step.params["y"] ?: "960"})"
    ActionType.SWIPE -> "(${step.params["x1"] ?: "540"},${step.params["y1"] ?: "1600"}) -> (${step.params["x2"] ?: "540"},${step.params["y2"] ?: "500"})"
    ActionType.INPUT_TEXT -> step.params["text"] ?: ""
    ActionType.GLOBAL_ACTION -> step.params["action"] ?: "BACK"
    ActionType.NOTIFY -> "${step.params["title"] ?: ""} — ${step.params["text"] ?: ""}"
    ActionType.PROMPT_INPUT -> "${step.params["title"] ?: "Input"} -> ${step.params["outputVar"] ?: "%input"}"
    ActionType.PROMPT_MENU -> "${step.params["options"] ?: ""} -> ${step.params["outputVar"] ?: "%pilihan"}"
    ActionType.REPLY_NOTIFICATION -> "Balas '${step.params["replyText"] ?: ""}'"
    ActionType.DISMISS_NOTIFICATION -> "Hapus notif ${step.params["packageFilter"]?.ifBlank { "(semua)" } ?: "(semua)"}"
    ActionType.FLASH, ActionType.LOG_MESSAGE -> step.params["message"] ?: ""
    ActionType.VIBRATE -> "${step.params["durationMs"] ?: "200"} ms"
    ActionType.SAY_TTS -> step.params["text"] ?: ""
    ActionType.SET_VOLUME -> "${step.params["stream"] ?: "MUSIC"} = ${step.params["percent"] ?: "50"}%"
    ActionType.MEDIA_CONTROL -> step.params["command"] ?: "PLAY_PAUSE"
    ActionType.SET_RINGER_MODE -> step.params["mode"] ?: "NORMAL"
    ActionType.SET_BRIGHTNESS -> if (step.params["mode"] == "AUTO") "Otomatis" else "${step.params["level"] ?: "128"}/255"
    ActionType.FLASHLIGHT -> step.params["mode"] ?: "TOGGLE"
    ActionType.LAUNCH_APP -> step.params["packageName"] ?: ""
    ActionType.OPEN_URL -> step.params["url"] ?: ""
    ActionType.SHARE_TEXT -> step.params["text"] ?: ""
    ActionType.SET_CLIPBOARD -> step.params["text"] ?: ""
    ActionType.WHATSAPP_SEND -> "WA +${step.params["phone"] ?: ""}: ${step.params["message"] ?: ""}"
    ActionType.TELEGRAM_SEND -> "Chat ${step.params["chatId"] ?: ""}: ${step.params["message"] ?: ""}"
    ActionType.HTTP_REQUEST -> "${step.params["method"] ?: "GET"} ${step.params["url"] ?: ""}"
    ActionType.WRITE_FILE, ActionType.READ_FILE -> step.params["fileName"] ?: "output.txt"
    ActionType.SEND_INTENT -> step.params["action"] ?: ""
    else -> ""
}
