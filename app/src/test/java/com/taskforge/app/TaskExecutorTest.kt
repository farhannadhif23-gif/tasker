package com.taskforge.app

import com.taskforge.app.data.model.ActionCondition
import com.taskforge.app.data.model.ActionStep
import com.taskforge.app.data.model.ActionType
import com.taskforge.app.data.model.ComparisonOp
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.data.repository.BackupManager
import com.taskforge.app.engine.ActionResult
import com.taskforge.app.engine.ActionRunner
import com.taskforge.app.engine.AutomationEvent
import com.taskforge.app.engine.AutomationEventBus
import com.taskforge.app.engine.LogSink
import com.taskforge.app.engine.SystemVariablesSource
import com.taskforge.app.engine.TaskExecutor
import com.taskforge.app.engine.TaskStore
import com.taskforge.app.engine.VariableStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskExecutorTest {

    private class FakeEnv {
        val tasks = mutableMapOf<String, TaskEntity>()
        val globals = mutableMapOf<String, String>()
        val logs = mutableListOf<Triple<String, String, String>>()
        val executedMessages = mutableListOf<String>()
        var systemVars: Map<String, String> = mapOf("%BATT" to "18", "%TIME" to "10:00")

        val executor = TaskExecutor(
            taskStore = object : TaskStore {
                override suspend fun getTaskById(id: String) = tasks[id]
                override suspend fun getTaskByName(name: String) =
                    tasks.values.firstOrNull { it.name.equals(name, ignoreCase = true) }
            },
            variableStore = object : VariableStore {
                override suspend fun getAllGlobalVariables() = globals.toMap()
                override suspend fun setGlobalVariable(name: String, value: String) {
                    globals[name] = value
                }
                override suspend fun deleteGlobalVariable(name: String) {
                    globals.remove(name)
                }
            },
            systemVariables = object : SystemVariablesSource {
                override fun getSnapshot() = systemVars
            },
            actionRunner = object : ActionRunner {
                override suspend fun execute(
                    step: ActionStep,
                    resolvedParams: Map<String, String>,
                    localVars: Map<String, String>,
                    globalVars: Map<String, String>
                ): ActionResult {
                    if (step.type == ActionType.HTTP_REQUEST) {
                        return ActionResult(
                            ok = true,
                            message = "HTTP 200",
                            outputVars = mapOf("%HTTP_STATUS" to "200", "%HTTP_DATA" to """{"ok":true}""")
                        )
                    }
                    val msg = resolvedParams["message"] ?: resolvedParams["text"] ?: step.type.name
                    executedMessages.add("${step.type.name}:$msg")
                    return ActionResult(ok = true, message = msg)
                }
            },
            logSink = object : LogSink {
                override suspend fun recordLog(
                    sourceType: String,
                    sourceName: String,
                    status: String,
                    message: String,
                    durationMs: Long
                ) {
                    logs.add(Triple(sourceName, status, message))
                }
            }
        )

        fun addTask(id: String, name: String, steps: List<ActionStep>): TaskEntity {
            val t = TaskEntity(id = id, projectId = "default", name = name, actionsJson = BackupManager.json.encodeToString(steps))
            tasks[id] = t
            return t
        }
    }

    @Test
    fun `executes nested IF ELSE END_IF branches correctly`() = runTest {
        val env = FakeEnv()
        val task = env.addTask(
            "t1",
            "Branch Test",
            listOf(
                ActionStep(type = ActionType.IF, condition = ActionCondition("%BATT", ComparisonOp.LESS_OR_EQUAL, "20")),
                ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "low")),
                ActionStep(type = ActionType.IF, condition = ActionCondition("%BATT", ComparisonOp.LESS_THAN, "10")),
                ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "critical")),
                ActionStep(type = ActionType.ELSE),
                ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "warning")),
                ActionStep(type = ActionType.END_IF),
                ActionStep(type = ActionType.ELSE),
                ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "ok")),
                ActionStep(type = ActionType.END_IF)
            )
        )

        val res = env.executor.executeTask(task)
        assertTrue(res.success)
        assertEquals(listOf("LOG_MESSAGE:low", "LOG_MESSAGE:warning"), env.executedMessages)
        assertEquals("OK", env.logs.single().second)
    }

    @Test
    fun `executes FOR_LOOP range with DoMaths and local vs global variable scope`() = runTest {
        val env = FakeEnv()
        val task = env.addTask(
            "t2",
            "Loop Math",
            listOf(
                ActionStep(type = ActionType.VAR_SET, params = mapOf("name" to "%sum", "value" to "0")),
                ActionStep(type = ActionType.FOR_LOOP, params = mapOf("varName" to "%i", "items" to "1:4")),
                ActionStep(type = ActionType.VAR_SET, params = mapOf("name" to "%sum", "value" to "%sum + %i", "doMaths" to "true")),
                ActionStep(type = ActionType.END_FOR),
                ActionStep(type = ActionType.VAR_SET, params = mapOf("name" to "%TotalSum", "value" to "%sum")),
                ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "total=%TotalSum"))
            )
        )

        val res = env.executor.executeTask(task)
        assertTrue(res.success)
        assertEquals("10", res.finalLocalVars["%sum"])
        assertEquals("10", env.globals["%TotalSum"])
        assertFalse(env.globals.containsKey("%sum"))
        assertEquals(listOf("LOG_MESSAGE:total=10"), env.executedMessages)
    }

    @Test
    fun `handles VAR_ADD wrapAround, VAR_SPLIT, per-step condition, and STOP`() = runTest {
        val env = FakeEnv()
        val task = env.addTask(
            "t3",
            "Var Ops",
            listOf(
                ActionStep(type = ActionType.VAR_SET, params = mapOf("name" to "%Counter", "value" to "2")),
                ActionStep(type = ActionType.VAR_ADD, params = mapOf("name" to "%Counter", "value" to "2", "wrapAround" to "3")),
                ActionStep(type = ActionType.VAR_SET, params = mapOf("name" to "%csv", "value" to "satu,dua,tiga")),
                ActionStep(type = ActionType.VAR_SPLIT, params = mapOf("name" to "%csv", "splitter" to ",")),
                ActionStep(
                    type = ActionType.LOG_MESSAGE,
                    params = mapOf("message" to "skipped"),
                    condition = ActionCondition("%Counter", ComparisonOp.EQUALS, "99")
                ),
                ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "%Counter:%csv2:%csv_count")),
                ActionStep(type = ActionType.STOP),
                ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "after_stop"))
            )
        )

        val res = env.executor.executeTask(task)
        assertTrue(res.success)
        assertEquals("1", env.globals["%Counter"])
        assertEquals(listOf("LOG_MESSAGE:1:dua:3"), env.executedMessages)
    }

    @Test
    fun `enforces PERFORM_TASK recursion guard`() = runTest {
        val env = FakeEnv()
        val selfTask = env.addTask(
            "t_rec",
            "Recursive",
            listOf(ActionStep(type = ActionType.PERFORM_TASK, params = mapOf("targetTaskId" to "t_rec")))
        )

        val res = env.executor.executeTask(selfTask)
        assertFalse(res.success)
        assertTrue(env.logs.any { it.second == "ERROR" })
    }

    @Test
    fun `executes JSON_PARSE and REGEX_EXTRACT actions into variables`() = runTest {
        val env = FakeEnv()
        val task = env.addTask(
            "t_parse",
            "JSON and Regex",
            listOf(
                ActionStep(
                    type = ActionType.VAR_SET,
                    params = mapOf("name" to "%raw", "value" to """{"data":{"msg":"Kode OTP Anda adalah 849201 berlaku 5 menit"}}""")
                ),
                ActionStep(
                    type = ActionType.JSON_PARSE,
                    params = mapOf("json" to "%raw", "path" to "data.msg", "outputVar" to "%msg")
                ),
                ActionStep(
                    type = ActionType.REGEX_EXTRACT,
                    params = mapOf("input" to "%msg", "pattern" to "\\b(\\d{6})\\b", "group" to "1", "outputVar" to "%OtpCode")
                ),
                ActionStep(
                    type = ActionType.LOG_MESSAGE,
                    params = mapOf("message" to "OTP=%OtpCode")
                )
            )
        )

        val res = env.executor.executeTask(task)
        assertTrue(res.success)
        assertEquals("849201", env.globals["%OtpCode"])
        assertEquals(listOf("LOG_MESSAGE:OTP=849201"), env.executedMessages)
    }

    @Test
    fun `executes TEXT_TRANSFORM and RANDOM_NUMBER accurately`() = runTest {
        val env = FakeEnv()
        val task = env.addTask(
            "t_text_rand",
            "Text and Random",
            listOf(
                ActionStep(type = ActionType.VAR_SET, params = mapOf("name" to "%raw", "value" to "  halo dunia  ")),
                ActionStep(type = ActionType.TEXT_TRANSFORM, params = mapOf("input" to "%raw", "operation" to "TRIM", "outputVar" to "%t1")),
                ActionStep(type = ActionType.TEXT_TRANSFORM, params = mapOf("input" to "%t1", "operation" to "REPLACE", "find" to "dunia", "replaceWith" to "TaskForge", "outputVar" to "%t2")),
                ActionStep(type = ActionType.TEXT_TRANSFORM, params = mapOf("input" to "%t2", "operation" to "UPPERCASE", "outputVar" to "%FinalText")),
                ActionStep(type = ActionType.TEXT_TRANSFORM, params = mapOf("input" to "%FinalText", "operation" to "LENGTH", "outputVar" to "%Len")),
                ActionStep(type = ActionType.RANDOM_NUMBER, params = mapOf("min" to "10", "max" to "20", "outputVar" to "%RandNum"))
            )
        )

        val res = env.executor.executeTask(task)
        assertTrue(res.success)
        assertEquals("HALO TASKFORGE", env.globals["%FinalText"])
        assertEquals("14", env.globals["%Len"])
        val r = env.globals["%RandNum"]!!.toInt()
        assertTrue(r in 10..20)
    }

    @Test
    fun `HTTP_REQUEST keeps HTTP_STATUS and HTTP_DATA out of global Room store`() = runTest {
        val env = FakeEnv()
        val task = env.addTask(
            "t_http",
            "HTTP Test",
            listOf(
                ActionStep(type = ActionType.HTTP_REQUEST, params = mapOf("url" to "https://example.com")),
                ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "code=%HTTP_STATUS data=%HTTP_DATA"))
            )
        )
        val res = env.executor.executeTask(task)
        assertTrue(res.success)
        assertFalse(env.globals.containsKey("%HTTP_STATUS"))
        assertFalse(env.globals.containsKey("%HTTP_DATA"))
        assertEquals(listOf("""LOG_MESSAGE:code=200 data={"ok":true}"""), env.executedMessages)
    }

    @Test
    fun `FOR_LOOP with false condition skips body and disabled ELSE skips else branch`() = runTest {
        val env = FakeEnv()
        val task = env.addTask(
            "t_ctrl",
            "Control Flow Edge",
            listOf(
                ActionStep(
                    type = ActionType.FOR_LOOP,
                    params = mapOf("varName" to "%i", "items" to "1:3"),
                    condition = ActionCondition("%BATT", ComparisonOp.GREATER_THAN, "90")
                ),
                ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "loop_%i")),
                ActionStep(type = ActionType.END_FOR),
                ActionStep(type = ActionType.IF, condition = ActionCondition("%BATT", ComparisonOp.LESS_THAN, "50")),
                ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "if_branch")),
                ActionStep(type = ActionType.ELSE, enabled = false),
                ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "else_branch")),
                ActionStep(type = ActionType.END_IF)
            )
        )
        val res = env.executor.executeTask(task)
        assertTrue(res.success)
        assertEquals(listOf("LOG_MESSAGE:if_branch"), env.executedMessages)
    }

    @Test
    fun `PERFORM_TASK refreshes parent globalVars and RANDOM_NUMBER handles Int MAX_VALUE`() = runTest {
        val env = FakeEnv()
        env.addTask(
            "sub",
            "Sub",
            listOf(ActionStep(type = ActionType.VAR_SET, params = mapOf("name" to "%SubVal", "value" to "updated")))
        )
        val parent = env.addTask(
            "parent",
            "Parent",
            listOf(
                ActionStep(type = ActionType.PERFORM_TASK, params = mapOf("targetTaskId" to "sub")),
                ActionStep(type = ActionType.LOG_MESSAGE, params = mapOf("message" to "sub=%SubVal")),
                ActionStep(
                    type = ActionType.RANDOM_NUMBER,
                    params = mapOf("min" to Int.MAX_VALUE.toString(), "max" to Int.MAX_VALUE.toString(), "outputVar" to "%maxr")
                )
            )
        )
        val res = env.executor.executeTask(parent)
        assertTrue(res.success)
        assertEquals(listOf("LOG_MESSAGE:sub=updated"), env.executedMessages)
        assertEquals(Int.MAX_VALUE.toString(), res.finalLocalVars["%maxr"])
        assertEquals(emptyList<String>(), TaskExecutor.expandLoopItems("999999999999999999999:10"))
    }

    @Test
    fun `AutomationEventBus buffers cold-start events until subscriber collects`() = runTest {
        val bus = AutomationEventBus()
        bus.emit(AutomationEvent.DeviceBooted)
        val received = bus.events.first()
        assertEquals(AutomationEvent.DeviceBooted, received)
    }
}
