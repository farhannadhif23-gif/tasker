package com.taskforge.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taskforge.app.data.model.ActionCondition
import com.taskforge.app.data.model.ComparisonOp
import com.taskforge.app.data.model.ConstraintType
import com.taskforge.app.data.model.ProfileConstraint
import com.taskforge.app.data.model.ProfileEntity
import com.taskforge.app.data.model.TriggerConfig
import com.taskforge.app.data.model.TriggerType
import com.taskforge.app.ui.theme.TaskForgeColors
import com.taskforge.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditorScreen(
    profileId: String?,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenTaskEditor: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var initialized by rememberSaveable(profileId) { mutableStateOf(false) }
    var loadedId by rememberSaveable(profileId) { mutableStateOf(profileId ?: UUID.randomUUID().toString()) }
    var name by rememberSaveable(profileId) { mutableStateOf("Profile Baru") }
    var enabled by rememberSaveable(profileId) { mutableStateOf(true) }
    var triggerTypeName by rememberSaveable(profileId) { mutableStateOf(TriggerType.BATTERY_LEVEL.name) }
    var savedParamsJson by rememberSaveable(profileId) { mutableStateOf("") }
    var savedConstraintsJson by rememberSaveable(profileId) { mutableStateOf("") }
    var triggerType by remember { mutableStateOf(runCatching { TriggerType.valueOf(triggerTypeName) }.getOrDefault(TriggerType.BATTERY_LEVEL)) }
    val params = remember {
        mutableStateMapOf<String, String>().apply {
            if (savedParamsJson.isNotEmpty()) {
                putAll(viewModel.decodeTriggerConfig(savedParamsJson).params)
            }
        }
    }
    val constraints = remember {
        mutableStateListOf<ProfileConstraint>().apply {
            if (savedConstraintsJson.isNotEmpty()) {
                addAll(viewModel.decodeConstraints(savedConstraintsJson))
            }
        }
    }
    var constraintMode by rememberSaveable(profileId) { mutableStateOf("ALL") }
    var showAddConstraintDialog by remember { mutableStateOf(false) }
    var entryTaskId by rememberSaveable(profileId) { mutableStateOf("") }
    var exitTaskId by rememberSaveable(profileId) { mutableStateOf<String?>(null) }
    var cooldownStr by rememberSaveable(profileId) { mutableStateOf("10") }
    var priorityStr by rememberSaveable(profileId) { mutableStateOf("5") }
    var showQuickTaskDialog by remember { mutableStateOf(false) }
    var creatingForExitTask by remember { mutableStateOf(false) }

    LaunchedEffect(triggerType, params.toMap(), constraints.toList()) {
        triggerTypeName = triggerType.name
        if (initialized) {
            savedParamsJson = viewModel.encodeTriggerConfig(TriggerConfig(params.toMap()))
            savedConstraintsJson = viewModel.encodeConstraints(constraints.toList())
        }
    }

    LaunchedEffect(profileId) {
        if (initialized) return@LaunchedEffect
        if (profileId != null) {
            val existing = viewModel.getProfile(profileId)
            if (existing != null) {
                loadedId = existing.id
                name = existing.name
                enabled = existing.enabled
                triggerType = runCatching { TriggerType.valueOf(existing.triggerType) }
                    .getOrDefault(TriggerType.BATTERY_LEVEL)
                triggerTypeName = triggerType.name
                params.clear()
                params.putAll(viewModel.decodeTriggerConfig(existing.triggerConfigJson).params)
                constraints.clear()
                constraints.addAll(viewModel.decodeConstraints(existing.constraintsJson))
                savedParamsJson = existing.triggerConfigJson
                savedConstraintsJson = existing.constraintsJson
                constraintMode = existing.constraintMode
                entryTaskId = existing.entryTaskId
                exitTaskId = existing.exitTaskId
                cooldownStr = existing.cooldownSeconds.toString()
                priorityStr = existing.priority.toString()
            }
        } else {
            params.clear()
            params.putAll(viewModel.defaultTriggerConfig(triggerType).params)
            savedParamsJson = viewModel.encodeTriggerConfig(TriggerConfig(params.toMap()))
            savedConstraintsJson = viewModel.encodeConstraints(constraints.toList())
            entryTaskId = state.tasks.firstOrNull()?.id ?: state.allTasks.firstOrNull()?.id.orEmpty()
        }
        initialized = true
    }

    LaunchedEffect(state.allTasks, initialized) {
        if (initialized && entryTaskId.isBlank()) {
            entryTaskId = state.tasks.firstOrNull()?.id ?: state.allTasks.firstOrNull()?.id.orEmpty()
        }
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
                title = { Text(if (profileId == null) "Buat Profile" else "Edit Profile", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            var resolvedEntryId = entryTaskId
                            if (resolvedEntryId.isBlank()) {
                                val created = viewModel.createEmptyTask("$name Task")
                                resolvedEntryId = created.id
                            }
                            val entity = ProfileEntity(
                                id = loadedId,
                                projectId = state.selectedProjectId,
                                name = name.trim().ifEmpty { "Profile Tanpa Nama" },
                                enabled = enabled,
                                triggerType = triggerType.name,
                                triggerConfigJson = viewModel.encodeTriggerConfig(TriggerConfig(params.toMap())),
                                constraintsJson = viewModel.encodeConstraints(constraints.toList()),
                                constraintMode = constraintMode,
                                entryTaskId = resolvedEntryId,
                                exitTaskId = exitTaskId?.takeIf { it.isNotBlank() && triggerType.supportsExitTask },
                                cooldownSeconds = cooldownStr.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                priority = priorityStr.toIntOrNull()?.coerceIn(1, 10) ?: 5
                            )
                            viewModel.saveProfile(entity)
                            onBack()
                        }
                    }) {
                        Icon(Icons.Default.Check, contentDescription = "Simpan", tint = TaskForgeColors.Amber)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama Profile") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(TaskForgeColors.Surface)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text("Profile Aktif", color = TaskForgeColors.TextPrimary, fontWeight = FontWeight.Medium)
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }

            TriggerTypeDropdown(
                selected = triggerType,
                onSelected = { newType ->
                    triggerType = newType
                    params.clear()
                    params.putAll(viewModel.defaultTriggerConfig(newType).params)
                }
            )

            // Dynamic trigger config card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(TaskForgeColors.Surface)
                    .border(1.dp, TaskForgeColors.Border, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Konfigurasi Trigger", fontWeight = FontWeight.SemiBold, color = TaskForgeColors.Amber, fontSize = 13.sp)
                TriggerConfigFields(type = triggerType, params = params)
            }

            // Multi-Constraints (AND / OR) Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(TaskForgeColors.Surface)
                    .border(1.dp, TaskForgeColors.Border, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Syarat Tambahan (${constraints.size})",
                        fontWeight = FontWeight.SemiBold,
                        color = TaskForgeColors.Teal,
                        fontSize = 13.sp
                    )
                    TextButton(onClick = { showAddConstraintDialog = true }) {
                        Text("+ Tambah Syarat", color = TaskForgeColors.Amber, fontSize = 12.sp)
                    }
                }
                if (constraints.isEmpty()) {
                    Text(
                        "Opsional: batasi Profile agar hanya berjalan di jam tertentu, hari tertentu, atau saat variabel/Wi-Fi/Baterai memenuhi syarat.",
                        fontSize = 11.sp,
                        color = TaskForgeColors.TextSecondary
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = constraintMode == "ALL",
                            onClick = { constraintMode = "ALL" },
                            label = { Text("Semua Syarat (AND)", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = constraintMode == "ANY",
                            onClick = { constraintMode = "ANY" },
                            label = { Text("Salah Satu (OR)", fontSize = 11.sp) }
                        )
                    }
                    constraints.forEachIndexed { idx, c ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(TaskForgeColors.SurfaceElevated)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = c.formatSummary(),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = TaskForgeColors.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { constraints.removeAt(idx) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus syarat", tint = TaskForgeColors.Coral)
                            }
                        }
                    }
                }
            }

            TaskSelectorRow(
                label = "Task Masuk (Entry Task)",
                selectedTaskId = entryTaskId,
                tasks = state.allTasks,
                allowNone = false,
                onSelect = { entryTaskId = it },
                onEditSelected = { if (entryTaskId.isNotBlank()) onOpenTaskEditor(entryTaskId) },
                onQuickCreate = {
                    creatingForExitTask = false
                    showQuickTaskDialog = true
                }
            )

            if (triggerType.supportsExitTask) {
                TaskSelectorRow(
                    label = "Task Keluar (Exit Task - Opsional)",
                    selectedTaskId = exitTaskId.orEmpty(),
                    tasks = state.allTasks,
                    allowNone = true,
                    onSelect = { exitTaskId = it.ifBlank { null } },
                    onEditSelected = { exitTaskId?.takeIf { it.isNotBlank() }?.let(onOpenTaskEditor) },
                    onQuickCreate = {
                        creatingForExitTask = true
                        showQuickTaskDialog = true
                    }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = cooldownStr,
                    onValueChange = { cooldownStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Cooldown (detik)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = priorityStr,
                    onValueChange = { priorityStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Prioritas (1–10)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    scope.launch {
                        var resolvedEntryId = entryTaskId
                        if (resolvedEntryId.isBlank()) {
                            val created = viewModel.createEmptyTask("$name Task")
                            resolvedEntryId = created.id
                        }
                        val entity = ProfileEntity(
                            id = loadedId,
                            projectId = state.selectedProjectId,
                            name = name.trim().ifEmpty { "Profile Tanpa Nama" },
                            enabled = enabled,
                            triggerType = triggerType.name,
                            triggerConfigJson = viewModel.encodeTriggerConfig(TriggerConfig(params.toMap())),
                            constraintsJson = viewModel.encodeConstraints(constraints.toList()),
                            constraintMode = constraintMode,
                            entryTaskId = resolvedEntryId,
                            exitTaskId = exitTaskId?.takeIf { it.isNotBlank() && triggerType.supportsExitTask },
                            cooldownSeconds = cooldownStr.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                            priority = priorityStr.toIntOrNull()?.coerceIn(1, 10) ?: 5
                        )
                        viewModel.saveProfile(entity)
                        onBack()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TaskForgeColors.Amber, contentColor = TaskForgeColors.Canvas),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Simpan Profile", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showQuickTaskDialog) {
        NameInputDialog(
            title = if (creatingForExitTask) "Buat Exit Task Baru" else "Buat Entry Task Baru",
            label = "Nama Task",
            placeholder = if (creatingForExitTask) "Misal: Pulihkan Setelan" else "Misal: Aksi Profile",
            onDismiss = { showQuickTaskDialog = false },
            onConfirm = { tName ->
                showQuickTaskDialog = false
                scope.launch {
                    val t = viewModel.createEmptyTask(tName)
                    if (creatingForExitTask) {
                        exitTaskId = t.id
                    } else {
                        entryTaskId = t.id
                    }
                    onOpenTaskEditor(t.id)
                }
            }
        )
    }

    if (showAddConstraintDialog) {
        AddConstraintDialog(
            onDismiss = { showAddConstraintDialog = false },
            onAdd = { added ->
                constraints.add(added)
                showAddConstraintDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TriggerTypeDropdown(
    selected: TriggerType,
    onSelected: (TriggerType) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected.displayName,
            onValueChange = {},
            readOnly = true,
            label = { Text("Jenis Trigger") },
            supportingText = { Text(selected.description) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            TriggerType.entries.forEach { t ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(t.displayName, fontWeight = FontWeight.Medium)
                            Text(t.description, fontSize = 11.sp, color = TaskForgeColors.TextSecondary)
                        }
                    },
                    onClick = {
                        onSelected(t)
                        expanded = false
                    }
                )
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun TriggerConfigFields(
    type: TriggerType,
    params: MutableMap<String, String>
) {
    val context = LocalContext.current
    var showAppPicker by remember { mutableStateOf(false) }

    when (type) {
        TriggerType.LOCATION_GEOFENCE -> {
            val mode = params["mode"] ?: "INSIDE"
            val radius = params["radius"]?.toFloatOrNull() ?: 150f
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == "INSIDE", onClick = { params["mode"] = "INSIDE" }, label = { Text("Saat Masuk Area") })
                FilterChip(selected = mode == "OUTSIDE", onClick = { params["mode"] = "OUTSIDE" }, label = { Text("Saat Keluar Area") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = params["lat"] ?: "",
                    onValueChange = { params["lat"] = it },
                    label = { Text("Latitude") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = params["lng"] ?: "",
                    onValueChange = { params["lng"] = it },
                    label = { Text("Longitude") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedButton(
                onClick = {
                    val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (hasFine || hasCoarse) {
                        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                        val loc = runCatching {
                            lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                                ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                                ?: lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
                        }.getOrNull()
                        if (loc != null) {
                            params["lat"] = String.format(java.util.Locale.US, "%.6f", loc.latitude)
                            params["lng"] = String.format(java.util.Locale.US, "%.6f", loc.longitude)
                            Toast.makeText(context, "Lokasi GPS berhasil diambil", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Lokasi belum tersedia. Aktifkan GPS lalu coba lagi.", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(context, "Izin Lokasi belum diberikan. Buka menu Izin.", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Ambil Lokasi GPS Saat Ini")
            }
            Text("Radius Area: ${radius.roundToInt()} meter", fontSize = 13.sp, color = TaskForgeColors.TextPrimary)
            Slider(
                value = radius.coerceIn(50f, 1000f),
                onValueChange = { params["radius"] = it.roundToInt().toString() },
                valueRange = 50f..1000f
            )
        }

        TriggerType.APP_OPENED -> {
            OutlinedTextField(
                value = params["packageName"] ?: "",
                onValueChange = { params["packageName"] = it },
                label = { Text("Package Aplikasi (pisahkan koma jika lebih dari 1)") },
                placeholder = { Text("Misal: com.google.android.youtube") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(onClick = { showAppPicker = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Pilih dari Aplikasi Terpasang")
            }
            Text(
                "Tips: Aktifkan Layanan Aksesibilitas di menu Izin (perisai) agar trigger ini mendeteksi aplikasi yang dibuka.",
                fontSize = 11.sp,
                color = TaskForgeColors.TextSecondary
            )
        }

        TriggerType.HABIT_COMPLETED -> {
            OutlinedTextField(
                value = params["habitTitle"] ?: "",
                onValueChange = { params["habitTitle"] = it },
                label = { Text("Filter Nama Habit (kosong = semua Habit)") },
                placeholder = { Text("Misal: Minum Air") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        TriggerType.INTERVAL -> {
            val mins = params["minutes"]?.toIntOrNull()?.coerceAtLeast(15) ?: 30
            OutlinedTextField(
                value = params["minutes"] ?: "30",
                onValueChange = { params["minutes"] = it.filter(Char::isDigit) },
                label = { Text("Interval Pengulangan (menit, minimal 15)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(15, 30, 60, 120, 360).forEach { preset ->
                    FilterChip(
                        selected = mins == preset,
                        onClick = { params["minutes"] = preset.toString() },
                        label = { Text("${preset}m") }
                    )
                }
            }
        }

        TriggerType.BLUETOOTH_DEVICE -> {
            val current = params["state"] ?: "CONNECTED"
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = current == "CONNECTED",
                    onClick = { params["state"] = "CONNECTED" },
                    label = { Text("Tersambung") }
                )
                FilterChip(
                    selected = current == "DISCONNECTED",
                    onClick = { params["state"] = "DISCONNECTED" },
                    label = { Text("Terputus") }
                )
            }
            OutlinedTextField(
                value = params["deviceName"] ?: "",
                onValueChange = { params["deviceName"] = it },
                label = { Text("Filter Nama Perangkat (misal Buds / Car, kosong = semua)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        TriggerType.TIME -> {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = params["hour"] ?: "7",
                    onValueChange = { params["hour"] = it.filter(Char::isDigit).take(2) },
                    label = { Text("Jam (0–23)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = params["minute"] ?: "0",
                    onValueChange = { params["minute"] = it.filter(Char::isDigit).take(2) },
                    label = { Text("Menit (0–59)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            val selectedDays = (params["days"] ?: "1,2,3,4,5,6,7")
                .split(",").mapNotNull { it.trim().toIntOrNull() }.toMutableSet()
            val dayNames = listOf(1 to "Sen", 2 to "Sel", 3 to "Rab", 4 to "Kam", 5 to "Jum", 6 to "Sab", 7 to "Min")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                dayNames.forEach { (num, label) ->
                    val active = selectedDays.contains(num)
                    FilterChip(
                        selected = active,
                        onClick = {
                            if (active) selectedDays.remove(num) else selectedDays.add(num)
                            params["days"] = selectedDays.sorted().joinToString(",")
                        },
                        label = { Text(label, fontSize = 11.sp) }
                    )
                }
            }
        }

        TriggerType.BATTERY_LEVEL -> {
            val level = params["level"]?.toIntOrNull() ?: 20
            val op = runCatching { ComparisonOp.valueOf(params["op"] ?: "LESS_OR_EQUAL") }
                .getOrDefault(ComparisonOp.LESS_OR_EQUAL)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    ComparisonOp.LESS_OR_EQUAL to "<=",
                    ComparisonOp.GREATER_OR_EQUAL to ">=",
                    ComparisonOp.EQUALS to "=="
                ).forEach { (candidate, sym) ->
                    FilterChip(
                        selected = op == candidate,
                        onClick = { params["op"] = candidate.name },
                        label = { Text(sym) }
                    )
                }
            }
            Text("Ambang Baterai: $level%", color = TaskForgeColors.TextPrimary, fontSize = 13.sp)
            Slider(
                value = level.toFloat(),
                onValueChange = { params["level"] = it.roundToInt().toString() },
                valueRange = 5f..100f
            )
        }

        TriggerType.POWER_STATE, TriggerType.WIFI_STATE, TriggerType.HEADSET_STATE -> {
            val current = params["state"] ?: "CONNECTED"
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = current == "CONNECTED",
                    onClick = { params["state"] = "CONNECTED" },
                    label = { Text("Terhubung / Terpasang") }
                )
                FilterChip(
                    selected = current == "DISCONNECTED",
                    onClick = { params["state"] = "DISCONNECTED" },
                    label = { Text("Terputus / Dilepas") }
                )
            }
            if (type == TriggerType.WIFI_STATE && current == "CONNECTED") {
                OutlinedTextField(
                    value = params["ssid"] ?: "",
                    onValueChange = { params["ssid"] = it },
                    label = { Text("Filter Nama SSID (kosong = semua Wi-Fi)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        TriggerType.SCREEN_STATE -> {
            val st = params["state"] ?: "UNLOCKED"
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ON" to "Menyala", "OFF" to "Mati", "UNLOCKED" to "Dibuka Kuncinya").forEach { (k, lbl) ->
                    FilterChip(
                        selected = st == k,
                        onClick = { params["state"] = k },
                        label = { Text(lbl) }
                    )
                }
            }
        }

        TriggerType.NOTIFICATION_RECEIVED -> {
            OutlinedTextField(
                value = params["packageFilter"] ?: "",
                onValueChange = { params["packageFilter"] = it },
                label = { Text("Filter Package App (misal: com.whatsapp, kosong = semua)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = params["titleContains"] ?: "",
                onValueChange = { params["titleContains"] = it },
                label = { Text("Judul Mengandung (opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = params["textContains"] ?: "",
                onValueChange = { params["textContains"] = it },
                label = { Text("Isi Teks Mengandung (opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        TriggerType.RINGER_MODE -> {
            val m = params["mode"] ?: "SILENT"
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("NORMAL" to "Normal", "VIBRATE" to "Getar", "SILENT" to "Senyap").forEach { (k, lbl) ->
                    FilterChip(selected = m == k, onClick = { params["mode"] = k }, label = { Text(lbl) })
                }
            }
        }

        TriggerType.VARIABLE_VALUE -> {
            OutlinedTextField(
                value = params["varName"] ?: "%Status",
                onValueChange = { params["varName"] = it },
                label = { Text("Nama Variabel Global (misal %Status)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            val op = runCatching { ComparisonOp.valueOf(params["op"] ?: "EQUALS") }.getOrDefault(ComparisonOp.EQUALS)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(ComparisonOp.EQUALS, ComparisonOp.NOT_EQUALS, ComparisonOp.GREATER_THAN, ComparisonOp.LESS_THAN, ComparisonOp.CONTAINS).forEach { candidate ->
                    FilterChip(selected = op == candidate, onClick = { params["op"] = candidate.name }, label = { Text(candidate.symbol) })
                }
            }
            OutlinedTextField(
                value = params["value"] ?: "",
                onValueChange = { params["value"] = it },
                label = { Text("Nilai Pembanding") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        TriggerType.SHAKE -> {
            val sens = params["sensitivity"]?.toFloatOrNull() ?: 14f
            Text("Sensitivitas Goyang: ${sens.roundToInt()} (lebih kecil = lebih sensitif)", fontSize = 13.sp, color = TaskForgeColors.TextPrimary)
            Slider(
                value = sens,
                onValueChange = { params["sensitivity"] = it.roundToInt().toString() },
                valueRange = 11f..25f
            )
        }

        TriggerType.INTENT_RECEIVED -> {
            OutlinedTextField(
                value = params["profileKey"] ?: "",
                onValueChange = { params["profileKey"] = it },
                label = { Text("Extra 'key' opsional (Broadcast com.taskforge.ACTION_TRIGGER)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        TriggerType.DEVICE_BOOT -> {
            Text(
                "Akan berjalan otomatis setiap perangkat selesai menyala ulang (BOOT_COMPLETED).",
                fontSize = 12.sp,
                color = TaskForgeColors.TextSecondary
            )
        }
    }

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskSelectorRow(
    label: String,
    selectedTaskId: String,
    tasks: List<com.taskforge.app.data.model.TaskEntity>,
    allowNone: Boolean,
    onSelect: (String) -> Unit,
    onEditSelected: () -> Unit,
    onQuickCreate: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = tasks.firstOrNull { it.id == selectedTaskId }?.name
        ?: if (allowNone) "Tidak ada" else "Pilih Task..."

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = Modifier.weight(1f)
        ) {
            OutlinedTextField(
                value = selectedName,
                onValueChange = {},
                readOnly = true,
                label = { Text(label) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                if (allowNone) {
                    DropdownMenuItem(
                        text = { Text("Tidak ada (None)") },
                        onClick = { onSelect(""); expanded = false }
                    )
                }
                tasks.forEach { t ->
                    DropdownMenuItem(
                        text = { Text(t.name) },
                        onClick = { onSelect(t.id); expanded = false }
                    )
                }
            }
        }
        if (selectedTaskId.isNotBlank()) {
            IconButton(onClick = onEditSelected) {
                Icon(Icons.Default.Edit, contentDescription = "Edit Task", tint = TaskForgeColors.Teal)
            }
        }
        IconButton(onClick = onQuickCreate) {
            Icon(Icons.Default.Add, contentDescription = "Buat Task", tint = TaskForgeColors.Amber)
        }
    }
}

@Composable
private fun AddConstraintDialog(
    onDismiss: () -> Unit,
    onAdd: (ProfileConstraint) -> Unit
) {
    var type by remember { mutableStateOf(ConstraintType.TIME_RANGE) }
    var startTime by remember { mutableStateOf("22:00") }
    var endTime by remember { mutableStateOf("06:00") }
    var days by remember { mutableStateOf("1,2,3,4,5") }
    var condLeft by remember { mutableStateOf("%WIFI") }
    var condOp by remember { mutableStateOf(ComparisonOp.EQUALS) }
    var condRight by remember { mutableStateOf("ON") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TaskForgeColors.Surface,
        title = { Text("Tambah Syarat Profile", color = TaskForgeColors.Amber, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ConstraintType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = {
                                Text(
                                    when (t) {
                                        ConstraintType.TIME_RANGE -> "Jam"
                                        ConstraintType.DAYS_OF_WEEK -> "Hari"
                                        ConstraintType.CONDITION -> "Variabel"
                                    },
                                    fontSize = 11.sp
                                )
                            }
                        )
                    }
                }
                when (type) {
                    ConstraintType.TIME_RANGE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = startTime,
                                onValueChange = { startTime = it },
                                label = { Text("Mulai (HH:mm)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = endTime,
                                onValueChange = { endTime = it },
                                label = { Text("Selesai (HH:mm)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    ConstraintType.DAYS_OF_WEEK -> {
                        val selected = days.split(",").mapNotNull { it.trim().toIntOrNull() }.toMutableSet()
                        val dayNames = listOf(1 to "Sen", 2 to "Sel", 3 to "Rab", 4 to "Kam", 5 to "Jum", 6 to "Sab", 7 to "Min")
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            dayNames.forEach { (num, lbl) ->
                                val active = selected.contains(num)
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        if (active) selected.remove(num) else selected.add(num)
                                        days = selected.sorted().joinToString(",")
                                    },
                                    label = { Text(lbl, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                    ConstraintType.CONDITION -> {
                        OutlinedTextField(
                            value = condLeft,
                            onValueChange = { condLeft = it },
                            label = { Text("Variabel (misal %WIFI, %BATT, %SCREEN)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(ComparisonOp.EQUALS, ComparisonOp.NOT_EQUALS, ComparisonOp.LESS_OR_EQUAL, ComparisonOp.GREATER_OR_EQUAL, ComparisonOp.CONTAINS).forEach { op ->
                                FilterChip(selected = condOp == op, onClick = { condOp = op }, label = { Text(op.symbol) })
                            }
                        }
                        OutlinedTextField(
                            value = condRight,
                            onValueChange = { condRight = it },
                            label = { Text("Nilai (misal ON, 30, true)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val c = when (type) {
                    ConstraintType.TIME_RANGE -> ProfileConstraint(type = type, startTime = startTime.trim(), endTime = endTime.trim())
                    ConstraintType.DAYS_OF_WEEK -> ProfileConstraint(type = type, days = days)
                    ConstraintType.CONDITION -> ProfileConstraint(type = type, condition = ActionCondition(condLeft.trim(), condOp, condRight))
                }
                onAdd(c)
            }) { Text("Tambahkan", color = TaskForgeColors.Amber) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal", color = TaskForgeColors.TextSecondary) }
        }
    )
}
