package com.fcs.startune.ui.components

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.fcs.startune.data.Artist
import com.fcs.startune.ui.common.LocalAppHaptics
import com.fcs.startune.ui.common.adaptiveMaxLines
import com.fcs.startune.ui.common.adaptiveTextOverflow
import com.fcs.startune.ui.navigation.LocalCollectionTopInset

internal val BrowseGutter = 20.dp

@Composable
internal fun BrowsePage(fullBleed: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = if (fullBleed) 0.dp else LocalCollectionTopInset.current),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 840.dp).fillMaxSize(), content = content)
    }
}

@Composable
internal fun BrowseTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: @Composable RowScope.() -> Unit = {},
) {
    BrowseTitle(
        modifier = modifier,
        subtitle = subtitle,
        titleContent = {
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
                maxLines = adaptiveMaxLines(),
                overflow = adaptiveTextOverflow(),
                modifier = Modifier.semantics { heading() },
            )
        },
        action = action,
    )
}

@Composable
internal fun BrowseTitle(
    titleContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleStyle: TextStyle = MaterialTheme.typography.bodySmall,
    action: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = BrowseGutter, end = BrowseGutter, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            titleContent()
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = subtitleStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = adaptiveMaxLines(),
                    overflow = adaptiveTextOverflow(),
                )
            }
        }
        action()
    }
}

@Composable
internal fun BrowseBackHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleStyle: TextStyle = MaterialTheme.typography.headlineLarge,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val haptic = LocalAppHaptics.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = BrowseGutter, end = BrowseGutter, top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FilledTonalIconButton(
            onClick = {
                haptic.click()
                onBack()
            },
            modifier = Modifier.size(46.dp),
            shape = CircleShape,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = titleStyle,
                fontWeight = FontWeight.ExtraBold,
                maxLines = adaptiveMaxLines(),
                overflow = adaptiveTextOverflow(),
                modifier = Modifier.semantics { heading() },
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = adaptiveMaxLines(),
                    overflow = adaptiveTextOverflow(),
                )
            }
        }
        trailing()
    }
}

@Composable
internal fun BrowseSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    action: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            maxLines = adaptiveMaxLines(),
            overflow = adaptiveTextOverflow(),
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (count != null) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = CircleShape,
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        action?.invoke(this)
    }
}

@Composable
internal fun BrowseCategories(
    labels: List<String>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    showCheckIcon: Boolean = false,
    reselectableIndex: Int? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = BrowseGutter),
    onSelect: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    LazyRow(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(labels, key = { index, label -> "${index}_$label" }) { index, label ->
            val selected = selectedIndex == index
            val radius by animateDpAsState(
                targetValue = if (selected) 20.dp else 12.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "chip-radius",
            )
            val containerColor by animateColorAsState(
                targetValue = if (selected) colors.secondaryContainer else colors.surfaceContainerHigh,
                animationSpec = tween(180),
                label = "chip-bg",
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                animationSpec = tween(180),
                label = "chip-fg",
            )
            Surface(
                selected = selected,
                onClick = {
                    if (!selected || index == reselectableIndex) {
                        haptic.click()
                        onSelect(index)
                    }
                },
                shape = RoundedCornerShape(radius),
                color = containerColor,
                contentColor = contentColor,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (showCheckIcon && selected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
internal fun BrowseLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
internal fun BrowseMessage(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                color = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
                }
            }
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (description != null) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun BrowseArtwork(
    uri: Uri?,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    showGrooves: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = shape,
        color = scheme.secondaryContainer,
        contentColor = scheme.onSecondaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (showGrooves && uri == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize(0.68f)
                        .clip(MaterialYouShapes.Cookie12)
                        .background(scheme.onSecondaryContainer.copy(alpha = 0.08f)),
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(if (showGrooves) 34.dp else 22.dp),
                tint = scheme.onSecondaryContainer.copy(alpha = 0.85f),
            )
            if (uri != null) {
                AsyncImage(
                    model = uri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
    }
}

private val SingleMediaRowShape = RoundedCornerShape(18.dp)
private val FirstMediaRowShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
private val LastMediaRowShape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
private val MiddleMediaRowShape = RoundedCornerShape(6.dp)

internal fun mediaRowShape(index: Int, lastIndex: Int): Shape = when {
    lastIndex <= 0 -> SingleMediaRowShape
    index == 0 -> FirstMediaRowShape
    index == lastIndex -> LastMediaRowShape
    else -> MiddleMediaRowShape
}

private val PlayingMediaRowShape = RoundedCornerShape(18.dp)

@Composable
internal fun BrowseMediaRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    isCurrent: Boolean = false,
    artwork: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalAppHaptics.current
    val rowColor = if (isCurrent) scheme.primaryContainer else Color.Transparent
    val textColor = if (isCurrent) scheme.onPrimaryContainer else scheme.onSurface
    val rowShape = PlayingMediaRowShape

    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            artwork()
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = adaptiveMaxLines(),
                    overflow = adaptiveTextOverflow(),
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isCurrent) scheme.onPrimaryContainer.copy(alpha = 0.82f) else scheme.onSurfaceVariant,
                    maxLines = adaptiveMaxLines(),
                    overflow = adaptiveTextOverflow(),
                )
            }
            trailing()
        }
    }

    if (onLongClick != null) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clip(rowShape)
                .combinedClickable(
                    role = Role.Button,
                    onClick = {
                        haptic.mediumClick()
                        onClick()
                    },
                    onLongClick = onLongClick,
                ),
            shape = rowShape,
            color = rowColor,
            contentColor = textColor,
            content = content,
        )
    } else {
        Surface(
            onClick = {
                haptic.mediumClick()
                onClick()
            },
            modifier = modifier.fillMaxWidth(),
            shape = rowShape,
            color = rowColor,
            contentColor = textColor,
            content = content,
        )
    }
}

@Composable
internal fun BrowseArtistRow(
    artist: Artist,
    shape: Shape,
    modifier: Modifier = Modifier,
    artworkUri: Uri? = null,
    onClick: () -> Unit,
) {
    BrowseMediaRow(
        title = artist.name,
        subtitle = "${mediaCount(artist.songCount, "song")} · ${mediaCount(artist.albumCount, "album")}",
        onClick = onClick,
        shape = shape,
        modifier = modifier,
        artwork = {
            BrowseArtwork(
                uri = artworkUri,
                icon = Icons.Default.Person,
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
            )
        },
        trailing = { BrowseChevron() },
    )
}

@Composable
internal fun BrowseChevron() {
    Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

internal fun mediaCount(count: Int, noun: String): String = "$count $noun${if (count == 1) "" else "s"}"

@Composable
internal fun MorphingIconBadge(
    icon: ImageVector,
    active: Boolean,
    size: Dp,
    iconSize: Dp,
    inactiveContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val colors = MaterialTheme.colorScheme
    val morphProgress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.76f,
            stiffness = 380f,
        ),
        label = "morphBadgeShape",
    )
    val containerColor by animateColorAsState(
        targetValue = if (active) colors.primaryContainer else inactiveContainerColor,
        animationSpec = tween(220),
        label = "morphBadgeContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
        animationSpec = tween(220),
        label = "morphBadgeContent",
    )

    Surface(
        shape = MaterialYouShapes.cookie9Morph(morphProgress),
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize))
        }
    }
}
