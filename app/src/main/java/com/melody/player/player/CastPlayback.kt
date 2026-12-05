package com.fcs.startune.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.media3.cast.Cast
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.DefaultMediaItemConverter
import androidx.media3.cast.MediaItemConverter
import androidx.media3.cast.RemoteCastPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlayerTransferState
import androidx.media3.common.util.UnstableApi
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaQueueItem
import java.io.Closeable
import java.io.IOException
import java.net.InetAddress

// Keep a LOAD message below the receiver's transport limit even with long track names.
internal const val CAST_QUEUE_LIMIT = 40

@UnstableApi
internal class CastPlayback(private val context: Context) : Closeable {
    private val cast = Cast.getSingletonInstance(context)
    private var server: CastAudioServer? = null
    private var localState: PlayerTransferState? = null
    private var transferredTrackIds: List<String> = emptyList()
    private val defaultConverter = DefaultMediaItemConverter()

    fun wrap(localPlayer: Player): Player {
        val remotePlayer = RemoteCastPlayer.Builder(context)
            .setMediaItemConverter(object : MediaItemConverter {
                override fun toMediaQueueItem(item: MediaItem): MediaQueueItem {
                    val uri = item.localConfiguration?.uri ?: return defaultConverter.toMediaQueueItem(item)
                    val track = if (uri.scheme == "content" && uri.authority == "media") {
                        server?.register(uri)
                    } else {
                        null
                    }
                    if (track == null) return defaultConverter.toMediaQueueItem(item)

                    val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MUSIC_TRACK)
                    item.mediaMetadata.title?.let { metadata.putString(MediaMetadata.KEY_TITLE, it.take(80).toString()) }
                    item.mediaMetadata.artist?.let { metadata.putString(MediaMetadata.KEY_ARTIST, it.take(64).toString()) }
                    item.mediaMetadata.albumTitle?.let { metadata.putString(MediaMetadata.KEY_ALBUM_TITLE, it.take(48).toString()) }
                    val info = MediaInfo.Builder(item.mediaId)
                        .setContentUrl(track.url)
                        .setContentType(track.mimeType)
                        .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                        .setMetadata(metadata)
                        .build()
                    return MediaQueueItem.Builder(info).build()
                }

                override fun toMediaItem(item: MediaQueueItem): MediaItem {
                    val converted = defaultConverter.toMediaItem(item)
                    val original = server?.localUri(item.media?.contentUrl) ?: return converted
                    return converted.buildUpon().setUri(original).build()
                }
            })
            .build()
        // Also cover a Cast session that was already connected when the playback service started.
        if (remotePlayer.isCastSessionAvailable) startServer()
        return CastPlayer.Builder(context)
            .setLocalPlayer(localPlayer)
            .setRemotePlayer(remotePlayer)
            .setTransferCallback(::transfer)
            .build()
    }

    private fun transfer(source: Player, target: Player) {
        val state = PlayerTransferState.builderFromPlayer(source).build()
        if (target is RemoteCastPlayer) {
            localState = state
            if (!startServer()) return
            val index = state.currentMediaItemIndex.coerceIn(0, state.mediaItems.lastIndex.coerceAtLeast(0))
            val from = (index - 5).coerceAtLeast(0)
            val window = state.mediaItems.drop(from).take(CAST_QUEUE_LIMIT)
            transferredTrackIds = window.map(MediaItem::mediaId)
            state.buildUpon().setMediaItems(window).setCurrentMediaItemIndex(index - from).build().setToPlayer(target)
            return
        }

        val saved = localState
        val currentId = state.mediaItems.getOrNull(state.currentMediaItemIndex)?.mediaId
        val savedIndex = saved?.mediaItems?.indexOfFirst { it.mediaId == currentId } ?: -1
        when {
            saved != null && state.mediaItems.isEmpty() -> saved.setToPlayer(target)
            saved != null && savedIndex >= 0 && state.mediaItems.map(MediaItem::mediaId) == transferredTrackIds ->
                saved.buildUpon()
                    .setCurrentMediaItemIndex(savedIndex)
                    .setCurrentPosition(state.currentPosition)
                    .setPlayWhenReady(state.playWhenReady)
                    .setRepeatMode(state.repeatMode)
                    .build().setToPlayer(target)
            else -> {
                val items = state.mediaItems.map { item ->
                    val uri = server?.localUri(item.localConfiguration?.uri?.toString())
                    if (uri == null) item else item.buildUpon().setUri(uri).build()
                }
                state.buildUpon().setMediaItems(items).build().setToPlayer(target)
            }
        }
        localState = null
        transferredTrackIds = emptyList()
        close()
    }

    private fun startServer(): Boolean {
        close()
        val receiver = runCatching { cast.currentCastSession?.castDevice?.inetAddress }.getOrNull()
        val address = receiver?.let { runCatching { localAddressFor(it) }.getOrNull() }
        if (receiver != null && address != null) {
            try {
                server = CastAudioServer(context.contentResolver, address, receiver)
                return true
            } catch (_: IOException) {
                // The selected network may have disconnected during handoff.
            } catch (_: SecurityException) {
                // Network permissions or socket binding restricted.
            }
        }
        Handler(Looper.getMainLooper()).post {
            runCatching { cast.endCurrentSession(true) }
            Toast.makeText(context, "Connect to the same network as the Cast device", Toast.LENGTH_SHORT).show()
        }
        return false
    }

    private fun localAddressFor(receiver: InetAddress): InetAddress? {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return null
        return try {
            connectivity.allNetworks.asSequence().filter { network ->
                val capabilities = connectivity.getNetworkCapabilities(network)
                capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
                    capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
            }.flatMap { network ->
                connectivity.getLinkProperties(network)?.linkAddresses.orEmpty().asSequence()
            }.firstOrNull { link ->
                !link.address.isLinkLocalAddress && sameSubnet(link.address, link.prefixLength, receiver)
            }?.address
        } catch (_: Exception) {
            null
        }
    }

    private fun sameSubnet(local: InetAddress, prefixLength: Int, target: InetAddress): Boolean {
        val a = local.address
        val b = target.address
        if (a.size != b.size) return false
        val maxBits = a.size * 8
        val bits = prefixLength.coerceIn(0, maxBits)
        val fullBytes = bits / 8
        for (i in 0 until fullBytes) {
            if (a[i] != b[i]) return false
        }
        val rem = bits % 8
        if (rem > 0) {
            val mask = (0xFF shl (8 - rem)) and 0xFF
            if ((a[fullBytes].toInt() and mask) != (b[fullBytes].toInt() and mask)) return false
        }
        return true
    }

    override fun close() {
        server?.let { runCatching { it.close() } }
        server = null
    }
}
