package com.hvkeyn.ceditneuro.tools

import android.content.Context
import com.hvkeyn.ceditneuro.workspace.Workspace
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.util.Locale

/** Extract the text layer from a PDF so the agent can make a sourced explainer. */
class PaperTextTool(private val context: Context, private val workspace: Workspace) : Tool {
    override val name = "paper_text"
    override val description =
        "Extract the text layer from a project PDF and save it as research/<name>.txt. " +
            "Use it before a paper explainer or a scientific video. It prints page and character counts plus a bounded excerpt. " +
            "It does not OCR a scanned page and does not read formulas, figures, or tables as math; say so when the text is empty or broken. " +
            "Download an arXiv PDF with http_request save_path first if you only have a URL."

    override val parameters = objectSchema(
        properties = mapOf(
            "path" to stringProp("Project-relative .pdf path."),
            "max_chars" to intProp("Excerpt characters to print, 2000 to 20000. Default 12000."),
        ),
        required = listOf("path"),
    )

    override suspend fun execute(args: JsonObject): ToolResult = withContext(Dispatchers.IO) {
        val path = args.stringArg("path")?.trim().orEmpty()
        if (path.isEmpty()) return@withContext ToolResult.error("path is required.")
        if (!path.endsWith(".pdf", ignoreCase = true)) return@withContext ToolResult.error("path must end in .pdf.")
        val file = runCatching { workspace.resolve(path) }.getOrElse {
            return@withContext ToolResult.error(it.message ?: "Bad PDF path.")
        }
        if (!file.isFile) return@withContext ToolResult.error("PDF not found: $path")
        if (file.length() > 80L * 1024L * 1024L) return@withContext ToolResult.error("PDF is larger than 80 MB.")
        PDFBoxResourceLoader.init(context.applicationContext)
        val text = runCatching {
            PDDocument.load(file).use { doc ->
                val pages = doc.numberOfPages
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                    lineSeparator = "\n"
                }
                Triple(pages, stripper.getText(doc), doc.isEncrypted)
            }
        }.getOrElse { error -> return@withContext ToolResult.error("Cannot read this PDF: ${error.message}") }
        val pages = text.first
        val cleaned = clean(text.second)
        if (cleaned.length < 120) {
            return@withContext ToolResult.error(
                "The PDF has only ${cleaned.length} characters of text on $pages page(s). " +
                    "It is probably scanned or image-only. This tool does not OCR it; use a different source or a text copy.",
            )
        }
        val stem = file.nameWithoutExtension.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "paper" }
        val out = workspace.resolve("research/$stem.txt")
        out.parentFile?.mkdirs()
        out.writeText(cleaned, Charsets.UTF_8)
        val max = (args.intArg("max_chars") ?: 12_000).coerceIn(2_000, 20_000)
        ToolResult.ok(
            "PDF: $path\npages=$pages\ntext_chars=${cleaned.length}\nsaved=research/$stem.txt\n" +
                (if (text.third) "WARNING: encrypted PDF; extracted text may be partial.\n" else "") +
                "\n${cleaned.take(max)}",
        )
    }

    private fun clean(raw: String): String = raw
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace(Regex("[ \t]+"), " ")
        .replace(Regex("\n{3,}"), "\n\n")
        .lines()
        .joinToString("\n") { it.trim() }
        .trim()
}
