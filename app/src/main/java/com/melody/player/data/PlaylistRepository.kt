package com.fcs.startune.data

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class Playlist(val id: String, val name: String, val songIds: List<Long>)

internal class PlaylistRepository(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "playlists.json"))
    private val mutex = Mutex()
    private var loaded = false
    private val state = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists = state.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        mutex.withLock { loadLocked() }
    }

    suspend fun create(name: String, songIds: List<Long>): Playlist = edit { current ->
        val playlist = Playlist(UUID.randomUUID().toString(), validName(name, current), songIds.distinct())
        (current + playlist) to playlist
    }

    suspend fun rename(id: String, name: String) = edit { current ->
        val playlist = current.firstOrNull { it.id == id } ?: throw IOException("Playlist no longer exists")
        val updated = playlist.copy(name = validName(name, current.filterNot { it.id == id }))
        current.map { if (it.id == id) updated else it } to Unit
    }

    suspend fun addSongs(id: String, songIds: List<Long>) = edit { current ->
        val playlist = current.firstOrNull { it.id == id } ?: throw IOException("Playlist no longer exists")
        val updated = playlist.copy(songIds = (playlist.songIds + songIds).distinct())
        current.map { if (it.id == id) updated else it } to Unit
    }

    suspend fun removeSong(id: String, songId: Long) = edit { current ->
        current.map { if (it.id == id) it.copy(songIds = it.songIds - songId) else it } to Unit
    }

    suspend fun removeSongs(id: String, songIds: Set<Long>) = edit { current ->
        if (songIds.isEmpty()) return@edit current to Unit
        current.map { playlist ->
            if (playlist.id == id) {
                playlist.copy(songIds = playlist.songIds.filterNot { it in songIds })
            } else {
                playlist
            }
        } to Unit
    }

    suspend fun reorderSongs(id: String, orderedVisibleIds: List<Long>) = edit { current ->
        current.map { playlist ->
            if (playlist.id == id) {
                val existingSet = playlist.songIds.toSet()
                val cleaned = orderedVisibleIds.distinct().filter { it in existingSet }
                val cleanedSet = cleaned.toSet()
                val preserved = playlist.songIds.filterNot { it in cleanedSet }
                playlist.copy(songIds = cleaned + preserved)
            } else {
                playlist
            }
        } to Unit
    }

    suspend fun delete(id: String) = edit { current -> current.filterNot { it.id == id } to Unit }

    private fun validName(name: String, current: List<Playlist>): String {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Enter a playlist name" }
        require(trimmed.length <= 80) { "Use 80 characters or fewer" }
        require(current.none { it.name.equals(trimmed, ignoreCase = true) }) { "A playlist with this name already exists" }
        return trimmed
    }

    private fun loadLocked() {
        if (loaded) return
        val text = try {
            file.openRead().bufferedReader().use { it.readText() }
        } catch (_: FileNotFoundException) {
            if (file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()) {
                throw IOException("Couldn't read saved playlists")
            }
            null
        }
        val array = text?.let { JSONObject(it).getJSONArray("playlists") } ?: JSONArray()
        val playlists = List(array.length()) { index ->
            val item = array.getJSONObject(index)
            val ids = item.getJSONArray("songIds")
            Playlist(item.getString("id"), item.getString("name"), List(ids.length()) { ids.getLong(it) }.distinct())
        }
        state.value = playlists
        loaded = true
    }

    private suspend fun <T> edit(transform: (List<Playlist>) -> Pair<List<Playlist>, T>): T =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                loadLocked()
                val (updated, result) = transform(state.value)
                val array = JSONArray()
                updated.forEach { playlist ->
                    array.put(JSONObject().put("id", playlist.id).put("name", playlist.name)
                        .put("songIds", JSONArray(playlist.songIds)))
                }
                val bytes = JSONObject().put("version", 1).put("playlists", array).toString().toByteArray(Charsets.UTF_8)
                val stream = file.startWrite()
                try {
                    stream.write(bytes)
                    file.finishWrite(stream)
                } catch (error: Exception) {
                    file.failWrite(stream)
                    throw error
                }
                state.value = updated
                result
            }
        }
}
