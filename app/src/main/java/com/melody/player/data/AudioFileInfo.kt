package com.fcs.startune.data

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class AudioFileInfo(
    val format: String? = null,
    val bitrate: Int? = null,
    val sampleRate: Int? = null,
) {
    val displayText: String
        get() = listOf(
            format ?: "Unknown format",
            bitrate?.let { "${it / 1000} kbps" } ?: "— kbps",
            sampleRate?.let { String.format(Locale.US, "%.3f", it / 1000.0).trimEnd('0').trimEnd('.') + " kHz" }
                ?: "— kHz",
        ).joinToString("  •  ")
}

suspend fun readAudioFileInfo(context: Context, song: Song): AudioFileInfo {
    if (song.source != MediaSource.LOCAL) {
        return AudioFileInfo(
            format = song.audioFormat?.uppercase(Locale.ROOT),
            bitrate = song.bitrateKbps?.takeIf { it > 0 }?.times(1000),
            sampleRate = song.sampleRateHz?.takeIf { it > 0 },
        )
    }
    return readAudioFileInfo(context, song.uri)
}

/** Reads only the selected file; unsupported or missing metadata stays unknown. */
suspend fun readAudioFileInfo(context: Context, uri: Uri): AudioFileInfo = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val name = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull()
    val extension = name?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() }
    var mime = runCatching { resolver.getType(uri) }.getOrNull()
    var bitrate: Int? = null
    var sampleRate: Int? = null

    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(context, uri, null)
        for (index in 0 until extractor.trackCount) {
            val track = extractor.getTrackFormat(index)
            val trackMime = track.getString(MediaFormat.KEY_MIME)
            if (trackMime?.startsWith("audio/") == true) {
                if (mime == null || mime == "application/octet-stream") mime = trackMime
                if (track.containsKey(MediaFormat.KEY_BIT_RATE)) {
                    bitrate = track.getInteger(MediaFormat.KEY_BIT_RATE).takeIf { it > 0 }
                }
                if (track.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    sampleRate = track.getInteger(MediaFormat.KEY_SAMPLE_RATE).takeIf { it > 0 }
                }
                break
            }
        }
    } catch (_: Exception) {
        // Some containers expose metadata only through MediaMetadataRetriever.
    } finally {
        runCatching { extractor.release() }
    }
    if (bitrate == null) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()?.takeIf { it > 0 }
            if (mime == null) mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
        } catch (_: Exception) {
            // An unreadable tag must not interrupt playback.
        } finally {
            runCatching { retriever.release() }
        }
    }

    val format = extension ?: when (mime) {
        "audio/mpeg" -> "MP3"
        "audio/flac", "audio/x-flac" -> "FLAC"
        "audio/mp4" -> "M4A"
        "audio/ogg", "application/ogg" -> "OGG"
        "audio/opus" -> "OPUS"
        "audio/wav", "audio/x-wav", "audio/raw" -> "WAV"
        "audio/aac", "audio/mp4a-latm" -> "AAC"
        else -> mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
    }
    AudioFileInfo(format?.uppercase(Locale.ROOT), bitrate, sampleRate)
}
