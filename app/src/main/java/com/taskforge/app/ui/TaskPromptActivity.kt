package com.taskforge.app.ui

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
import com.taskforge.app.engine.TaskPromptBridge
import com.taskforge.app.ui.theme.TaskForgeColors
import com.taskforge.app.ui.theme.TaskForgeTheme

class TaskPromptActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val requestId = intent.getStringExtra(EXTRA_REQUEST_ID).orEmpty()
        val req = TaskPromptBridge.getRequest(requestId)
        if (req == null) {
            finish()
            return
        }

        setContent {
            TaskForgeTheme {
                if (req.isMenu) {
                    AlertDialog(
                        onDismissRequest = {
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
                                TaskPromptBridge.cancel(requestId)
                                finish()
                            }) {
                                Text("Batal", color = TaskForgeColors.TextSecondary)
                            }
                        }
                    )
                } else {
                    var value by remember { mutableStateOf(req.defaultValue) }
                    AlertDialog(
                        onDismissRequest = {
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
                                TaskPromptBridge.complete(requestId, value)
                                finish()
                            }) {
                                Text("OK", color = TaskForgeColors.Amber, fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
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

    companion object {
        const val EXTRA_REQUEST_ID = "prompt_request_id"
    }
}
