package com.fcs.startune.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.style.TextOverflow

val LocalWrapLongText = staticCompositionLocalOf { true }

@Composable
internal fun adaptiveMaxLines(singleLine: Int = 1, wrappedLines: Int = 2): Int =
    if (LocalWrapLongText.current) wrappedLines else singleLine

@Composable
internal fun adaptiveTextOverflow(): TextOverflow =
    if (LocalWrapLongText.current) TextOverflow.Clip else TextOverflow.Ellipsis
