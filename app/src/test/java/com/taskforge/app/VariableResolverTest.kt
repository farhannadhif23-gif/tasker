package com.taskforge.app

import com.taskforge.app.engine.VariableResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VariableResolverTest {
    @Test
    fun `resolves local then global then system variables`() {
        val local = mapOf("%x" to "localVal", "%BATT" to "99")
        val global = mapOf("%x" to "globalVal", "%Status" to "AKTIF")
        val system = mapOf("%BATT" to "45", "%TIME" to "08:30")

        val resolved = VariableResolver.resolve(
            input = "x=%x batt=%BATT st=%Status t=%TIME unknown=%NONE",
            localVars = local,
            globalVars = global,
            systemVars = system
        )
        assertEquals("x=localVal batt=99 st=AKTIF t=08:30 unknown=%NONE", resolved)
    }

    @Test
    fun `identifies global vs local variable names using Tasker uppercase rule`() {
        assertTrue(VariableResolver.isGlobalVariableName("%Counter"))
        assertTrue(VariableResolver.isGlobalVariableName("%STATUS"))
        assertTrue(VariableResolver.isGlobalVariableName("myVar"))
        assertFalse(VariableResolver.isGlobalVariableName("%temp"))
        assertFalse(VariableResolver.isGlobalVariableName("%item_1"))
    }
}
