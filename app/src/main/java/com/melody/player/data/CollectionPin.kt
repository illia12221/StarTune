package com.fcs.startune.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONException

enum class CollectionKind(val label: String) {
    Album("Album"),
    Artist("Artist"),
    Playlist("Playlist"),
}

data class CollectionPin(val kind: CollectionKind, val id: String) {
    val key: String get() = "${kind.name}:$id"
}

internal class CollectionPinStore(context: Context) {
    private val preferences = context.getSharedPreferences("home_collections", Context.MODE_PRIVATE)

    fun load(): List<CollectionPin> {
        val saved = preferences.getString("pins", null) ?: return emptyList()
        val array = try {
            JSONArray(saved)
        } catch (_: JSONException) {
            return emptyList()
        }
        return (0 until array.length()).mapNotNull { index ->
            val key = array.optString(index)
            val kind = CollectionKind.entries.firstOrNull { it.name == key.substringBefore(':') }
            val id = key.substringAfter(':', "")
            if (kind != null && id.isNotEmpty()) CollectionPin(kind, id) else null
        }.distinct()
    }

    fun save(pins: List<CollectionPin>) {
        preferences.edit().putString("pins", JSONArray(pins.map { it.key }).toString()).apply()
    }
}
