package com.fcs.startune

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.cast.Cast
import androidx.media3.common.util.UnstableApi
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.intercept.Interceptor
import coil.request.ImageResult
import coil.size.Dimension
import coil.size.Size
import okhttp3.HttpUrl
import com.fcs.startune.data.AppSettingsStore
import com.fcs.startune.data.NetworkSessionRegistry
import com.fcs.startune.data.ServerCoverArtPolicy
import com.fcs.startune.player.ServerTrackCache

class KokosApp : Application(), ImageLoaderFactory {
    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        runCatching {
            val initial = AppSettingsStore(this).settings.value
            ServerCoverArtPolicy.maxSizePx = initial.serverCoverArtMaxSizePx
            ServerTrackCache.initLimitFromSettings(initial.serverTrackCacheMaxMb)
        }
        runCatching { NetworkSessionRegistry.init(this) }
        // Initialize Media3 Cast explicitly so GMS Cast does not fall back to incompatible
        // manifest-only auto-session management, and swallow any GMS/OEM init failures cleanly.
        runCatching { Cast.getSingletonInstance(this).initialize() }
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .okHttpClient { NetworkSessionRegistry.sharedHttpClient }
            .components {
                add(ServerCoverSizeInterceptor())
            }
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .build()
}

/**
 * Enforces the user's "Max server cover art size" setting exclusively for remote server
 * artwork (OpenSubsonic & YaNEGR Music over HTTP/HTTPS). Local device artwork
 * (content://, file://, resources) is left untouched at full resolution.
 */
private class ServerCoverSizeInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val rawData = chain.request.data
        val remoteUri = extractRemoteHttpUri(rawData) ?: return chain.proceed(chain.request)

        val maxPx = ServerCoverArtPolicy.maxSizePx
        val updatedUri = rewriteSubsonicCoverSize(remoteUri, maxPx)
        val uriChanged = updatedUri != remoteUri

        val nextChain = if (maxPx > 0) {
            val cappedSize = capSize(chain.size, maxPx)
            if (cappedSize != chain.size) chain.withSize(cappedSize) else chain
        } else {
            chain
        }

        val nextRequest = if (uriChanged) {
            val replacementData: Any = when (rawData) {
                is Uri -> updatedUri
                is String -> updatedUri.toString()
                is HttpUrl -> updatedUri.toString()
                else -> updatedUri
            }
            nextChain.request.newBuilder()
                .data(replacementData)
                .build()
        } else {
            nextChain.request
        }

        return nextChain.proceed(nextRequest)
    }

    private fun extractRemoteHttpUri(data: Any): Uri? {
        val uri = when (data) {
            is Uri -> data
            is String -> runCatching { Uri.parse(data) }.getOrNull()
            is HttpUrl -> runCatching { Uri.parse(data.toString()) }.getOrNull()
            else -> null
        } ?: return null
        val scheme = uri.scheme?.lowercase()
        return if (scheme == "http" || scheme == "https") uri else null
    }

    private fun rewriteSubsonicCoverSize(uri: Uri, maxPx: Int): Uri {
        val path = uri.path ?: return uri
        if (!path.endsWith("/rest/getCoverArt.view")) return uri
        val existingSize = uri.getQueryParameter("size")?.toIntOrNull()
        val desiredSize: Int? = if (maxPx <= 0) null else maxPx
        if (existingSize == desiredSize) return uri

        val builder = uri.buildUpon().clearQuery()
        for (name in uri.queryParameterNames) {
            if (name == "size") continue
            for (value in uri.getQueryParameters(name)) {
                builder.appendQueryParameter(name, value)
            }
        }
        if (desiredSize != null) {
            builder.appendQueryParameter("size", desiredSize.toString())
        }
        return builder.build()
    }

    private fun capSize(size: Size, maxPx: Int): Size {
        val w = capDimension(size.width, maxPx)
        val h = capDimension(size.height, maxPx)
        return if (w == size.width && h == size.height) size else Size(w, h)
    }

    private fun capDimension(dim: Dimension, maxPx: Int): Dimension = when (dim) {
        is Dimension.Pixels -> if (dim.px > maxPx) Dimension.Pixels(maxPx) else dim
        Dimension.Undefined -> Dimension.Pixels(maxPx)
    }
}
