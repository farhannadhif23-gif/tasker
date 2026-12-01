package com.taskforge.app

import com.taskforge.app.engine.JsonPathExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonPathExtractorTest {
    private val sampleJson = """
        {
          "data": {
            "currency": "BTC",
            "amount": "94250.50",
            "tags": ["crypto", "spot", "usd"]
          },
          "choices": [
            { "message": { "content": "Halo dari AI!" } }
          ]
        }
    """.trimIndent()

    @Test
    fun `extracts nested objects, array indices, and length`() {
        assertEquals("94250.50", JsonPathExtractor.extract(sampleJson, "data.amount").getOrThrow())
        assertEquals("Halo dari AI!", JsonPathExtractor.extract(sampleJson, "choices[0].message.content").getOrThrow())
        assertEquals("Halo dari AI!", JsonPathExtractor.extract(sampleJson, "choices.0.message.content").getOrThrow())
        assertEquals("spot", JsonPathExtractor.extract(sampleJson, "data.tags[1]").getOrThrow())
        assertEquals("3", JsonPathExtractor.extract(sampleJson, "data.tags.length").getOrThrow())
    }

    @Test
    fun `fails cleanly on missing key or bad index`() {
        assertTrue(JsonPathExtractor.extract(sampleJson, "data.missing").isFailure)
        assertTrue(JsonPathExtractor.extract(sampleJson, "data.tags[99]").isFailure)
    }
}
