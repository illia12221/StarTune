package com.fcs.startune.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.fcs.startune.data.Album
import com.fcs.startune.data.Artist
import com.fcs.startune.data.Song
import com.fcs.startune.data.creditedArtists
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.components.BrowseArtistRow
import com.fcs.startune.ui.components.BrowseArtwork
import com.fcs.startune.ui.components.BrowseCategories
import com.fcs.startune.ui.components.BrowseChevron
import com.fcs.startune.ui.components.BrowseGutter
import com.fcs.startune.ui.components.BrowseMediaRow
import com.fcs.startune.ui.components.BrowseMessage
import com.fcs.startune.ui.components.BrowsePage
import com.fcs.startune.ui.components.BrowseSectionTitle
import com.fcs.startune.ui.components.BrowseTitle
import com.fcs.startune.ui.components.SongItem
import com.fcs.startune.ui.components.mediaCount
import com.fcs.startune.ui.components.mediaRowShape
import com.fcs.startune.ui.icons.Album
import com.fcs.startune.ui.icons.SearchOff
import com.fcs.startune.ui.navigation.LocalPlayerBottomPadding
import com.fcs.startune.viewmodel.PlayerState

private enum class SearchCategory(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
}

private val searchLabels = SearchCategory.entries.map { it.label }

@Composable
fun SearchScreen(
    focusRequested: Boolean,
    onFocusHandled: () -> Unit,
    songs: List<Song>,
    albums: List<Album>,
    artists: List<Artist>,
    playerState: PlayerState,
    onSongClick: (Song) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onArtistClick: (Artist) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(SearchCategory.ALL) }
    val haptic = LocalAppHaptics.current

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val resultsState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(focusRequested) {
        if (focusRequested) {
            focusRequester.requestFocus()
            keyboard?.show()
            onFocusHandled()
        }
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

    val term = query.trim()
    val matchingSongs = remember(songs, term, category) {
        if (term.isEmpty() || category == SearchCategory.ALBUMS || category == SearchCategory.ARTISTS) {
            emptyList()
        } else {
            songs.filter {
                it.title.contains(term, ignoreCase = true) ||
                    it.artist.contains(term, ignoreCase = true) ||
                    it.album.contains(term, ignoreCase = true)
            }
        }
    }
    val matchingAlbums = remember(albums, term, category) {
        if (term.isEmpty() || category == SearchCategory.SONGS || category == SearchCategory.ARTISTS) {
            emptyList()
        } else {
            albums.filter { it.title.contains(term, ignoreCase = true) || it.artist.contains(term, ignoreCase = true) }
        }
    }
    val matchingArtists = remember(artists, term, category) {
        if (term.isEmpty() || category == SearchCategory.SONGS || category == SearchCategory.ALBUMS) {
            emptyList()
        } else {
            artists.filter { it.name.contains(term, ignoreCase = true) }
        }
    }

    val suggestions = remember(artists) { artists.sortedByDescending { it.songCount }.take(5) }
    val hasResults = matchingSongs.isNotEmpty() || matchingAlbums.isNotEmpty() || matchingArtists.isNotEmpty()

    BrowsePage {
        BrowseTitle(
            title = "Search",
            subtitle = "Find songs, albums & artists",
        )
        TextField(
            value = query,
            onValueChange = {
                query = it
                scope.launch { resultsState.scrollToItem(0) }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = BrowseGutter, end = BrowseGutter, bottom = 6.dp)
                .focusRequester(focusRequester),
            placeholder = { Text("Search your library…", maxLines = 1) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search music") },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            haptic.click()
                            query = ""
                            focusRequester.requestFocus()
                            keyboard?.show()
                            scope.launch { resultsState.scrollToItem(0) }
                        },
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        )

        BrowseCategories(
            labels = searchLabels,
            selectedIndex = category.ordinal,
        ) { index ->
            category = SearchCategory.entries[index]
            scope.launch { resultsState.scrollToItem(0) }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = resultsState,
            contentPadding = PaddingValues(
                start = BrowseGutter,
                top = 6.dp,
                end = BrowseGutter,
                bottom = 20.dp + LocalPlayerBottomPadding.current,
            ),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (term.isEmpty()) {
                if (suggestions.isEmpty()) {
                    item(key = "search-empty", contentType = "message") {
                        BrowseMessage(
                            title = "Find your music",
                            icon = Icons.Default.Search,
                            description = "Type a song, album or artist name to search your library.",
                        )
                    }
                } else {
                    item(key = "suggestions-heading", contentType = "heading") { BrowseSectionTitle("Top artists") }
                    itemsIndexed(
                        items = suggestions,
                        key = { _, artist -> "suggestion_${artist.id}_${artist.name}" },
                        contentType = { _, _ -> "artist" },
                    ) { index, artist ->
                        BrowseArtistRow(
                            artist = artist,
                            shape = mediaRowShape(index, suggestions.lastIndex),
                            artworkUri = artistCovers[artist.name],
                        ) {
                            onArtistClick(artist)
                        }
                    }
                }
                return@LazyColumn
            }

            if (!hasResults) {
                item(key = "search-no-matches", contentType = "message") {
                    BrowseMessage(
                        title = "No matches",
                        icon = Icons.Outlined.SearchOff,
                        description = if (category == SearchCategory.ALL) {
                            "Try a different spelling or a shorter search."
                        } else {
                            "Try a different search or choose All to see other types of matches."
                        },
                    )
                }
                return@LazyColumn
            }

            if (matchingSongs.isNotEmpty()) {
                item(key = "songs-heading", contentType = "heading") { BrowseSectionTitle("Songs", count = matchingSongs.size) }
                itemsIndexed(
                    items = matchingSongs,
                    key = { _, song -> "song_${song.id}" },
                    contentType = { _, _ -> "song" },
                ) { index, song ->
                    SongItem(
                        song = song,
                        isPlaying = playerState.currentSong?.id == song.id,
                        onClick = {
                            focusManager.clearFocus()
                            onSongClick(song)
                        },
                        shape = mediaRowShape(index, matchingSongs.lastIndex),
                        subtitle = "${song.artist} · ${song.album}",
                    )
                }
            }

            if (matchingAlbums.isNotEmpty()) {
                item(key = "albums-heading", contentType = "heading") { BrowseSectionTitle("Albums", count = matchingAlbums.size) }
                itemsIndexed(
                    items = matchingAlbums,
                    key = { _, album -> "album_${album.id}" },
                    contentType = { _, _ -> "album" },
                ) { index, album ->
                    BrowseMediaRow(
                        title = album.title,
                        subtitle = "${album.artist} · ${mediaCount(album.songCount, "song")}",
                        onClick = {
                            focusManager.clearFocus()
                            onAlbumClick(album)
                        },
                        shape = mediaRowShape(index, matchingAlbums.lastIndex),
                        artwork = {
                            BrowseArtwork(
                                uri = album.artUri,
                                icon = Icons.Default.Album,
                                modifier = Modifier.size(48.dp),
                                shape = RoundedCornerShape(12.dp),
                            )
                        },
                        trailing = { BrowseChevron() },
                    )
                }
            }

            if (matchingArtists.isNotEmpty()) {
                item(key = "artists-heading", contentType = "heading") { BrowseSectionTitle("Artists", count = matchingArtists.size) }
                itemsIndexed(
                    items = matchingArtists,
                    key = { _, artist -> "artist_${artist.id}_${artist.name}" },
                    contentType = { _, _ -> "artist" },
                ) { index, artist ->
                    BrowseArtistRow(
                        artist = artist,
                        shape = mediaRowShape(index, matchingArtists.lastIndex),
                        artworkUri = artistCovers[artist.name],
                    ) {
                        focusManager.clearFocus()
                        onArtistClick(artist)
                    }
                }
            }
        }
    }
}
