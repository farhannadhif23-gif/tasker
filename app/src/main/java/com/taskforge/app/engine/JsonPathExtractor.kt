package com.taskforge.app.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

object JsonPathExtractor {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Supports dot and bracket paths:
     * e.g. "data.amount", "choices[0].message.content", "choices.0.message.content", "items.length"
     */
    fun extract(rawJson: String, path: String): Result<String> {
        return runCatching {
            val root = json.parseToJsonElement(rawJson.trim())
            val segments = tokenizePath(path)
            var current: JsonElement = root

            for (seg in segments) {
                current = when (current) {
                    is JsonObject -> {
                        if (seg == "length" && !current.containsKey("length")) {
                            return@runCatching current.size.toString()
                        }
                        current[seg] ?: throw IllegalArgumentException("Key '$seg' tidak ditemukan di JSON")
                    }
                    is JsonArray -> {
                        if (seg == "length") {
                            return@runCatching current.size.toString()
                        }
                        val idx = seg.toIntOrNull()
                            ?: throw IllegalArgumentException("Indeks array tidak valid: '$seg'")
                        if (idx !in 0 until current.size) {
                            throw IllegalArgumentException("Indeks array $idx di luar batas (ukuran ${current.size})")
                        }
                        current[idx]
                    }
                    else -> throw IllegalArgumentException("Tidak bisa menelusuri '$seg' pada nilai primitif")
                }
            }

            when (current) {
                is JsonNull -> ""
                is JsonPrimitive -> current.contentOrNull ?: current.toString()
                else -> current.toString()
            }
        }
    }

    private fun tokenizePath(path: String): List<String> {
        val cleaned = path.trim().removePrefix("$").removePrefix(".")
        if (cleaned.isEmpty()) return emptyList()
        val normalized = cleaned.replace("[", ".").replace("]", "")
        return normalized.split(".").map { it.trim() }.filter { it.isNotEmpty() }
    }
}
