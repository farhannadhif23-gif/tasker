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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taskforge.app.data.model.HabitEntity
import com.taskforge.app.data.model.ProfileEntity
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.data.repository.AutomationRepository
import com.taskforge.app.engine.AutomationEvent
import com.taskforge.app.ui.theme.TaskForgeColors
import com.taskforge.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onEditProfile: (String?) -> Unit,
    onEditTask: (String) -> Unit,
    onOpenPermissions: () -> Unit,
    onExportToSaf: () -> Unit,
    onImportFromSaf: (Boolean) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showSimulatorDialog by remember { mutableStateOf(false) }
    var showNewTaskDialog by remember { mutableStateOf(false) }
    var showNewVarDialog by remember { mutableStateOf(false) }
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var showHabitEditor by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var pendingDeleteHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var backupPreviewJson by remember { mutableStateOf("") }
    var pendingDeleteProfile by remember { mutableStateOf<ProfileEntity?>(null) }
    var pendingDeleteTask by remember { mutableStateOf<TaskEntity?>(null) }
    var pendingDeleteProjectId by remember { mutableStateOf<String?>(null) }
    var pendingClearLogs by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        containerColor = TaskForgeColors.Canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = TaskForgeColors.Surface,
                    titleContentColor = TaskForgeColors.TextPrimary
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = TaskForgeColors.Amber,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text("TaskForge v4.0", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (state.runtime.isServiceRunning) TaskForgeColors.Green
                                            else TaskForgeColors.TextSecondary
                                        )
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = buildString {
                                        append(if (state.runtime.isServiceRunning) "AKTIF" else "MATI")
                                        if (state.runtime.isAccessibilityRunning) append(" • AUTO-UI")
                                    },
                                    fontSize = 10.sp,
                                    color = if (state.runtime.isServiceRunning) TaskForgeColors.Green
                                    else TaskForgeColors.TextSecondary
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showSimulatorDialog = true }) {
                        Icon(Icons.Default.Science, contentDescription = "Simulator Trigger", tint = TaskForgeColors.Teal)
                    }
                    IconButton(onClick = { showTemplatesSheet = true }) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Template", tint = TaskForgeColors.Amber)
                    }
                    IconButton(onClick = onOpenPermissions) {
                        Icon(Icons.Default.Security, contentDescription = "Izin", tint = TaskForgeColors.Teal)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            backupPreviewJson = viewModel.exportBackupJson()
                            showBackupDialog = true
                        }
                    }) {
                        Icon(Icons.Default.SettingsBackupRestore, contentDescription = "Backup", tint = TaskForgeColors.TextPrimary)
                    }
                    Switch(
                        checked = state.engineEnabled,
                        onCheckedChange = { viewModel.toggleEngine(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TaskForgeColors.Canvas,
                            checkedTrackColor = TaskForgeColors.Amber
                        ),
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            )
        },
        floatingActionButton = {
            if (selectedTab in 0..3) {
                FloatingActionButton(
                    onClick = {
                        when (selectedTab) {
                            0 -> onEditProfile(null)
                            1 -> showNewTaskDialog = true
                            2 -> {
                                editingHabit = null
                                showHabitEditor = true
                            }
                            3 -> showNewVarDialog = true
                        }
                    },
                    containerColor = TaskForgeColors.Amber,
                    contentColor = TaskForgeColors.Canvas
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah")
                }
            }
        },
        bottomBar = {
            ProjectsBar(
                projects = state.projects,
                selectedId = state.selectedProjectId,
                onSelect = viewModel::selectProject,
                onAddProject = { showNewProjectDialog = true },
                onDeleteProject = { pendingDeleteProjectId = it }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val tabTitles = listOf(
                "PROFILE (${state.profiles.size})",
                "TASK (${state.tasks.size})",
                "HABIT (${state.habits.size})",
                "VAR (${state.variables.size})",
                "LOG (${state.logs.size})"
            )
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 4.dp,
                containerColor = TaskForgeColors.Surface,
                contentColor = TaskForgeColors.Amber
            ) {
                tabTitles.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                text = title,
                                fontSize = 11.sp,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            // Compact live dashboard + Favorite Tasks quick bar
            val favTasks = remember(state.allTasks) { state.allTasks.filter { it.isFavorite } }
            val activeCount = remember(state.profiles) { state.profiles.count { it.enabled } }
            val okLogs = remember(state.logs) { state.logs.count { it.status == "OK" } }
            val errLogs = remember(state.logs) { state.logs.count { it.status == "ERROR" } }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TaskForgeColors.Surface)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Aktif: $activeCount",
                        fontSize = 11.sp,
                        color = TaskForgeColors.Amber,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("•", color = TaskForgeColors.Border, fontSize = 11.sp)
                    Text(
                        text = "OK: $okLogs",
                        fontSize = 11.sp,
                        color = TaskForgeColors.Green
                    )
                    if (errLogs > 0) {
                        Text("•", color = TaskForgeColors.Border, fontSize = 11.sp)
                        Text(
                            text = "Err: $errLogs",
                            fontSize = 11.sp,
                            color = TaskForgeColors.Coral
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (state.runtime.isAccessibilityRunning) "Aksesibilitas ON" else "Aksesibilitas OFF",
                        fontSize = 10.sp,
                        color = if (state.runtime.isAccessibilityRunning) TaskForgeColors.Teal else TaskForgeColors.TextSecondary,
                        modifier = Modifier.clickable { onOpenPermissions() }
                    )
                }
                if (favTasks.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        favTasks.forEach { fav ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(TaskForgeColors.AmberDark)
                                    .clickable { viewModel.runTask(fav) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = TaskForgeColors.Amber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = fav.name,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TaskForgeColors.TextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Live running task abort banner
            if (state.runtime.runningTaskId != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TaskForgeColors.CoralDark)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Berjalan: ${state.runtime.runningTaskName ?: "Task"} (langkah ${state.runtime.runningStepIndex + 1})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TaskForgeColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.stopRunningTask() }) {
                        Icon(Icons.Default.Stop, contentDescription = null, tint = TaskForgeColors.Amber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("HENTIKAN", color = TaskForgeColors.Amber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    0 -> ProfilesTab(
                        profiles = state.profiles,
                        tasks = state.allTasks,
                        decodeTrigger = viewModel::decodeTriggerConfig,
                        onToggle = viewModel::setProfileEnabled,
                        onEdit = { onEditProfile(it.id) },
                        onTest = viewModel::testRunProfile,
                        onDelete = { pendingDeleteProfile = it },
                        onOpenTemplates = { showTemplatesSheet = true }
                    )
                    1 -> TasksTab(
                        tasks = state.tasks,
                        decodeActions = viewModel::decodeActions,
                        runningTaskId = state.runtime.runningTaskId,
                        onRun = viewModel::runTask,
                        onEdit = { onEditTask(it.id) },
                        onToggleFavorite = viewModel::toggleTaskFavorite,
                        onDuplicate = viewModel::duplicateTask,
                        onDelete = { pendingDeleteTask = it }
                    )
                    2 -> HabitsTab(
                        habits = state.habits,
                        tasks = state.allTasks,
                        onCheckIn = viewModel::checkInHabit,
                        onResetToday = viewModel::resetHabitToday,
                        onEdit = {
                            editingHabit = it
                            showHabitEditor = true
                        },
                        onDelete = { pendingDeleteHabit = it },
                        onLoadDefaults = viewModel::seedDefaultHabits
                    )
                    3 -> VariablesTab(
                        variables = state.variables,
                        systemVars = state.systemVars,
                        onRefreshSystem = viewModel::refreshSystemVars,
                        onSaveVar = viewModel::setVariable,
                        onDeleteVar = viewModel::deleteVariable
                    )
                    4 -> LogsTab(
                        logs = state.logs,
                        onClear = { pendingClearLogs = true }
                    )
                }
            }
        }
    }

    if (showTemplatesSheet) {
        TemplatesSheet(
            onDismiss = { showTemplatesSheet = false },
            onImport = { templateId ->
                viewModel.importTemplate(templateId)
                showTemplatesSheet = false
            }
        )
    }

    if (showBackupDialog) {
        BackupDialog(
            initialJson = backupPreviewJson,
            onDismiss = { showBackupDialog = false },
            onImportJson = { raw, replace ->
                viewModel.importBackupJson(raw, replace)
                showBackupDialog = false
            },
            onExportFile = {
                showBackupDialog = false
                onExportToSaf()
            },
            onImportFile = { replace ->
                showBackupDialog = false
                onImportFromSaf(replace)
            }
        )
    }

    if (showNewTaskDialog) {
        NameInputDialog(
            title = "Buat Task Baru",
            label = "Nama Task",
            placeholder = "Misal: Mode Hemat Siang",
            onDismiss = { showNewTaskDialog = false },
            onConfirm = { name ->
                showNewTaskDialog = false
                scope.launch {
                    val created = viewModel.createEmptyTask(name)
                    onEditTask(created.id)
                }
            }
        )
    }

    if (showNewVarDialog) {
        VariableEditDialog(
            initialName = "%",
            initialValue = "",
            isNew = true,
            onDismiss = { showNewVarDialog = false },
            onConfirm = { n, v ->
                viewModel.setVariable(n, v)
                showNewVarDialog = false
            }
        )
    }

    if (showNewProjectDialog) {
        NameInputDialog(
            title = "Tambah Project",
            label = "Nama Project",
            placeholder = "Misal: Kantor, Rumah, Mobil",
            onDismiss = { showNewProjectDialog = false },
            onConfirm = { name ->
                viewModel.createProject(name)
                showNewProjectDialog = false
            }
        )
    }

    if (showSimulatorDialog) {
        TriggerSimulatorDialog(
            onDismiss = { showSimulatorDialog = false },
            onSimulate = { evt, lbl ->
                viewModel.simulateEvent(evt, lbl)
                showSimulatorDialog = false
            }
        )
    }

    pendingDeleteProfile?.let { target ->
        ConfirmDeleteDialog(
            title = "Hapus Profile?",
            message = "Profile '${target.name}' akan dihapus permanen.",
            onDismiss = { pendingDeleteProfile = null },
            onConfirm = {
                viewModel.deleteProfile(target.id)
                pendingDeleteProfile = null
            }
        )
    }

    pendingDeleteTask?.let { target ->
        ConfirmDeleteDialog(
            title = "Hapus Task?",
            message = "Task '${target.name}' beserta seluruh langkah aksinya akan dihapus permanen.",
            onDismiss = { pendingDeleteTask = null },
            onConfirm = {
                viewModel.deleteTask(target.id)
                pendingDeleteTask = null
            }
        )
    }

    pendingDeleteProjectId?.let { projId ->
        ConfirmDeleteDialog(
            title = "Hapus Project?",
            message = "Semua Profile dan Task di dalam project ini akan ikut dihapus.",
            onDismiss = { pendingDeleteProjectId = null },
            onConfirm = {
                viewModel.deleteProject(projId)
                pendingDeleteProjectId = null
            }
        )
    }

    if (pendingClearLogs) {
        ConfirmDeleteDialog(
            title = "Bersihkan Semua Log?",
            message = "Seluruh riwayat eksekusi di Run Log akan dihapus.",
            onDismiss = { pendingClearLogs = false },
            onConfirm = {
                viewModel.clearLogs()
                pendingClearLogs = false
            }
        )
    }

    if (showHabitEditor) {
        HabitEditorDialog(
            initial = editingHabit,
            tasks = state.allTasks,
            onDismiss = { showHabitEditor = false },
            onSave = { title, desc, cat, target, linkedId ->
                viewModel.saveHabit(editingHabit, title, desc, cat, target, linkedId)
                showHabitEditor = false
            }
        )
    }

    pendingDeleteHabit?.let { target ->
        ConfirmDeleteDialog(
            title = "Hapus Habit?",
            message = "Habit '${target.title}' beserta riwayat streak-nya akan dihapus.",
            onDismiss = { pendingDeleteHabit = null },
            onConfirm = {
                viewModel.deleteHabit(target.id)
                pendingDeleteHabit = null
            }
        )
    }
}

@Composable
private fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TaskForgeColors.Surface,
        title = { Text(title, color = TaskForgeColors.Coral, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = TaskForgeColors.TextPrimary, fontSize = 13.sp) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Hapus", color = TaskForgeColors.Coral, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TaskForgeColors.TextSecondary)
            }
        }
    )
}

@Composable
private fun TriggerSimulatorDialog(
    onDismiss: () -> Unit,
    onSimulate: (AutomationEvent, String) -> Unit
) {
    var notifText by remember { mutableStateOf("Kode OTP Anda adalah 482910") }
    var appPkg by remember { mutableStateOf("com.mobile.legends") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TaskForgeColors.Surface,
        title = { Text("Simulator Trigger (Uji Profile)", color = TaskForgeColors.Amber, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Kirim event palsu untuk menguji apakah Profile aktif kamu merespons dengan benar:",
                    fontSize = 12.sp,
                    color = TaskForgeColors.TextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onSimulate(AutomationEvent.BatteryChanged(15, false), "Baterai 15%") },
                        colors = ButtonDefaults.buttonColors(containerColor = TaskForgeColors.SurfaceElevated),
                        modifier = Modifier.weight(1f)
                    ) { Text("Batt 15%", fontSize = 11.sp, color = TaskForgeColors.TextPrimary) }
                    Button(
                        onClick = { onSimulate(AutomationEvent.BatteryChanged(96, true), "Baterai 96%") },
                        colors = ButtonDefaults.buttonColors(containerColor = TaskForgeColors.SurfaceElevated),
                        modifier = Modifier.weight(1f)
                    ) { Text("Batt 96%", fontSize = 11.sp, color = TaskForgeColors.TextPrimary) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onSimulate(AutomationEvent.WifiChanged(true, "WiFi_Rumah"), "Wi-Fi ON") },
                        colors = ButtonDefaults.buttonColors(containerColor = TaskForgeColors.SurfaceElevated),
                        modifier = Modifier.weight(1f)
                    ) { Text("Wi-Fi ON", fontSize = 11.sp, color = TaskForgeColors.TextPrimary) }
                    Button(
                        onClick = { onSimulate(AutomationEvent.BluetoothChanged(true, "TWS Buds"), "BT TWS") },
                        colors = ButtonDefaults.buttonColors(containerColor = TaskForgeColors.SurfaceElevated),
                        modifier = Modifier.weight(1f)
                    ) { Text("BT Nyambung", fontSize = 11.sp, color = TaskForgeColors.TextPrimary) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onSimulate(AutomationEvent.ShakeDetected(18f), "Goyang HP") },
                        colors = ButtonDefaults.buttonColors(containerColor = TaskForgeColors.SurfaceElevated),
                        modifier = Modifier.weight(1f)
                    ) { Text("Goyang HP", fontSize = 11.sp, color = TaskForgeColors.TextPrimary) }
                    Button(
                        onClick = { onSimulate(AutomationEvent.PowerChanged(true), "Charger ON") },
                        colors = ButtonDefaults.buttonColors(containerColor = TaskForgeColors.SurfaceElevated),
                        modifier = Modifier.weight(1f)
                    ) { Text("Charger ON", fontSize = 11.sp, color = TaskForgeColors.TextPrimary) }
                }
                OutlinedTextField(
                    value = notifText,
                    onValueChange = { notifText = it },
                    label = { Text("Teks Simulasi Notifikasi WA") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onSimulate(
                            AutomationEvent.NotificationPosted("com.whatsapp", "Budi", notifText),
                            "Notif WA"
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TaskForgeColors.TealDark),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Simulasi Notifikasi WA Masuk", fontSize = 12.sp, color = TaskForgeColors.TextPrimary) }

                OutlinedTextField(
                    value = appPkg,
                    onValueChange = { appPkg = it },
                    label = { Text("Package Simulasi Buka Aplikasi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onSimulate(AutomationEvent.AppChanged(appPkg.trim()), "Buka $appPkg") },
                    colors = ButtonDefaults.buttonColors(containerColor = TaskForgeColors.AmberDark),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Simulasi Aplikasi Dibuka", fontSize = 12.sp, color = TaskForgeColors.Amber) }

                Button(
                    onClick = {
                        onSimulate(
                            AutomationEvent.HabitCompleted("sim_habit", "Minum Air Putih 8 Gelas", 3),
                            "Habit Selesai"
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TaskForgeColors.SurfaceElevated),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Simulasi Habit Selesai", fontSize = 12.sp, color = TaskForgeColors.Teal) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup", color = TaskForgeColors.TextSecondary) }
        }
    )
}

@Composable
private fun ProjectsBar(
    projects: List<com.taskforge.app.data.model.ProjectEntity>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onAddProject: () -> Unit,
    onDeleteProject: (String) -> Unit
) {
    Surface(
        color = TaskForgeColors.Surface,
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .border(width = 1.dp, color = TaskForgeColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = null,
                tint = TaskForgeColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
            projects.forEach { proj ->
                val selected = proj.id == selectedId
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) TaskForgeColors.Amber else TaskForgeColors.SurfaceElevated)
                        .clickable { onSelect(proj.id) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = proj.name,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) TaskForgeColors.Canvas else TaskForgeColors.TextPrimary
                    )
                    if (proj.id != AutomationRepository.DEFAULT_PROJECT_ID && selected) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Hapus project",
                            tint = TaskForgeColors.Canvas,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { onDeleteProject(proj.id) }
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, TaskForgeColors.Border, RoundedCornerShape(16.dp))
                    .clickable { onAddProject() }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = TaskForgeColors.Amber, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(2.dp))
                Text("Project", fontSize = 12.sp, color = TaskForgeColors.Amber)
            }
        }
    }
}

@Composable
fun NameInputDialog(
    title: String,
    label: String,
    placeholder: String,
    initialValue: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TaskForgeColors.Surface,
        title = { Text(title, color = TaskForgeColors.TextPrimary) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                placeholder = { Text(placeholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }) {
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
