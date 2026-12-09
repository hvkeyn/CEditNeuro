package com.hvkeyn.ceditneuro.tools

import com.hvkeyn.ceditneuro.net.AgentNet
import com.hvkeyn.ceditneuro.workspace.Workspace
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.net.ServerSocket
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.concurrent.thread

class RemoteZipToolTest {
    @Test
    fun readsOnlyTheIndexAndOneEntryOverRangeRequests() = runBlocking {
        val dir = Files.createTempDirectory("remote-zip").toFile()
        val zip = dir.resolve("fixture.zip")
        ZipOutputStream(zip.outputStream()).use { out ->
            out.putNextEntry(ZipEntry("docs/readme.txt"))
            out.write("remote zip test\n".toByteArray())
            out.closeEntry()
            out.putNextEntry(ZipEntry("data/big.txt"))
            out.write("x".repeat(100_000).toByteArray())
            out.closeEntry()
        }
        val bytes = zip.readBytes()
        var ranged = 0
        val server = ServerSocket(0)
        val closed = java.util.concurrent.atomic.AtomicBoolean(false)
        thread(isDaemon = true) {
            while (!closed.get()) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                socket.use { s ->
                    val input = BufferedInputStream(s.getInputStream())
                    val requestLine = readLine(input) ?: return@use
                    if (!requestLine.startsWith("GET ")) return@use
                    var range: String? = null
                    while (true) {
                        val line = readLine(input) ?: break
                        if (line.isBlank()) break
                        if (line.startsWith("Range:", ignoreCase = true)) range = line.substringAfter(':').trim()
                    }
                    val start: Long
                    val end: Long
                    if (range == null) {
                        start = 0L; end = bytes.size - 1L
                    } else {
                        ranged++
                        val spec = range.removePrefix("bytes=").split("-")
                        start = spec[0].toLong()
                        end = (spec.getOrNull(1)?.toLongOrNull() ?: (bytes.size - 1L)).coerceAtMost(bytes.size - 1L)
                    }
                    val slice = bytes.copyOfRange(start.toInt(), end.toInt() + 1)
                    val head = buildString {
                        append(if (range == null) "HTTP/1.1 200 OK\r\n" else "HTTP/1.1 206 Partial Content\r\n")
                        if (range != null) append("Content-Range: bytes $start-$end/${bytes.size}\r\n")
                        append("Content-Length: ${slice.size}\r\n")
                        append("Accept-Ranges: bytes\r\n")
                        append("Connection: close\r\n\r\n")
                    }.toByteArray()
                    s.getOutputStream().use { out -> out.write(head); out.write(slice); out.flush() }
                }
            }
        }
        try {
            val workspace = Workspace(Files.createTempDirectory("remote-out").toFile())
            val tool = RemoteZipTool(workspace, AgentNet())
            val url = "http://127.0.0.1:${server.localPort}/fixture.zip"
            val inspect = tool.execute(buildJsonObject {
                put("action", "inspect"); put("url", url); put("limit", 10)
            })
            assertTrue(inspect.content, !inspect.isError)
            assertTrue(inspect.content.contains("docs/readme.txt"))
            assertTrue(inspect.content.contains("data/big.txt"))
            val extract = tool.execute(buildJsonObject {
                put("action", "extract"); put("url", url); put("entry", "docs/readme.txt")
            })
            assertTrue(extract.content, !extract.isError)
            assertEquals("remote zip test\n", workspace.resolve("remote/readme.txt").readText())
            assertTrue("expected range requests, got $ranged", ranged >= 3)
        } finally {
            closed.set(true)
            server.close()
            dir.deleteRecursively()
        }
    }

    private fun readLine(input: BufferedInputStream): String? {
        val line = StringBuilder()
        while (true) {
            val c = input.read()
            if (c < 0) return if (line.isEmpty()) null else line.toString()
            if (c == '\n'.code) return line.toString().removeSuffix("\r")
            line.append(c.toChar())
        }
    }
}
