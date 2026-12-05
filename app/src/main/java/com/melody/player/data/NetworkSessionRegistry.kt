package com.fcs.startune.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Authenticator
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import org.json.JSONObject
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.MessageDigest
import java.time.Instant
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
private const val KEY_ALIAS = "kokos_yanegr_token_aes_gcm_v1"
private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_IV_BYTES = 12
private const val GCM_TAG_BITS = 128
private const val ENCRYPTED_PREFIX = "v1:"

private const val HEADER_AUTH_RETRY = "X-Kokos-Auth-Retry"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private const val DEFAULT_REFRESH_TTL_MS = 14L * 24L * 3600L * 1000L

/**
 * Fail-closed Android Keystore AES-256-GCM cipher for persisted access/refresh tokens.
 * Never falls back to plaintext storage on Keystore errors.
 */
private object TokenCipher {
    @Volatile
    private var cachedKey: SecretKey? = null
    private val keyLock = Any()

    fun encrypt(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        return try {
            encryptOnce(plaintext)
        } catch (_: Exception) {
            evictCachedKey()
            try {
                encryptOnce(plaintext)
            } catch (e: Exception) {
                throw IOException("Failed to encrypt auth token with Android Keystore", e)
            }
        }
    }

    fun decrypt(stored: String?): String? {
        if (stored.isNullOrBlank() || !stored.startsWith(ENCRYPTED_PREFIX)) return null
        val payload = try {
            Base64.decode(stored.removePrefix(ENCRYPTED_PREFIX), Base64.NO_WRAP)
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (payload.size <= GCM_IV_BYTES) return null
        return try {
            decryptOnce(payload)
        } catch (_: Exception) {
            evictCachedKey()
            try {
                decryptOnce(payload)
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun encryptOnce(plaintext: String): String {
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        if (iv == null || iv.size != GCM_IV_BYTES) {
            throw GeneralSecurityException("Unexpected GCM IV length")
        }
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        return ENCRYPTED_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptOnce(payload: ByteArray): String {
        val key = getExistingKey() ?: throw GeneralSecurityException("Missing Keystore key")
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        val spec = GCMParameterSpec(GCM_TAG_BITS, payload, 0, GCM_IV_BYTES)
        cipher.init(Cipher.DECRYPT_MODE, key, spec)
        val plainBytes = cipher.doFinal(payload, GCM_IV_BYTES, payload.size - GCM_IV_BYTES)
        return String(plainBytes, Charsets.UTF_8)
    }

    private fun evictCachedKey() {
        synchronized(keyLock) {
            cachedKey = null
        }
    }

    private fun getExistingKey(): SecretKey? {
        cachedKey?.let { return it }
        synchronized(keyLock) {
            cachedKey?.let { return it }
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            cachedKey = existing
            return existing
        }
    }

    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
        synchronized(keyLock) {
            getExistingKey()?.let { return it }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            generator.init(spec)
            return generator.generateKey().also { cachedKey = it }
        }
    }
}

internal enum class RefreshOutcome {
    REFRESHED,
    REVOKED,
    TRANSIENT_ERROR,
}

internal object NetworkSessionRegistry {
    private val refreshLock = Any()

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var miuiOrigin: String? = null

    @Volatile
    private var sessionGeneration: Long = 0L

    private val _config = MutableStateFlow(MiuiConfig())
    val config: StateFlow<MiuiConfig> = _config.asStateFlow()

    /**
     * Dedicated auth client for IdP credential and token endpoints.
     * Strictly disables redirects and SSL downgrades.
     */
    val authHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    /**
     * Single shared OkHttpClient for YaNEGR Music API calls, Coil album covers, and
     * ExoPlayer OkHttpDataSource streaming. Shares one single-flight TokenRefreshAuthenticator
     * guarded by [refreshLock] so concurrent 401s (including mid-track Range: resumes)
     * trigger at most one /api/auth/refresh call.
     */
    val sharedHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(false)
            .addInterceptor(attachBearerInterceptor)
            .addNetworkInterceptor(networkCredentialGuardInterceptor)
            .authenticator(tokenRefreshAuthenticator)
            .build()
    }

    private val attachBearerInterceptor = Interceptor { chain ->
        val original = chain.request()
        if (!isMiuiOrigin(original.url)) {
            return@Interceptor chain.proceed(original)
        }
        val token = _config.value.accessToken
        val builder = original.newBuilder().removeHeader("Cookie")
        if (token.isNotBlank() && original.header("Authorization") == null) {
            builder.header("Authorization", "Bearer $token")
        }
        chain.proceed(builder.build())
    }

    private val networkCredentialGuardInterceptor = Interceptor { chain ->
        val original = chain.request()
        val builder = original.newBuilder().removeHeader(HEADER_AUTH_RETRY)
        if (!isMiuiOrigin(original.url)) {
            // Strip credentials on any cross-origin redirect hop.
            if (original.header("Authorization")?.startsWith("Bearer ", ignoreCase = true) == true) {
                builder.removeHeader("Authorization")
            }
            builder.removeHeader("Cookie")
        } else {
            builder.removeHeader("Cookie")
        }
        chain.proceed(builder.build())
    }

    private val tokenRefreshAuthenticator = Authenticator { _: Route?, response: Response ->
        val failedRequest = response.request
        if (!isMiuiOrigin(failedRequest.url)) return@Authenticator null
        if (responseCount(response) >= 2 || failedRequest.header(HEADER_AUTH_RETRY) != null) {
            return@Authenticator null
        }

        val failedBearer = failedRequest.header("Authorization")
            ?.takeIf { it.startsWith("Bearer ", ignoreCase = true) }
            ?.substring(7)
            ?.trim()

        synchronized(refreshLock) {
            val current = _config.value
            val gen = sessionGeneration
            if (!current.isSignedIn) return@Authenticator null

            // Another concurrent request already rotated the token while we waited for the lock.
            if (current.accessToken.isNotBlank() && current.accessToken != failedBearer) {
                return@Authenticator failedRequest.newBuilder()
                    .header("Authorization", "Bearer ${current.accessToken}")
                    .header(HEADER_AUTH_RETRY, "1")
                    .removeHeader("Cookie")
                    .build()
            }

            if (current.refreshToken.isBlank()) {
                clearSessionLocked(expectedGeneration = gen)
                return@Authenticator null
            }

            if (current.refreshExpiresAtMs > 0L && System.currentTimeMillis() >= current.refreshExpiresAtMs) {
                clearSessionLocked(expectedGeneration = gen)
                return@Authenticator null
            }

            when (performRefreshLocked(current, gen)) {
                RefreshOutcome.REFRESHED -> {
                    val freshToken = _config.value.accessToken
                    if (freshToken.isBlank()) return@Authenticator null
                    failedRequest.newBuilder()
                        .header("Authorization", "Bearer $freshToken")
                        .header(HEADER_AUTH_RETRY, "1")
                        .removeHeader("Cookie")
                        .build()
                }
                RefreshOutcome.REVOKED, RefreshOutcome.TRANSIENT_ERROR -> null
            }
        }
    }

    fun init(context: Context) {
        synchronized(refreshLock) {
            if (prefs != null) return
            val store = context.applicationContext.getSharedPreferences(MIUI_PREFS_NAME, Context.MODE_PRIVATE)
            prefs = store
            val loaded = runCatching { loadFromPrefs(store) }.getOrElse { MiuiConfig() }
            miuiOrigin = originKey(loaded.musicBaseUrl)
            _config.value = loaded
        }
    }

    fun saveConfig(config: MiuiConfig) {
        val normalizedMusic = normalizeMiuiUrl(config.musicBaseUrl, DEFAULT_MIUI_MUSIC_URL)
        val normalizedAuth = normalizeMiuiUrl(
            raw = config.authBaseUrl,
            fallback = defaultAuthUrlForMusic(normalizedMusic),
        )
        val normalized = config.copy(
            musicBaseUrl = normalizedMusic,
            authBaseUrl = normalizedAuth,
        )
        synchronized(refreshLock) {
            val previous = _config.value
            val serverOrUserChanged = !previous.musicBaseUrl.equals(normalized.musicBaseUrl, ignoreCase = true) ||
                !previous.authBaseUrl.equals(normalized.authBaseUrl, ignoreCase = true) ||
                !previous.username.equals(normalized.username, ignoreCase = true)
            if (serverOrUserChanged || normalized.accessToken != previous.accessToken) {
                sessionGeneration++
            }
            persistLocked(normalized)
            miuiOrigin = originKey(normalized.musicBaseUrl)
            _config.value = normalized
        }
    }

    /**
     * Atomically clears local credentials and increments session generation before any network logout.
     * Returns the previous [MiuiConfig] so the caller can best-effort revoke on the IdP.
     */
    fun clearSessionAtomically(): MiuiConfig {
        synchronized(refreshLock) {
            val previous = _config.value
            clearSessionLocked(expectedGeneration = sessionGeneration)
            return previous
        }
    }

    /**
     * Ensures a usable access token is present before an explicit API request when the app
     * only holds an unexpired refresh token (e.g. cold start after 15m expiry).
     */
    fun ensureAccessToken(): RefreshOutcome {
        val snapshot = _config.value
        if (snapshot.accessToken.isNotBlank()) return RefreshOutcome.REFRESHED
        if (snapshot.refreshToken.isBlank()) return RefreshOutcome.REVOKED
        synchronized(refreshLock) {
            val current = _config.value
            val gen = sessionGeneration
            if (current.accessToken.isNotBlank()) return RefreshOutcome.REFRESHED
            if (current.refreshToken.isBlank()) {
                clearSessionLocked(expectedGeneration = gen)
                return RefreshOutcome.REVOKED
            }
            if (current.refreshExpiresAtMs > 0L && System.currentTimeMillis() >= current.refreshExpiresAtMs) {
                clearSessionLocked(expectedGeneration = gen)
                return RefreshOutcome.REVOKED
            }
            return performRefreshLocked(current, gen)
        }
    }

    fun isMiuiOrigin(uri: Uri?): Boolean {
        if (uri == null) return false
        return isMiuiOrigin(uri.scheme, uri.host, uri.port)
    }

    fun isMiuiOrigin(url: HttpUrl?): Boolean {
        if (url == null) return false
        return isMiuiOrigin(url.scheme, url.host, url.port)
    }

    fun isMiuiOrigin(scheme: String?, host: String?, port: Int): Boolean {
        val target = miuiOrigin ?: return false
        val key = originKey(scheme, host, port) ?: return false
        return key.equals(target, ignoreCase = true)
    }

    private fun performRefreshLocked(current: MiuiConfig, expectedGeneration: Long): RefreshOutcome {
        val payload = JSONObject()
            .put("refreshToken", current.refreshToken)
            .toString()
        val request = Request.Builder()
            .url("${current.authBaseUrl}/api/auth/refresh")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .build()
        return try {
            authHttpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                when (resp.code) {
                    in 200..299 -> {
                        val json = runCatching { JSONObject(body) }.getOrNull()
                            ?: return RefreshOutcome.TRANSIENT_ERROR
                        val newAccess = json.optString("access_token")
                            .ifBlank { json.optString("accessToken") }
                            .ifBlank { json.optString("token") }
                        val newRefresh = json.optString("refresh_token")
                            .ifBlank { json.optString("refreshToken") }
                            .ifBlank { current.refreshToken }
                        if (newAccess.isBlank()) {
                            return RefreshOutcome.TRANSIENT_ERROR
                        }
                        if (sessionGeneration != expectedGeneration) {
                            return RefreshOutcome.REVOKED
                        }
                        val newRefreshExp = parseRefreshExpiryMs(json)
                            ?: current.refreshExpiresAtMs.takeIf { it > 0L }
                            ?: (System.currentTimeMillis() + DEFAULT_REFRESH_TTL_MS)
                        val updated = current.copy(
                            accessToken = newAccess,
                            refreshToken = newRefresh,
                            refreshExpiresAtMs = newRefreshExp,
                        )
                        persistLocked(updated)
                        _config.value = updated
                        RefreshOutcome.REFRESHED
                    }
                    401, 403 -> {
                        clearSessionLocked(expectedGeneration = expectedGeneration)
                        RefreshOutcome.REVOKED
                    }
                    else -> RefreshOutcome.TRANSIENT_ERROR
                }
            }
        } catch (_: IOException) {
            RefreshOutcome.TRANSIENT_ERROR
        }
    }

    private fun clearSessionLocked(expectedGeneration: Long) {
        if (sessionGeneration != expectedGeneration) return
        sessionGeneration++
        val cleared = _config.value.copy(
            accessToken = "",
            refreshToken = "",
            refreshExpiresAtMs = 0L,
        )
        persistLocked(cleared)
        _config.value = cleared
    }

    private fun loadFromPrefs(store: SharedPreferences): MiuiConfig {
        val rawMusic = store.getString(KEY_MIUI_MUSIC_URL, DEFAULT_MIUI_MUSIC_URL)
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_MIUI_MUSIC_URL
        val musicUrl = normalizeMiuiUrl(rawMusic, DEFAULT_MIUI_MUSIC_URL)
        val rawAuth = store.getString(KEY_MIUI_AUTH_URL, "")
            ?.takeIf { it.isNotBlank() } ?: defaultAuthUrlForMusic(musicUrl)
        val authUrl = normalizeMiuiUrl(rawAuth, defaultAuthUrlForMusic(musicUrl))
        val username = store.getString(KEY_MIUI_USERNAME, "").orEmpty()
        val accessToken = TokenCipher.decrypt(store.getString(KEY_MIUI_ACCESS_TOKEN_ENC, null)).orEmpty()
        val refreshToken = TokenCipher.decrypt(store.getString(KEY_MIUI_REFRESH_TOKEN_ENC, null)).orEmpty()
        val refreshExpiresAt = store.getLong(KEY_MIUI_REFRESH_EXPIRES_AT, 0L)
        return MiuiConfig(
            musicBaseUrl = musicUrl,
            authBaseUrl = authUrl,
            username = username,
            accessToken = accessToken,
            refreshToken = refreshToken,
            refreshExpiresAtMs = refreshExpiresAt,
        )
    }

    private fun persistLocked(config: MiuiConfig) {
        val store = prefs ?: return
        val encAccess = if (config.accessToken.isNotBlank()) TokenCipher.encrypt(config.accessToken) else ""
        val encRefresh = if (config.refreshToken.isNotBlank()) TokenCipher.encrypt(config.refreshToken) else ""
        store.edit()
            .putString(KEY_MIUI_MUSIC_URL, config.musicBaseUrl)
            .putString(KEY_MIUI_AUTH_URL, config.authBaseUrl)
            .putString(KEY_MIUI_USERNAME, config.username)
            .putString(KEY_MIUI_ACCESS_TOKEN_ENC, encAccess)
            .putString(KEY_MIUI_REFRESH_TOKEN_ENC, encRefresh)
            .putLong(KEY_MIUI_REFRESH_EXPIRES_AT, config.refreshExpiresAtMs)
            // Scrub legacy plaintext credentials if present.
            .remove(KEY_MIUI_PASSWORD)
            .remove(KEY_MIUI_COOKIE)
            .apply()
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    private fun originKey(url: String?): String? {
        val parsed = url?.trim()?.takeIf { it.isNotEmpty() }?.let(Uri::parse) ?: return null
        return originKey(parsed.scheme, parsed.host, parsed.port)
    }

    private fun originKey(scheme: String?, host: String?, port: Int): String? {
        val cleanScheme = scheme?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        val cleanHost = host?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        val resolvedPort = when {
            port > 0 -> port
            cleanScheme == "https" -> 443
            else -> 80
        }
        return "$cleanScheme://$cleanHost:$resolvedPort"
    }
}

internal fun parseRefreshExpiryMs(json: JSONObject): Long? {
    val rawAt = json.opt("refresh_expires_at") ?: json.opt("refreshExpiresAt")
    when (rawAt) {
        is Number -> {
            val v = rawAt.toLong()
            if (v > 0L) return if (v < 10_000_000_000L) v * 1000L else v
        }
        is String -> {
            val trimmed = rawAt.trim()
            if (trimmed.isNotEmpty() && trimmed != "null") {
                trimmed.toLongOrNull()?.let { v ->
                    if (v > 0L) return if (v < 10_000_000_000L) v * 1000L else v
                }
                runCatching { Instant.parse(trimmed).toEpochMilli() }.getOrNull()?.let { return it }
            }
        }
    }
    val rawIn = json.opt("refresh_expires_in") ?: json.opt("refreshExpiresIn")
    if (rawIn is Number) {
        val sec = rawIn.toLong()
        if (sec > 0L) return System.currentTimeMillis() + sec * 1000L
    }
    return null
}

/** Deterministic negative Long ID so remote songs/albums never collide with MediaStore IDs (> 0). */
internal fun stableRemoteId(namespace: String, rawId: String): Long {
    val bytes = MessageDigest.getInstance("SHA-256")
        .digest("$namespace:$rawId".toByteArray(Charsets.UTF_8))
    var acc = 0L
    for (i in 0 until 8) {
        acc = (acc shl 8) or (bytes[i].toLong() and 0xFFL)
    }
    return -(acc and Long.MAX_VALUE) - 1L
}
