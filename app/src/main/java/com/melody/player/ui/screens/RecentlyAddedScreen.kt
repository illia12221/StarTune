package com.fcs.startune.ui.screens

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fcs.startune.data.Song
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.components.BrowseBackHeader
import com.fcs.startune.ui.components.BrowseLoading
import com.fcs.startune.ui.components.BrowsePage
import com.fcs.startune.ui.components.mediaCount
import com.fcs.startune.ui.icons.Shuffle
import com.fcs.startune.viewmodel.PlayerState

@Composable
internal fun RecentlyAddedScreen(
    songs: List<Song>,
    playerState: PlayerState,
    isLoading: Boolean,
    onBack: () -> Unit,
    onSongClick: (Song) -> Unit,
    onShuffle: () -> Unit = {},
) {
    val haptic = LocalAppHaptics.current
    BrowsePage {
        BrowseBackHeader(
            title = "Recently added",
            subtitle = if (isLoading) null else mediaCount(songs.size, "track"),
            onBack = onBack,
            trailing = {
                FilledTonalIconButton(
                    onClick = {
                        haptic.mediumClick()
                        onShuffle()
                    },
                    enabled = !isLoading && songs.isNotEmpty(),
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle recently added",
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
        )
        if (isLoading) BrowseLoading() else SongsScreen(songs, playerState, onSongClick)
    }
}
