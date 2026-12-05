package com.fcs.startune.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import java.io.IOException
import java.net.URLDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val InvalidFileNameCharsRegex = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")
private val PlaylistExtensionRegex = Regex("\\.(m3u8?|txt)$", RegexOption.IGNORE_CASE)
private val MultipleSlashesRegex = Regex("/+")

internal data class ImportedM3uPlaylist(
    val name: String,
    val songIds: List<Long>,
)

internal fun sanitizeM3uFileName(name: String): String {
    val cleaned = name.trim()
        .replace(InvalidFileNameCharsRegex, "_")
        .trim('.', ' ')
    return (cleaned.ifEmpty { "Playlist" }).take(64) + ".m3u"
}

internal suspend fun exportM3uToUri(
    context: Context,
    targetUri: Uri,
    playlistName: String,
    songs: List<Song>,
) = withContext(Dispatchers.IO) {
    val pathsById = queryAudioFilePaths(context.contentResolver)
    val stream = context.contentResolver.openOutputStream(targetUri, "wt")
        ?: context.contentResolver.openOutputStream(targetUri)
        ?: throw IOException("Couldn't open destination file")

    stream.bufferedWriter(Charsets.UTF_8).use { writer ->
        writer.appendLine("#EXTM3U")
        val cleanPlaylistName = playlistName.replace('\n', ' ').replace('\r', ' ').trim()
        if (cleanPlaylistName.isNotEmpty()) {
            writer.appendLine("#PLAYLIST:$cleanPlaylistName")
        }
        for (song in songs) {
            val seconds = (song.duration / 1000L).coerceAtLeast(-1L)
            val artist = song.artist.replace('\n', ' ').replace('\r', ' ').trim()
            val title = song.title.replace('\n', ' ').replace('\r', ' ').trim()
            writer.appendLine("#EXTINF:$seconds,$artist - $title")
            val location = pathsById[song.id]?.takeIf { it.isNotBlank() } ?: song.uri.toString()
            writer.appendLine(location)
        }
    }
}

internal suspend fun importM3uFromUri(
    context: Context,
    sourceUri: Uri,
    librarySongs: List<Song>,
    existingNames: Collection<String>,
): ImportedM3uPlaylist = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val text = resolver.openInputStream(sourceUri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        ?: throw IOException("Couldn't read playlist file")

    val lines = text.removePrefix("\uFEFF").lineSequence().map { it.trim() }
    var declaredName: String? = null
    var pendingExtInfTitle: String? = null

    data class RawEntry(val location: String, val extInfMeta: String?)
    val entries = ArrayList<RawEntry>()

    for (line in lines) {
        if (line.isEmpty()) continue
        when {
            line.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                val candidate = line.substringAfter(':').trim()
                if (candidate.isNotEmpty()) declaredName = candidate
            }
            line.startsWith("#EXTINF:", ignoreCase = true) -> {
                pendingExtInfTitle = line.substringAfter(',', "").trim().takeIf { it.isNotEmpty() }
            }
            line.startsWith("#") -> Unit
            else -> {
                entries.add(RawEntry(location = line, extInfMeta = pendingExtInfTitle))
                pendingExtInfTitle = null
            }
        }
    }

    val fallbackName = queryDisplayName(resolver, sourceUri)
        ?.replace(PlaylistExtensionRegex, "")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: "Imported playlist"

    val baseName = (declaredName ?: fallbackName).take(72).trim().ifEmpty { "Imported playlist" }
    val uniqueName = deduplicatePlaylistName(baseName, existingNames)

    if (entries.isEmpty() || librarySongs.isEmpty()) {
        return@withContext ImportedM3uPlaylist(
            name = uniqueName,
            songIds = emptyList(),
        )
    }

    val pathsById = queryAudioFilePaths(resolver)
    val songsById = librarySongs.associateBy { it.id }

    val exactPathMap = HashMap<String, Long>(pathsById.size)
    val fileNameMap = HashMap<String, MutableList<Long>>()
    val normalizedPaths = ArrayList<Pair<String, Long>>(pathsById.size)

    for (song in librarySongs) {
        val rawPath = pathsById[song.id] ?: continue
        val norm = normalizePath(rawPath)
        if (norm.isNotEmpty()) {
            exactPathMap.putIfAbsent(norm, song.id)
            normalizedPaths.add(norm to song.id)
            val base = norm.substringAfterLast('/')
            if (base.isNotEmpty()) {
                fileNameMap.getOrPut(base) { ArrayList(1) }.add(song.id)
            }
        }
    }

    val artistTitleMap = HashMap<String, Long>(librarySongs.size)
    val titleOnlyMap = HashMap<String, MutableList<Long>>()
    for (song in librarySongs) {
        val key = "${song.artist.trim().lowercase()} - ${song.title.trim().lowercase()}"
        artistTitleMap.putIfAbsent(key, song.id)
        titleOnlyMap.getOrPut(song.title.trim().lowercase()) { ArrayList(1) }.add(song.id)
    }

    val matchedIds = ArrayList<Long>(entries.size)
    for (entry in entries) {
        val loc = entry.location
        val matchedId: Long? = when {
            loc.startsWith("content://", ignoreCase = true) -> {
                loc.substringAfterLast('/').toLongOrNull()?.takeIf { it in songsById }
            }
            else -> {
                val cleanLoc = decodeFileUriOrPath(loc)
                val normLoc = normalizePath(cleanLoc)
                val relativeTail = normLoc.trimStart('.')
                exactPathMap[normLoc]
                    ?: relativeTail.takeIf { it.contains('/') }?.let { tail ->
                        val suffix = if (tail.startsWith('/')) tail else "/$tail"
                        normalizedPaths.firstOrNull { (devicePath, _) -> devicePath.endsWith(suffix) }?.second
                    }
                    ?: entry.extInfMeta?.lowercase()?.let { meta -> artistTitleMap[meta] }
                    ?: normLoc.substringAfterLast('/').takeIf { it.isNotEmpty() }?.let { base ->
                        val candidates = fileNameMap[base]
                        when {
                            candidates == null -> {
                                val stem = base.substringBeforeLast('.').trim()
                                titleOnlyMap[stem]?.singleOrNull()
                            }
                            candidates.size == 1 -> candidates[0]
                            else -> {
                                val meta = entry.extInfMeta?.lowercase()
                                candidates.firstOrNull { id ->
                                    val s = songsById[id] ?: return@firstOrNull false
                                    meta != null && (meta.contains(s.artist.lowercase()) || meta.contains(s.title.lowercase()))
                                } ?: candidates.first()
                            }
                        }
                    }
            }
        }
        if (matchedId != null) {
            matchedIds.add(matchedId)
        }
    }

    ImportedM3uPlaylist(
        name = uniqueName,
        songIds = matchedIds.distinct(),
    )
}

private fun deduplicatePlaylistName(baseName: String, existingNames: Collection<String>): String {
    val existingLower = existingNames.mapTo(HashSet()) { it.trim().lowercase() }
    if (baseName.lowercase() !in existingLower) return baseName
    var suffix = 2
    while (true) {
        val tag = " ($suffix)"
        val candidate = baseName.take(80 - tag.length).trimEnd() + tag
        if (candidate.lowercase() !in existingLower) return candidate
        suffix++
    }
}

private fun decodeFileUriOrPath(raw: String): String {
    val withoutScheme = if (raw.startsWith("file://", ignoreCase = true)) {
        val pathPart = raw.substring(7)
        try {
            URLDecoder.decode(pathPart, "UTF-8")
        } catch (_: IllegalArgumentException) {
            pathPart
        }
    } else {
        raw
    }
    return withoutScheme
}

private fun normalizePath(path: String): String =
    path.replace('\\', '/')
        .replace(MultipleSlashesRegex, "/")
        .trim()
        .lowercase()

private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
    return try {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    } catch (_: Exception) {
        null
    } ?: uri.lastPathSegment?.substringAfterLast('/')
}

@Suppress("DEPRECATION")
private fun queryAudioFilePaths(resolver: ContentResolver): Map<Long, String> {
    val result = HashMap<Long, String>()
    val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
    } else {
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    }
    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.DATA,
    )
    try {
        resolver.query(collection, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
            val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            if (idCol < 0 || dataCol < 0) return result
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val path = cursor.getString(dataCol)
                if (!path.isNullOrBlank()) {
                    result[id] = path
                }
            }
        }
    } catch (_: Exception) {
        // Fallback to content URIs if path column is restricted.
    }
    return result
}
