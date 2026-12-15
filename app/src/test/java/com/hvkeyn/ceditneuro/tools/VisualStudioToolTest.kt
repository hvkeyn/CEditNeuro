package com.hvkeyn.ceditneuro.tools

import com.hvkeyn.ceditneuro.workspace.Workspace
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class VisualStudioToolTest {
    @Test
    fun writesAnInteractiveCutawayLesson() = runBlocking {
        val dir = Files.createTempDirectory("visual-studio").toFile()
        try {
            val spec = """{"engine":"spatial","title":"Jet","subtitle":"Air in","parts":[{"id":"fan","label":"Fan","x":60,"y":100,"w":120,"h":120,"color":"#8fa3bf","detail":"Pulls air."},{"id":"core","label":"Core","kind":"cylinder","x":320,"y":110,"w":220,"h":100,"color":"#c58f67"}],"flows":[{"from":"fan","to":"core","label":"air"}],"controls":[{"id":"bypass","label":"Bypass","min":1,"max":10,"value":5,"unit":":1"}],"readouts":[{"label":"Flow","control":"bypass","base":0,"rate":10,"unit":"%"}],"steps":[{"title":"Air enters","caption":"The fan pulls air.","focus":["fan"]},{"title":"Core","caption":"Air enters the core.","focus":["core"],"set":{"bypass":7}}],"quiz":{"question":"More bypass?","options":["Around","Inside"],"answer":0,"why":"More goes around."},"evidence":["Illustrative."]}"""
            val out = VisualStudioTool(Workspace(dir)).execute(buildJsonObject { put("spec", spec) })
            assertTrue(out.content, !out.isError)
            val html = dir.resolve("visual/jet.html").readText()
            assertTrue(html.contains("stage-svg"))
            assertTrue(html.contains("Air enters"))
            assertTrue(html.contains("Now you try"))
            assertTrue(html.contains("speechSynthesis"))
            assertTrue(html.contains("setInterval"))
            assertTrue(out.content.startsWith("```svg"))
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun refusesAFlowToAMissingPart() = runBlocking {
        val dir = Files.createTempDirectory("visual-bad").toFile()
        try {
            val out = VisualStudioTool(Workspace(dir)).execute(buildJsonObject {
                put("spec", """{"parts":[{"id":"a","label":"A"}],"flows":[{"from":"a","to":"ghost"}],"steps":[{"title":"One","caption":"x"}]}""")
            })
            assertTrue(out.isError)
            assertTrue(out.content.contains("missing part"))
        } finally { dir.deleteRecursively() }
    }
}
