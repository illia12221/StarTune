package com.fcs.startune.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

internal data class SavedPlaybackState(
    val songs: List<Song>,
    val currentIndex: Int,
    val positionMs: Long,
)

internal class LastPlaybackStateStore(context: Context) {
    private val prefs = context.getSharedPreferences("last_playback_state", Context.MODE_PRIVATE)
    private val ioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "kokos-playback-state").apply { isDaemon = true }
    }
    @Volatile
    private var saveGeneration = 0L

    fun save(songs: List<Song>, currentIndex: Int, positionMs: Long) {
        val generation = ++saveGeneration
        if (songs.isEmpty() || currentIndex !in songs.indices) {
            ioExecutor.execute {
                if (generation == saveGeneration) {
                    prefs.edit().remove(KEY_STATE).apply()
                }
            }
            return
        }
        val maxWindow = 250
        val start = if (songs.size <= maxWindow) {
            0
        } else {
            (currentIndex - 50).coerceIn(0, songs.size - maxWindow)
        }
        val end = (start + maxWindow).coerceAtMost(songs.size)
        val slice = songs.subList(start, end).toList()
        val adjustedIndex = (currentIndex - start).coerceIn(0, slice.lastIndex)
        val clampedPos = positionMs.coerceAtLeast(0L)

        ioExecutor.execute {
            if (generation != saveGeneration) return@execute
            val arr = JSONArray()
            for (song in slice) {
                if (generation != saveGeneration) return@execute
                arr.put(
                    JSONObject().apply {
                        put("id", song.id)
                        put("title", song.title)
                        put("artist", song.artist)
                        put("album", song.album)
                        put("albumId", song.albumId)
                        put("duration", song.duration)
                        put("uri", song.uri.toString())
                        put("trackNumber", song.trackNumber)
                        put("dateAdded", song.dateAdded)
                        song.artworkUri?.let { put("artworkUri", it.toString()) }
                        put("source", song.source.name)
                        song.remoteId?.let { put("remoteId", it) }
                        song.remoteAlbumId?.let { put("remoteAlbumId", it) }
                        song.audioFormat?.let { put("audioFormat", it) }
                        song.bitrateKbps?.let { put("bitrateKbps", it) }
                        song.sampleRateHz?.let { put("sampleRateHz", it) }
                    },
                )
            }
            val root = JSONObject().apply {
                put("index", adjustedIndex)
                put("positionMs", clampedPos)
                put("songs", arr)
            }
            if (generation == saveGeneration) {
                prefs.edit().putString(KEY_STATE, root.toString()).apply()
            }
        }
    }

    fun load(): SavedPlaybackState? {
        val raw = prefs.getString(KEY_STATE, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("songs") ?: return null
            val songs = ArrayList<Song>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val uriStr = obj.optString("uri")
                if (uriStr.isBlank()) continue
                val sourceName = obj.optString("source", MediaSource.LOCAL.name)
                val source = MediaSource.entries.firstOrNull { it.name == sourceName } ?: MediaSource.LOCAL
                songs.add(
                    Song(
                        id = obj.getLong("id"),
                        title = obj.optString("title", "Unknown"),
                        artist = obj.optString("artist", "Unknown Artist"),
                        album = obj.optString("album", "Unknown Album"),
                        albumId = obj.optLong("albumId", 0L),
                        duration = obj.optLong("duration", 0L),
                        uri = Uri.parse(uriStr),
                        trackNumber = obj.optInt("trackNumber", 0),
                        dateAdded = obj.optLong("dateAdded", 0L),
                        artworkUri = obj.optString("artworkUri").takeIf { it.isNotBlank() }?.let(Uri::parse),
                        source = source,
                        remoteId = obj.optString("remoteId").takeIf { it.isNotBlank() },
                        remoteAlbumId = obj.optString("remoteAlbumId").takeIf { it.isNotBlank() },
                        audioFormat = obj.optString("audioFormat").takeIf { it.isNotBlank() },
                        bitrateKbps = obj.takeIf { it.has("bitrateKbps") }?.optInt("bitrateKbps"),
                        sampleRateHz = obj.takeIf { it.has("sampleRateHz") }?.optInt("sampleRateHz"),
                    ),
                )
            }
            if (songs.isEmpty()) return null
            val idx = root.optInt("index", 0).coerceIn(0, songs.lastIndex)
            val pos = root.optLong("positionMs", 0L).coerceAtLeast(0L)
            SavedPlaybackState(songs = songs, currentIndex = idx, positionMs = pos)
        }.getOrNull()
    }

    private companion object {
        const val KEY_STATE = "state_json"
    }
}
