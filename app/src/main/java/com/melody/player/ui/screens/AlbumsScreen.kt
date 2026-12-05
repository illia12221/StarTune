package com.fcs.startune.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fcs.startune.data.Album
import com.fcs.startune.data.AppSettings
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.components.AlbumCard
import com.fcs.startune.ui.components.AlbumGridColumnPicker
import com.fcs.startune.ui.components.BrowseCategories
import com.fcs.startune.ui.components.BrowseGutter
import com.fcs.startune.ui.components.BrowseMessage
import com.fcs.startune.ui.components.albumGridGutter
import com.fcs.startune.ui.components.albumGridSpacing
import com.fcs.startune.ui.components.mediaCount
import com.fcs.startune.ui.icons.Album
import com.fcs.startune.ui.navigation.LocalPlayerBottomPadding

private enum class AlbumSortOrder(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    YEAR("Year"),
    TRACKS("Tracks"),
}

private val albumSortLabels = AlbumSortOrder.entries.map { it.label }

@Composable
fun AlbumsScreen(
    albums: List<Album>,
    onAlbumClick: (Album) -> Unit,
    allowSorting: Boolean = true,
    gridColumns: Int = AppSettings.DEFAULT_ALBUM_GRID_COLUMNS,
    onGridColumnsChange: (Int) -> Unit = {},
) {
    if (albums.isEmpty()) {
        BrowseMessage(
            title = "No albums found",
            icon = Icons.Default.Album,
            description = "Albums from your audio collection will appear here.",
            modifier = Modifier.padding(horizontal = BrowseGutter, vertical = 10.dp),
        )
        return
    }

    var sortOrder by rememberSaveable { mutableStateOf(AlbumSortOrder.TITLE) }
    val displayedAlbums = remember(albums, sortOrder, allowSorting) {
        if (!allowSorting) {
            albums
        } else {
            when (sortOrder) {
                AlbumSortOrder.TITLE -> albums.sortedBy { it.title.lowercase() }
                AlbumSortOrder.ARTIST -> albums.sortedWith(
                    compareBy<Album> { it.artist.lowercase() }.thenBy { it.title.lowercase() }
                )
                AlbumSortOrder.YEAR -> albums.sortedWith(
                    compareByDescending<Album> { it.year }.thenBy { it.title.lowercase() }
                )
                AlbumSortOrder.TRACKS -> albums.sortedWith(
                    compareByDescending<Album> { it.songCount }.thenBy { it.title.lowercase() }
                )
            }
        }
    }
    val totalTracks = remember(albums) { albums.sumOf { it.songCount } }
    val safeColumns = gridColumns.coerceIn(
        AppSettings.MIN_ALBUM_GRID_COLUMNS,
        AppSettings.MAX_ALBUM_GRID_COLUMNS,
    )
    val gutter = albumGridGutter(safeColumns)
    val spacing = albumGridSpacing(safeColumns)

    LazyVerticalGrid(
        modifier = Modifier.fillMaxSize(),
        columns = GridCells.Fixed(safeColumns),
        contentPadding = PaddingValues(
            start = gutter,
            end = gutter,
            top = 6.dp,
            bottom = 20.dp + LocalPlayerBottomPadding.current,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        item(key = "albums-controls", span = { GridItemSpan(maxLineSpan) }, contentType = "controls") {
            Column(
                modifier = Modifier.padding(horizontal = (BrowseGutter - gutter).coerceAtLeast(0.dp)),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (allowSorting) {
                    BrowseCategories(
                        labels = albumSortLabels,
                        selectedIndex = sortOrder.ordinal,
                        showCheckIcon = true,
                        contentPadding = PaddingValues(0.dp),
                    ) { index ->
                        sortOrder = AlbumSortOrder.entries[index]
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${mediaCount(albums.size, "album")} · ${mediaCount(totalTracks, "track")}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = adaptiveMaxLines(),
                        overflow = adaptiveTextOverflow(),
                    )
                    AlbumGridColumnPicker(
                        columns = safeColumns,
                        onColumnsChange = onGridColumnsChange,
                    )
                }
            }
        }

        items(
            items = displayedAlbums,
            key = { it.id },
            contentType = { "album" },
        ) { album ->
            AlbumCard(
                album = album,
                onClick = { onAlbumClick(album) },
                tonalContainer = false,
                showYearBadge = true,
                gridColumns = safeColumns,
            )
        }
    }
}
