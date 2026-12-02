package com.taskforge.app.engine

import com.taskforge.app.data.model.ActionStep
import com.taskforge.app.data.model.ActionType
import com.taskforge.app.data.model.TaskEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.math.min
import kotlin.random.Random

interface TaskStore {
    suspend fun getTaskById(id: String): TaskEntity?
    suspend fun getTaskByName(name: String): TaskEntity?
}

interface VariableStore {
    suspend fun getAllGlobalVariables(): Map<String, String>
    suspend fun setGlobalVariable(name: String, value: String)
    suspend fun deleteGlobalVariable(name: String)
}

interface LogSink {
    suspend fun recordLog(
        sourceType: String,
        sourceName: String,
        status: String,
        message: String,
        durationMs: Long
    )
}

interface HabitStore {
    suspend fun checkInByTitle(title: String, delta: Int): String?
}

data class TaskExecutionResult(
    val success: Boolean,
    val summary: String,
    val executedSteps: Int,
    val finalLocalVars: Map<String, String>,
    val durationMs: Long
)

class TaskExecutor(
    private val taskStore: TaskStore,
    private val variableStore: VariableStore,
    private val systemVariables: SystemVariablesSource,
    private val actionRunner: ActionRunner,
    private val logSink: LogSink,
    private val stateHolder: EngineStateHolder? = null,
    private val onGlobalVariableChanged: ((String, String) -> Unit)? = null,
    private val habitStore: HabitStore? = null
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun executeTaskById(
        taskId: String,
        sourceType: String = "MANUAL",
        sourceName: String? = null,
        initialLocalVars: Map<String, String> = emptyMap(),
        depth: Int = 0
    ): TaskExecutionResult {
        val task = taskStore.getTaskById(taskId)
            ?: return TaskExecutionResult(
                success = false,
                summary = "Task tidak ditemukan ($taskId)",
                executedSteps = 0,
                finalLocalVars = initialLocalVars,
                durationMs = 0L
            )
        return executeTask(task, sourceType, sourceName ?: task.name, initialLocalVars, depth)
    }

    suspend fun executeTask(
        task: TaskEntity,
        sourceType: String = "MANUAL",
        sourceName: String = task.name,
        initialLocalVars: Map<String, String> = emptyMap(),
        depth: Int = 0
    ): TaskExecutionResult {
        val startedAt = System.currentTimeMillis()
        if (depth > MAX_RECURSION_DEPTH) {
            val msg = "Batas rekursi PERFORM_TASK ($MAX_RECURSION_DEPTH) terlampaui pada '${task.name}'"
            logSink.recordLog(sourceType, sourceName, "ERROR", msg, 0L)
            return TaskExecutionResult(false, msg, 0, initialLocalVars, 0L)
        }

        val steps = runCatching {
            json.decodeFromString<List<ActionStep>>(task.actionsJson)
        }.getOrElse {
            val msg = "Gagal membaca daftar aksi '${task.name}': ${it.message}"
            logSink.recordLog(sourceType, sourceName, "ERROR", msg, 0L)
            return TaskExecutionResult(false, msg, 0, initialLocalVars, 0L)
        }

        val localVars = initialLocalVars.toMutableMap()
        val globalVars = variableStore.getAllGlobalVariables().toMutableMap()
        var systemVars = systemVariables.getSnapshot()

        val jumpMap = buildControlFlowMap(steps)
        val loopStack = ArrayDeque<LoopFrame>()
        val runKey = if (depth == 0) UUID.randomUUID().toString() else null
        if (runKey != null) {
            currentCoroutineContext()[Job]?.let { stateHolder?.registerJob(runKey, it) }
        }

        var pc = 0
        var executedCount = 0
        var hasError = false
        val notes = mutableListOf<String>()

        try {
            while (pc < steps.size) {
                currentCoroutineContext().ensureActive()
                if (executedCount >= MAX_STEPS_PER_RUN) {
                    hasError = true
                    notes.add("Dihentikan: batas $MAX_STEPS_PER_RUN langkah tercapai (mencegah infinite loop)")
                    break
                }

                val step = steps[pc]
                if (runKey != null) {
                    stateHolder?.setRunningStep(runKey, task.id, pc, task.name)
                }

                if (!step.enabled) {
                    if (step.type == ActionType.END_FOR) {
                        val matchingFor = jumpMap.endForToFor[pc]
                        if (loopStack.lastOrNull()?.forIndex == matchingFor) {
                            loopStack.removeLast()
                        }
                    }
                    pc = skipDisabledBlockOrStep(step, pc, jumpMap)
                    continue
                }

                if (step.type != ActionType.IF && step.condition != null) {
                    val condOk = ConditionEvaluator.evaluate(step.condition, localVars, globalVars, systemVars)
                    if (!condOk) {
                        pc = if (step.type == ActionType.FOR_LOOP) {
                            (jumpMap.forToEndFor[pc] ?: pc) + 1
                        } else {
                            pc + 1
                        }
                        continue
                    }
                }

                executedCount++
                when (step.type) {
                    ActionType.IF -> {
                        val cond = step.condition
                        val condOk = cond == null ||
                            ConditionEvaluator.evaluate(cond, localVars, globalVars, systemVars)
                        if (condOk) {
                            pc++
                        } else {
                            val elseIdx = jumpMap.ifToElse[pc]
                            val endIdx = jumpMap.ifToEndIf[pc]
                            pc = when {
                                elseIdx != null -> elseIdx + 1
                                endIdx != null -> endIdx + 1
                                else -> pc + 1
                            }
                        }
                    }

                    ActionType.ELSE -> {
                        val endIdx = jumpMap.elseToEndIf[pc]
                        pc = if (endIdx != null) endIdx + 1 else pc + 1
                    }

                    ActionType.END_IF -> {
                        pc++
                    }

                    ActionType.FOR_LOOP -> {
                        val varName = VariableResolver.normalizeName(
                            step.params["varName"].orEmpty().ifBlank { "%item" }
                        )
                        val itemsExpr = VariableResolver.resolve(
                            step.params["items"].orEmpty(),
                            localVars,
                            globalVars,
                            systemVars
                        )
                        val items = expandLoopItems(itemsExpr)
                        val endForIdx = jumpMap.forToEndFor[pc]
                        if (items.isEmpty()) {
                            pc = if (endForIdx != null) endForIdx + 1 else pc + 1
                        } else {
                            loopStack.addLast(LoopFrame(forIndex = pc, varName = varName, items = items, cursor = 0))
                            assignVariable(varName, items[0], localVars, globalVars)
                            pc++
                        }
                    }

                    ActionType.END_FOR -> {
                        val top = loopStack.lastOrNull()
                        val matchingFor = jumpMap.endForToFor[pc]
                        if (top != null && top.forIndex == matchingFor) {
                            val nextCursor = top.cursor + 1
                            if (nextCursor < top.items.size) {
                                loopStack.removeLast()
                                loopStack.addLast(top.copy(cursor = nextCursor))
                                assignVariable(top.varName, top.items[nextCursor], localVars, globalVars)
                                pc = top.forIndex + 1
                            } else {
                                loopStack.removeLast()
                                pc++
                            }
                        } else {
                            pc++
                        }
                    }

                    ActionType.WAIT -> {
                        val ms = VariableResolver.resolve(
                            step.params["durationMs"].orEmpty().ifBlank { "1000" },
                            localVars,
                            globalVars,
                            systemVars
                        ).toLongOrNull()?.coerceIn(0L, 60_000L) ?: 1000L
                        delay(ms)
                        systemVars = systemVariables.getSnapshot()
                        pc++
                    }

                    ActionType.STOP -> {
                        notes.add("Task dihentikan oleh aksi Stop pada langkah ${pc + 1}")
                        break
                    }

                    ActionType.PERFORM_TASK -> {
                        val targetId = step.params["targetTaskId"].orEmpty()
                        val targetName = step.params["targetTaskName"].orEmpty()
                        val target = when {
                            targetId.isNotBlank() -> taskStore.getTaskById(targetId)
                            targetName.isNotBlank() -> taskStore.getTaskByName(targetName)
                            else -> null
                        }
                        if (target == null) {
                            hasError = true
                            notes.add("Sub-task tidak ditemukan")
                        } else {
                            val subResult = executeTask(
                                task = target,
                                sourceType = "SUBTASK",
                                sourceName = "${task.name} -> ${target.name}",
                                initialLocalVars = localVars,
                                depth = depth + 1
                            )
                            if (!subResult.success) hasError = true
                            notes.add("Sub-task '${target.name}': ${subResult.summary}")
                            globalVars.clear()
                            globalVars.putAll(variableStore.getAllGlobalVariables())
                            systemVars = systemVariables.getSnapshot()
                        }
                        pc++
                    }

                    ActionType.VAR_SET -> {
                        val rawName = step.params["name"].orEmpty()
                        if (rawName.isBlank()) {
                            hasError = true
                            notes.add("VAR_SET: nama variabel kosong")
                        } else {
                            val varName = VariableResolver.normalizeName(rawName)
                            val rawValue = step.params["value"].orEmpty()
                            val resolved = VariableResolver.resolve(rawValue, localVars, globalVars, systemVars)
                            val doMaths = step.params["doMaths"] == "true"
                            val append = step.params["append"] == "true"

                            val computed = if (doMaths) {
                                runCatching { MathEvaluator.evaluateFormatted(resolved) }.getOrElse {
                                    hasError = true
                                    notes.add("DoMaths error pada '$resolved': ${it.message}")
                                    resolved
                                }
                            } else {
                                resolved
                            }
                            val finalValue = if (append) {
                                val prev = localVars[varName] ?: globalVars[varName] ?: ""
                                prev + computed
                            } else {
                                computed
                            }
                            assignVariable(varName, finalValue, localVars, globalVars)
                        }
                        pc++
                    }

                    ActionType.VAR_CLEAR -> {
                        val rawName = step.params["name"].orEmpty()
                        if (rawName.isNotBlank()) {
                            val varName = VariableResolver.normalizeName(rawName)
                            localVars.remove(varName)
                            if (VariableResolver.isGlobalVariableName(varName)) {
                                globalVars.remove(varName)
                                variableStore.deleteGlobalVariable(varName)
                            }
                        }
                        pc++
                    }

                    ActionType.VAR_ADD -> {
                        val rawName = step.params["name"].orEmpty()
                        if (rawName.isNotBlank()) {
                            val varName = VariableResolver.normalizeName(rawName)
                            val delta = VariableResolver.resolve(
                                step.params["value"].orEmpty().ifBlank { "1" },
                                localVars,
                                globalVars,
                                systemVars
                            ).toDoubleOrNull() ?: 1.0
                            val wrapAround = step.params["wrapAround"]?.toIntOrNull() ?: 0
                            val current = (localVars[varName] ?: globalVars[varName])?.toDoubleOrNull() ?: 0.0
                            var next = current + delta
                            if (wrapAround > 0) {
                                next = ((next % wrapAround) + wrapAround) % wrapAround
                            }
                            assignVariable(varName, MathEvaluator.formatDouble(next), localVars, globalVars)
                        }
                        pc++
                    }

                    ActionType.VAR_SPLIT -> {
                        val rawName = step.params["name"].orEmpty()
                        val splitter = step.params["splitter"].orEmpty().ifBlank { "," }
                        if (rawName.isNotBlank()) {
                            val varName = VariableResolver.normalizeName(rawName)
                            val sourceVal = localVars[varName] ?: globalVars[varName] ?: systemVars[varName] ?: ""
                            val parts = if (sourceVal.isEmpty()) emptyList() else sourceVal.split(splitter)
                            parts.forEachIndexed { idx, part ->
                                assignVariable("${varName}${idx + 1}", part, localVars, globalVars)
                            }
                            assignVariable("${varName}_count", parts.size.toString(), localVars, globalVars)
                        }
                        pc++
                    }

                    ActionType.JSON_PARSE -> {
                        val rawJson = VariableResolver.resolve(
                            step.params["json"].orEmpty().ifBlank { "%HTTP_DATA" },
                            localVars,
                            globalVars,
                            systemVars
                        )
                        val path = VariableResolver.resolve(
                            step.params["path"].orEmpty(),
                            localVars,
                            globalVars,
                            systemVars
                        )
                        val outVar = VariableResolver.normalizeName(
                            step.params["outputVar"].orEmpty().ifBlank { "%json_val" }
                        )
                        val parsed = JsonPathExtractor.extract(rawJson, path)
                        parsed.onSuccess { value ->
                            assignVariable(outVar, value, localVars, globalVars)
                            notes.add("JSON '$path' -> $outVar")
                        }.onFailure { err ->
                            hasError = true
                            notes.add("JSON_PARSE error: ${err.message}")
                        }
                        pc++
                    }

                    ActionType.REGEX_EXTRACT -> {
                        val input = VariableResolver.resolve(
                            step.params["input"].orEmpty(),
                            localVars,
                            globalVars,
                            systemVars
                        )
                        val pattern = step.params["pattern"].orEmpty()
                        val groupIdx = step.params["group"]?.toIntOrNull()?.coerceAtLeast(0) ?: 1
                        val outVar = VariableResolver.normalizeName(
                            step.params["outputVar"].orEmpty().ifBlank { "%match" }
                        )
                        runCatching {
                            val match = Regex(pattern).find(input)
                            if (match != null) {
                                val extracted = match.groupValues.getOrNull(groupIdx) ?: match.value
                                assignVariable(outVar, extracted, localVars, globalVars)
                                notes.add("Regex cocok -> $outVar")
                            } else {
                                assignVariable(outVar, "", localVars, globalVars)
                                notes.add("Regex tidak menemukan kecocokan")
                            }
                        }.onFailure { err ->
                            hasError = true
                            notes.add("Regex error: ${err.message}")
                        }
                        pc++
                    }

                    ActionType.TEXT_TRANSFORM -> {
                        val input = VariableResolver.resolve(
                            step.params["input"].orEmpty(),
                            localVars,
                            globalVars,
                            systemVars
                        )
                        val op = step.params["operation"].orEmpty().ifBlank { "TRIM" }.uppercase()
                        val outVar = VariableResolver.normalizeName(
                            step.params["outputVar"].orEmpty().ifBlank { "%teks_hasil" }
                        )
                        val transformed = when (op) {
                            "UPPERCASE" -> input.uppercase()
                            "LOWERCASE" -> input.lowercase()
                            "TRIM" -> input.trim()
                            "LENGTH" -> input.length.toString()
                            "REPLACE" -> {
                                val find = VariableResolver.resolve(step.params["find"].orEmpty(), localVars, globalVars, systemVars)
                                val replaceWith = VariableResolver.resolve(step.params["replaceWith"].orEmpty(), localVars, globalVars, systemVars)
                                if (find.isEmpty()) input else input.replace(find, replaceWith)
                            }
                            else -> input
                        }
                        assignVariable(outVar, transformed, localVars, globalVars)
                        pc++
                    }

                    ActionType.RANDOM_NUMBER -> {
                        val minVal = VariableResolver.resolve(
                            step.params["min"].orEmpty().ifBlank { "1" },
                            localVars,
                            globalVars,
                            systemVars
                        ).toIntOrNull() ?: 1
                        val maxVal = VariableResolver.resolve(
                            step.params["max"].orEmpty().ifBlank { "100" },
                            localVars,
                            globalVars,
                            systemVars
                        ).toIntOrNull() ?: 100
                        val lo = kotlin.math.min(minVal, maxVal)
                        val hi = kotlin.math.max(minVal, maxVal)
                        val picked = Random.nextLong(lo.toLong(), hi.toLong() + 1L).toInt().toString()
                        val outVar = VariableResolver.normalizeName(
                            step.params["outputVar"].orEmpty().ifBlank { "%rand" }
                        )
                        assignVariable(outVar, picked, localVars, globalVars)
                        notes.add("Acak ($lo..$hi) -> $outVar=$picked")
                        pc++
                    }

                    ActionType.HABIT_CHECKIN -> {
                        val title = VariableResolver.resolve(
                            step.params["title"].orEmpty(),
                            localVars,
                            globalVars,
                            systemVars
                        ).trim()
                        val delta = VariableResolver.resolve(
                            step.params["delta"].orEmpty().ifBlank { "1" },
                            localVars,
                            globalVars,
                            systemVars
                        ).toIntOrNull()?.coerceAtLeast(1) ?: 1
                        val msg = habitStore?.checkInByTitle(title, delta)
                        if (msg != null) {
                            notes.add(msg)
                            systemVars = systemVariables.getSnapshot()
                        } else {
                            hasError = true
                            notes.add("Habit tidak ditemukan: '$title'")
                        }
                        pc++
                    }

                    else -> {
                        val resolvedParams = step.params.mapValues { (_, v) ->
                            VariableResolver.resolve(v, localVars, globalVars, systemVars)
                        }
                        val result = actionRunner.execute(step, resolvedParams, localVars, globalVars)
                        if (!result.ok) {
                            hasError = true
                        }
                        if (result.message.isNotBlank()) {
                            notes.add(result.message)
                        }
                        result.outputVars.forEach { (k, v) ->
                            val normalized = VariableResolver.normalizeName(k)
                            if (normalized in EPHEMERAL_SYSTEM_OUTPUT_VARS) {
                                localVars[normalized] = v
                            } else {
                                assignVariable(normalized, v, localVars, globalVars)
                            }
                        }
                        systemVars = systemVariables.getSnapshot()
                        pc++
                    }
                }
            }
        } catch (ce: CancellationException) {
            val duration = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
            withContext(NonCancellable) {
                logSink.recordLog(sourceType, sourceName, "ERROR", "Task dibatalkan oleh pengguna", duration)
            }
            throw ce
        } finally {
            if (runKey != null) {
                stateHolder?.clearRunningRun(runKey)
            }
        }

        val duration = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
        val status = if (hasError) "ERROR" else "OK"
        val summary = notes.takeLast(4).joinToString(" | ").ifBlank {
            "Selesai ($executedCount aksi dalam ${duration}ms)"
        }
        logSink.recordLog(sourceType, sourceName, status, summary, duration)
        return TaskExecutionResult(!hasError, summary, executedCount, localVars, duration)
    }

    private suspend fun assignVariable(
        varName: String,
        value: String,
        localVars: MutableMap<String, String>,
        globalVars: MutableMap<String, String>
    ) {
        if (VariableResolver.isGlobalVariableName(varName)) {
            globalVars[varName] = value
            variableStore.setGlobalVariable(varName, value)
            onGlobalVariableChanged?.invoke(varName, value)
        } else {
            localVars[varName] = value
        }
    }

    private fun skipDisabledBlockOrStep(step: ActionStep, pc: Int, jumpMap: ControlFlowMap): Int {
        return when (step.type) {
            ActionType.IF -> (jumpMap.ifToEndIf[pc] ?: pc) + 1
            ActionType.ELSE -> (jumpMap.elseToEndIf[pc] ?: pc) + 1
            ActionType.FOR_LOOP -> (jumpMap.forToEndFor[pc] ?: pc) + 1
            else -> pc + 1
        }
    }

    private data class LoopFrame(
        val forIndex: Int,
        val varName: String,
        val items: List<String>,
        val cursor: Int
    )

    private data class ControlFlowMap(
        val ifToElse: Map<Int, Int>,
        val ifToEndIf: Map<Int, Int>,
        val elseToEndIf: Map<Int, Int>,
        val forToEndFor: Map<Int, Int>,
        val endForToFor: Map<Int, Int>
    )

    private fun buildControlFlowMap(steps: List<ActionStep>): ControlFlowMap {
        val ifStack = ArrayDeque<Int>()
        val forStack = ArrayDeque<Int>()

        val ifToElse = mutableMapOf<Int, Int>()
        val ifToEndIf = mutableMapOf<Int, Int>()
        val elseToEndIf = mutableMapOf<Int, Int>()
        val forToEndFor = mutableMapOf<Int, Int>()
        val endForToFor = mutableMapOf<Int, Int>()

        steps.forEachIndexed { index, step ->
            when (step.type) {
                ActionType.IF -> ifStack.addLast(index)
                ActionType.ELSE -> {
                    val matchingIf = ifStack.lastOrNull()
                    if (matchingIf != null) {
                        ifToElse[matchingIf] = index
                    }
                }
                ActionType.END_IF -> {
                    val matchingIf = ifStack.removeLastOrNull()
                    if (matchingIf != null) {
                        ifToEndIf[matchingIf] = index
                        val matchingElse = ifToElse[matchingIf]
                        if (matchingElse != null) {
                            elseToEndIf[matchingElse] = index
                        }
                    }
                }
                ActionType.FOR_LOOP -> forStack.addLast(index)
                ActionType.END_FOR -> {
                    val matchingFor = forStack.removeLastOrNull()
                    if (matchingFor != null) {
                        forToEndFor[matchingFor] = index
                        endForToFor[index] = matchingFor
                    }
                }
                else -> Unit
            }
        }
        return ControlFlowMap(ifToElse, ifToEndIf, elseToEndIf, forToEndFor, endForToFor)
    }

    companion object {
        const val MAX_STEPS_PER_RUN = 1000
        const val MAX_RECURSION_DEPTH = 10
        private val EPHEMERAL_SYSTEM_OUTPUT_VARS = setOf("%HTTP_STATUS", "%HTTP_DATA")

        fun expandLoopItems(expr: String): List<String> {
            val trimmed = expr.trim()
            if (trimmed.isEmpty()) return emptyList()
            val rangeRegex = Regex("^(-?\\d+):(-?\\d+)(?::(-?\\d+))?$")
            val match = rangeRegex.matchEntire(trimmed)
            if (match != null) {
                val start = match.groupValues[1].toIntOrNull() ?: return emptyList()
                val end = match.groupValues[2].toIntOrNull() ?: return emptyList()
                val rawStep = match.groupValues[3].takeIf { it.isNotEmpty() }?.let {
                    it.toIntOrNull() ?: return emptyList()
                } ?: if (start <= end) 1 else -1
                if (rawStep == 0) return emptyList()
                val out = mutableListOf<String>()
                var cur = start
                if (rawStep > 0) {
                    while (cur <= end && out.size < MAX_STEPS_PER_RUN) {
                        out.add(cur.toString())
                        cur += rawStep
                    }
                } else {
                    while (cur >= end && out.size < MAX_STEPS_PER_RUN) {
                        out.add(cur.toString())
                        cur += rawStep
                    }
                }
                return out
            }
            return trimmed.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }

        fun computeIndentLevels(steps: List<ActionStep>): List<Int> {
            var depth = 0
            return steps.map { step ->
                when (step.type) {
                    ActionType.ELSE -> (depth - 1).coerceAtLeast(0)
                    ActionType.END_IF, ActionType.END_FOR -> {
                        depth = (depth - 1).coerceAtLeast(0)
                        depth
                    }
                    ActionType.IF, ActionType.FOR_LOOP -> {
                        val current = depth
                        depth++
                        current
                    }
                    else -> min(depth, 6)
                }
            }
        }
    }
}
