package com.fcs.startune.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

private const val SUBSONIC_PREFS = "opensubsonic_config"
private const val SUBSONIC_API_VERSION = "1.16.1"
private const val SUBSONIC_CLIENT_NAME = "StarTune"

data class SubsonicConfig(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val useLegacyAuth: Boolean = false,
    val serverType: String = "",
    val serverVersion: String = "",
    val isOpenSubsonic: Boolean = false,
) {
    val isConfigured: Boolean
        get() = serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()

    val displayHost: String
        get() = Uri.parse(normalizeServerUrl(serverUrl)).host?.takeIf { it.isNotBlank() } ?: serverUrl
}

data class SubsonicServerInfo(
    val serverType: String,
    val serverVersion: String,
    val apiVersion: String,
    val isOpenSubsonic: Boolean,
)

data class SubsonicArtist(
    val id: String,
    val name: String,
    val albumCount: Int,
    val artworkUri: Uri?,
)

data class SubsonicPlaylist(
    val id: String,
    val name: String,
    val songCount: Int,
    val durationSec: Int,
    val artworkUri: Uri?,
)

data class SubsonicAlbumDetail(
    val album: Album,
    val songs: List<Song>,
)

data class SubsonicArtistDetail(
    val artist: SubsonicArtist,
    val albums: List<Album>,
)

data class SubsonicStarred(
    val songs: List<Song>,
    val albums: List<Album>,
    val artists: List<SubsonicArtist>,
)

data class SubsonicSearchResult(
    val songs: List<Song>,
    val albums: List<Album>,
    val artists: List<SubsonicArtist>,
)

internal fun normalizeServerUrl(raw: String): String {
    val trimmed = raw.trim().trimEnd('/')
    if (trimmed.isEmpty()) return ""
    val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "https://$trimmed"
    }
    return withScheme.removeSuffix("/rest")
}

internal class SubsonicStore(context: Context) {
    private val prefs = context.getSharedPreferences(SUBSONIC_PREFS, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(load())
    val config = state.asStateFlow()

    private fun load(): SubsonicConfig = SubsonicConfig(
        serverUrl = prefs.getString("server_url", "").orEmpty(),
        username = prefs.getString("username", "").orEmpty(),
        password = prefs.getString("password", "").orEmpty(),
        useLegacyAuth = prefs.getBoolean("legacy_auth", false),
        serverType = prefs.getString("server_type", "").orEmpty(),
        serverVersion = prefs.getString("server_version", "").orEmpty(),
        isOpenSubsonic = prefs.getBoolean("is_opensubsonic", false),
    )

    fun save(config: SubsonicConfig) {
        val normalized = config.copy(serverUrl = normalizeServerUrl(config.serverUrl))
        prefs.edit()
            .putString("server_url", normalized.serverUrl)
            .putString("username", normalized.username)
            .putString("password", normalized.password)
            .putBoolean("legacy_auth", normalized.useLegacyAuth)
            .putString("server_type", normalized.serverType)
            .putString("server_version", normalized.serverVersion)
            .putBoolean("is_opensubsonic", normalized.isOpenSubsonic)
            .apply()
        state.value = normalized
    }

    fun clear() {
        prefs.edit().clear().apply()
        state.value = SubsonicConfig()
    }
}

class SubsonicClient(private val configProvider: () -> SubsonicConfig) {
    private val random = SecureRandom()

    suspend fun ping(overrideConfig: SubsonicConfig? = null): SubsonicServerInfo = withContext(Dispatchers.IO) {
        val cfg = (overrideConfig ?: configProvider()).let {
            it.copy(serverUrl = normalizeServerUrl(it.serverUrl))
        }
        val root = executeRequest(cfg, "ping.view")
        SubsonicServerInfo(
            serverType = root.optString("type", "").ifBlank { "OpenSubsonic" },
            serverVersion = root.optString("serverVersion", ""),
            apiVersion = root.optString("version", SUBSONIC_API_VERSION),
            isOpenSubsonic = root.optBoolean("openSubsonic", false),
        )
    }

    suspend fun getAlbumList(
        type: String = "newest",
        size: Int = 30,
        offset: Int = 0,
    ): List<Album> = withContext(Dispatchers.IO) {
        val cfg = requireConfig()
        val root = executeRequest(
            cfg,
            "getAlbumList2.view",
            mapOf(
                "type" to type,
                "size" to size.toString(),
                "offset" to offset.toString(),
            ),
        )
        val arr = root.optJSONObject("albumList2")?.optJSONArray("album")
        parseAlbums(cfg, arr)
    }

    suspend fun getAlbum(albumId: String): SubsonicAlbumDetail = withContext(Dispatchers.IO) {
        val cfg = requireConfig()
        val root = executeRequest(cfg, "getAlbum.view", mapOf("id" to albumId))
        val obj = root.optJSONObject("album") ?: throw IOException("Album not found")
        val album = parseAlbum(cfg, obj)
        val songs = parseSongs(cfg, obj.optJSONArray("song"), fallbackAlbumId = albumId, fallbackAlbumTitle = album.title)
        SubsonicAlbumDetail(album = album, songs = songs)
    }

    suspend fun getArtists(): List<SubsonicArtist> = withContext(Dispatchers.IO) {
        val cfg = requireConfig()
        val root = executeRequest(cfg, "getArtists.view")
        val indices = root.optJSONObject("artists")?.optJSONArray("index") ?: return@withContext emptyList()
        val result = ArrayList<SubsonicArtist>()
        for (i in 0 until indices.length()) {
            val artistsArr = indices.optJSONObject(i)?.optJSONArray("artist") ?: continue
            for (j in 0 until artistsArr.length()) {
                val obj = artistsArr.optJSONObject(j) ?: continue
                parseArtist(cfg, obj)?.let(result::add)
            }
        }
        result
    }

    suspend fun getArtist(artistId: String): SubsonicArtistDetail = withContext(Dispatchers.IO) {
        val cfg = requireConfig()
        val root = executeRequest(cfg, "getArtist.view", mapOf("id" to artistId))
        val obj = root.optJSONObject("artist") ?: throw IOException("Artist not found")
        val artist = parseArtist(cfg, obj) ?: throw IOException("Invalid artist payload")
        val albums = parseAlbums(cfg, obj.optJSONArray("album"))
        SubsonicArtistDetail(artist = artist, albums = albums)
    }

    suspend fun getPlaylists(): List<SubsonicPlaylist> = withContext(Dispatchers.IO) {
        val cfg = requireConfig()
        val root = executeRequest(cfg, "getPlaylists.view")
        val arr = root.optJSONObject("playlists")?.optJSONArray("playlist") ?: return@withContext emptyList()
        val list = ArrayList<SubsonicPlaylist>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            val coverId = obj.optString("coverArt").takeIf { it.isNotBlank() }
            list.add(
                SubsonicPlaylist(
                    id = id,
                    name = obj.optString("name", "Playlist"),
                    songCount = obj.optInt("songCount", 0),
                    durationSec = obj.optInt("duration", 0),
                    artworkUri = coverId?.let { coverArtUri(cfg, it) },
                ),
            )
        }
        list
    }

    suspend fun getPlaylistSongs(playlistId: String): Pair<SubsonicPlaylist, List<Song>> = withContext(Dispatchers.IO) {
        val cfg = requireConfig()
        val root = executeRequest(cfg, "getPlaylist.view", mapOf("id" to playlistId))
        val obj = root.optJSONObject("playlist") ?: throw IOException("Playlist not found")
        val coverId = obj.optString("coverArt").takeIf { it.isNotBlank() }
        val playlist = SubsonicPlaylist(
            id = obj.optString("id", playlistId),
            name = obj.optString("name", "Playlist"),
            songCount = obj.optInt("songCount", 0),
            durationSec = obj.optInt("duration", 0),
            artworkUri = coverId?.let { coverArtUri(cfg, it) },
        )
        val songs = parseSongs(cfg, obj.optJSONArray("entry"))
        playlist to songs
    }

    suspend fun getRandomSongs(size: Int = 35): List<Song> = withContext(Dispatchers.IO) {
        val cfg = requireConfig()
        val root = executeRequest(cfg, "getRandomSongs.view", mapOf("size" to size.toString()))
        parseSongs(cfg, root.optJSONObject("randomSongs")?.optJSONArray("song"))
    }

    suspend fun getStarred(): SubsonicStarred = withContext(Dispatchers.IO) {
        val cfg = requireConfig()
        val root = executeRequest(cfg, "getStarred2.view")
        val starred = root.optJSONObject("starred2") ?: return@withContext SubsonicStarred(emptyList(), emptyList(), emptyList())
        val songs = parseSongs(cfg, starred.optJSONArray("song"))
        val albums = parseAlbums(cfg, starred.optJSONArray("album"))
        val artistsArr = starred.optJSONArray("artist")
        val artists = buildList {
            if (artistsArr != null) {
                for (i in 0 until artistsArr.length()) {
                    artistsArr.optJSONObject(i)?.let { parseArtist(cfg, it) }?.let(::add)
                }
            }
        }
        SubsonicStarred(songs = songs, albums = albums, artists = artists)
    }

    suspend fun search(query: String): SubsonicSearchResult = withContext(Dispatchers.IO) {
        val cfg = requireConfig()
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext SubsonicSearchResult(emptyList(), emptyList(), emptyList())
        val root = executeRequest(
            cfg,
            "search3.view",
            mapOf(
                "query" to clean,
                "artistCount" to "15",
                "albumCount" to "20",
                "songCount" to "40",
            ),
        )
        val result = root.optJSONObject("searchResult3")
            ?: return@withContext SubsonicSearchResult(emptyList(), emptyList(), emptyList())
        val songs = parseSongs(cfg, result.optJSONArray("song"))
        val albums = parseAlbums(cfg, result.optJSONArray("album"))
        val artistsArr = result.optJSONArray("artist")
        val artists = buildList {
            if (artistsArr != null) {
                for (i in 0 until artistsArr.length()) {
                    artistsArr.optJSONObject(i)?.let { parseArtist(cfg, it) }?.let(::add)
                }
            }
        }
        SubsonicSearchResult(songs = songs, albums = albums, artists = artists)
    }

    private fun requireConfig(): SubsonicConfig {
        val cfg = configProvider()
        if (!cfg.isConfigured) throw IOException("OpenSubsonic server is not configured")
        return cfg.copy(serverUrl = normalizeServerUrl(cfg.serverUrl))
    }

    private fun buildEndpointUrl(
        cfg: SubsonicConfig,
        endpoint: String,
        params: Map<String, String> = emptyMap(),
    ): String {
        val base = normalizeServerUrl(cfg.serverUrl)
        val query = LinkedHashMap<String, String>()
        query["u"] = cfg.username
        if (cfg.useLegacyAuth) {
            query["p"] = "enc:" + cfg.password.toByteArray(Charsets.UTF_8)
                .joinToString("") { "%02x".format(it) }
        } else {
            val salt = generateSalt()
            query["t"] = md5Hex(cfg.password + salt)
            query["s"] = salt
        }
        query["v"] = SUBSONIC_API_VERSION
        query["c"] = SUBSONIC_CLIENT_NAME
        query["f"] = "json"
        query.putAll(params)
        val encoded = query.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        return "$base/rest/$endpoint?$encoded"
    }

    private fun streamUri(cfg: SubsonicConfig, songId: String): Uri =
        Uri.parse(buildEndpointUrl(cfg, "stream.view", mapOf("id" to songId)))

    private fun coverArtUri(cfg: SubsonicConfig, coverArtId: String, sizeOverride: Int? = null): Uri {
        val maxPx = ServerCoverArtPolicy.maxSizePx
        val params = LinkedHashMap<String, String>(2)
        params["id"] = coverArtId
        if (maxPx > 0) {
            val effectiveSize = sizeOverride?.coerceAtMost(maxPx) ?: maxPx
            params["size"] = effectiveSize.toString()
        }
        return Uri.parse(buildEndpointUrl(cfg, "getCoverArt.view", params))
    }

    private fun executeRequest(
        cfg: SubsonicConfig,
        endpoint: String,
        params: Map<String, String> = emptyMap(),
    ): JSONObject {
        val url = buildEndpointUrl(cfg, endpoint, params)
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "$SUBSONIC_CLIENT_NAME/1.1")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IOException("HTTP $code from server")
            }
            val json = JSONObject(body)
            val response = json.optJSONObject("subsonic-response")
                ?: throw IOException("Invalid OpenSubsonic response")
            if (!response.optString("status").equals("ok", ignoreCase = true)) {
                val errMsg = response.optJSONObject("error")?.optString("message")
                    ?.takeIf { it.isNotBlank() } ?: "Server returned an error"
                throw IOException(errMsg)
            }
            return response
        } finally {
            conn.disconnect()
        }
    }

    private fun parseAlbums(cfg: SubsonicConfig, arr: JSONArray?): List<Album> {
        if (arr == null) return emptyList()
        val list = ArrayList<Album>(arr.length())
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { list.add(parseAlbum(cfg, it)) }
        }
        return list
    }

    private fun parseAlbum(cfg: SubsonicConfig, obj: JSONObject): Album {
        val remoteId = obj.optString("id")
        val coverId = obj.optString("coverArt").takeIf { it.isNotBlank() } ?: remoteId.takeIf { it.isNotBlank() }
        return Album(
            id = stableRemoteId("subsonic_album", remoteId),
            title = obj.optString("name").ifBlank { obj.optString("title", "Unknown Album") },
            artist = obj.optString("artist", "Unknown Artist"),
            songCount = obj.optInt("songCount", 0),
            year = obj.optInt("year", 0),
            artworkUri = coverId?.let { coverArtUri(cfg, it) },
            source = MediaSource.SUBSONIC,
            remoteId = remoteId,
        )
    }

    private fun parseArtist(cfg: SubsonicConfig, obj: JSONObject): SubsonicArtist? {
        val id = obj.optString("id")
        if (id.isBlank()) return null
        val coverId = obj.optString("coverArt").takeIf { it.isNotBlank() }
        return SubsonicArtist(
            id = id,
            name = obj.optString("name", "Unknown Artist"),
            albumCount = obj.optInt("albumCount", 0),
            artworkUri = coverId?.let { coverArtUri(cfg, it, sizeOverride = 400) },
        )
    }

    private fun parseSongs(
        cfg: SubsonicConfig,
        arr: JSONArray?,
        fallbackAlbumId: String? = null,
        fallbackAlbumTitle: String? = null,
    ): List<Song> {
        if (arr == null) return emptyList()
        val list = ArrayList<Song>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val remoteId = obj.optString("id")
            if (remoteId.isBlank()) continue
            val remoteAlbId = obj.optString("albumId").ifBlank { fallbackAlbumId.orEmpty() }
            val coverId = obj.optString("coverArt").takeIf { it.isNotBlank() }
                ?: remoteAlbId.takeIf { it.isNotBlank() }
            val suffix = obj.optString("suffix").takeIf { it.isNotBlank() }
                ?.uppercase(Locale.ROOT)
                ?: formatFromMime(obj.optString("contentType"))
            val disc = obj.optInt("discNumber", 0)
            val track = obj.optInt("track", 0)
            val combinedTrack = if (disc > 0) disc * 1000 + track else track
            val rgObj = obj.optJSONObject("replayGain")
            val rgFallback = rgObj?.optDouble("fallbackGain", Double.NaN)
                ?.takeIf { it.isFinite() }?.toFloat()
            val rgTrackDb = rgObj?.optDouble("trackGain", Double.NaN)
                ?.takeIf { it.isFinite() }?.toFloat() ?: rgFallback
            val rgAlbumDb = rgObj?.optDouble("albumGain", Double.NaN)
                ?.takeIf { it.isFinite() }?.toFloat() ?: rgFallback
            val rgTrackPeak = rgObj?.optDouble("trackPeak", Double.NaN)
                ?.takeIf { it.isFinite() && it > 0.0 }?.toFloat()
            val rgAlbumPeak = rgObj?.optDouble("albumPeak", Double.NaN)
                ?.takeIf { it.isFinite() && it > 0.0 }?.toFloat()
            list.add(
                Song(
                    id = stableRemoteId("subsonic_song", remoteId),
                    title = obj.optString("title", "Unknown"),
                    artist = obj.optString("artist", "Unknown Artist"),
                    album = obj.optString("album").ifBlank { fallbackAlbumTitle ?: "Unknown Album" },
                    albumId = if (remoteAlbId.isNotBlank()) stableRemoteId("subsonic_album", remoteAlbId) else 0L,
                    duration = obj.optLong("duration", 0L) * 1000L,
                    uri = streamUri(cfg, remoteId),
                    trackNumber = combinedTrack,
                    artworkUri = coverId?.let { coverArtUri(cfg, it) },
                    source = MediaSource.SUBSONIC,
                    remoteId = remoteId,
                    remoteAlbumId = remoteAlbId.takeIf { it.isNotBlank() },
                    audioFormat = suffix,
                    bitrateKbps = obj.optInt("bitRate", 0).takeIf { it > 0 },
                    sampleRateHz = obj.optInt("samplingRate", 0).takeIf { it > 0 },
                    replayGainTrackDb = rgTrackDb,
                    replayGainAlbumDb = rgAlbumDb,
                    replayGainTrackPeak = rgTrackPeak,
                    replayGainAlbumPeak = rgAlbumPeak,
                ),
            )
        }
        return list
    }

    private fun generateSalt(): String {
        val bytes = ByteArray(6)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun md5Hex(input: String): String =
        MessageDigest.getInstance("MD5")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}

internal fun formatFromMime(mime: String?): String? {
    val clean = mime?.lowercase(Locale.ROOT)?.trim().orEmpty()
    if (clean.isEmpty()) return null
    return when {
        "opus" in clean -> "OPUS"
        "flac" in clean -> "FLAC"
        "mpeg" in clean || "mp3" in clean -> "MP3"
        "aac" in clean -> "AAC"
        "mp4" in clean || "m4a" in clean -> "M4A"
        "ogg" in clean || "vorbis" in clean -> "OGG"
        "wav" in clean -> "WAV"
        else -> clean.substringAfter('/', "").substringBefore(';').uppercase(Locale.ROOT).takeIf { it.isNotBlank() }
    }
}
