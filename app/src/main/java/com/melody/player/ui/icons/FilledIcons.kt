/*
 * Copyright 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.fcs.startune.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes

// Used icons from AndroidX Material Icons 1.7.8. Original vector paths are preserved.

internal val Icons.Filled.MusicNote: ImageVector
    get() {
        if (_musicNote != null) {
            return _musicNote!!
        }
        _musicNote = materialIcon(name = "Filled.MusicNote") {
            materialPath {
                moveTo(12.0f, 3.0f)
                verticalLineToRelative(10.55f)
                curveToRelative(-0.59f, -0.34f, -1.27f, -0.55f, -2.0f, -0.55f)
                curveToRelative(-2.21f, 0.0f, -4.0f, 1.79f, -4.0f, 4.0f)
                reflectiveCurveToRelative(1.79f, 4.0f, 4.0f, 4.0f)
                reflectiveCurveToRelative(4.0f, -1.79f, 4.0f, -4.0f)
                verticalLineTo(7.0f)
                horizontalLineToRelative(4.0f)
                verticalLineTo(3.0f)
                horizontalLineToRelative(-6.0f)
                close()
            }
        }
        return _musicNote!!
    }

private var _musicNote: ImageVector? = null

internal val Icons.Filled.Album: ImageVector
    get() {
        if (_album != null) {
            return _album!!
        }
        _album = materialIcon(name = "Filled.Album") {
            materialPath {
                moveTo(12.0f, 2.0f)
                curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                close()
                moveTo(12.0f, 16.5f)
                curveToRelative(-2.49f, 0.0f, -4.5f, -2.01f, -4.5f, -4.5f)
                reflectiveCurveTo(9.51f, 7.5f, 12.0f, 7.5f)
                reflectiveCurveToRelative(4.5f, 2.01f, 4.5f, 4.5f)
                reflectiveCurveToRelative(-2.01f, 4.5f, -4.5f, 4.5f)
                close()
                moveTo(12.0f, 11.0f)
                curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
                reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                close()
            }
        }
        return _album!!
    }

private var _album: ImageVector? = null

internal val Icons.Filled.Pause: ImageVector
    get() {
        if (_pause != null) {
            return _pause!!
        }
        _pause = materialIcon(name = "Filled.Pause") {
            materialPath {
                moveTo(6.0f, 19.0f)
                horizontalLineToRelative(4.0f)
                lineTo(10.0f, 5.0f)
                lineTo(6.0f, 5.0f)
                verticalLineToRelative(14.0f)
                close()
                moveTo(14.0f, 5.0f)
                verticalLineToRelative(14.0f)
                horizontalLineToRelative(4.0f)
                lineTo(18.0f, 5.0f)
                horizontalLineToRelative(-4.0f)
                close()
            }
        }
        return _pause!!
    }

private var _pause: ImageVector? = null

internal val Icons.Filled.SkipNext: ImageVector
    get() {
        if (_skipNext != null) {
            return _skipNext!!
        }
        _skipNext = materialIcon(name = "Filled.SkipNext") {
            materialPath {
                moveTo(6.0f, 18.0f)
                lineToRelative(8.5f, -6.0f)
                lineTo(6.0f, 6.0f)
                verticalLineToRelative(12.0f)
                close()
                moveTo(16.0f, 6.0f)
                verticalLineToRelative(12.0f)
                horizontalLineToRelative(2.0f)
                verticalLineTo(6.0f)
                horizontalLineToRelative(-2.0f)
                close()
            }
        }
        return _skipNext!!
    }

private var _skipNext: ImageVector? = null

internal val Icons.Filled.SkipPrevious: ImageVector
    get() {
        if (_skipPrevious != null) {
            return _skipPrevious!!
        }
        _skipPrevious = materialIcon(name = "Filled.SkipPrevious") {
            materialPath {
                moveTo(6.0f, 6.0f)
                horizontalLineToRelative(2.0f)
                verticalLineToRelative(12.0f)
                lineTo(6.0f, 18.0f)
                close()
                moveTo(9.5f, 12.0f)
                lineToRelative(8.5f, 6.0f)
                lineTo(18.0f, 6.0f)
                close()
            }
        }
        return _skipPrevious!!
    }

private var _skipPrevious: ImageVector? = null

internal val Icons.Filled.Equalizer: ImageVector
    get() {
        if (_equalizer != null) {
            return _equalizer!!
        }
        _equalizer = materialIcon(name = "Filled.Equalizer") {
            materialPath {
                moveTo(10.0f, 20.0f)
                horizontalLineToRelative(4.0f)
                lineTo(14.0f, 4.0f)
                horizontalLineToRelative(-4.0f)
                verticalLineToRelative(16.0f)
                close()
                moveTo(4.0f, 20.0f)
                horizontalLineToRelative(4.0f)
                verticalLineToRelative(-8.0f)
                lineTo(4.0f, 12.0f)
                verticalLineToRelative(8.0f)
                close()
                moveTo(16.0f, 9.0f)
                verticalLineToRelative(11.0f)
                horizontalLineToRelative(4.0f)
                lineTo(20.0f, 9.0f)
                horizontalLineToRelative(-4.0f)
                close()
            }
        }
        return _equalizer!!
    }

private var _equalizer: ImageVector? = null

internal val Icons.Filled.Remove: ImageVector
    get() {
        if (_remove != null) {
            return _remove!!
        }
        _remove = materialIcon(name = "Filled.Remove") {
            materialPath {
                moveTo(19.0f, 13.0f)
                horizontalLineTo(5.0f)
                verticalLineToRelative(-2.0f)
                horizontalLineToRelative(14.0f)
                verticalLineToRelative(2.0f)
                close()
            }
        }
        return _remove!!
    }

private var _remove: ImageVector? = null

internal val Icons.Filled.Tune: ImageVector
    get() {
        if (_tune != null) {
            return _tune!!
        }
        _tune = materialIcon(name = "Filled.Tune") {
            materialPath {
                moveTo(3.0f, 17.0f)
                verticalLineToRelative(2.0f)
                horizontalLineToRelative(6.0f)
                verticalLineToRelative(-2.0f)
                lineTo(3.0f, 17.0f)
                close()
                moveTo(3.0f, 5.0f)
                verticalLineToRelative(2.0f)
                horizontalLineToRelative(10.0f)
                lineTo(13.0f, 5.0f)
                lineTo(3.0f, 5.0f)
                close()
                moveTo(13.0f, 21.0f)
                verticalLineToRelative(-2.0f)
                horizontalLineToRelative(8.0f)
                verticalLineToRelative(-2.0f)
                horizontalLineToRelative(-8.0f)
                verticalLineToRelative(-2.0f)
                horizontalLineToRelative(-2.0f)
                verticalLineToRelative(6.0f)
                horizontalLineToRelative(2.0f)
                close()
                moveTo(7.0f, 9.0f)
                verticalLineToRelative(2.0f)
                lineTo(3.0f, 11.0f)
                verticalLineToRelative(2.0f)
                horizontalLineToRelative(4.0f)
                verticalLineToRelative(2.0f)
                horizontalLineToRelative(2.0f)
                lineTo(9.0f, 9.0f)
                lineTo(7.0f, 9.0f)
                close()
                moveTo(21.0f, 13.0f)
                verticalLineToRelative(-2.0f)
                lineTo(11.0f, 11.0f)
                verticalLineToRelative(2.0f)
                horizontalLineToRelative(10.0f)
                close()
                moveTo(15.0f, 9.0f)
                horizontalLineToRelative(2.0f)
                lineTo(17.0f, 7.0f)
                horizontalLineToRelative(4.0f)
                lineTo(21.0f, 5.0f)
                horizontalLineToRelative(-4.0f)
                lineTo(17.0f, 3.0f)
                horizontalLineToRelative(-2.0f)
                verticalLineToRelative(6.0f)
                close()
            }
        }
        return _tune!!
    }

private var _tune: ImageVector? = null

internal val Icons.Filled.Shuffle: ImageVector
    get() {
        if (_shuffle != null) {
            return _shuffle!!
        }
        _shuffle = materialIcon(name = "Filled.Shuffle") {
            materialPath {
                moveTo(10.59f, 9.17f)
                lineTo(5.41f, 4.0f)
                lineTo(4.0f, 5.41f)
                lineToRelative(5.17f, 5.17f)
                lineToRelative(1.42f, -1.41f)
                close()
                moveTo(14.5f, 4.0f)
                lineToRelative(2.04f, 2.04f)
                lineTo(4.0f, 18.59f)
                lineTo(5.41f, 20.0f)
                lineTo(17.96f, 7.46f)
                lineTo(20.0f, 9.5f)
                lineTo(20.0f, 4.0f)
                horizontalLineToRelative(-5.5f)
                close()
                moveTo(14.83f, 13.41f)
                lineToRelative(-1.41f, 1.41f)
                lineToRelative(3.13f, 3.13f)
                lineTo(14.5f, 20.0f)
                lineTo(20.0f, 20.0f)
                verticalLineToRelative(-5.5f)
                lineToRelative(-2.04f, 2.04f)
                lineToRelative(-3.13f, -3.13f)
                close()
            }
        }
        return _shuffle!!
    }

private var _shuffle: ImageVector? = null

internal val Icons.Filled.Forward5: ImageVector
    get() {
        if (_forward5 != null) {
            return _forward5!!
        }
        _forward5 = materialIcon(name = "Filled.Forward5") {
            materialPath {
                moveTo(18.0f, 13.0f)
                curveToRelative(0.0f, 3.31f, -2.69f, 6.0f, -6.0f, 6.0f)
                reflectiveCurveToRelative(-6.0f, -2.69f, -6.0f, -6.0f)
                reflectiveCurveToRelative(2.69f, -6.0f, 6.0f, -6.0f)
                verticalLineToRelative(4.0f)
                lineToRelative(5.0f, -5.0f)
                lineToRelative(-5.0f, -5.0f)
                verticalLineToRelative(4.0f)
                curveToRelative(-4.42f, 0.0f, -8.0f, 3.58f, -8.0f, 8.0f)
                curveToRelative(0.0f, 4.42f, 3.58f, 8.0f, 8.0f, 8.0f)
                curveToRelative(4.42f, 0.0f, 8.0f, -3.58f, 8.0f, -8.0f)
                horizontalLineTo(18.0f)
                close()
            }
            materialPath {
                moveTo(12.03f, 15.38f)
                curveToRelative(-0.44f, 0.0f, -0.58f, -0.31f, -0.6f, -0.56f)
                horizontalLineToRelative(-0.84f)
                curveToRelative(0.03f, 0.85f, 0.79f, 1.25f, 1.44f, 1.25f)
                curveToRelative(0.93f, 0.0f, 1.44f, -0.63f, 1.44f, -1.43f)
                curveToRelative(0.0f, -1.33f, -0.97f, -1.44f, -1.3f, -1.44f)
                curveToRelative(-0.2f, 0.0f, -0.43f, 0.05f, -0.64f, 0.16f)
                lineToRelative(0.11f, -0.92f)
                horizontalLineToRelative(1.7f)
                verticalLineToRelative(-0.71f)
                horizontalLineToRelative(-2.39f)
                lineToRelative(-0.25f, 2.17f)
                lineToRelative(0.67f, 0.17f)
                curveToRelative(0.13f, -0.13f, 0.28f, -0.23f, 0.57f, -0.23f)
                curveToRelative(0.4f, 0.0f, 0.69f, 0.23f, 0.69f, 0.75f)
                curveTo(12.62f, 14.64f, 12.65f, 15.38f, 12.03f, 15.38f)
                close()
            }
        }
        return _forward5!!
    }

private var _forward5: ImageVector? = null

internal val Icons.Filled.Replay5: ImageVector
    get() {
        if (_replay5 != null) {
            return _replay5!!
        }
        _replay5 = materialIcon(name = "Filled.Replay5") {
            materialPath {
                moveTo(12.0f, 5.0f)
                verticalLineTo(1.0f)
                lineTo(7.0f, 6.0f)
                lineToRelative(5.0f, 5.0f)
                verticalLineTo(7.0f)
                curveToRelative(3.31f, 0.0f, 6.0f, 2.69f, 6.0f, 6.0f)
                reflectiveCurveToRelative(-2.69f, 6.0f, -6.0f, 6.0f)
                reflectiveCurveToRelative(-6.0f, -2.69f, -6.0f, -6.0f)
                horizontalLineTo(4.0f)
                curveToRelative(0.0f, 4.42f, 3.58f, 8.0f, 8.0f, 8.0f)
                reflectiveCurveToRelative(8.0f, -3.58f, 8.0f, -8.0f)
                reflectiveCurveTo(16.42f, 5.0f, 12.0f, 5.0f)
                close()
            }
            materialPath {
                moveTo(10.69f, 13.9f)
                lineToRelative(0.25f, -2.17f)
                horizontalLineToRelative(2.39f)
                verticalLineToRelative(0.71f)
                horizontalLineToRelative(-1.7f)
                lineToRelative(-0.11f, 0.92f)
                curveToRelative(0.03f, -0.02f, 0.07f, -0.03f, 0.11f, -0.05f)
                reflectiveCurveToRelative(0.09f, -0.04f, 0.15f, -0.05f)
                reflectiveCurveToRelative(0.12f, -0.03f, 0.18f, -0.04f)
                reflectiveCurveToRelative(0.13f, -0.02f, 0.2f, -0.02f)
                curveToRelative(0.21f, 0.0f, 0.39f, 0.03f, 0.55f, 0.1f)
                reflectiveCurveToRelative(0.3f, 0.16f, 0.41f, 0.28f)
                reflectiveCurveToRelative(0.2f, 0.27f, 0.25f, 0.45f)
                reflectiveCurveToRelative(0.09f, 0.38f, 0.09f, 0.6f)
                curveToRelative(0.0f, 0.19f, -0.03f, 0.37f, -0.09f, 0.54f)
                reflectiveCurveToRelative(-0.15f, 0.32f, -0.27f, 0.45f)
                reflectiveCurveToRelative(-0.27f, 0.24f, -0.45f, 0.31f)
                reflectiveCurveToRelative(-0.39f, 0.12f, -0.64f, 0.12f)
                curveToRelative(-0.18f, 0.0f, -0.36f, -0.03f, -0.53f, -0.08f)
                reflectiveCurveToRelative(-0.32f, -0.14f, -0.46f, -0.24f)
                reflectiveCurveToRelative(-0.24f, -0.24f, -0.32f, -0.39f)
                reflectiveCurveToRelative(-0.13f, -0.33f, -0.13f, -0.53f)
                horizontalLineToRelative(0.84f)
                curveToRelative(0.02f, 0.18f, 0.08f, 0.32f, 0.19f, 0.41f)
                reflectiveCurveToRelative(0.25f, 0.15f, 0.42f, 0.15f)
                curveToRelative(0.11f, 0.0f, 0.2f, -0.02f, 0.27f, -0.06f)
                reflectiveCurveToRelative(0.14f, -0.1f, 0.18f, -0.17f)
                reflectiveCurveToRelative(0.08f, -0.15f, 0.11f, -0.25f)
                reflectiveCurveToRelative(0.03f, -0.2f, 0.03f, -0.31f)
                reflectiveCurveToRelative(-0.01f, -0.21f, -0.04f, -0.31f)
                reflectiveCurveToRelative(-0.07f, -0.17f, -0.13f, -0.24f)
                reflectiveCurveToRelative(-0.13f, -0.12f, -0.21f, -0.15f)
                reflectiveCurveToRelative(-0.19f, -0.05f, -0.3f, -0.05f)
                curveToRelative(-0.08f, 0.0f, -0.15f, 0.01f, -0.2f, 0.02f)
                reflectiveCurveToRelative(-0.11f, 0.03f, -0.15f, 0.05f)
                reflectiveCurveToRelative(-0.08f, 0.05f, -0.12f, 0.07f)
                reflectiveCurveToRelative(-0.07f, 0.06f, -0.1f, 0.09f)
                lineTo(10.69f, 13.9f)
                close()
            }
        }
        return _replay5!!
    }

private var _replay5: ImageVector? = null

internal val Icons.Filled.Sensors: ImageVector
    get() {
        if (_sensors != null) {
            return _sensors!!
        }
        _sensors = materialIcon(name = "Filled.Sensors") {
            materialPath {
                moveTo(7.76f, 16.24f)
                curveTo(6.67f, 15.16f, 6.0f, 13.66f, 6.0f, 12.0f)
                reflectiveCurveToRelative(0.67f, -3.16f, 1.76f, -4.24f)
                lineToRelative(1.42f, 1.42f)
                curveTo(8.45f, 9.9f, 8.0f, 10.9f, 8.0f, 12.0f)
                curveToRelative(0.0f, 1.1f, 0.45f, 2.1f, 1.17f, 2.83f)
                lineTo(7.76f, 16.24f)
                close()
                moveTo(16.24f, 16.24f)
                curveTo(17.33f, 15.16f, 18.0f, 13.66f, 18.0f, 12.0f)
                reflectiveCurveToRelative(-0.67f, -3.16f, -1.76f, -4.24f)
                lineToRelative(-1.42f, 1.42f)
                curveTo(15.55f, 9.9f, 16.0f, 10.9f, 16.0f, 12.0f)
                curveToRelative(0.0f, 1.1f, -0.45f, 2.1f, -1.17f, 2.83f)
                lineTo(16.24f, 16.24f)
                close()
                moveTo(12.0f, 10.0f)
                curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                reflectiveCurveTo(13.1f, 10.0f, 12.0f, 10.0f)
                close()
                moveTo(20.0f, 12.0f)
                curveToRelative(0.0f, 2.21f, -0.9f, 4.21f, -2.35f, 5.65f)
                lineToRelative(1.42f, 1.42f)
                curveTo(20.88f, 17.26f, 22.0f, 14.76f, 22.0f, 12.0f)
                reflectiveCurveToRelative(-1.12f, -5.26f, -2.93f, -7.07f)
                lineToRelative(-1.42f, 1.42f)
                curveTo(19.1f, 7.79f, 20.0f, 9.79f, 20.0f, 12.0f)
                close()
                moveTo(6.35f, 6.35f)
                lineTo(4.93f, 4.93f)
                curveTo(3.12f, 6.74f, 2.0f, 9.24f, 2.0f, 12.0f)
                reflectiveCurveToRelative(1.12f, 5.26f, 2.93f, 7.07f)
                lineToRelative(1.42f, -1.42f)
                curveTo(4.9f, 16.21f, 4.0f, 14.21f, 4.0f, 12.0f)
                reflectiveCurveTo(4.9f, 7.79f, 6.35f, 6.35f)
                close()
            }
        }
        return _sensors!!
    }

private var _sensors: ImageVector? = null

internal val Icons.Filled.Bedtime: ImageVector
    get() {
        if (_bedtime != null) {
            return _bedtime!!
        }
        _bedtime = materialIcon(name = "Filled.Bedtime") {
            materialPath {
                moveTo(12.34f, 2.02f)
                curveTo(6.59f, 1.82f, 2.0f, 6.42f, 2.0f, 12.0f)
                curveToRelative(0.0f, 5.52f, 4.48f, 10.0f, 10.0f, 10.0f)
                curveToRelative(3.71f, 0.0f, 6.93f, -2.02f, 8.66f, -5.02f)
                curveTo(13.15f, 16.73f, 8.57f, 8.55f, 12.34f, 2.02f)
                close()
            }
        }
        return _bedtime!!
    }

private var _bedtime: ImageVector? = null

internal val Icons.Filled.MoreHoriz: ImageVector
    get() {
        if (_moreHoriz != null) {
            return _moreHoriz!!
        }
        _moreHoriz = materialIcon(name = "Filled.MoreHoriz") {
            materialPath {
                moveTo(6.0f, 10.0f)
                curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                close()
                moveTo(18.0f, 10.0f)
                curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                close()
                moveTo(12.0f, 10.0f)
                curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                close()
            }
        }
        return _moreHoriz!!
    }

private var _moreHoriz: ImageVector? = null

internal val Icons.Filled.Repeat: ImageVector
    get() {
        if (_repeat != null) {
            return _repeat!!
        }
        _repeat = materialIcon(name = "Filled.Repeat") {
            materialPath {
                moveTo(7.0f, 7.0f)
                horizontalLineToRelative(10.0f)
                verticalLineToRelative(3.0f)
                lineToRelative(4.0f, -4.0f)
                lineToRelative(-4.0f, -4.0f)
                verticalLineToRelative(3.0f)
                lineTo(5.0f, 5.0f)
                verticalLineToRelative(6.0f)
                horizontalLineToRelative(2.0f)
                lineTo(7.0f, 7.0f)
                close()
                moveTo(17.0f, 17.0f)
                lineTo(7.0f, 17.0f)
                verticalLineToRelative(-3.0f)
                lineToRelative(-4.0f, 4.0f)
                lineToRelative(4.0f, 4.0f)
                verticalLineToRelative(-3.0f)
                horizontalLineToRelative(12.0f)
                verticalLineToRelative(-6.0f)
                horizontalLineToRelative(-2.0f)
                verticalLineToRelative(4.0f)
                close()
            }
        }
        return _repeat!!
    }

private var _repeat: ImageVector? = null

internal val Icons.Filled.RepeatOne: ImageVector
    get() {
        if (_repeatOne != null) {
            return _repeatOne!!
        }
        _repeatOne = materialIcon(name = "Filled.RepeatOne") {
            materialPath {
                moveTo(7.0f, 7.0f)
                horizontalLineToRelative(10.0f)
                verticalLineToRelative(3.0f)
                lineToRelative(4.0f, -4.0f)
                lineToRelative(-4.0f, -4.0f)
                verticalLineToRelative(3.0f)
                lineTo(5.0f, 5.0f)
                verticalLineToRelative(6.0f)
                horizontalLineToRelative(2.0f)
                lineTo(7.0f, 7.0f)
                close()
                moveTo(17.0f, 17.0f)
                lineTo(7.0f, 17.0f)
                verticalLineToRelative(-3.0f)
                lineToRelative(-4.0f, 4.0f)
                lineToRelative(4.0f, 4.0f)
                verticalLineToRelative(-3.0f)
                horizontalLineToRelative(12.0f)
                verticalLineToRelative(-6.0f)
                horizontalLineToRelative(-2.0f)
                verticalLineToRelative(4.0f)
                close()
                moveTo(13.0f, 15.0f)
                lineTo(13.0f, 9.0f)
                horizontalLineToRelative(-1.0f)
                lineToRelative(-2.0f, 1.0f)
                verticalLineToRelative(1.0f)
                horizontalLineToRelative(1.5f)
                verticalLineToRelative(4.0f)
                lineTo(13.0f, 15.0f)
                close()
            }
        }
        return _repeatOne!!
    }

private var _repeatOne: ImageVector? = null

internal val Icons.Filled.DragHandle: ImageVector
    get() {
        if (_dragHandle != null) {
            return _dragHandle!!
        }
        _dragHandle = materialIcon(name = "Filled.DragHandle") {
            materialPath {
                moveTo(20.0f, 9.0f)
                horizontalLineTo(4.0f)
                verticalLineToRelative(2.0f)
                horizontalLineToRelative(16.0f)
                verticalLineTo(9.0f)
                close()
                moveTo(4.0f, 15.0f)
                horizontalLineToRelative(16.0f)
                verticalLineToRelative(-2.0f)
                horizontalLineTo(4.0f)
                verticalLineTo(15.0f)
                close()
            }
        }
        return _dragHandle!!
    }

private var _dragHandle: ImageVector? = null

internal val Icons.Filled.Smartphone: ImageVector
    get() {
        if (_smartphone != null) {
            return _smartphone!!
        }
        _smartphone = materialIcon(name = "Filled.Smartphone") {
            materialPath {
                moveTo(17.0f, 1.01f)
                lineTo(7.0f, 1.0f)
                curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                verticalLineToRelative(18.0f)
                curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                horizontalLineToRelative(10.0f)
                curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                verticalLineTo(3.0f)
                curveToRelative(0.0f, -1.1f, -0.9f, -1.99f, -2.0f, -1.99f)
                close()
                moveTo(17.0f, 19.0f)
                horizontalLineTo(7.0f)
                verticalLineTo(5.0f)
                horizontalLineToRelative(10.0f)
                verticalLineToRelative(14.0f)
                close()
            }
        }
        return _smartphone!!
    }

private var _smartphone: ImageVector? = null

internal val Icons.Filled.Headphones: ImageVector
    get() {
        if (_headphones != null) {
            return _headphones!!
        }
        _headphones = materialIcon(name = "Filled.Headphones") {
            materialPath {
                moveTo(12.0f, 3.0f)
                curveToRelative(-4.97f, 0.0f, -9.0f, 4.03f, -9.0f, 9.0f)
                verticalLineToRelative(7.0f)
                curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                horizontalLineToRelative(4.0f)
                verticalLineToRelative(-8.0f)
                horizontalLineTo(5.0f)
                verticalLineToRelative(-1.0f)
                curveToRelative(0.0f, -3.87f, 3.13f, -7.0f, 7.0f, -7.0f)
                reflectiveCurveToRelative(7.0f, 3.13f, 7.0f, 7.0f)
                verticalLineToRelative(1.0f)
                horizontalLineToRelative(-4.0f)
                verticalLineToRelative(8.0f)
                horizontalLineToRelative(4.0f)
                curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                verticalLineToRelative(-7.0f)
                curveToRelative(0.0f, -4.97f, -4.03f, -9.0f, -9.0f, -9.0f)
                close()
            }
        }
        return _headphones!!
    }

private var _headphones: ImageVector? = null

internal val Icons.Filled.FileDownload: ImageVector
    get() {
        if (_fileDownload != null) {
            return _fileDownload!!
        }
        _fileDownload = materialIcon(name = "Filled.FileDownload") {
            materialPath {
                moveTo(19.0f, 9.0f)
                horizontalLineToRelative(-4.0f)
                verticalLineTo(3.0f)
                horizontalLineTo(9.0f)
                verticalLineToRelative(6.0f)
                horizontalLineTo(5.0f)
                lineToRelative(7.0f, 7.0f)
                lineToRelative(7.0f, -7.0f)
                close()
                moveTo(5.0f, 18.0f)
                verticalLineToRelative(2.0f)
                horizontalLineToRelative(14.0f)
                verticalLineToRelative(-2.0f)
                horizontalLineTo(5.0f)
                close()
            }
        }
        return _fileDownload!!
    }

private var _fileDownload: ImageVector? = null

internal val Icons.Filled.FileUpload: ImageVector
    get() {
        if (_fileUpload != null) {
            return _fileUpload!!
        }
        _fileUpload = materialIcon(name = "Filled.FileUpload") {
            materialPath {
                moveTo(9.0f, 16.0f)
                horizontalLineToRelative(6.0f)
                verticalLineToRelative(-6.0f)
                horizontalLineToRelative(4.0f)
                lineToRelative(-7.0f, -7.0f)
                lineToRelative(-7.0f, 7.0f)
                horizontalLineToRelative(4.0f)
                verticalLineToRelative(6.0f)
                close()
                moveTo(5.0f, 18.0f)
                horizontalLineToRelative(14.0f)
                verticalLineToRelative(2.0f)
                horizontalLineTo(5.0f)
                verticalLineToRelative(-2.0f)
                close()
            }
        }
        return _fileUpload!!
    }

private var _fileUpload: ImageVector? = null

internal val Icons.Filled.Wallpaper: ImageVector
    get() {
        if (_wallpaper != null) {
            return _wallpaper!!
        }
        _wallpaper = materialIcon(name = "Filled.Wallpaper") {
            addPath(
                pathData = addPathNodes(
                    "M4,4h7V2H4C2.9,2 2,2.9 2,4v7h2V4z" +
                        "M10,13l-4,5h12l-3,-4l-2.03,2.71L10,13z" +
                        "M17,8.5c0,-0.83 -0.67,-1.5 -1.5,-1.5S14,7.67 14,8.5s0.67,1.5 1.5,1.5S17,9.33 17,8.5z" +
                        "M20,2h-7v2h7v7h2V4C22,2.9 21.1,2 20,2z" +
                        "M20,20h-7v2h7c1.1,0 2,-0.9 2,-2v-7h-2V20z" +
                        "M4,13H2v7c0,1.1 0.9,2 2,2h7v-2H4V13z",
                ),
                fill = SolidColor(Color.Black),
            )
        }
        return _wallpaper!!
    }

private var _wallpaper: ImageVector? = null

internal val Icons.Filled.Speed: ImageVector
    get() {
        if (_speed != null) {
            return _speed!!
        }
        _speed = materialIcon(name = "Filled.Speed") {
            addPath(
                pathData = addPathNodes(
                    "M12,16.09q0.95-0.01 1.4-0.69L19,7l-8.4,5.6q-0.68,0.45-0.71,1.38t0.56,1.53T12,16.09Z" +
                        "M12,4q1.48,0 2.84,0.41T17.4,5.65l-1.9,1.2q-0.82-0.42-1.71-0.64T12,6" +
                        "Q8.68,6 6.34,8.34Q4,10.68 4,14q0,1.05 0.29,2.07T5.1,18H18.9" +
                        "q0.57-0.95 0.84-1.98T20,13.9q0-0.9-0.21-1.75T19.15,10.5l1.2-1.9" +
                        "q0.75,1.17 1.19,2.5T22,13.85t-0.32,2.72t-1.02,2.48q-0.28,0.45-0.75,0.7T18.9,20H5.1" +
                        "q-0.53,0-1-0.25t-0.75-0.7q-0.65-1.13-1-2.39T2,14q0-2.08 0.79-3.89T4.94,6.94" +
                        "Q6.3,5.57 8.13,4.79T12,4Zm0.18,7.82Z",
                ),
                fill = SolidColor(Color.Black),
            )
        }
        return _speed!!
    }

private var _speed: ImageVector? = null

internal val Icons.Filled.Subsonic: ImageVector
    get() {
        if (_subsonic != null) {
            return _subsonic!!
        }
        _subsonic = materialIcon(name = "Filled.Subsonic") {
            addPath(
                pathData = addPathNodes(
                    "M10,11.25ZM2,20V8l8-6l6.75,5.02q-0.7,0.03-1.35,0.15T14.13,7.55L10,4.5L4,9v9H9.6" +
                        "q0.22,0.55 0.54,1.05T10.8,20H2Zm10.4-0.4q-0.88-0.95-1.39-2.14T10.5,15" +
                        "q0-2.73 1.9-4.61T17,8.5q2.73,0 4.61,1.89T23.5,15q0,1.27-0.47,2.46t-1.4,2.11" +
                        "L20.55,18.5q0.73-0.73 1.09-1.63T22,15q0-2.1-1.45-3.55T17,10" +
                        "q-2.07,0-3.54,1.45T12,15q0,0.97 0.39,1.89t1.09,1.64L12.4,19.6Z" +
                        "m1.78-1.78q-0.55-0.57-0.86-1.3T13,15q0-1.68 1.18-2.84T17,11" +
                        "q1.68,0 2.84,1.16T21,15q0,0.78-0.29,1.5t-0.86,1.3l-1.07-1.05" +
                        "q0.35-0.35 0.54-0.8T19.5,15q0-1.05-0.72-1.78T17,12.5t-1.77,0.72T14.5,15" +
                        "q0,0.5 0.2,0.95t0.55,0.8l-1.07,1.07ZM16.25,21V16q-0.22-0.2-0.36-0.46T15.75,15" +
                        "q0-0.53 0.38-0.89T17,13.75q0.53,0 0.89,0.36q0.36,0.36 0.36,0.89" +
                        "q0,0.28-0.11,0.55Q18.03,15.83 17.75,16v5h-1.5Z",
                ),
                fill = SolidColor(Color.Black),
            )
        }
        return _subsonic!!
    }

private var _subsonic: ImageVector? = null

internal val Icons.Filled.SpatialAudio: ImageVector
    get() {
        if (_spatialAudio != null) {
            return _spatialAudio!!
        }
        _spatialAudio = materialIcon(name = "Filled.SpatialAudio") {
            addPath(
                pathData = addPathNodes(
                    "M12,13q-1.65,0-2.82-1.18T8,9T9.18,6.18T12,5t2.83,1.18T16,9t-1.17,2.82T12,13Z" +
                        "M4,21V18.2q0-0.82 0.42-1.55q0.43-0.72 1.18-1.1q1.27-0.65 2.87-1.1Q10.08,14 12,14" +
                        "t3.53,0.45t2.88,1.1q0.75,0.38 1.18,1.1T20,18.2V21H4Zm2-2H18V18.2" +
                        "q0-0.27-0.14-0.5q-0.14-0.22-0.36-0.35q-0.9-0.45-2.31-0.9Q13.78,16 12,16" +
                        "T8.81,16.45T6.5,17.35Q6.28,17.48 6.14,17.7Q6,17.93 6,18.2V19Z" +
                        "m6-8q0.83,0 1.41-0.59T14,9q0-0.83-0.59-1.41T12,7T10.59,7.59T10,9q0,0.82 0.59,1.41T12,11Z" +
                        "M0.98,5V3Q1.4,3 1.75,2.84T2.38,2.4T2.8,1.77T2.95,1H4.98q0,0.82-0.31,1.55T3.8,3.82" +
                        "T2.53,4.69T0.98,5Zm0,4.02v-2q1.27,0 2.36-0.47q1.09-0.48 1.89-1.3Q6.03,4.42 6.5,3.34" +
                        "T6.98,1H9Q9,2.65 8.38,4.11T6.65,6.68Q5.55,7.77 4.1,8.4T0.98,9.02Z" +
                        "M23,9.02q-1.65,0-3.11-0.63T17.33,6.68q-1.1-1.1-1.72-2.56T14.98,1h2" +
                        "q0,1.25 0.47,2.34q0.48,1.09 1.3,1.91q0.83,0.82 1.91,1.3Q21.75,7.02 23,7.02v2Z" +
                        "M23,5q-0.82,0-1.55-0.31T20.18,3.82T19.31,2.55T19,1h2q0,0.42 0.16,0.77T21.6,2.4" +
                        "t0.63,0.44T23,3V5ZM12,9Zm0,10Z",
                ),
                fill = SolidColor(Color.Black),
            )
        }
        return _spatialAudio!!
    }

private var _spatialAudio: ImageVector? = null

internal val Icons.Filled.WrapText: ImageVector
    get() {
        if (_wrapText != null) {
            return _wrapText!!
        }
        _wrapText = materialIcon(name = "Filled.WrapText") {
            addPath(
                pathData = addPathNodes(
                    "M4,19h6v-2H4v2ZM20,5H4v2h16V5Zm-3,6H4v2h13.25c1.1,0 2,0.9 2,2s-0.9,2-2,2H15v-2l-3,3l3,3v-2h2c2.21,0 4-1.79 4-4s-1.79-4-4-4Z",
                ),
                fill = SolidColor(Color.Black),
            )
        }
        return _wrapText!!
    }

private var _wrapText: ImageVector? = null
