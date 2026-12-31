package com.druk.lmplayground.conversation

import androidx.compose.animation.core.EaseIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/** The edge where a [progressiveFrost] is strongest. */
internal enum class FrostEdge { Top, Bottom, Start }

/**
 * A blur of the chat behind, strongest at [edge] and easing off toward the
 * opposite side, under a tint of [background] that fades the same way: the
 * chat dissolves into the chrome instead of meeting it at a hard line.
 *
 * [endIntensity] is the blur left at the far side: 0 fades out completely
 * (the bars), more keeps a slight blur up to the edge (the sidebar).
 * [tint] gives the tint's opacity at the strong edge, the middle and the far
 * side. Below Android 12, where there is no blur, the strong end's tint is
 * drawn instead.
 */
@Composable
internal fun Modifier.progressiveFrost(
    hazeState: HazeState,
    edge: FrostEdge,
    background: Color,
    alpha: Float = 1f,
    blurRadius: Dp = 28.dp,
    endIntensity: Float = 0f,
    tint: Triple<Float, Float, Float> = Triple(0.9f, 0.7f, 0f),
): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val stops = arrayOf(
        0f to background.copy(alpha = tint.first),
        0.5f to background.copy(alpha = tint.second),
        1f to background.copy(alpha = tint.third),
    )
    val tintBrush = when (edge) {
        FrostEdge.Top -> Brush.verticalGradient(*stops)
        FrostEdge.Bottom -> Brush.verticalGradient(*stops.reversedArray().map { (f, c) -> (1f - f) to c }.toTypedArray())
        FrostEdge.Start -> if (rtl) {
            Brush.horizontalGradient(*stops.reversedArray().map { (f, c) -> (1f - f) to c }.toTypedArray())
        } else {
            Brush.horizontalGradient(*stops)
        }
    }
    // Eased in, so the blur stays strong over most of the chrome and gives
    // way toward the far side.
    val progressive = when (edge) {
        FrostEdge.Top -> HazeProgressive.verticalGradient(
            easing = EaseIn, startIntensity = 1f, endIntensity = endIntensity,
        )
        FrostEdge.Bottom -> HazeProgressive.verticalGradient(
            easing = EaseIn, startIntensity = endIntensity, endIntensity = 1f,
        )
        FrostEdge.Start -> HazeProgressive.horizontalGradient(
            easing = EaseIn,
            startIntensity = if (rtl) endIntensity else 1f,
            endIntensity = if (rtl) 1f else endIntensity,
        )
    }
    return this
        .hazeEffect(hazeState) {
            this.backgroundColor = background
            this.blurRadius = blurRadius
            this.noiseFactor = 0f
            // At full size this blur drops most frames while a long chat scrolls.
            this.inputScale = HazeInputScale.Fixed(0.33f)
            this.tints = emptyList()
            this.fallbackTint = HazeTint(background.copy(alpha = 0.95f))
            this.progressive = progressive
            this.alpha = alpha
        }
        // Over the blur, under the content.
        .drawBehind { drawRect(tintBrush, alpha = alpha) }
}
