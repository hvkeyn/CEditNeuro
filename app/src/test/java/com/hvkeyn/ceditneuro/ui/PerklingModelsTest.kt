package com.hvkeyn.ceditneuro.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerklingModelsTest {
    @Test
    fun allElevenPerklingsModelsArePresent() {
        assertEquals(11, PerklingModels.all.size)
        assertEquals(
            listOf("claude", "cursor", "antigravity", "lmstudio", "codex", "copilot", "ollama", "gemini", "opencode", "cline", "grok"),
            PerklingModels.all.map { it.id },
        )
        PerklingModels.all.forEach { model ->
            assertEquals(16, model.rows.size)
            assertTrue(model.rows.all { it.length == 16 })
            assertTrue(model.palette.isNotEmpty())
            assertTrue(model.eyes.isNotEmpty())
        }
    }

    @Test
    fun rosterExposesThePixelModelsAndKeepsTheDrawChibis() {
        val ids = CompanionRoster.all.mapNotNull { it.pixelModel }.toSet()
        assertEquals(PerklingModels.all.map { it.id }.toSet(), ids)
        assertTrue(CompanionRoster.byId("kira") != null)
        assertTrue(CompanionRoster.byId("perk-claude") != null)
    }
}
