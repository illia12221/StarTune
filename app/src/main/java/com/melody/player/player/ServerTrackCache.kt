package com.fcs.startune.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.CacheSpan
import androidx.media3.datasource.cache.SimpleCache
import com.fcs.startune.data.AppSettings
import java.io.File
import java.util.TreeSet

/**
 * Manages the disk cache for streamed server tracks (OpenSubsonic & YaNEGR Music).
 * Local device tracks (content:// / file://) always bypass this cache.
 */
@OptIn(UnstableApi::class)
internal object ServerTrackCache {
    private const val CACHE_DIR_NAME = "server_track_cache"
    private const val FRAGMENT_SIZE_BYTES = 2L * 1024L * 1024L
    private const val BYTES_PER_MB = 1024L * 1024L

    private val lock = Any()
    private var cache: SimpleCache? = null
    private var evictor: DynamicLruCacheEvictor? = null

    @Volatile
    var maxBytes: Long = AppSettings.DEFAULT_SERVER_TRACK_CACHE_MAX_MB * BYTES_PER_MB
        private set

    fun initLimitFromSettings(maxMb: Int) {
        maxBytes = maxMb.coerceAtLeast(0).toLong() * BYTES_PER_MB
        synchronized(lock) {
            evictor?.setMaxBytes(maxBytes, cache)
        }
    }

    fun getOrCreateCache(context: Context): SimpleCache {
        cache?.let { return it }
        synchronized(lock) {
            cache?.let { return it }
            val appCtx = context.applicationContext
            val dir = File(appCtx.cacheDir, CACHE_DIR_NAME)
            val lru = DynamicLruCacheEvictor(maxBytes)
            val created = SimpleCache(dir, lru, StandaloneDatabaseProvider(appCtx))
            evictor = lru
            cache = created
            return created
        }
    }

    fun setMaxSizeMb(context: Context, maxMb: Int) {
        val clampedMb = maxMb.coerceAtLeast(0)
        val newLimit = clampedMb.toLong() * BYTES_PER_MB
        maxBytes = newLimit
        synchronized(lock) {
            val activeCache = cache
            if (newLimit == 0L) {
                if (activeCache != null) {
                    evictor?.setMaxBytes(0L, activeCache)
                    clearActiveCacheLocked(activeCache)
                } else {
                    deleteDirectoryContents(File(context.applicationContext.cacheDir, CACHE_DIR_NAME))
                }
            } else {
                evictor?.setMaxBytes(newLimit, activeCache)
            }
        }
    }

    fun getUsedBytes(context: Context): Long {
        synchronized(lock) {
            cache?.let { return it.cacheSpace.coerceAtLeast(0L) }
            val dir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
            return computeCachedMediaBytes(dir)
        }
    }

    fun clearCache(context: Context): Long {
        synchronized(lock) {
            val before = cache?.cacheSpace ?: computeCachedMediaBytes(
                File(context.applicationContext.cacheDir, CACHE_DIR_NAME),
            )
            val activeCache = cache
            if (activeCache != null) {
                clearActiveCacheLocked(activeCache)
            } else {
                deleteDirectoryContents(File(context.applicationContext.cacheDir, CACHE_DIR_NAME))
            }
            return before.coerceAtLeast(0L)
        }
    }

    private fun clearActiveCacheLocked(activeCache: SimpleCache) {
        val keys = activeCache.keys.toList()
        for (key in keys) {
            runCatching { activeCache.removeResource(key) }
        }
    }

    private fun computeCachedMediaBytes(dir: File): Long {
        if (!dir.exists() || !dir.isDirectory) return 0L
        var total = 0L
        dir.walkTopDown().forEach { file ->
            if (file.isFile && !file.name.endsWith(".uid") && !file.name.startsWith("cached_content_index")) {
                total += file.length()
            }
        }
        return total
    }

    private fun deleteDirectoryContents(dir: File) {
        if (!dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
    }

    /**
     * Produces stable cache keys for server audio streams.
     * Prefers explicit MediaItem customCacheKey (e.g. "subsonic:<id>" / "miui:<id>"),
     * and strips volatile OpenSubsonic auth query parameters (salt/token) as a fallback.
     */
    val cacheKeyFactory = CacheKeyFactory { dataSpec ->
        dataSpec.key?.takeIf { it.isNotBlank() } ?: normalizeStreamCacheKey(dataSpec.uri)
    }

    private fun normalizeStreamCacheKey(uri: Uri): String {
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return uri.toString()
        val path = uri.path.orEmpty()
        if (path.endsWith("/rest/stream.view")) {
            val id = uri.getQueryParameter("id").orEmpty()
            if (id.isNotBlank()) {
                return "subsonic:${uri.authority.orEmpty()}:$id"
            }
        }
        return uri.buildUpon().clearQuery().build().toString()
    }

    fun buildRoutingDataSourceFactory(
        context: Context,
        directDataSourceFactory: DataSource.Factory,
        upstreamHttpFactory: DataSource.Factory,
    ): DataSource.Factory {
        val appCtx = context.applicationContext
        return DataSource.Factory {
            RoutingServerCacheDataSource(
                context = appCtx,
                directDataSourceFactory = directDataSourceFactory,
                upstreamHttpFactory = upstreamHttpFactory,
            )
        }
    }

    private class RoutingServerCacheDataSource(
        private val context: Context,
        private val directDataSourceFactory: DataSource.Factory,
        private val upstreamHttpFactory: DataSource.Factory,
    ) : DataSource {
        private val listeners = ArrayList<TransferListener>(2)
        private var directSource: DataSource? = null
        private var cacheSource: CacheDataSource? = null
        private var activeSource: DataSource? = null

        override fun addTransferListener(transferListener: TransferListener) {
            listeners.add(transferListener)
            directSource?.addTransferListener(transferListener)
            cacheSource?.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val scheme = dataSpec.uri.scheme?.lowercase()
            val isRemoteHttp = scheme == "http" || scheme == "https"
            val useCache = isRemoteHttp && maxBytes > 0L
            val source = if (useCache) {
                getOrCreateCacheSource()
            } else {
                getOrCreateDirectSource()
            }
            activeSource = source
            return source.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            return activeSource?.read(buffer, offset, length) ?: -1
        }

        override fun getUri(): Uri? = activeSource?.uri

        override fun getResponseHeaders(): Map<String, List<String>> =
            activeSource?.responseHeaders ?: emptyMap()

        override fun close() {
            activeSource?.close()
            activeSource = null
        }

        private fun getOrCreateDirectSource(): DataSource {
            directSource?.let { return it }
            val created = directDataSourceFactory.createDataSource()
            listeners.forEach { created.addTransferListener(it) }
            directSource = created
            return created
        }

        private fun getOrCreateCacheSource(): CacheDataSource {
            cacheSource?.let { return it }
            val simpleCache = getOrCreateCache(context)
            val created = CacheDataSource.Factory()
                .setCache(simpleCache)
                .setUpstreamDataSourceFactory(upstreamHttpFactory)
                .setCacheWriteDataSinkFactory(
                    CacheDataSink.Factory()
                        .setCache(simpleCache)
                        .setFragmentSize(FRAGMENT_SIZE_BYTES),
                )
                .setCacheKeyFactory(cacheKeyFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                .createDataSource()
            listeners.forEach { created.addTransferListener(it) }
            cacheSource = created
            return created
        }
    }

    /**
     * Thread-safe LRU CacheEvictor whose maximum byte capacity can be changed live at runtime.
     */
    private class DynamicLruCacheEvictor(initialMaxBytes: Long) : CacheEvictor {
        @Volatile
        private var limitBytes: Long = initialMaxBytes.coerceAtLeast(0L)

        private val leastRecentlyUsed = TreeSet<CacheSpan> { lhs, rhs ->
            val d = lhs.lastTouchTimestamp - rhs.lastTouchTimestamp
            if (d == 0L) lhs.compareTo(rhs) else if (d < 0L) -1 else 1
        }
        private var currentSize = 0L

        @Synchronized
        fun setMaxBytes(newMaxBytes: Long, activeCache: Cache?) {
            limitBytes = newMaxBytes.coerceAtLeast(0L)
            if (activeCache != null) {
                evictCache(activeCache, 0L)
            }
        }

        override fun requiresCacheSpanTouches(): Boolean = true

        @Synchronized
        override fun onCacheInitialized() {
            // No-op
        }

        @Synchronized
        override fun onStartFile(cache: Cache, key: String, position: Long, length: Long) {
            if (length > 0L) {
                evictCache(cache, length)
            }
        }

        @Synchronized
        override fun onSpanAdded(cache: Cache, span: CacheSpan) {
            leastRecentlyUsed.add(span)
            currentSize += span.length
            evictCache(cache, 0L)
        }

        @Synchronized
        override fun onSpanRemoved(cache: Cache, span: CacheSpan) {
            if (leastRecentlyUsed.remove(span)) {
                currentSize = (currentSize - span.length).coerceAtLeast(0L)
            }
        }

        @Synchronized
        override fun onSpanTouched(cache: Cache, oldSpan: CacheSpan, newSpan: CacheSpan) {
            onSpanRemoved(cache, oldSpan)
            onSpanAdded(cache, newSpan)
        }

        private fun evictCache(cache: Cache, requiredSpace: Long) {
            val max = limitBytes
            while (currentSize + requiredSpace > max && leastRecentlyUsed.isNotEmpty()) {
                val oldest = leastRecentlyUsed.first()
                runCatching { cache.removeSpan(oldest) }
                // Guard against stuck loop if removeSpan didn't trigger onSpanRemoved
                if (leastRecentlyUsed.isNotEmpty() && leastRecentlyUsed.first() === oldest) {
                    leastRecentlyUsed.remove(oldest)
                    currentSize = (currentSize - oldest.length).coerceAtLeast(0L)
                }
            }
        }
    }
}
