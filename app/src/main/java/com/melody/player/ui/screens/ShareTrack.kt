package com.fcs.startune.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.fcs.startune.data.MediaSource
import com.fcs.startune.data.Song
import com.fcs.startune.player.audioMimeType
import java.io.IOException

internal suspend fun shareTrack(context: Context, song: Song) {
    try {
        if (song.source != MediaSource.LOCAL) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, song.title)
                putExtra(Intent.EXTRA_TEXT, "${song.artist} — ${song.title}\n${song.album}")
            }
            context.startActivity(Intent.createChooser(send, null))
            return
        }
        val send = withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val track = resolver.openAssetFileDescriptor(song.uri, "r")
                ?: throw IOException("Track is no longer available")
            track.use {
                Intent(Intent.ACTION_SEND).apply {
                    type = resolver.audioMimeType(song.uri)
                    putExtra(Intent.EXTRA_STREAM, song.uri)
                    clipData = ClipData.newRawUri(song.title, song.uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }
        context.startActivity(Intent.createChooser(send, null))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No app available to share this track", Toast.LENGTH_SHORT).show()
    } catch (_: IOException) {
        Toast.makeText(context, "Couldn't open the track to share it", Toast.LENGTH_SHORT).show()
    } catch (_: SecurityException) {
        Toast.makeText(context, "Couldn't access the track to share it", Toast.LENGTH_SHORT).show()
    }
}
