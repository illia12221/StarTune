package com.fcs.startune.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fcs.startune.data.Artist
import com.fcs.startune.data.Song
import com.fcs.startune.data.creditedArtists
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.BrowseArtistRow
import com.fcs.startune.ui.components.BrowseArtwork
import com.fcs.startune.ui.components.BrowseGutter
import com.fcs.startune.ui.components.BrowseMessage
import com.fcs.startune.ui.components.BrowseSectionTitle
import com.fcs.startune.ui.components.mediaCount
import com.fcs.startune.ui.components.mediaRowShape
import com.fcs.startune.ui.navigation.LocalPlayerBottomPadding

@Composable
fun ArtistsScreen(
    artists: List<Artist>,
    onArtistClick: (Artist) -> Unit,
    songs: List<Song> = emptyList(),
) {
    if (artists.isEmpty()) {
        BrowseMessage(
            title = "No artists found",
            icon = Icons.Default.Person,
            description = "Artists from your audio files will show up here.",
            modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 10.dp),
        )
        return
    }

    val artistCovers = remember(artists, songs) {
        val exactMap = HashMap<String, Uri>()
        val creditedMap = HashMap<String, Uri>()
        for (song in songs) {
            val art = song.albumArtUri
            exactMap.putIfAbsent(song.artist.lowercase(), art)
            for (credit in creditedArtists(song.artist)) {
                creditedMap.putIfAbsent(credit.lowercase(), art)
            }
        }
        artists.associate { artist ->
            val key = artist.name.lowercase()
            artist.name to (exactMap[key] ?: creditedMap[key])
        }
    }

    val spotlightArtists = remember(artists) {
        if (artists.size >= 3) artists.sortedByDescending { it.songCount }.take(8) else emptyList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 6.dp,
            bottom = 20.dp + LocalPlayerBottomPadding.current,
        ),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (spotlightArtists.isNotEmpty()) {
            item(key = "spotlight-heading", contentType = "heading") {
                BrowseSectionTitle(
                    title = "Top artists",
                    modifier = Modifier.padding(horizontal = BrowseGutter),
                )
            }
            item(key = "spotlight-row", contentType = "spotlight-shelf") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = BrowseGutter, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = spotlightArtists,
                        key = { "top_${it.id}_${it.name}" },
                        contentType = { "spotlight-artist" },
                    ) { artist ->
                        FeaturedArtistCard(
                            artist = artist,
                            artworkUri = artistCovers[artist.name],
                            onClick = { onArtistClick(artist) },
                        )
                    }
                }
            }
        }

        item(key = "all-artists-heading", contentType = "heading") {
            BrowseSectionTitle(
                title = "All artists",
                count = artists.size,
                modifier = Modifier.padding(horizontal = BrowseGutter),
            )
        }

        itemsIndexed(
            items = artists,
            key = { _, artist -> "${artist.id}_${artist.name}" },
            contentType = { _, _ -> "artist" },
        ) { index, artist ->
            BrowseArtistRow(
                artist = artist,
                shape = mediaRowShape(index, artists.lastIndex),
                artworkUri = artistCovers[artist.name],
                modifier = Modifier.padding(horizontal = BrowseGutter),
                onClick = { onArtistClick(artist) },
            )
        }
    }
}

@Composable
private fun FeaturedArtistCard(
    artist: Artist,
    artworkUri: Uri?,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalAppHaptics.current
    Surface(
        onClick = {
            haptics.mediumClick()
            onClick()
        },
        modifier = Modifier.width(124.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        contentColor = colors.onSurface,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BrowseArtwork(
                uri = artworkUri,
                icon = Icons.Default.Person,
                modifier = Modifier.size(78.dp),
                shape = CircleShape,
            )
            Text(
                text = artist.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = adaptiveMaxLines(),
                overflow = adaptiveTextOverflow(),
            )
            Surface(
                shape = CircleShape,
                color = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
            ) {
                Text(
                    text = mediaCount(artist.songCount, "song"),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    maxLines = 1,
                )
            }
        }
    }
}
