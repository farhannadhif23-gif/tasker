package com.taskforge.app.engine

import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.ConcurrentHashMap

data class PromptRequest(
    val id: String,
    val isMenu: Boolean,
    val title: String,
    val message: String,
    val defaultValue: String = "",
    val options: List<String> = emptyList()
)

object TaskPromptBridge {
    private val pending = ConcurrentHashMap<String, Pair<PromptRequest, CompletableDeferred<String?>>>()

    fun register(request: PromptRequest): CompletableDeferred<String?> {
        val deferred = CompletableDeferred<String?>()
        pending[request.id] = request to deferred
        return deferred
    }

    fun getRequest(id: String): PromptRequest? = pending[id]?.first

    fun complete(id: String, result: String?) {
        pending.remove(id)?.second?.complete(result)
    }

    fun cancel(id: String) {
        pending.remove(id)?.second?.complete(null)
    }
}
