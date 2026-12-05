package com.fcs.startune.ui.components

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

internal object MaterialYouShapes {
    val Cookie9: Shape = ScallopShape(
        lobes = 9,
        innerRatio = 0.78f,
        outerCut = 0.52f,
        innerCut = 0.48f,
    )

    /**
     * Smoothly morphs from [CircleShape] (`progress = 0f`) to [Cookie9] (`progress = 1f`),
     * supporting subtle spring overshoot while keeping cached singletons at both endpoints.
     */
    fun cookie9Morph(progress: Float): Shape {
        val p = progress.coerceIn(0f, 1.15f)
        if (p <= 0.001f) return CircleShape
        if ((p >= 0.999f) && (p <= 1.001f)) return Cookie9
        return ScallopShape(
            lobes = 9,
            innerRatio = (1f + (0.78f - 1f) * p).coerceIn(0.68f, 1f),
            outerCut = (0.50f + (0.52f - 0.50f) * p).coerceIn(0.40f, 0.60f),
            innerCut = (0.50f + (0.48f - 0.50f) * p).coerceIn(0.40f, 0.60f),
            rotationDeg = (1f - p) * -20f,
        )
    }

    val Cookie12: Shape = ScallopShape(
        lobes = 12,
        innerRatio = 0.83f,
        outerCut = 0.50f,
        innerCut = 0.50f,
    )

    val Clover4: Shape = ScallopShape(
        lobes = 4,
        innerRatio = 0.46f,
        outerCut = 0.56f,
        innerCut = 0.36f,
        rotationDeg = 45f,
    )

    val Sparkle4: Shape = ScallopShape(
        lobes = 4,
        innerRatio = 0.42f,
        outerCut = 0.24f,
        innerCut = 0.68f,
        rotationDeg = 0f,
    )
}

private data class ScallopShape(
    private val lobes: Int,
    private val innerRatio: Float,
    private val outerCut: Float,
    private val innerCut: Float,
    private val rotationDeg: Float = 0f,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if ((size.width <= 0f) || (size.height <= 0f)) {
            return Outline.Rectangle(Rect.Zero)
        }
        val count = lobes * 2
        val vx = FloatArray(count)
        val vy = FloatArray(count)
        val baseRad = Math.toRadians(rotationDeg.toDouble()) - PI / 2.0
        val step = PI / lobes
        for (i in 0 until count) {
            val angle = baseRad + i * step
            val radius = if (i % 2 == 0) 1f else innerRatio
            vx[i] = (cos(angle) * radius).toFloat()
            vy[i] = (sin(angle) * radius).toFloat()
        }

        val path = Path()
        for (i in 0 until count) {
            val prev = (i - 1 + count) % count
            val next = (i + 1) % count
            val cut = if (i % 2 == 0) outerCut else innerCut
            val sx = vx[i] + (vx[prev] - vx[i]) * cut
            val sy = vy[i] + (vy[prev] - vy[i]) * cut
            val ex = vx[i] + (vx[next] - vx[i]) * cut
            val ey = vy[i] + (vy[next] - vy[i]) * cut
            if (i == 0) {
                path.moveTo(sx, sy)
            } else {
                path.lineTo(sx, sy)
            }
            path.quadraticTo(vx[i], vy[i], ex, ey)
        }
        path.close()

        val bounds = path.getBounds()
        if ((bounds.width > 0f) && (bounds.height > 0f)) {
            val maxExtentX = maxOf(kotlin.math.abs(bounds.left), kotlin.math.abs(bounds.right))
            val maxExtentY = maxOf(kotlin.math.abs(bounds.top), kotlin.math.abs(bounds.bottom))
            if ((maxExtentX > 0f) && (maxExtentY > 0f)) {
                val uniformScale = min((size.width * 0.5f) / maxExtentX, (size.height * 0.5f) / maxExtentY)
                val matrix = Matrix().apply {
                    scale(x = uniformScale, y = uniformScale)
                }
                path.transform(matrix)
                path.translate(Offset(size.width * 0.5f, size.height * 0.5f))
            }
        }
        return Outline.Generic(path)
    }
}
