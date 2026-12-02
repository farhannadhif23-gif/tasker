package com.taskforge.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taskforge.app.engine.PromptRequest
import com.taskforge.app.engine.TaskPromptBridge
import com.taskforge.app.ui.theme.TaskForgeColors
import com.taskforge.app.ui.theme.TaskForgeTheme

class TaskPromptActivity : ComponentActivity() {
    private var activeRequestState = mutableStateOf<PromptRequest?>(null)
    private var resolvedCurrent = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadRequestFromIntent(intent)
        if (activeRequestState.value == null) {
            finish()
            return
        }

        setContent {
            TaskForgeTheme {
                val req = activeRequestState.value
                if (req == null) {
                    finish()
                    return@TaskForgeTheme
                }
                val requestId = req.id
                if (req.isMenu) {
                    AlertDialog(
                        onDismissRequest = {
                            resolvedCurrent = true
                            TaskPromptBridge.cancel(requestId)
                            finish()
                        },
                        containerColor = TaskForgeColors.Surface,
                        title = { Text(req.title, color = TaskForgeColors.Amber, fontWeight = FontWeight.Bold) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                if (req.message.isNotBlank()) {
                                    Text(req.message, fontSize = 13.sp, color = TaskForgeColors.TextSecondary)
                                }
                                req.options.forEach { option ->
                                    Button(
                                        onClick = {
                                            resolvedCurrent = true
                                            TaskPromptBridge.complete(requestId, option)
                                            finish()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = TaskForgeColors.SurfaceElevated,
                                            contentColor = TaskForgeColors.TextPrimary
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(option, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        },
                        confirmButton = {},
                        dismissButton = {
                            TextButton(onClick = {
                                resolvedCurrent = true
                                TaskPromptBridge.cancel(requestId)
                                finish()
                            }) {
                                Text("Batal", color = TaskForgeColors.TextSecondary)
                            }
                        }
                    )
                } else {
                    var value by remember(requestId) { mutableStateOf(req.defaultValue) }
                    AlertDialog(
                        onDismissRequest = {
                            resolvedCurrent = true
                            TaskPromptBridge.cancel(requestId)
                            finish()
                        },
                        containerColor = TaskForgeColors.Surface,
                        title = { Text(req.title, color = TaskForgeColors.Amber, fontWeight = FontWeight.Bold) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                if (req.message.isNotBlank()) {
                                    Text(req.message, fontSize = 13.sp, color = TaskForgeColors.TextSecondary)
                                }
                                OutlinedTextField(
                                    value = value,
                                    onValueChange = { value = it },
                                    singleLine = false,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                resolvedCurrent = true
                                TaskPromptBridge.complete(requestId, value)
                                finish()
                            }) {
                                Text("OK", color = TaskForgeColors.Amber, fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                resolvedCurrent = true
                                TaskPromptBridge.cancel(requestId)
                                finish()
                            }) {
                                Text("Batal", color = TaskForgeColors.TextSecondary)
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val prev = activeRequestState.value
        if (prev != null && !resolvedCurrent) {
            TaskPromptBridge.cancel(prev.id)
        }
        loadRequestFromIntent(intent)
        if (activeRequestState.value == null) {
            finish()
        }
    }

    override fun onDestroy() {
        val current = activeRequestState.value
        if (current != null && !resolvedCurrent && !isChangingConfigurations) {
            TaskPromptBridge.cancel(current.id)
        }
        super.onDestroy()
    }

    private fun loadRequestFromIntent(intent: Intent?) {
        val requestId = intent?.getStringExtra(EXTRA_REQUEST_ID).orEmpty()
        resolvedCurrent = false
        activeRequestState.value = TaskPromptBridge.getRequest(requestId)
    }

    companion object {
        const val EXTRA_REQUEST_ID = "prompt_request_id"
    }
}
