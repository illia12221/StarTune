package com.fcs.startune.player

import android.content.ContentResolver
import android.net.Uri
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Serves only the files queued for the selected receiver, for the lifetime of its Cast session. */
internal class CastAudioServer(
    private val resolver: ContentResolver,
    localAddress: InetAddress,
    private val receiverAddress: InetAddress,
) : Closeable {
    private val token = UUID.randomUUID().toString()
    private val tracks = ConcurrentHashMap<String, Track>()
    private val clients = ConcurrentHashMap.newKeySet<Socket>()
    private val workers = ThreadPoolExecutor(0, 4, 30, TimeUnit.SECONDS, SynchronousQueue())
    private val listener = ServerSocket().apply {
        try {
            bind(InetSocketAddress(localAddress, 0), 8)
        } catch (error: IOException) {
            close()
            throw error
        }
    }
    private val baseUrl = URI(
        "http", null, localAddress.hostAddress?.substringBefore('%'), listener.localPort, null, null, null,
    ).toASCIIString()

    private val acceptThread = thread(name = "cast-audio-listener") {
        try {
            while (!listener.isClosed) {
                val client = listener.accept()
                if (client.inetAddress != receiverAddress || listener.isClosed) {
                    client.close()
                    continue
                }
                clients.add(client)
                try {
                    workers.execute { serveClient(client) }
                } catch (_: RejectedExecutionException) {
                    clients.remove(client)
                    client.close()
                }
            }
        } catch (_: IOException) {
            // Closing the listener interrupts accept().
        }
    }

    fun register(uri: Uri): Track {
        val path = "/$token/${uri.lastPathSegment.orEmpty()}"
        return tracks.computeIfAbsent(path) {
            Track(uri, "$baseUrl$path", resolver.audioMimeType(uri))
        }
    }

    fun localUri(url: String?): Uri? =
        url?.takeIf { it.startsWith("$baseUrl/") }?.removePrefix(baseUrl)?.let { tracks[it]?.uri }

    private fun serveClient(client: Socket) {
        try {
            client.use {
                client.soTimeout = 5000
                serve(BufferedInputStream(client.getInputStream()), BufferedOutputStream(client.getOutputStream()))
            }
        } catch (_: IOException) {
            // Seeking or disconnecting can cancel an in-flight request.
        } catch (_: SecurityException) {
            // Android may revoke access to a track while a Cast session is active.
        } finally {
            clients.remove(client)
        }
    }

    private fun serve(input: BufferedInputStream, output: BufferedOutputStream) {
        val request = readHeaders(input).lineSequence().iterator()
        val (method, path, _) = request.next().split(' ', limit = 3).takeIf { it.size == 3 } ?: return
        val track = tracks[path] ?: return output.respond("404 Not Found")
        if (method == "OPTIONS") return output.respond("204 No Content")
        if (method != "GET" && method != "HEAD") return output.respond("405 Method Not Allowed")
        val rangeHeader = request.asSequence()
            .firstOrNull { it.substringBefore(':').equals("Range", ignoreCase = true) }
            ?.substringAfter(':')?.trim()
        val asset = try {
            resolver.openAssetFileDescriptor(track.uri, "r")
        } catch (_: IOException) {
            null
        } ?: return output.respond("404 Not Found")
        asset.use {
            val size = asset.length
            if (size <= 0) return output.respond("404 Not Found")
            val range = if (rangeHeader == null) 0L until size else parseByteRange(rangeHeader, size)
            if (range == null) {
                return output.respond("416 Range Not Satisfiable", headers = "Content-Range: bytes */$size\r\n")
            }
            val length = range.last - range.first + 1
            val partial = rangeHeader != null
            val rangeResponse = if (partial) "Content-Range: bytes ${range.first}-${range.last}/$size\r\n" else ""
            val headers = "Content-Type: ${track.mimeType}\r\nAccept-Ranges: bytes\r\n$rangeResponse"
            if (method == "HEAD") {
                output.respond(if (partial) "206 Partial Content" else "200 OK", length, headers)
                return
            }
            asset.createInputStream().use { audio ->
                audio.skipNBytesCompat(range.first)
                output.respond(if (partial) "206 Partial Content" else "200 OK", length, headers)
                var remaining = length
                val buffer = ByteArray(32 * 1024)
                while (remaining > 0) {
                    val count = audio.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    remaining -= count
                }
                output.flush()
            }
        }
    }

    override fun close() {
        listener.close()
        workers.shutdownNow()
        clients.forEach { client -> runCatching { client.close() } }
        tracks.clear()
        acceptThread.interrupt()
    }

    data class Track(val uri: Uri, val url: String, val mimeType: String)
}

private fun readHeaders(input: InputStream): String {
    val headers = StringBuilder()
    while (headers.length < 8192) {
        val value = input.read()
        if (value < 0) throw IOException("Incomplete HTTP request")
        headers.append(value.toChar())
        if (headers.endsWith("\r\n\r\n")) return headers.toString()
    }
    throw IOException("HTTP headers exceed the request limit")
}

internal fun parseByteRange(header: String, size: Long): LongRange? {
    if (size <= 0 || !header.startsWith("bytes=", ignoreCase = true)) return null
    val (first, last) = header.substringAfter('=').split('-', limit = 2).takeIf { it.size == 2 } ?: return null
    if (first.isEmpty()) {
        val suffix = last.toLongOrNull()?.takeIf { it > 0 } ?: return null
        return (size - suffix.coerceAtMost(size)) until size
    }
    val start = first.toLongOrNull()?.takeIf { it in 0 until size } ?: return null
    val end = if (last.isEmpty()) size - 1 else last.toLongOrNull()?.coerceAtMost(size - 1) ?: return null
    return (start..end).takeUnless { it.isEmpty() }
}

private fun InputStream.skipNBytesCompat(count: Long) {
    var remaining = count
    while (remaining > 0) {
        val skipped = skip(remaining)
        if (skipped > 0) {
            remaining -= skipped
        } else {
            if (read() == -1) throw IOException("Track ended before the requested offset")
            remaining--
        }
    }
}

private fun BufferedOutputStream.respond(status: String, length: Long = 0, headers: String = "") {
    write((
        "HTTP/1.1 $status\r\nConnection: close\r\nContent-Length: $length\r\n" +
            "Access-Control-Allow-Origin: *\r\nAccess-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n" +
            "Access-Control-Allow-Headers: Range\r\nAccess-Control-Expose-Headers: Content-Range, Accept-Ranges\r\n" +
            "Cache-Control: no-store\r\n$headers\r\n"
        ).toByteArray(Charsets.US_ASCII))
    flush()
}

internal fun ContentResolver.audioMimeType(uri: Uri): String =
    getType(uri)?.takeIf { it.startsWith("audio/") && it.all { char -> char.isLetterOrDigit() || char in "/.+-" } }
        ?: "application/octet-stream"
