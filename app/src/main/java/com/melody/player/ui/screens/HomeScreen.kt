package com.fcs.startune.ui.screens

import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fcs.startune.R
import com.fcs.startune.data.Album
import com.fcs.startune.data.Artist
import com.fcs.startune.data.CollectionKind
import com.fcs.startune.data.CollectionPin
import com.fcs.startune.data.Song
import com.fcs.startune.data.creditedArtists
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.AlbumCard
import com.fcs.startune.ui.components.BrowseArtwork
import com.fcs.startune.ui.components.BrowseChevron
import com.fcs.startune.ui.components.BrowseGutter
import com.fcs.startune.ui.components.BrowseLoading
import com.fcs.startune.ui.components.BrowseMediaRow
import com.fcs.startune.ui.components.BrowseMessage
import com.fcs.startune.ui.components.BrowsePage
import com.fcs.startune.ui.components.BrowseSectionTitle
import com.fcs.startune.ui.components.BrowseTitle
import com.fcs.startune.ui.components.SongItem
import com.fcs.startune.ui.components.mediaRowShape
import com.fcs.startune.ui.icons.Equalizer
import com.fcs.startune.ui.icons.MusicNote
import com.fcs.startune.ui.icons.Shuffle
import com.fcs.startune.ui.icons.Subsonic
import com.fcs.startune.ui.navigation.LocalPlayerBottomPadding
import kotlin.random.Random

internal data class HomePin(val pin: CollectionPin, val title: String, val cover: Uri?, val route: String)

@OptIn(ExperimentalTextApi::class)
val HomeSubtitleFontFamily = FontFamily(
    Font(
        resId = R.font.bahnschrift,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(600),
            FontVariation.width(75f),
        ),
    ),
)

@Composable
internal fun HomeScreen(
    pinned: List<HomePin>,
    onOpenPin: (String) -> Unit,
    songs: List<Song>,
    albums: List<Album>,
    artists: List<Artist>,
    recentlyAdded: List<Song>,
    currentSongId: Long?,
    isLoading: Boolean,
    onSongClick: (Song, List<Song>) -> Unit,
    onShuffleRecent: (List<Song>) -> Unit,
    onOpenRecent: () -> Unit,
    onOpenSongs: () -> Unit = {},
    onOpenAlbums: () -> Unit = {},
    onOpenArtists: () -> Unit = {},
    onAddToPlaylist: (Song) -> Unit,
    onArtistClick: (Artist) -> Unit,
    onAlbumClick: (Album) -> Unit,
    subsonicConnected: Boolean = false,
    onOpenSubsonic: () -> Unit = {},
    onOpenMiuiMusic: () -> Unit = {},
    settingsReturnTick: Int = 0,
    onOpenSettings: () -> Unit,
) {
    val recent = remember(recentlyAdded) { recentlyAdded.take(15) }
    val seed = rememberSaveable { Random.nextInt() }
    val randomPicks = remember(songs, seed) { songs.shuffled(Random(seed)).take(12) }
    val featuredArtists = remember(artists) { artists.take(10) }
    val artistCovers = remember(featuredArtists, songs) {
        val exactMap = HashMap<String, Uri>()
        val creditedMap = HashMap<String, Uri>()
        for (song in songs) {
            val art = song.albumArtUri
            exactMap.putIfAbsent(song.artist.lowercase(), art)
            for (credit in creditedArtists(song.artist)) {
                creditedMap.putIfAbsent(credit.lowercase(), art)
            }
        }
        featuredArtists.associateWith { artist ->
            val key = artist.name.lowercase()
            exactMap[key] ?: creditedMap[key]
        }
    }
    val featuredAlbums = remember(albums) { albums.take(10) }
    val bottomPadding = LocalPlayerBottomPadding.current
    val haptic = LocalAppHaptics.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val settingsGearRotation = remember { Animatable(0f) }

    LaunchedEffect(settingsReturnTick) {
        if (settingsReturnTick > 0) {
            settingsGearRotation.animateTo(
                targetValue = settingsGearRotation.value - 180f,
                animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
            )
        }
    }

    BrowsePage {
        BrowseTitle(
            titleContent = {
                Image(
                    painter = painterResource(R.drawable.ic_startune_logo),
                    contentDescription = "StarTune",
                    colorFilter = ColorFilter.tint(colors.onBackground),
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .semantics { heading() },
                )
            },
            subtitle = if (com.fcs.startune.BuildConfig.IS_NIGHTLY) "Nightly | Home" else "Home",
            subtitleStyle = MaterialTheme.typography.bodySmall.copy(
                fontFamily = HomeSubtitleFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                lineHeight = 17.sp,
            ),
        ) {
            if (com.fcs.startune.BuildConfig.IS_NIGHTLY) {
                MiuiLogoBadge(
                    size = 44.dp,
                    shape = CircleShape,
                    onClick = {
                        haptic.click()
                        onOpenMiuiMusic()
                    },
                )
            }
            if (subsonicConnected) {
                FilledTonalIconButton(
                    onClick = {
                        haptic.click()
                        onOpenSubsonic()
                    },
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                ) {
                    Icon(Icons.Default.Subsonic, contentDescription = "OpenSubsonic")
                }
            }
            FilledTonalIconButton(
                onClick = {
                    haptic.click()
                    scope.launch {
                        launch {
                            settingsGearRotation.animateTo(
                                targetValue = settingsGearRotation.value + 180f,
                                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                            )
                        }
                        delay(55L)
                        onOpenSettings()
                    }
                },
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    modifier = Modifier.graphicsLayer {
                        rotationZ = settingsGearRotation.value
                    },
                )
            }
        }

        if (isLoading) {
            BrowseLoading(Modifier.padding(bottom = bottomPadding))
            return@BrowsePage
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding + 20.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (pinned.isNotEmpty()) {
                item(key = "pinned-heading", contentType = "heading") {
                    BrowseSectionTitle(
                        title = "Pinned",
                        count = pinned.size,
                        modifier = Modifier.padding(horizontal = BrowseGutter),
                    )
                }
                item(key = "pinned-collections", contentType = "pinned-shelf") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = BrowseGutter, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(pinned, key = { it.pin.key }, contentType = { "pin" }) { entry ->
                            BrowseMediaRow(
                                title = entry.title,
                                subtitle = entry.pin.kind.label,
                                onClick = { onOpenPin(entry.route) },
                                modifier = Modifier.width(212.dp),
                                shape = RoundedCornerShape(18.dp),
                                artwork = {
                                    BrowseArtwork(
                                        uri = entry.cover,
                                        icon = entry.pin.kind.icon,
                                        modifier = Modifier.size(46.dp),
                                        shape = if (entry.pin.kind == CollectionKind.Artist) {
                                            CircleShape
                                        } else {
                                            RoundedCornerShape(12.dp)
                                        },
                                    )
                                },
                                trailing = { BrowseChevron() },
                            )
                        }
                    }
                }
            }

            if (songs.isEmpty()) {
                item(key = "home-empty", contentType = "message") {
                    BrowseMessage(
                        title = "Your library is empty",
                        description = "Add audio files to your device to start listening.",
                        icon = Icons.Default.MusicNote,
                        modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 8.dp),
                    )
                }
                return@LazyColumn
            }

            item(key = "recently-added", contentType = "recent-shelf") {
                RecentShelf(
                    songs = recent,
                    currentSongId = currentSongId,
                    onSongClick = { onSongClick(it, recentlyAdded) },
                    onShuffle = { onShuffleRecent(recent) },
                    onOpen = onOpenRecent,
                    onAddToPlaylist = onAddToPlaylist,
                )
            }

            if (featuredAlbums.isNotEmpty()) {
                item(key = "albums-heading", contentType = "heading") {
                    BrowseSectionTitle(
                        title = "Albums",
                        modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 4.dp),
                    ) {
                        IconButton(
                            onClick = {
                                haptic.click()
                                onOpenAlbums()
                            },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "View all albums",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                item(key = "albums-shelf", contentType = "albums-shelf") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = BrowseGutter, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(featuredAlbums, key = { it.id }, contentType = { "album" }) { album ->
                            AlbumCard(
                                album = album,
                                onClick = { onAlbumClick(album) },
                                modifier = Modifier.width(154.dp),
                                tonalContainer = false,
                                showSongCount = false,
                            )
                        }
                    }
                }
            }

            if (featuredArtists.isNotEmpty()) {
                item(key = "artists-heading", contentType = "heading") {
                    BrowseSectionTitle(
                        title = "Artists",
                        modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 4.dp),
                    ) {
                        IconButton(
                            onClick = {
                                haptic.click()
                                onOpenArtists()
                            },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "View all artists",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                item(key = "artists-shelf", contentType = "artists-shelf") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = BrowseGutter, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(featuredArtists, key = { "${it.id}_${it.name}" }, contentType = { "artist" }) { artist ->
                            Surface(
                                onClick = {
                                    haptic.mediumClick()
                                    onArtistClick(artist)
                                },
                                modifier = Modifier.width(118.dp),
                                shape = RoundedCornerShape(20.dp),
                                color = Color.Transparent,
                                contentColor = colors.onSurface,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    BrowseArtwork(
                                        uri = artistCovers[artist],
                                        icon = Icons.Default.Person,
                                        modifier = Modifier.size(76.dp),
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
                                }
                            }
                        }
                    }
                }
            }

            item(key = "random-picks-heading", contentType = "heading") {
                BrowseSectionTitle(
                    title = "Quick picks",
                    modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 4.dp),
                ) {
                    IconButton(
                        onClick = {
                            haptic.click()
                            onOpenSongs()
                        },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "View all tracks",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            itemsIndexed(
                items = randomPicks,
                key = { _, song -> song.id },
                contentType = { _, _ -> "song" },
            ) { index, song ->
                SongItem(
                    song = song,
                    isPlaying = currentSongId == song.id,
                    onClick = { onSongClick(song, randomPicks) },
                    modifier = Modifier.padding(horizontal = BrowseGutter),
                    shape = mediaRowShape(index, randomPicks.lastIndex),
                    subtitle = "${song.artist} · ${song.album}",
                )
            }
        }
    }
}

@Composable
private fun RecentShelf(
    songs: List<Song>,
    currentSongId: Long?,
    onSongClick: (Song) -> Unit,
    onShuffle: () -> Unit,
    onOpen: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
) {
    val haptic = LocalAppHaptics.current
    BrowseSectionTitle(
        title = "Recently added",
        modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 2.dp),
    ) {
        FilledTonalIconButton(
            onClick = {
                haptic.click()
                onShuffle()
            },
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
        ) {
            Icon(
                Icons.Default.Shuffle,
                contentDescription = "Shuffle recently added tracks",
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(
            onClick = {
                haptic.click()
                onOpen()
            },
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "View all recently added tracks",
                modifier = Modifier.size(20.dp),
            )
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columnWidth = (maxWidth * 0.84f).coerceIn(264.dp, 340.dp).coerceAtMost(maxWidth)
        val columns = remember(songs) { songs.chunked(3) }
        LazyRow(
            contentPadding = PaddingValues(horizontal = BrowseGutter, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(
                items = columns,
                key = { _, tracks -> tracks.first().id },
                contentType = { _, _ -> "recent-column" },
            ) { _, tracks ->
                Column(
                    modifier = Modifier.width(columnWidth),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    tracks.forEachIndexed { row, song ->
                        RecentTrack(
                            song = song,
                            shape = mediaRowShape(row, tracks.lastIndex),
                            isCurrent = song.id == currentSongId,
                            onClick = { onSongClick(song) },
                            onAddToPlaylist = { onAddToPlaylist(song) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentTrack(
    song: Song,
    shape: Shape,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    val haptic = LocalAppHaptics.current
    val songOptions = LocalSongOptions.current
    val openOptions: () -> Unit = {
        if (songOptions != null) {
            songOptions(song, null)
        } else {
            onAddToPlaylist()
        }
    }

    BrowseMediaRow(
        title = song.title,
        subtitle = "${song.artist} · ${song.durationText}",
        onClick = onClick,
        onLongClick = openOptions,
        shape = shape,
        isCurrent = isCurrent,
        artwork = {
            BrowseArtwork(
                uri = song.albumArtUri,
                icon = Icons.Default.MusicNote,
                modifier = Modifier.size(46.dp),
                shape = RoundedCornerShape(12.dp),
            )
        },
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (isCurrent) {
                    Icon(
                        imageVector = Icons.Default.Equalizer,
                        contentDescription = "Playing",
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = {
                        haptic.click()
                        openOptions()
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options for ${song.title}",
                        modifier = Modifier.size(20.dp),
                        tint = if (isCurrent) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}
