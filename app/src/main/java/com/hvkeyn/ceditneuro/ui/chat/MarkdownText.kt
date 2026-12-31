package com.hvkeyn.ceditneuro.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.hvkeyn.ceditneuro.chat.ChartSheet
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import android.webkit.WebView
import com.hvkeyn.ceditneuro.reader.BookText
import com.hvkeyn.ceditneuro.ui.WebPictureStage
import com.hvkeyn.ceditneuro.ui.editor.ExpandableMarkup
import com.hvkeyn.ceditneuro.ui.editor.MarkupPreview
import com.hvkeyn.ceditneuro.ui.editor.svgAspect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Renders the Markdown the agent already writes: headings, lists, inline code,
 * fenced blocks, quotes, tables, and links. A single newline stays a space, so a
 * reply wrapped for a narrow column reads as a paragraph.
 */
@Composable
fun MarkdownText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    projectRoot: String? = null,
    onOpen: (String) -> Unit = {},
) {
    val blocks = remember(text) { parseMarkdown(text) }
    val linkColor = MaterialTheme.colorScheme.primary
    val codeColor = MaterialTheme.colorScheme.tertiary
    val codeBackground = MaterialTheme.colorScheme.background
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (block in blocks) {
            val drawing = block is MdBlock.Scheme ||
                (block is MdBlock.Code && (isSvgMarkup(block.lang, block.text) || isChartBlock(block.lang)))
            DrawBlock(block, color, linkColor, codeColor, codeBackground, projectRoot, onOpen)
        }
    }
}

@Composable
private fun DrawBlock(
    block: MdBlock,
    color: Color,
    linkColor: Color,
    codeColor: Color,
    codeBackground: Color,
    projectRoot: String?,
    onOpen: (String) -> Unit,
) {
    when (block) {
                is MdBlock.Paragraph -> Text(
                    text = block.inlines.toAnnotated(color, linkColor, codeColor, codeBackground, onOpen),
                    style = MaterialTheme.typography.bodyMedium,
                    color = color,
                )
                is MdBlock.Heading -> Text(
                    text = block.inlines.toAnnotated(color, linkColor, codeColor, codeBackground, onOpen),
                    style = when (block.level) {
                        1 -> MaterialTheme.typography.titleMedium
                        2 -> MaterialTheme.typography.titleSmall
                        else -> MaterialTheme.typography.labelLarge
                    },
                    color = color,
                )
                is MdBlock.Bullets -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    block.items.forEach { item ->
                        ListRow("•", item, color, linkColor, codeColor, codeBackground, onOpen)
                    }
                }
                is MdBlock.Numbered -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    block.items.forEachIndexed { index, item ->
                        ListRow("${index + 1}.", item, color, linkColor, codeColor, codeBackground, onOpen)
                    }
                }
                is MdBlock.Code -> when {
                    isSvgMarkup(block.lang, block.text) -> SvgDrawing(block.text)
                    isHtmlBlock(block.lang, block.text) -> HtmlDrawing(block.text)
                    isChartBlock(block.lang) -> ChartDrawing(block.text)
                    else -> CodeBlock(block.lang, block.text, color)
                }
                is MdBlock.Scheme -> SchemeDrawing(block.path, projectRoot, linkColor, onOpen)
                is MdBlock.Quote -> Row(modifier = Modifier.height(IntrinsicSize.Min).fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 2.dp)
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)),
                    )
                    Text(
                        text = block.inlines.toAnnotated(color, linkColor, codeColor, codeBackground, onOpen),
                        style = MaterialTheme.typography.bodyMedium,
                        color = color,
                        modifier = Modifier.padding(start = 8.dp).weight(1f),
                    )
                }
                MdBlock.Rule -> HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                is MdBlock.Table -> {
                    val drawn = ChartSheet.fromTable(
                        block.header.map { inlineText(it) },
                        block.rows.map { row -> row.map { inlineText(it) } },
                    )
                    if (drawn != null) ChartDrawing(drawn)
                    TableBlock(block, color, linkColor, codeColor, codeBackground, onOpen)
                }
            }
}

private fun inlineText(nodes: List<MdInline>): String = buildString {
    fun walk(list: List<MdInline>) {
        for (node in list) {
            when (node) {
                is MdInline.Text -> append(node.value)
                is MdInline.Code -> append(node.value)
                is MdInline.Bold -> walk(node.children)
                is MdInline.Italic -> walk(node.children)
                is MdInline.Link -> walk(node.children)
            }
        }
    }
    walk(nodes)
}

@Composable
private fun ListRow(
    marker: String,
    item: List<MdInline>,
    color: Color,
    linkColor: Color,
    codeColor: Color,
    codeBackground: Color,
    onOpen: (String) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            text = marker,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(if (marker == "•") 16.dp else 24.dp),
        )
        Text(
            text = item.toAnnotated(color, linkColor, codeColor, codeBackground, onOpen),
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HtmlDrawing(markup: String) {
    val density = LocalDensity.current
    val fixedDp = remember(markup) {
        Regex("""data-card-height-dp\s*=\s*["'](\d+)["']""")
            .find(markup)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(96, 600)
    }
    val fixedPx = fixedDp?.let { with(density) { it.dp.roundToPx() } }
    var heightPx by remember(markup) { mutableIntStateOf(fixedPx ?: 0) }
    var fittedWidth by remember(markup) { mutableIntStateOf(0) }
    var wide by remember(markup) { mutableStateOf(false) }
    var web by remember(markup) { mutableStateOf<WebView?>(null) }
    var zoomed by remember(markup) { mutableStateOf<WebView?>(null) }
    var open by remember(markup) { mutableStateOf(false) }
    val height = with(density) {
        if (heightPx <= 0) 96.dp else heightPx.toDp().coerceIn(80.dp, 4800.dp)
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (wide) {
                Text(
                    text = "Wide table",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
                IconButton(
                    onClick = { web?.let { it.scrollBy(-(it.width * 0.6f).toInt().coerceAtLeast(1), 0) } },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowLeft,
                        contentDescription = "Scroll table left",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = { web?.let { it.scrollBy((it.width * 0.6f).toInt().coerceAtLeast(1), 0) } },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowRight,
                        contentDescription = "Scroll table right",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = { open = true },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.height(36.dp),
            ) {
                Icon(Icons.Default.ZoomIn, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Zoom", style = MaterialTheme.typography.labelMedium)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(8.dp)),
        ) {
            MarkupPreview(
                kind = "html",
                text = markup,
                baseDir = null,
                modifier = Modifier.fillMaxSize(),
                onTap = { open = true },
                allowZoom = false,
                onContentHeight = { contentPx, _, widthPx ->
                    // WebView reports a document height that itself grows with the view
                    // height (font autosizing), so re-measuring after a resize spirals
                    // into a huge white gap. The first measurement at a small probe
                    // height is accurate: fit once per width and keep that height.
                    if (fixedDp != null || contentPx <= 0 || widthPx <= 0) return@MarkupPreview
                    if (widthPx == fittedWidth) return@MarkupPreview
                    fittedWidth = widthPx
                    heightPx = (contentPx + 16).coerceAtMost(with(density) { 4800.dp.roundToPx() })
                },
                onView = { web = it },
                onHorizontalOverflow = { wide = it },
            )
        }
    }
    if (open) {
        WebPictureStage(onClose = { open = false }) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    MarkupPreview(
                        kind = "html",
                        text = markup,
                        baseDir = null,
                        modifier = Modifier.fillMaxSize(),
                        allowZoom = true,
                        onView = { zoomed = it },
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1B1B1B))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Pinch to zoom, drag to pan",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { zoomed?.let { it.scrollBy(-(it.width * 0.6f).toInt().coerceAtLeast(1), 0) } }) {
                        Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Pan left", tint = Color.White)
                    }
                    IconButton(onClick = { zoomed?.let { it.scrollBy((it.width * 0.6f).toInt().coerceAtLeast(1), 0) } }) {
                        Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Pan right", tint = Color.White)
                    }
                    IconButton(onClick = { zoomed?.zoomOut() }) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out", tint = Color.White)
                    }
                    IconButton(onClick = { zoomed?.zoomIn() }) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun SvgDrawing(markup: String) {
    val aspect = remember(markup) { svgAspect(markup) }
    val replayMs = remember(markup) { svgReplayMs(markup) }
    var generation by remember(markup) { mutableIntStateOf(0) }
    LaunchedEffect(markup, replayMs) {
        val wait = replayMs ?: return@LaunchedEffect
        while (true) {
            delay(wait)
            generation++
        }
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp)),
    ) {
        key(generation) {
            ExpandableMarkup(
                kind = "svg",
                text = markup,
                baseDir = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height((maxWidth * aspect).coerceIn(160.dp, 720.dp)),
            )
        }
    }
}

/** A finite SVG animation is re-created after it ends, so it gets a five-second pause and starts over. */
internal fun svgReplayMs(markup: String): Long? {
    val animated = Regex("""@keyframes|animation\s*:|<animate\b|<animateTransform\b""", RegexOption.IGNORE_CASE)
        .containsMatchIn(markup)
    if (!animated) return null
    val durations = Regex("""([0-9]+(?:\.[0-9]+)?)\s*(ms|s)\b""", RegexOption.IGNORE_CASE)
        .findAll(markup)
        .mapNotNull { match ->
            val value = match.groupValues[1].toDoubleOrNull() ?: return@mapNotNull null
            if (match.groupValues[2].equals("ms", ignoreCase = true)) value.toLong() else (value * 1000).toLong()
        }
        .toList()
    val duration = durations.maxOrNull() ?: 2000L
    return (duration + 5_000L).coerceAtLeast(5_000L)
}

@Composable
private fun SchemeDrawing(
    path: String,
    projectRoot: String?,
    linkColor: Color,
    onOpen: (String) -> Unit,
) {
    var markup by remember(path, projectRoot) { mutableStateOf<String?>(null) }
    LaunchedEffect(path, projectRoot) {
        markup = withContext(Dispatchers.IO) {
            val file = ChatLinks.file(projectRoot, path) ?: return@withContext null
            if (file.length() !in 1..400_000) return@withContext null
            val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return@withContext null
            text.takeIf { BookText.isSvgBytes(text.toByteArray(Charsets.UTF_8)) }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        markup?.let { SvgDrawing(it) }
        Text(
            text = path.substringAfterLast('/'),
            color = linkColor,
            textDecoration = TextDecoration.Underline,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.clickable { onOpen(path) },
        )
    }
}

@Composable
private fun CodeBlock(lang: String, text: String, color: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        if (lang.isNotBlank()) {
            Text(
                text = lang,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Text(
            text = text.ifEmpty { " " },
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = color,
            softWrap = false,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        )
    }
}

@Composable
private fun TableBlock(
    table: MdBlock.Table,
    color: Color,
    linkColor: Color,
    codeColor: Color,
    codeBackground: Color,
    onOpen: (String) -> Unit,
) {
    val columns = maxOf(table.header.size, table.rows.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)
    val scroll = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll),
    ) {
        Column(modifier = Modifier.width((140 * columns).dp)) {
            TableRow(table.header, color, linkColor, codeColor, codeBackground, onOpen, header = true)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            table.rows.forEach { row ->
                TableRow(row, color, linkColor, codeColor, codeBackground, onOpen, header = false)
            }
        }
    }
    if (columns >= 4) {
        Text(
            "Swipe the table horizontally →",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TableRow(
    cells: List<List<MdInline>>,
    color: Color,
    linkColor: Color,
    codeColor: Color,
    codeBackground: Color,
    onOpen: (String) -> Unit,
    header: Boolean,
) {
    Row(modifier = Modifier.padding(vertical = 3.dp)) {
        cells.forEach { cell ->
            Text(
                text = cell.toAnnotated(color, linkColor, codeColor, codeBackground, onOpen),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = color,
                modifier = Modifier.width(140.dp).padding(end = 8.dp),
            )
        }
    }
}

private fun List<MdInline>.toAnnotated(
    color: Color,
    linkColor: Color,
    codeColor: Color,
    codeBackground: Color,
    onOpen: (String) -> Unit,
): AnnotatedString = buildAnnotatedString {
    fun write(nodes: List<MdInline>, bold: Boolean, italic: Boolean) {
        for (node in nodes) {
            when (node) {
                is MdInline.Text -> withStyle(
                    SpanStyle(
                        color = color,
                        fontWeight = if (bold) FontWeight.SemiBold else null,
                        fontStyle = if (italic) FontStyle.Italic else null,
                    ),
                ) { append(node.value) }
                is MdInline.Code -> withStyle(
                    SpanStyle(
                        color = codeColor,
                        background = codeBackground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 0.92.em,
                    ),
                ) { append(node.value) }
                is MdInline.Bold -> write(node.children, bold = true, italic = italic)
                is MdInline.Italic -> write(node.children, bold = bold, italic = true)
                is MdInline.Link -> withLink(
                    LinkAnnotation.Clickable(
                        tag = node.url,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                                fontWeight = if (bold) FontWeight.SemiBold else null,
                                fontStyle = if (italic) FontStyle.Italic else null,
                            ),
                        ),
                        linkInteractionListener = { onOpen(node.url) },
                    ),
                ) { write(node.children, bold, italic) }
            }
        }
    }
    write(this@toAnnotated, bold = false, italic = false)
}

private sealed class MdBlock {
    data class Paragraph(val inlines: List<MdInline>) : MdBlock()
    data class Heading(val level: Int, val inlines: List<MdInline>) : MdBlock()
    data class Bullets(val items: List<List<MdInline>>) : MdBlock()
    data class Numbered(val items: List<List<MdInline>>) : MdBlock()
    data class Code(val lang: String, val text: String) : MdBlock()
    data class Scheme(val path: String) : MdBlock()
    data class Quote(val inlines: List<MdInline>) : MdBlock()
    data object Rule : MdBlock()
    data class Table(val header: List<List<MdInline>>, val rows: List<List<List<MdInline>>>) : MdBlock()
}

private sealed class MdInline {
    data class Text(val value: String) : MdInline()
    data class Code(val value: String) : MdInline()
    data class Bold(val children: List<MdInline>) : MdInline()
    data class Italic(val children: List<MdInline>) : MdInline()
    data class Link(val children: List<MdInline>, val url: String) : MdInline()
}

private fun parseMarkdown(text: String): List<MdBlock> {
    val lines = text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val blocks = ArrayList<MdBlock>()
    var i = 0
    while (i < lines.size) {
        val trimmed = lines[i].trim()
        if (trimmed.isEmpty()) {
            i++
            continue
        }
        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            val fence = if (trimmed.startsWith("```")) "```" else "~~~"
            val lang = trimmed.removePrefix(fence).trim()
            val body = StringBuilder()
            i++
            while (i < lines.size && !lines[i].trimStart().startsWith(fence)) {
                if (body.isNotEmpty()) body.append('\n')
                body.append(lines[i])
                i++
            }
            if (i < lines.size) i++
            blocks += MdBlock.Code(lang, body.toString().trimEnd())
            continue
        }
        if (trimmed.startsWith("<svg", ignoreCase = true) ||
            (trimmed.startsWith("<?xml", ignoreCase = true) && trimmed.contains("<svg", ignoreCase = true))
        ) {
            val body = StringBuilder()
            while (i < lines.size) {
                if (body.isNotEmpty()) body.append('\n')
                body.append(lines[i])
                val closed = lines[i].contains("</svg>", ignoreCase = true)
                i++
                if (closed) break
            }
            blocks += MdBlock.Code("svg", body.toString().trimEnd())
            continue
        }
        val heading = headingLevel(trimmed)
        if (heading != null) {
            blocks += MdBlock.Heading(heading, inlines(trimmed.drop(heading).trim()))
            i++
            continue
        }
        if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
            blocks += MdBlock.Rule
            i++
            continue
        }
        if (trimmed.startsWith(">")) {
            val quote = StringBuilder()
            while (i < lines.size && lines[i].trimStart().startsWith(">")) {
                val piece = lines[i].trimStart().removePrefix(">").trim()
                if (quote.isNotEmpty() && piece.isNotEmpty()) quote.append(' ')
                quote.append(piece)
                i++
            }
            blocks += MdBlock.Quote(inlines(quote.toString()))
            continue
        }
        if (trimmed.contains('|') && i + 1 < lines.size && isTableSep(lines[i + 1])) {
            val header = splitRow(trimmed).map { inlines(it) }
            i += 2
            val rows = ArrayList<List<List<MdInline>>>()
            while (i < lines.size && lines[i].contains('|') && lines[i].isNotBlank()) {
                rows += splitRow(lines[i]).map { inlines(it) }
                i++
            }
            blocks += MdBlock.Table(header, rows)
            continue
        }
        val marker = listMarker(trimmed)
        if (marker != null) {
            val ordered = marker.second
            val items = ArrayList<String>()
            while (i < lines.size) {
                val current = lines[i].trim()
                val next = listMarker(current)
                if (next != null && next.second == ordered) {
                    items += next.first
                    i++
                    continue
                }
                if (items.isNotEmpty() && current.isNotEmpty() &&
                    (lines[i].startsWith("  ") || lines[i].startsWith("\t")) &&
                    next == null
                ) {
                    items[items.lastIndex] = items.last() + " " + current
                    i++
                    continue
                }
                break
            }
            val parsed = items.map { inlines(it) }
            blocks += if (ordered) MdBlock.Numbered(parsed) else MdBlock.Bullets(parsed)
            continue
        }
        val paragraph = StringBuilder()
        while (i < lines.size && !isBlockStart(lines, i)) {
            val raw = lines[i]
            val piece = raw.trim()
            if (piece.isEmpty()) break
            val hardBreak = raw.endsWith("  ") || raw.trimEnd().endsWith("\\")
            val content = if (hardBreak) piece.removeSuffix("\\").trimEnd() else piece
            if (paragraph.isNotEmpty() && !paragraph.endsWith('\n')) paragraph.append(' ')
            paragraph.append(content)
            if (hardBreak) paragraph.append('\n')
            i++
        }
        if (paragraph.isNotEmpty()) blocks += MdBlock.Paragraph(inlines(paragraph.toString()))
        else i++
    }
    val parsed = blocks.ifEmpty { listOf(MdBlock.Paragraph(inlines(text))) }
    return attachSchemes(parsed)
}

private fun attachSchemes(blocks: List<MdBlock>): List<MdBlock> {
    val out = ArrayList<MdBlock>()
    for (block in blocks) {
        out += block
        val paths = LinkedHashSet<String>()
        fun walk(nodes: List<MdInline>) {
            for (node in nodes) {
                when (node) {
                    is MdInline.Link -> {
                        if (ChatLinks.isSvgPath(node.url)) paths += node.url
                        walk(node.children)
                    }
                    is MdInline.Bold -> walk(node.children)
                    is MdInline.Italic -> walk(node.children)
                    else -> Unit
                }
            }
        }
        when (block) {
            is MdBlock.Paragraph -> walk(block.inlines)
            is MdBlock.Heading -> walk(block.inlines)
            is MdBlock.Quote -> walk(block.inlines)
            is MdBlock.Bullets -> block.items.forEach(::walk)
            is MdBlock.Numbered -> block.items.forEach(::walk)
            is MdBlock.Table -> {
                block.header.forEach(::walk)
                block.rows.forEach { row -> row.forEach(::walk) }
            }
            else -> Unit
        }
        paths.forEach { out += MdBlock.Scheme(it) }
    }
    return out
}

internal fun isChartBlock(lang: String): Boolean {
    val head = lang.trim().substringBefore(' ').substringBefore('\t').lowercase()
    return head == "chart" || head == "chartli"
}

internal fun isHtmlBlock(lang: String, text: String): Boolean {
    if (isSvgMarkup(lang, text)) return false
    if (lang.equals("html", ignoreCase = true) || lang.equals("htm", ignoreCase = true)) {
        return text.contains('<')
    }
    val trimmed = text.trim()
    return trimmed.startsWith("<!doctype html", ignoreCase = true) ||
        trimmed.startsWith("<html", ignoreCase = true)
}

internal fun isSvgMarkup(lang: String, text: String): Boolean {
    val trimmed = text.trim()
    if (lang.equals("svg", ignoreCase = true)) return trimmed.contains("<svg", ignoreCase = true)
    return trimmed.startsWith("<svg", ignoreCase = true) ||
        (trimmed.startsWith("<?xml", ignoreCase = true) && trimmed.contains("<svg", ignoreCase = true))
}

private fun isBlockStart(lines: List<String>, index: Int): Boolean {
    val trimmed = lines[index].trim()
    if (trimmed.isEmpty()) return true
    if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) return true
    if (trimmed.startsWith("<svg", ignoreCase = true)) return true
    if (headingLevel(trimmed) != null) return true
    if (trimmed == "---" || trimmed == "***" || trimmed == "___") return true
    if (trimmed.startsWith(">")) return true
    if (listMarker(trimmed) != null) return true
    return trimmed.contains('|') && index + 1 < lines.size && isTableSep(lines[index + 1])
}

private fun headingLevel(trimmed: String): Int? {
    val level = trimmed.takeWhile { it == '#' }.length
    if (level !in 1..6) return null
    if (trimmed.length == level || trimmed[level] == ' ') return level
    return null
}

private fun listMarker(trimmed: String): Pair<String, Boolean>? {
    if (trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ")) {
        return trimmed.drop(2) to false
    }
    val dot = trimmed.indexOf(". ")
    if (dot in 1..3 && trimmed.substring(0, dot).all { it.isDigit() }) {
        return trimmed.substring(dot + 2) to true
    }
    return null
}

private fun isTableSep(line: String): Boolean {
    val trimmed = line.trim()
    if (!trimmed.contains('-') || !trimmed.contains('|')) return false
    return trimmed.all { it == '|' || it == '-' || it == ':' || it == ' ' }
}

private fun splitRow(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim() }

private fun inlines(src: String): List<MdInline> = inlines(src, 0, src.length)

private fun inlines(src: String, start: Int, end: Int): List<MdInline> {
    val out = ArrayList<MdInline>()
    val plain = StringBuilder()
    fun flush() {
        if (plain.isNotEmpty()) {
            out += MdInline.Text(plain.toString())
            plain.clear()
        }
    }
    var i = start
    while (i < end) {
        val code = takeWrap(src, i, end, "`")
        if (code != null && code.content.isNotEmpty()) {
            flush()
            val linked = ChatLinks.target(code.content.trim())
            out += if (linked != null) {
                MdInline.Link(listOf(MdInline.Text(code.content.trim())), linked)
            } else {
                MdInline.Code(code.content)
            }
            i = code.next
            continue
        }
        val both = takeWrap(src, i, end, "***") ?: takeWrap(src, i, end, "___")
        if (both != null && both.content.isNotEmpty()) {
            flush()
            out += MdInline.Bold(listOf(MdInline.Italic(inlines(src, i + both.marker.length, both.next - both.marker.length))))
            i = both.next
            continue
        }
        val bold = takeWrap(src, i, end, "**") ?: takeWrap(src, i, end, "__")
        if (bold != null && bold.content.isNotEmpty()) {
            flush()
            out += MdInline.Bold(inlines(src, i + bold.marker.length, bold.next - bold.marker.length))
            i = bold.next
            continue
        }
        if (src[i] == '*' || (src[i] == '_' && (i == start || !src[i - 1].isLetterOrDigit()))) {
            val marker = src[i]
            var close = -1
            var j = i + 1
            while (j < end) {
                val wordAfter = marker == '_' && j + 1 < end && src[j + 1].isLetterOrDigit()
                if (src[j] == marker && !wordAfter && j > i + 1) {
                    close = j
                    break
                }
                j++
            }
            if (close > i) {
                flush()
                out += MdInline.Italic(inlines(src, i + 1, close))
                i = close + 1
                continue
            }
        }
        if (i == start || src[i - 1].isWhitespace() || src[i - 1] == '(') {
            var j = i
            while (j < end && !src[j].isWhitespace() && src[j] != ')' && src[j] != ']') j++
            val word = src.substring(i, j).trimEnd('.', ',', ';', ':', '"', '\'')
            val linked = ChatLinks.target(word)
            if (linked != null && word.length >= 3 && (word.contains('/') || word.contains('.'))) {
                flush()
                out += MdInline.Link(listOf(MdInline.Text(word)), linked)
                i += word.length
                continue
            }
        }
        if (src[i] == '[') {
            val labelEnd = src.indexOf(']', i + 1).takeIf { it in (i + 1) until end } ?: -1
            if (labelEnd > 0 && labelEnd + 1 < end && src[labelEnd + 1] == '(') {
                val urlEnd = src.indexOf(')', labelEnd + 2).takeIf { it in (labelEnd + 2)..end } ?: -1
                if (urlEnd > 0) {
                    flush()
                    val label = inlines(src, i + 1, labelEnd).ifEmpty {
                        listOf(MdInline.Text(src.substring(labelEnd + 2, urlEnd)))
                    }
                    out += MdInline.Link(label, src.substring(labelEnd + 2, urlEnd))
                    i = urlEnd + 1
                    continue
                }
            }
        }
        plain.append(src[i])
        i++
    }
    flush()
    return out
}

private class Wrap(val marker: String, val content: String, val next: Int)

private fun takeWrap(src: String, index: Int, end: Int, marker: String): Wrap? {
    if (index + marker.length > end || !src.startsWith(marker, index)) return null
    val from = index + marker.length
    val close = src.indexOf(marker, from).takeIf { it >= 0 && it + marker.length <= end } ?: return null
    return Wrap(marker, src.substring(from, close), close + marker.length)
}
