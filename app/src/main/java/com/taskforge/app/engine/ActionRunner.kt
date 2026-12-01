package com.taskforge.app.engine

import com.taskforge.app.data.model.ActionStep

data class ActionResult(
    val ok: Boolean = true,
    val message: String = "",
    val outputVars: Map<String, String> = emptyMap()
)

interface ActionRunner {
    suspend fun execute(
        step: ActionStep,
        resolvedParams: Map<String, String>,
        localVars: Map<String, String>,
        globalVars: Map<String, String>
    ): ActionResult
}
