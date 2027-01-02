package com.druk.lmplayground.conversation

import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.SweepGradient
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Blue, violet, pink, orange, teal and blue again, so the turn has no seam. */
private val GlowColors = intArrayOf(
    0xFF1A8CFF.toInt(), 0xFF8E5CFF.toInt(), 0xFFFF4FA3.toInt(),
    0xFFFF9A3D.toInt(), 0xFF2FCFC4.toInt(), 0xFF1A8CFF.toInt(),
)

/**
 * Model loading as light around the field: a glow whose colors travel around
 * it, and a bright line, clockwise from the middle of the top, as far as the
 * load has come. Fades out once the load ends.
 */
@Composable
internal fun Modifier.loadingGlow(progress: Float, cornerRadius: Dp): Modifier {
    val drawn = remember { Animatable(0f) }
    val visibility = remember { Animatable(0f) }
    val turn = remember { Animatable(0f) }
    val loading = progress > 0f
    LaunchedEffect(progress) {
        if (progress < drawn.value) {
            // The reported progress can slip back a little: the line waits. A
            // big drop is another load, which starts from the top.
            if (loading && drawn.value - progress > 0.5f) drawn.snapTo(0f) else return@LaunchedEffect
        }
        drawn.animateTo(progress, tween(200, easing = LinearEasing))
    }
    LaunchedEffect(loading) {
        visibility.animateTo(if (loading) 1f else 0f, tween(if (loading) 250 else 600))
        if (!loading) drawn.snapTo(0f)
    }
    LaunchedEffect(loading) {
        // Only while there is something to see.
        if (loading) {
            turn.snapTo(0f)
            turn.animateTo(360f, infiniteRepeatable(tween(3200, easing = LinearEasing)))
        }
    }
    return drawWithCache {
        val stroke = 2.5.dp.toPx()
        val inset = stroke / 2
        val right = size.width - inset
        val bottom = size.height - inset
        val r = minOf(cornerRadius.toPx() - inset, (bottom - inset) / 2)
        val outline = Path().apply {
            moveTo(size.width / 2, inset)
            lineTo(right - r, inset)
            arcTo(Rect(right - 2 * r, inset, right, inset + 2 * r), -90f, 90f, false)
            lineTo(right, bottom - r)
            arcTo(Rect(right - 2 * r, bottom - 2 * r, right, bottom), 0f, 90f, false)
            lineTo(inset + r, bottom)
            arcTo(Rect(inset, bottom - 2 * r, inset + 2 * r, bottom), 90f, 90f, false)
            lineTo(inset, inset + r)
            arcTo(Rect(inset, inset, inset + 2 * r, inset + 2 * r), 180f, 90f, false)
            close()
        }
        val measure = PathMeasure().apply { setPath(outline, false) }
        val line = Path()
        val colors = SweepGradient(0f, 0f, GlowColors, null)
        val matrix = Matrix()
        fun paint(width: Float, blur: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = width
            shader = colors
            if (blur > 0f) maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }
        val wide = paint(10.dp.toPx(), 14.dp.toPx())
        val near = paint(5.dp.toPx(), 5.dp.toPx())
        val core = paint(stroke, 0f)
        onDrawWithContent {
            val shown = visibility.value
            if (shown == 0f) {
                drawContent()
                return@onDrawWithContent
            }
            // The turn happens on a circle, then flattens to the field's
            // shape, so the colors keep their pace along the long sides.
            matrix.setRotate(turn.value)
            matrix.postScale(1f, size.height / size.width)
            matrix.postTranslate(size.width / 2, size.height / 2)
            colors.setLocalMatrix(matrix)
            line.reset()
            measure.getSegment(0f, measure.length * drawn.value, line, true)

            fun stroke(path: Path, paint: Paint, alpha: Float) = drawIntoCanvas {
                paint.alpha = (255 * alpha * shown).toInt()
                it.nativeCanvas.drawPath(path.asAndroidPath(), paint)
            }
            clipPath(outline, ClipOp.Difference) {
                stroke(outline, wide, 0.55f)
                stroke(line, near, 0.8f)
            }
            drawContent()
            clipPath(outline) { stroke(outline, near, 0.35f) }
            stroke(outline, core, 0.3f)
            stroke(line, core, 1f)
        }
    }
}
