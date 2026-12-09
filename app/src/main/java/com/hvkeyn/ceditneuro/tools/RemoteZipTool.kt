package com.hvkeyn.ceditneuro.tools

import com.hvkeyn.ceditneuro.net.AgentNet
import com.hvkeyn.ceditneuro.workspace.Workspace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.util.zip.CRC32
import java.util.zip.Inflater

/**
 * Read a ZIP's central directory over HTTP Range requests and download only selected
 * entries. The archive itself is never written. This is the phone implementation of the
 * idea popularised by CincaAlex/LinkUnzip (GPL-3.0); no upstream code is copied.
 */
class RemoteZipTool(
    private val workspace: Workspace,
    private val net: AgentNet,
    private val allowed: () -> Boolean = { true },
    private val onSaved: (String) -> Unit = {},
) : Tool {
    override val name = "remote_zip"
    override val description =
        "Read a ZIP hosted at a URL without downloading the whole archive: inspect its central directory, then extract one " +
            "entry with HTTP Range requests. action=inspect lists names and sizes; action=extract downloads only that entry, " +
            "checks its CRC-32, and writes it into the project. Supports stored and deflate entries and ZIP64. The server must " +
            "answer 206 byte ranges. Encrypted, multi-disk, and non-ZIP archives are refused. This is not a browser extension; " +
            "the upstream LinkUnzip helper is not installed."

    override val parameters = objectSchema(
        properties = mapOf(
            "action" to stringProp("inspect or extract. Defaults to inspect."),
            "url" to stringProp("Public http(s) URL of a .zip."),
            "pattern" to stringProp("For inspect: case-insensitive substring; optional."),
            "limit" to intProp("For inspect: maximum entries to print, 1 to 500. Default 80."),
            "entry" to stringProp("For extract: exact ZIP entry name."),
            "out" to stringProp("For extract: project-relative output path; defaults to remote/<entry basename>."),
            "max_bytes" to intProp("Maximum uncompressed file size in MB, 1 to 64. Default 32."),
        ),
        required = listOf("url"),
    )

    private data class Entry(
        val name: String,
        val flags: Int,
        val method: Int,
        val crc: Long,
        val compressed: Long,
        val uncompressed: Long,
        val localOffset: Long,
    )

    private data class Archive(val total: Long, val entries: List<Entry>)

    override suspend fun execute(args: JsonObject): ToolResult = withContext(Dispatchers.IO) {
        if (!allowed()) return@withContext ToolResult.error("Network is disabled in Settings.")
        val url = args.stringArg("url")?.trim().orEmpty()
        if (url.isEmpty()) return@withContext ToolResult.error("url is required.")
        if (!url.startsWith("http://") && !url.startsWith("https://")) return@withContext ToolResult.error("Only http(s) URLs are allowed.")
        val action = args.stringArg("action")?.trim()?.lowercase().orEmpty().ifBlank { "inspect" }
        val archive = runCatching { open(url) }.getOrElse { error ->
            return@withContext ToolResult.error(error.message ?: "Cannot read this ZIP.")
        }
        when (action) {
            "inspect", "list" -> inspect(archive, args)
            "extract" -> extract(url, archive, args)
            else -> ToolResult.error("action is inspect or extract.")
        }
    }

    private fun inspect(archive: Archive, args: JsonObject): ToolResult {
        val pattern = args.stringArg("pattern").orEmpty().trim()
        val limit = (args.intArg("limit") ?: 80).coerceIn(1, 500)
        val matches = archive.entries.filter { pattern.isEmpty() || it.name.contains(pattern, ignoreCase = true) }
        if (matches.isEmpty()) return ToolResult.ok("No entry matches ${if (pattern.isBlank()) "the archive" else "\"$pattern\""}.")
        val sb = StringBuilder()
        sb.append("ZIP index: ${archive.entries.size} entries, ${archive.total} bytes total.\n")
        sb.append("Showing ${minOf(limit, matches.size)} of ${matches.size} matches.\n\n")
        matches.take(limit).forEach { e ->
            val enc = if (e.flags and 1 != 0) " [encrypted: refused]" else ""
            val method = if (e.method == 0) "stored" else if (e.method == 8) "deflate" else "method ${e.method}: refused"
            sb.append(e.name).append("  ").append(e.uncompressed).append(" B  ").append(method).append(enc).append('\n')
        }
        if (matches.size > limit) sb.append("... ${matches.size - limit} more; narrow pattern or raise limit to 500.\n")
        sb.append("\nUse action=extract entry=\"<exact name>\" to fetch one. Only that entry is downloaded and CRC-checked.")
        return ToolResult.ok(sb.toString())
    }

    private fun extract(url: String, archive: Archive, args: JsonObject): ToolResult {
        val name = args.stringArg("entry")?.trim().orEmpty()
        if (name.isEmpty()) return ToolResult.error("entry is required for extract; use inspect first.")
        val entry = archive.entries.firstOrNull { it.name == name }
            ?: return ToolResult.error("No exact entry named \"$name\". Use inspect and copy the exact name.")
        if (entry.flags and 1 != 0) return ToolResult.error("This entry is encrypted; this build does not ask for or store a password.")
        if (entry.method != 0 && entry.method != 8) return ToolResult.error("Only stored and deflate entries are supported; this is method ${entry.method}.")
        val maxMb = (args.intArg("max_bytes") ?: 32).coerceIn(1, 64)
        val max = maxMb.toLong() * 1024L * 1024L
        if (entry.uncompressed > max) return ToolResult.error("Entry is ${entry.uncompressed} bytes; limit is $maxMb MB.")
        val local = range(url, entry.localOffset, entry.localOffset + 29, 30)
        if (local.size < 30) return ToolResult.error("Truncated local header for $name.")
        if (u32(local, 0) != 0x04034b50L) return ToolResult.error("Bad local header for $name.")
        val nameLen = u16(local, 26)
        val extraLen = u16(local, 28)
        val dataStart = entry.localOffset + 30L + nameLen + extraLen
        if (entry.compressed > max) return ToolResult.error("Compressed entry is too large: ${entry.compressed} bytes.")
        val compressed = range(url, dataStart, dataStart + entry.compressed - 1, entry.compressed.toInt())
        if (compressed.size.toLong() != entry.compressed) {
            return ToolResult.error("Short read for $name: ${compressed.size} of ${entry.compressed} bytes.")
        }
        val raw = when (entry.method) {
            0 -> compressed
            8 -> inflate(compressed, entry.uncompressed, max)
            else -> return ToolResult.error("Unsupported method ${entry.method}.")
        }
        if (raw.size.toLong() != entry.uncompressed) {
            return ToolResult.error("Size check failed for $name: ${raw.size} of ${entry.uncompressed} bytes.")
        }
        val crc = CRC32().apply { update(raw) }.value
        if (crc != entry.crc) return ToolResult.error("CRC-32 check failed for $name; the extracted file was not saved.")
        val safe = safeEntry(entry.name)
        val asked = args.stringArg("out")?.trim()?.trimStart('/').orEmpty()
        val rel = asked.ifBlank { "remote/$safe" }
        val out = runCatching { workspace.resolve(rel) }.getOrElse { return ToolResult.error(it.message ?: "Bad output path.") }
        out.parentFile?.mkdirs()
        out.writeBytes(raw)
        onSaved(rel)
        return ToolResult.ok(
            "Extracted $name\nSaved $rel (${raw.size} bytes)\nCRC-32 ok: ${"%08x".format(crc)}\n" +
                "Downloaded only the local header and ${compressed.size} compressed bytes; the archive was not saved.",
        )
    }

    private fun open(url: String): Archive {
        val probe = net.range(url, 0, 0, 1)
        val total = probeTotal(probe)
        if (total <= 0) throw IllegalArgumentException("The server did not report the archive size.")
        val tailStart = (total - 131_072L).coerceAtLeast(0)
        var tail = range(url, tailStart, total - 1, 131_072)
        var eocd = findEocd(tail)
        if (eocd < 0) throw IllegalArgumentException("No ZIP end-of-central-directory record in the last 128 KB.")
        var entries = u16(tail, eocd + 10).toLong()
        var centralSize = u32(tail, eocd + 12)
        var centralOffset = u32(tail, eocd + 16)
        var zip64 = false
        if (entries == 0xffffL || centralSize == 0xffffffffL || centralOffset == 0xffffffffL) {
            val locAbs = total - tail.size + eocd - 20
            if (locAbs < 0) throw IllegalArgumentException("ZIP64 locator is outside the file.")
            val loc = range(url, locAbs, locAbs + 19, 20)
            if (u32(loc, 0) != 0x07064b50L) throw IllegalArgumentException("ZIP64 locator is missing.")
            val z64Abs = u64(loc, 8)
            val z = range(url, z64Abs, z64Abs + 55, 56)
            if (u32(z, 0) != 0x06064b50L) throw IllegalArgumentException("ZIP64 end record is missing.")
            entries = u64(z, 32)
            centralSize = u64(z, 40)
            centralOffset = u64(z, 48)
            zip64 = true
        }
        if (centralSize < 0 || centralSize > 8L * 1024L * 1024L) {
            throw IllegalArgumentException("Central directory is too large (${centralSize} bytes); limit is 8 MB.")
        }
        if (centralOffset < 0 || centralOffset + centralSize > total) {
            throw IllegalArgumentException("Central directory is outside the file.")
        }
        val central = range(url, centralOffset, centralOffset + centralSize - 1, centralSize.toInt())
        if (central.size.toLong() != centralSize) throw IllegalArgumentException("Short central directory.")
        val list = ArrayList<Entry>()
        var pos = 0
        while (pos + 46 <= central.size) {
            if (u32(central, pos) != 0x02014b50L) break
            val flags = u16(central, pos + 8)
            val method = u16(central, pos + 10)
            val crc = u32(central, pos + 16)
            var comp = u32(central, pos + 20)
            var uncomp = u32(central, pos + 24)
            val nameLen = u16(central, pos + 28)
            val extraLen = u16(central, pos + 30)
            val commentLen = u16(central, pos + 32)
            var local = u32(central, pos + 42)
            val nameStart = pos + 46
            if (nameStart + nameLen + extraLen > central.size) break
            val name = String(central, nameStart, nameLen, charset(flags))
            if (comp == 0xffffffffL || uncomp == 0xffffffffL || local == 0xffffffffL) {
                val extra = central.copyOfRange(nameStart + nameLen, nameStart + nameLen + extraLen)
                val z = zip64Extra(extra, comp == 0xffffffffL, uncomp == 0xffffffffL, local == 0xffffffffL)
                if (z != null) {
                    uncomp = z.first
                    comp = z.second
                    local = z.third
                }
            }
            list += Entry(name, flags, method, crc, comp, uncomp, local)
            pos = nameStart + nameLen + extraLen + commentLen
            if (list.size > 200_000) throw IllegalArgumentException("Too many entries (limit 200000).")
        }
        if (list.isEmpty()) throw IllegalArgumentException("This ZIP has no readable central-directory entries.")
        if (!zip64 && entries >= 0 && list.size.toLong() != entries) {
            // Some archives have a damaged count; the parsed entries are still usable. Do not fail on the counter alone.
        }
        return Archive(total, list)
    }

    private fun range(url: String, start: Long, end: Long, expected: Int, timeout: Long = 60): ByteArray {
        if (end < start) return ByteArray(0)
        val page = net.range(url, start, end, timeout)
        if (page.body.size > expected + 64) throw IllegalArgumentException("Range returned ${page.body.size} bytes, expected $expected.")
        return page.body
    }

    private fun probeTotal(page: com.hvkeyn.ceditneuro.net.RangePage): Long {
        if (page.total > 0) return page.total
        val m = Regex("bytes\\s+0-0/(\\d+)").find(page.contentRange)
        return m?.groupValues?.get(1)?.toLongOrNull() ?: -1
    }

    private fun findEocd(bytes: ByteArray): Int {
        for (i in bytes.size - 22 downTo 0) {
            if (u32(bytes, i) == 0x06054b50L) return i
        }
        return -1
    }

    private fun zip64Extra(extra: ByteArray, hasComp: Boolean, hasUncomp: Boolean, hasOffset: Boolean): Triple<Long, Long, Long>? {
        var pos = 0
        while (pos + 4 <= extra.size) {
            val id = u16(extra, pos)
            val len = u16(extra, pos + 2)
            if (id == 1) {
                var at = pos + 4
                var uncomp = -1L; var comp = -1L; var off = -1L
                if (hasUncomp && at + 8 <= extra.size) { uncomp = u64(extra, at); at += 8 }
                if (hasComp && at + 8 <= extra.size) { comp = u64(extra, at); at += 8 }
                if (hasOffset && at + 8 <= extra.size) { off = u64(extra, at) }
                if (uncomp >= 0 && comp >= 0 && off >= 0) return Triple(uncomp, comp, off)
            }
            pos += 4 + len
        }
        return null
    }

    private fun inflate(input: ByteArray, expected: Long, max: Long): ByteArray {
        val inflater = Inflater(true)
        val out = ByteArrayOutputStream(minOf(expected, max).coerceAtLeast(1024L).toInt())
        val buffer = ByteArray(8192)
        try {
            inflater.setInput(input)
            while (!inflater.finished()) {
                val n = inflater.inflate(buffer)
                if (n == 0 && inflater.needsInput()) break
                out.write(buffer, 0, n)
                if (out.size().toLong() > max) throw IllegalArgumentException("Inflated entry is over the ${max / 1024 / 1024} MB limit.")
            }
        } finally { inflater.end() }
        return out.toByteArray()
    }

    private fun safeEntry(name: String): String {
        val clean = name.replace('\\', '/').trimStart('/')
        if (clean.isEmpty() || clean.split('/').any { it == ".." || it == "." || it.contains('\u0000') }) {
            throw IllegalArgumentException("Unsafe ZIP entry name.")
        }
        return clean.substringAfterLast('/')
    }

    private fun charset(flags: Int): Charset =
        if (flags and 0x800 != 0) Charsets.UTF_8 else Charset.forName("CP437")

    private fun u16(b: ByteArray, at: Int): Int = ByteBuffer.wrap(b, at, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xffff
    private fun u32(b: ByteArray, at: Int): Long = ByteBuffer.wrap(b, at, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xffffffffL
    private fun u64(b: ByteArray, at: Int): Long = ByteBuffer.wrap(b, at, 8).order(ByteOrder.LITTLE_ENDIAN).long
}
