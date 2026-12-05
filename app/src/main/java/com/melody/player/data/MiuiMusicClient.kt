package com.fcs.startune.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

internal const val MIUI_PREFS_NAME = "miui_music_config"
internal const val KEY_MIUI_MUSIC_URL = "music_url"
internal const val KEY_MIUI_AUTH_URL = "auth_url"
internal const val KEY_MIUI_USERNAME = "username"
internal const val KEY_MIUI_PASSWORD = "password" // legacy — scrubbed on save
internal const val KEY_MIUI_COOKIE = "session_cookie" // legacy — scrubbed on save
internal const val KEY_MIUI_ACCESS_TOKEN_ENC = "access_token_enc"
internal const val KEY_MIUI_REFRESH_TOKEN_ENC = "refresh_token_enc"
internal const val KEY_MIUI_REFRESH_EXPIRES_AT = "refresh_expires_at"

const val DEFAULT_MIUI_MUSIC_URL = "http://192.168.191.153:3001"
const val DEFAULT_MIUI_AUTH_URL = "http://192.168.191.153:3000"
private const val PRODUCTION_ACCOUNTS_ORIGIN = "https://accounts.yanegr.ks.ua"
private const val YANEGR_MUSIC_CLIENT_ID = "yanegr-music"
private const val DEFAULT_REFRESH_TTL_MS = 14L * 24L * 3600L * 1000L

private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private val SECURE_RANDOM = SecureRandom()

data class MiuiConfig(
    val musicBaseUrl: String = DEFAULT_MIUI_MUSIC_URL,
    val authBaseUrl: String = DEFAULT_MIUI_AUTH_URL,
    val username: String = "",
    val accessToken: String = "",
    val refreshToken: String = "",
    val refreshExpiresAtMs: Long = 0L,
) {
    val isSignedIn: Boolean
        get() = accessToken.isNotBlank() ||
            (refreshToken.isNotBlank() && (refreshExpiresAtMs == 0L || System.currentTimeMillis() < refreshExpiresAtMs))
}

data class MiuiTrackPage(
    val songs: List<Song>,
    val nextCursor: String?,
)

data class MiuiAlbumDetail(
    val album: Album,
    val songs: List<Song>,
)

data class MiuiPlaylist(
    val id: String,
    val name: String,
    val songCount: Int,
)

internal class MiuiMusicStore(context: Context) {
    init {
        NetworkSessionRegistry.init(context)
    }

    val config: StateFlow<MiuiConfig> = NetworkSessionRegistry.config

    fun save(config: MiuiConfig) {
        NetworkSessionRegistry.saveConfig(config)
    }

    fun signOut(): MiuiConfig = NetworkSessionRegistry.clearSessionAtomically()
}

internal fun defaultAuthUrlForMusic(musicBaseUrl: String): String {
    val host = Uri.parse(musicBaseUrl).host?.lowercase().orEmpty()
    return if (host == "yanegr.ks.ua" || host.endsWith(".yanegr.ks.ua")) {
        PRODUCTION_ACCOUNTS_ORIGIN
    } else {
        DEFAULT_MIUI_AUTH_URL
    }
}

internal fun isAllowedCleartextHost(host: String?): Boolean {
    val h = host?.trim()?.lowercase()?.removePrefix("[")?.removeSuffix("]") ?: return false
    if (h == "localhost" || h == "127.0.0.1" || h == "10.0.2.2" || h == "::1") return true
    val parts = h.split('.')
    if (parts.size != 4) return false
    val octets = parts.map { it.toIntOrNull() ?: return false }
    if (octets.any { it !in 0..255 }) return false
    val a = octets[0]
    val b = octets[1]
    return when {
        a == 10 -> true // 10.0.0.0/8 (RFC1918)
        a == 127 -> true // 127.0.0.0/8 (loopback)
        a == 172 && b in 16..31 -> true // 172.16.0.0/12 (RFC1918)
        a == 192 && b == 168 -> true // 192.168.0.0/16 (RFC1918)
        a == 100 && b in 64..127 -> true // 100.64.0.0/10 (ZeroTier/CGNAT)
        else -> false
    }
}

internal fun normalizeMiuiUrl(raw: String, fallback: String): String {
    val trimmed = raw.trim().trimEnd('/')
    if (trimmed.isEmpty()) return fallback
    val hasScheme = trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    val tentative = if (hasScheme) {
        trimmed
    } else {
        val candidateHost = trimmed.substringBefore('/').substringBefore(':')
        val scheme = if (isAllowedCleartextHost(candidateHost)) "http://" else "https://"
        "$scheme$trimmed"
    }
    val cleaned = tentative.removeSuffix("/api/covers").removeSuffix("/api").trimEnd('/')
    val parsed = Uri.parse(cleaned)
    val host = parsed.host
    // Enforce TLS for public (non-loopback, non-RFC1918, non-CGNAT) hosts per AUTH_SSO_POLICY §6.1.
    if (parsed.scheme.equals("http", ignoreCase = true) && !isAllowedCleartextHost(host)) {
        return "https://" + cleaned.removePrefix("http://").removePrefix("HTTP://")
    }
    return cleaned
}

class MiuiAuthRequiredException(message: String = "Sign in required") : IOException(message)

class MiuiMusicClient(
    private val configProvider: () -> MiuiConfig,
    private val onSessionUpdated: (MiuiConfig) -> Unit,
) {
    /**
     * Authenticates with YaNEGR Accounts IdP and completes OAuth2 Authorization Code + PKCE
     * exchange for a `yanegr-music`-scoped Bearer access token + rotating refresh token.
     */
    suspend fun login(
        identifier: String,
        password: String,
        musicBaseUrl: String = DEFAULT_MIUI_MUSIC_URL,
        authBaseUrl: String = DEFAULT_MIUI_AUTH_URL,
    ): MiuiConfig = withContext(Dispatchers.IO) {
        val trimmedIdentifier = identifier.trim()
        if (trimmedIdentifier.isBlank() || password.isBlank()) {
            throw IOException("Enter login and password")
        }
        val cleanMusic = normalizeMiuiUrl(musicBaseUrl, DEFAULT_MIUI_MUSIC_URL)
        val cleanAuth = resolveAuthBaseUrl(cleanMusic, authBaseUrl)

        val tokens = performSsoPkceLogin(
            authBaseUrl = cleanAuth,
            musicBaseUrl = cleanMusic,
            identifier = trimmedIdentifier,
            password = password,
        )

        val updated = MiuiConfig(
            musicBaseUrl = cleanMusic,
            authBaseUrl = cleanAuth,
            username = tokens.username?.takeIf { it.isNotBlank() } ?: trimmedIdentifier,
            accessToken = tokens.accessToken,
            refreshToken = tokens.refreshToken,
            refreshExpiresAtMs = tokens.refreshExpiresAtMs,
        )
        onSessionUpdated(updated)
        updated
    }

    /**
     * Best-effort server-side revocation at IdP `POST /api/auth/logout`.
     * Local credentials MUST already be cleared atomically before invoking this.
     */
    suspend fun revokeRemoteSession(previous: MiuiConfig) = withContext(Dispatchers.IO) {
        if (previous.accessToken.isBlank() && previous.refreshToken.isBlank()) return@withContext
        val payload = JSONObject().apply {
            if (previous.refreshToken.isNotBlank()) {
                put("refreshToken", previous.refreshToken)
            }
        }.toString()
        val builder = Request.Builder()
            .url("${previous.authBaseUrl}/api/auth/logout")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
        if (previous.accessToken.isNotBlank()) {
            builder.header("Authorization", "Bearer ${previous.accessToken}")
        }
        runCatching {
            NetworkSessionRegistry.authHttpClient.newCall(builder.build()).execute().close()
        }
    }

    suspend fun getRecommended(): List<Song> = withContext(Dispatchers.IO) {
        val (cfg, json) = getJson("/api/tracks/recommended")
        parseTracks(cfg, json.optJSONArray("items"))
    }

    suspend fun getTracks(limit: Int = 100, cursor: String? = null, query: String? = null): MiuiTrackPage =
        withContext(Dispatchers.IO) {
            val params = buildList {
                add("limit=${limit.coerceIn(1, 100)}")
                if (!cursor.isNullOrBlank()) {
                    add("cursor=${URLEncoder.encode(cursor, "UTF-8")}")
                }
                if (!query.isNullOrBlank()) {
                    add("q=${URLEncoder.encode(query.trim(), "UTF-8")}")
                }
            }.joinToString("&")
            val (cfg, json) = getJson("/api/tracks?$params")
            val songs = parseTracks(cfg, json.optJSONArray("items"))
            val next = json.optString("nextCursor", "").takeIf { it.isNotBlank() && it != "null" }
            MiuiTrackPage(songs = songs, nextCursor = next)
        }

    suspend fun getAlbums(limit: Int = 100, query: String? = null): List<Album> = withContext(Dispatchers.IO) {
        val params = buildList {
            add("limit=${limit.coerceIn(1, 100)}")
            if (!query.isNullOrBlank()) {
                add("q=${URLEncoder.encode(query.trim(), "UTF-8")}")
            }
        }.joinToString("&")
        val (cfg, json) = getJson("/api/albums?$params")
        val arr = json.optJSONArray("albums") ?: json.optJSONArray("items")
        parseAlbums(cfg, arr)
    }

    suspend fun getAlbumDetail(remoteAlbumId: String): MiuiAlbumDetail = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(remoteAlbumId, "UTF-8")
        val (cfg, json) = getJson("/api/albums/$encoded")
        val albumObj = json.optJSONObject("album") ?: json
        val album = parseAlbum(cfg, albumObj)
        val songs = parseTracks(
            cfg,
            albumObj.optJSONArray("tracks") ?: json.optJSONArray("tracks"),
            fallbackAlbumId = remoteAlbumId,
            fallbackAlbumTitle = album.title,
        )
        MiuiAlbumDetail(album = album.copy(songCount = songs.size), songs = songs)
    }

    suspend fun getLibrary(): List<Song> = withContext(Dispatchers.IO) {
        val (cfg, json) = getJson("/api/library")
        parseTracks(cfg, json.optJSONArray("items"))
    }

    suspend fun setTrackLiked(remoteTrackId: String, liked: Boolean) = withContext(Dispatchers.IO) {
        val cleanId = remoteTrackId.trim()
        if (cleanId.isEmpty()) throw IOException("Invalid track ID")
        val cfg = ensureAuthorizedConfig()
        val request = if (liked) {
            val payload = JSONObject().put("trackId", cleanId).toString()
            Request.Builder()
                .url("${cfg.musicBaseUrl}/api/library")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .header("Accept", "application/json")
                .build()
        } else {
            val encoded = URLEncoder.encode(cleanId, "UTF-8")
            Request.Builder()
                .url("${cfg.musicBaseUrl}/api/library?trackId=$encoded")
                .delete()
                .header("Accept", "application/json")
                .build()
        }

        NetworkSessionRegistry.sharedHttpClient.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            handleErrorIfNeeded(resp.code, resp.priorResponse != null, body)
        }
    }

    suspend fun getPlaylists(): List<MiuiPlaylist> = withContext(Dispatchers.IO) {
        val (_, json) = getJson("/api/playlists")
        val arr = json.optJSONArray("items") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                if (id.isBlank()) continue
                add(
                    MiuiPlaylist(
                        id = id,
                        name = obj.optString("name").ifBlank { obj.optString("title", "Playlist") },
                        songCount = obj.optInt("track_count", obj.optInt("songCount", 0)),
                    ),
                )
            }
        }
    }

    private data class IssuedTokens(
        val accessToken: String,
        val refreshToken: String,
        val refreshExpiresAtMs: Long,
        val username: String?,
    )

    private fun resolveAuthBaseUrl(cleanMusic: String, rawAuth: String): String {
        val musicHost = Uri.parse(cleanMusic).host?.lowercase().orEmpty()
        val isProductionYanegr = musicHost == "yanegr.ks.ua" || musicHost.endsWith(".yanegr.ks.ua")
        if (isProductionYanegr) {
            // Policy §6.1: *.yanegr.ks.ua servers must authenticate exclusively against https://accounts.yanegr.ks.ua.
            return PRODUCTION_ACCOUNTS_ORIGIN
        }
        val trimmedAuth = rawAuth.trim()
        if (trimmedAuth.isNotEmpty()) {
            return normalizeMiuiUrl(trimmedAuth, DEFAULT_MIUI_AUTH_URL)
        }
        // Auto-discover IdP origin from /api/auth/sso/login redirect when auth URL is left blank.
        val discovered = discoverAuthOrigin(cleanMusic)
        return discovered ?: DEFAULT_MIUI_AUTH_URL
    }

    private fun discoverAuthOrigin(cleanMusic: String): String? {
        val req = Request.Builder()
            .url("$cleanMusic/api/auth/sso/login?continue=%2F")
            .get()
            .build()
        return runCatching {
            NetworkSessionRegistry.authHttpClient.newCall(req).execute().use { resp ->
                val loc = resp.header("Location") ?: return@use null
                val parsed = loc.toHttpUrlOrNull() ?: return@use null
                val defaultPort = if (parsed.isHttps) 443 else 80
                val portPart = if (parsed.port != defaultPort) ":${parsed.port}" else ""
                normalizeMiuiUrl("${parsed.scheme}://${parsed.host}$portPart", DEFAULT_MIUI_AUTH_URL)
            }
        }.getOrNull()
    }

    private fun performSsoPkceLogin(
        authBaseUrl: String,
        musicBaseUrl: String,
        identifier: String,
        password: String,
    ): IssuedTokens {
        val authClient = NetworkSessionRegistry.authHttpClient

        // Step 1: Authenticate against Accounts IdP (/api/auth/login) to establish an IdP session.
        val loginPayload = JSONObject()
            .put("identifier", identifier)
            .put("password", password)
            .toString()
        val loginReq = Request.Builder()
            .url("$authBaseUrl/api/auth/login")
            .post(loginPayload.toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .build()

        val idpCookies = LinkedHashMap<String, String>()
        var loginUsername: String? = null
        var directMusicTokens: IssuedTokens? = null

        authClient.newCall(loginReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrNull()
            if (resp.code == 403 && (json?.has("email") == true || json?.optBoolean("requiresVerification") == true)) {
                throw IOException("Email verification required. Verify your account on YaNEGR Accounts first.")
            }
            if (!resp.isSuccessful) {
                val msg = json?.optString("error")?.takeIf { it.isNotBlank() }
                    ?: "Login failed (HTTP ${resp.code})"
                throw IOException(msg)
            }
            loginUsername = json?.optJSONObject("user")?.optString("username")?.takeIf { it.isNotBlank() }
                ?: json?.optString("username")?.takeIf { it.isNotBlank() }

            // Collect active (non-cleared) IdP session cookies from Set-Cookie headers.
            extractActiveCookies(resp.headers("Set-Cookie"), idpCookies)

            // Fast path only if the IdP directly returned a yanegr-music scoped token pair.
            if (json != null) {
                val directAccess = json.optString("access_token")
                    .ifBlank { json.optString("accessToken") }
                val directRefresh = json.optString("refresh_token")
                    .ifBlank { json.optString("refreshToken") }
                if (directAccess.isNotBlank() && extractJwtAudience(directAccess) == YANEGR_MUSIC_CLIENT_ID) {
                    directMusicTokens = IssuedTokens(
                        accessToken = directAccess,
                        refreshToken = directRefresh,
                        refreshExpiresAtMs = parseRefreshExpiryMs(json)
                            ?: (System.currentTimeMillis() + DEFAULT_REFRESH_TTL_MS),
                        username = loginUsername,
                    )
                }
            }
        }

        directMusicTokens?.let { return it }

        if (idpCookies.isEmpty()) {
            throw IOException("Accounts server did not establish a login session")
        }

        // Step 2: Request a single-use OAuth2 Authorization Code with PKCE S256 for yanegr-music.
        val codeVerifier = randomBase64Url(32)
        val codeChallenge = sha256Base64Url(codeVerifier)
        val state = randomBase64Url(16)
        val redirectUri = "$musicBaseUrl/api/auth/callback"

        val authorizeUrl = "$authBaseUrl/api/auth/sso/authorize" +
            "?client_id=$YANEGR_MUSIC_CLIENT_ID" +
            "&redirect_uri=${URLEncoder.encode(redirectUri, "UTF-8")}" +
            "&code_challenge=${URLEncoder.encode(codeChallenge, "UTF-8")}" +
            "&code_challenge_method=S256" +
            "&state=${URLEncoder.encode(state, "UTF-8")}"

        val cookieHeader = idpCookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
        val authorizeReq = Request.Builder()
            .url(authorizeUrl)
            .get()
            .header("Cookie", cookieHeader)
            .header("Accept", "application/json")
            .build()

        val authCode = authClient.newCall(authorizeReq).execute().use { resp ->
            val location = resp.header("Location")
            if (resp.code !in 300..399 || location.isNullOrBlank()) {
                val body = resp.body?.string().orEmpty()
                val msg = runCatching { JSONObject(body).optString("error") }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "SSO authorization failed (HTTP ${resp.code})"
                throw IOException(msg)
            }
            val resolved = resp.request.url.resolve(location)
                ?: throw IOException("Invalid SSO redirect URL")
            val path = resolved.encodedPath
            if (path.startsWith("/verify")) {
                throw IOException("Account verification required before signing in.")
            }
            if (path.startsWith("/login")) {
                throw IOException("Accounts session was rejected during SSO authorization.")
            }
            val returnedState = resolved.queryParameter("state")
            if (returnedState != state) {
                throw IOException("SSO state mismatch — please try again.")
            }
            val errorParam = resolved.queryParameter("error")
            if (!errorParam.isNullOrBlank()) {
                throw IOException("SSO error: $errorParam")
            }
            resolved.queryParameter("code")?.takeIf { it.isNotBlank() }
                ?: throw IOException("SSO redirect did not include an authorization code")
        }

        // Step 3: Exchange authorization code + PKCE verifier for yanegr-music access & refresh tokens.
        val tokenPayload = JSONObject()
            .put("grant_type", "authorization_code")
            .put("client_id", YANEGR_MUSIC_CLIENT_ID)
            .put("code", authCode)
            .put("redirect_uri", redirectUri)
            .put("code_verifier", codeVerifier)
            .toString()

        val tokenReq = Request.Builder()
            .url("$authBaseUrl/api/auth/sso/token")
            .post(tokenPayload.toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .build()

        authClient.newCall(tokenReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrNull()
            if (!resp.isSuccessful || json == null) {
                val msg = json?.optString("error")?.takeIf { it.isNotBlank() }
                    ?: "Token exchange failed (HTTP ${resp.code})"
                throw IOException(msg)
            }
            val accessToken = json.optString("access_token")
                .ifBlank { json.optString("accessToken") }
                .ifBlank { json.optString("token") }
            val refreshToken = json.optString("refresh_token")
                .ifBlank { json.optString("refreshToken") }
            if (accessToken.isBlank()) {
                throw IOException("Server did not return an access token")
            }
            val resolvedUsername = json.optJSONObject("user")?.optString("username")?.takeIf { it.isNotBlank() }
                ?: json.optString("username").takeIf { it.isNotBlank() }
                ?: loginUsername
            val refreshExp = parseRefreshExpiryMs(json)
                ?: (System.currentTimeMillis() + DEFAULT_REFRESH_TTL_MS)

            return IssuedTokens(
                accessToken = accessToken,
                refreshToken = refreshToken,
                refreshExpiresAtMs = refreshExp,
                username = resolvedUsername,
            )
        }
    }

    private fun ensureAuthorizedConfig(): MiuiConfig {
        var cfg = configProvider()
        if (!cfg.isSignedIn) {
            throw MiuiAuthRequiredException()
        }
        if (cfg.accessToken.isBlank()) {
            when (NetworkSessionRegistry.ensureAccessToken()) {
                RefreshOutcome.REFRESHED -> cfg = configProvider()
                RefreshOutcome.REVOKED -> throw MiuiAuthRequiredException("Session expired. Please sign in again.")
                RefreshOutcome.TRANSIENT_ERROR -> throw IOException("Couldn't reach auth server. Try again.")
            }
        }
        return cfg
    }

    private fun handleErrorIfNeeded(code: Int, hadPriorResponse: Boolean, body: String) {
        when (code) {
            in 200..299 -> return
            401 -> {
                val latestCfg = configProvider()
                if (!latestCfg.isSignedIn) {
                    // Authoritative refresh rejection already cleared the session.
                    throw MiuiAuthRequiredException("Session expired. Please sign in again.")
                }
                if (hadPriorResponse) {
                    // Persistent 401 even after a fresh access-token rotation (§1.3 & §7.3).
                    NetworkSessionRegistry.clearSessionAtomically()
                    throw MiuiAuthRequiredException("Session revoked. Please sign in again.")
                }
                // Refresh failed transiently (e.g. IdP down/timeout) — preserve local session.
                throw IOException("Couldn't refresh session right now. Try again.")
            }
            503 -> {
                // Policy §2.2: 503 means IdP introspect outage — never sign the user out.
                val msg = runCatching { JSONObject(body).optString("error") }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: "Auth service temporarily unavailable (503)"
                throw IOException(msg)
            }
            else -> {
                // Permission 403 or 4xx/5xx — never wipe session (§7.3).
                val msg = runCatching { JSONObject(body).optString("error") }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: "Server error (HTTP $code)"
                throw IOException(msg)
            }
        }
    }

    private fun getJson(pathAndQuery: String): Pair<MiuiConfig, JSONObject> {
        val cfg = ensureAuthorizedConfig()
        val url = "${cfg.musicBaseUrl}$pathAndQuery"
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .build()

        NetworkSessionRegistry.sharedHttpClient.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            handleErrorIfNeeded(resp.code, resp.priorResponse != null, body)
            val latestCfg = configProvider()
            return latestCfg to JSONObject(body)
        }
    }

    private fun extractActiveCookies(setCookieHeaders: List<String>, target: MutableMap<String, String>) {
        for (raw in setCookieHeaders) {
            val parts = raw.split(';')
            val pair = parts.firstOrNull()?.trim().orEmpty()
            val eqIdx = pair.indexOf('=')
            if (eqIdx <= 0) continue
            val name = pair.substring(0, eqIdx).trim()
            val value = pair.substring(eqIdx + 1).trim()
            val attrs = parts.drop(1).map { it.trim().lowercase() }
            val isCleared = value.isEmpty() ||
                attrs.any { it == "max-age=0" || it.startsWith("expires=") && it.contains("1970") }
            if (isCleared) {
                target.remove(name)
            } else {
                target[name] = value
            }
        }
    }

    private fun extractJwtAudience(jwt: String): String? {
        val parts = jwt.split('.')
        if (parts.size < 2) return null
        return runCatching {
            val decoded = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
            val payload = JSONObject(String(decoded, Charsets.UTF_8))
            payload.optString("aud").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun randomBase64Url(numBytes: Int): String {
        val bytes = ByteArray(numBytes)
        SECURE_RANDOM.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun sha256Base64Url(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun parseAlbums(cfg: MiuiConfig, arr: JSONArray?): List<Album> {
        if (arr == null) return emptyList()
        val list = ArrayList<Album>(arr.length())
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { list.add(parseAlbum(cfg, it)) }
        }
        return list
    }

    private fun parseAlbum(cfg: MiuiConfig, obj: JSONObject): Album {
        val rawId = obj.optString("id").ifBlank { obj.optLong("id", 0L).toString() }
        val hasCover = obj.optBoolean("has_cover", true)
        val artistsArr = obj.optJSONArray("album_artists") ?: obj.optJSONArray("artists")
        val artistText = joinArtistNames(artistsArr)
            ?: obj.optString("album_artist_name").takeIf { it.isNotBlank() && it != "null" }
            ?: obj.optString("artist_name").takeIf { it.isNotBlank() && it != "null" }
            ?: "Unknown Artist"
        return Album(
            id = stableRemoteId("miui_album", rawId),
            title = obj.optString("title", "Unknown Album"),
            artist = artistText,
            songCount = obj.optInt("track_count", 0),
            year = obj.optInt("year", 0),
            artworkUri = if (hasCover && rawId.isNotBlank() && rawId != "0") {
                Uri.parse("${cfg.musicBaseUrl}/api/covers/$rawId")
            } else {
                null
            },
            source = MediaSource.MIUI,
            remoteId = rawId,
        )
    }

    private fun parseTracks(
        cfg: MiuiConfig,
        arr: JSONArray?,
        fallbackAlbumId: String? = null,
        fallbackAlbumTitle: String? = null,
    ): List<Song> {
        if (arr == null) return emptyList()
        val list = ArrayList<Song>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val rawId = obj.optString("id")
            if (rawId.isBlank()) continue
            val rawAlbumId = obj.optString("album_id").takeIf { it.isNotBlank() && it != "null" }
                ?: fallbackAlbumId.orEmpty()
            val hasCover = obj.optBoolean("has_cover", rawAlbumId.isNotBlank())
            val artistText = joinArtistNames(obj.optJSONArray("artists"))
                ?: obj.optString("artist_name").takeIf { it.isNotBlank() && it != "null" }
                ?: "Unknown Artist"
            val durationMs = (obj.optDouble("duration_sec", 0.0) * 1000.0).toLong().coerceAtLeast(0L)
            val coverUri = if (hasCover && rawAlbumId.isNotBlank() && rawAlbumId != "0") {
                Uri.parse("${cfg.musicBaseUrl}/api/covers/$rawAlbumId")
            } else {
                null
            }
            val rgObj = obj.optJSONObject("replay_gain") ?: obj.optJSONObject("replayGain")
            val rgTrackDb = parseOptGainDb(rgObj, "track_gain", "trackGain")
                ?: parseOptGainDb(obj, "replaygain_track_gain", "track_gain", "replayGainTrack")
            val rgAlbumDb = parseOptGainDb(rgObj, "album_gain", "albumGain")
                ?: parseOptGainDb(obj, "replaygain_album_gain", "album_gain", "replayGainAlbum")
            val rgTrackPeak = parseOptPeak(rgObj, "track_peak", "trackPeak")
                ?: parseOptPeak(obj, "replaygain_track_peak", "track_peak", "replayGainTrackPeak")
            val rgAlbumPeak = parseOptPeak(rgObj, "album_peak", "albumPeak")
                ?: parseOptPeak(obj, "replaygain_album_peak", "album_peak", "replayGainAlbumPeak")
            list.add(
                Song(
                    id = stableRemoteId("miui_song", rawId),
                    title = obj.optString("title", "Unknown"),
                    artist = artistText,
                    album = obj.optString("album_title").takeIf { it.isNotBlank() && it != "null" }
                        ?: fallbackAlbumTitle ?: "Unknown Album",
                    albumId = if (rawAlbumId.isNotBlank()) stableRemoteId("miui_album", rawAlbumId) else 0L,
                    duration = durationMs,
                    uri = Uri.parse("${cfg.musicBaseUrl}/api/tracks/${URLEncoder.encode(rawId, "UTF-8")}/stream"),
                    trackNumber = i + 1,
                    artworkUri = coverUri,
                    source = MediaSource.MIUI,
                    remoteId = rawId,
                    remoteAlbumId = rawAlbumId.takeIf { it.isNotBlank() },
                    audioFormat = formatFromMime(obj.optString("mime")),
                    bitrateKbps = obj.optInt("bitrate_kbps", 0).takeIf { it > 0 },
                    sampleRateHz = obj.optInt("sample_rate", 0).takeIf { it > 0 },
                    replayGainTrackDb = rgTrackDb,
                    replayGainAlbumDb = rgAlbumDb,
                    replayGainTrackPeak = rgTrackPeak,
                    replayGainAlbumPeak = rgAlbumPeak,
                ),
            )
        }
        return list
    }

    private fun parseOptGainDb(obj: JSONObject?, vararg keys: String): Float? {
        if (obj == null) return null
        for (key in keys) {
            if (!obj.has(key) || obj.isNull(key)) continue
            val num = obj.optDouble(key, Double.NaN)
            if (num.isFinite()) return num.toFloat()
            val parsed = com.fcs.startune.player.ReplayGainAudioProcessor.parseGainDb(obj.optString(key))
            if (parsed != null) return parsed
        }
        return null
    }

    private fun parseOptPeak(obj: JSONObject?, vararg keys: String): Float? {
        if (obj == null) return null
        for (key in keys) {
            if (!obj.has(key) || obj.isNull(key)) continue
            val num = obj.optDouble(key, Double.NaN)
            if (num.isFinite() && num > 0.0) return num.toFloat()
            val parsed = com.fcs.startune.player.ReplayGainAudioProcessor.parsePeak(obj.optString(key))
            if (parsed != null) return parsed
        }
        return null
    }

    private fun joinArtistNames(arr: JSONArray?): String? {
        if (arr == null || arr.length() == 0) return null
        val names = buildList {
            for (i in 0 until arr.length()) {
                val name = arr.optJSONObject(i)?.optString("name")?.trim()
                if (!name.isNullOrBlank()) add(name)
            }
        }
        return names.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }
}
