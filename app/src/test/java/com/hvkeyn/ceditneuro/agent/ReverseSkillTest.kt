package com.hvkeyn.ceditneuro.agent

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class ReverseSkillTest {
    @Test
    fun reaIsLeanAndExplicitlyOptional() {
        val text = StarterSkills.skills.getValue("rea")
        assertTrue(text.contains("LeanREA"))
        assertTrue(text.contains("optional desktop MCP"))
        assertTrue(text.contains("38% faster"))
        assertTrue(text.contains("2–4 calls"))
        assertTrue(text.contains("**seen**"))
        assertTrue(text.contains("**unknown**"))
        assertFalse(text.contains("Node 23 and 25 are not supported"))
        assertTrue(text.length <= 12_000)
    }

    @Test
    fun paperExplainerKeepsScienceButNotManim() {
        val text = StarterSkills.skills.getValue("paper-explainer")
        listOf("paper_text", "3Blue1Brown", "Manim", "render_video", "Do not invent", "voiceover")
            .forEach { assertTrue("paper-explainer lacks $it", text.contains(it, ignoreCase = true)) }
        assertTrue(text.length <= 12_000)
    }

    @Test
    fun visualizeInteractiveKeepsTheLessonLoopButNotTheDesktopStudio() {
        val text = StarterSkills.skills.getValue("visualize-interactive")
        listOf("visual_studio", "Three.js", "Kokoro", "isometric", "evidence", "try")
            .forEach { assertTrue("visualize-interactive lacks $it", text.contains(it, ignoreCase = true)) }
        assertTrue(text.length <= 12_000)
    }

    @Test
    fun archifyWritesTypedIrWithoutClaimingNodeValidation() {
        val text = StarterSkills.skills.getValue("archify")
        listOf("typed JSON IR", "upstream", "Node", "architecture", "sequence", "interactive")
            .forEach { assertTrue("archify lacks $it", text.contains(it, ignoreCase = true)) }
        assertTrue(text.length <= 12_000)
    }

    @Test
    fun reelmimicKeeps2dStyleWithoutClaimingTheStudio() {
        val text = StarterSkills.skills.getValue("reelmimic")
        listOf("edenfunf/reelmimic", "rea_video", "watercolor", "render_video", "six", "not installed")
            .forEach { assertTrue("reelmimic lacks $it", text.contains(it, ignoreCase = true)) }
        assertTrue(text.length <= 12_000)
    }

    @Test
    fun cinecodeKeepsFilmProcessWithoutTheDesktopKit() {
        val text = StarterSkills.skills.getValue("cinecode")
        listOf("sarpstar/cinecode", "3–8 beats", "first two seconds", "render_video", "No `Math.random`", "-14 LUFS")
            .forEach { assertTrue("cinecode lacks $it", text.contains(it, ignoreCase = true)) }
        assertTrue(text.length <= 12_000)
    }

    @Test
    fun autoloopIsExplainedAsAPcDaemonNotAPhoneSkill() {
        val text = StarterSkills.skills.getValue("agent-autoloop")
        listOf("not a skill", "Node 24", "Windows port is pending", "agent-autoloop", "approval", "team", "Do not install")
            .forEach { assertTrue("agent-autoloop lacks $it", text.contains(it, ignoreCase = true)) }
        assertTrue(text.length <= 12_000)
    }

    @Test
    fun stageshowKeepsTheFauxUiRulesOnPlainHtml() {
        val text = StarterSkills.skills.getValue("stageshow")
        listOf("faux product UI", "3–7", "stage_review", "render_video", "one hero", "bento", "React")
            .forEach { assertTrue("stageshow lacks $it", text.contains(it, ignoreCase = true)) }
        assertTrue(text.length <= 12_000)
    }

    @Test
    fun reaVideoHasALocalPassAndAPcRoute() {
        val text = StarterSkills.skills.getValue("rea-video")
        listOf("rea_video", "storyboard", "does not classify", "REA-Video", "download_video", "No paid generation")
            .forEach { assertTrue("rea-video lacks $it", text.contains(it, ignoreCase = true)) }
        assertTrue(text.length <= 12_000)
    }

    @Test
    fun oldReaSkillsAreMigrated() {
        val dir = Files.createTempDirectory("rea-migration").toFile()
        java.io.File(dir, "rea.md").writeText("# REA\nREA 6.8.0 is the reference toolkit.\n")
        java.io.File(dir, "reverse-engineering.md").writeText("# Reverse engineering a program\nParanoia is required.\n")
        ResearchSkill.ensure(dir)
        val rea = java.io.File(dir, "rea.md").readText()
        val reverse = java.io.File(dir, "reverse-engineering.md").readText()
        assertTrue(rea.contains("LeanREA"))
        assertTrue(rea.contains("optional desktop MCP"))
        assertTrue(reverse.contains("Fast path (LeanREA pattern)"))
        assertTrue(reverse.contains("rg -uu"))
        assertFalse(reverse.contains("Paranoia"))
    }

    @Test
    fun reverseEngineeringHasABatchedEvidenceFirstPath() {
        val text = StarterSkills.skills.getValue("reverse-engineering")
        assertTrue(text.contains("Fast path (LeanREA pattern)"))
        assertTrue(text.contains("rg -uu"))
        assertTrue(text.contains("**seen**"))
        assertTrue(text.contains("**unknown**"))
        assertTrue(text.contains("Budget **2–4 tool calls**"))
        assertFalse(text.contains("Paranoia"))
        assertTrue(text.length <= 12_000)
    }
}
