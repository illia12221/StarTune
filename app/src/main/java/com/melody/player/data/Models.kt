package com.fcs.startune.data

import android.net.Uri

enum class MediaSource {
    LOCAL,
    SUBSONIC,
    MIUI,
}

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val duration: Long,
    val uri: Uri,
    val trackNumber: Int = 0,
    val dateAdded: Long = 0L,
    val artworkUri: Uri? = null,
    val source: MediaSource = MediaSource.LOCAL,
    val remoteId: String? = null,
    val remoteAlbumId: String? = null,
    val audioFormat: String? = null,
    val bitrateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val replayGainTrackDb: Float? = null,
    val replayGainAlbumDb: Float? = null,
    val replayGainTrackPeak: Float? = null,
    val replayGainAlbumPeak: Float? = null,
) {
    val durationText: String = formatTrackDuration(duration)
    val albumArtUri: Uri = artworkUri ?: Uri.parse("content://media/external/audio/albumart/$albumId")
}

data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val songCount: Int,
    val year: Int = 0,
    val artworkUri: Uri? = null,
    val source: MediaSource = MediaSource.LOCAL,
    val remoteId: String? = null,
) {
    val artUri: Uri = artworkUri ?: Uri.parse("content://media/external/audio/albumart/$id")
}

private fun formatTrackDuration(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return if (seconds < 10L) "$minutes:0$seconds" else "$minutes:$seconds"
}

data class Artist(
    val id: Long,
    val name: String,
    val songCount: Int,
    val albumCount: Int,
)
