package com.taskforge.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.taskforge.app.ui.screens.HomeScreen
import com.taskforge.app.ui.screens.PermissionsScreen
import com.taskforge.app.ui.screens.ProfileEditorScreen
import com.taskforge.app.ui.screens.TaskEditorScreen
import com.taskforge.app.ui.theme.TaskForgeTheme
import com.taskforge.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TaskForgeTheme {
                val navController = rememberNavController()
                val mainVm: MainViewModel = viewModel()
                val scope = rememberCoroutineScope()
                var pendingImportReplace by remember { mutableStateOf(false) }

                val exportLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/json")
                ) { uri: Uri? ->
                    if (uri != null) {
                        scope.launch {
                            val result = runCatching {
                                val json = mainVm.exportBackupJson()
                                withContext(Dispatchers.IO) {
                                    contentResolver.openOutputStream(uri)?.use {
                                        it.write(json.toByteArray(Charsets.UTF_8))
                                    } ?: error("Tidak dapat membuka file tujuan")
                                }
                            }
                            result.onSuccess {
                                mainVm.emitMessage("Backup berhasil disimpan ke file")
                            }.onFailure { err ->
                                mainVm.emitMessage("Gagal menyimpan backup: ${err.message}")
                            }
                        }
                    }
                }

                val importLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri != null) {
                        val replace = pendingImportReplace
                        scope.launch {
                            val readResult = runCatching {
                                withContext(Dispatchers.IO) {
                                    contentResolver.openInputStream(uri)
                                        ?.bufferedReader()
                                        ?.use { it.readText() }
                                        ?: error("Tidak dapat membaca file backup")
                                }
                            }
                            readResult.onSuccess { text ->
                                mainVm.importBackupJson(text, replaceExisting = replace)
                            }.onFailure { err ->
                                mainVm.emitMessage("Gagal membaca file backup: ${err.message}")
                            }
                        }
                    }
                }

                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeScreen(
                            viewModel = mainVm,
                            onEditProfile = { pid ->
                                if (pid == null) navController.navigate("profile_editor/new")
                                else navController.navigate("profile_editor/$pid")
                            },
                            onEditTask = { tid -> navController.navigate("task_editor/$tid") },
                            onOpenPermissions = { navController.navigate("permissions") },
                            onExportToSaf = { exportLauncher.launch("taskforge_backup.json") },
                            onImportFromSaf = { replaceExisting ->
                                pendingImportReplace = replaceExisting
                                importLauncher.launch(arrayOf("application/json", "text/*"))
                            }
                        )
                    }
                    composable(
                        route = "profile_editor/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.StringType })
                    ) { backStack ->
                        val arg = backStack.arguments?.getString("id")
                        ProfileEditorScreen(
                            profileId = if (arg == "new") null else arg,
                            viewModel = mainVm,
                            onBack = { navController.popBackStack() },
                            onOpenTaskEditor = { tid -> navController.navigate("task_editor/$tid") }
                        )
                    }
                    composable(
                        route = "task_editor/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.StringType })
                    ) { backStack ->
                        val tid = backStack.arguments?.getString("id").orEmpty()
                        TaskEditorScreen(
                            taskId = tid,
                            viewModel = mainVm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("permissions") {
                        PermissionsScreen(onBack = { navController.popBackStack() })
                    }
                }
            }
        }
    }
}
