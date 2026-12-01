package com.taskforge.app.engine

object VariableResolver {
    private val varRegex = Regex("%[A-Za-z_][A-Za-z0-9_]*")

    fun normalizeName(name: String): String {
        val trimmed = name.trim()
        return if (trimmed.startsWith("%")) trimmed else "%$trimmed"
    }

    /**
     * Tasker convention: any variable name containing at least one uppercase letter
     * (e.g. %Counter, %STATUS) is global; all-lowercase (e.g. %temp, %item) is local.
     */
    fun isGlobalVariableName(name: String): Boolean {
        val clean = normalizeName(name).removePrefix("%")
        return clean.any { it.isUpperCase() }
    }

    fun resolve(
        input: String,
        localVars: Map<String, String>,
        globalVars: Map<String, String>,
        systemVars: Map<String, String>
    ): String {
        if (!input.contains('%')) return input
        return varRegex.replace(input) { match ->
            val key = match.value
            localVars[key]
                ?: globalVars[key]
                ?: systemVars[key]
                ?: key
        }
    }

    fun isResolvedValueSet(rawToken: String, resolvedValue: String): Boolean {
        if (resolvedValue.isEmpty()) return false
        val trimmed = rawToken.trim()
        if (trimmed.startsWith("%") && resolvedValue == trimmed) return false
        return true
    }
}
