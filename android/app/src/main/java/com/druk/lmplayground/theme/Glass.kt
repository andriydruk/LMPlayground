package com.druk.lmplayground.theme

import android.graphics.BlurMaskFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/** What [glass] elements lie over and show through them. */
@Stable
class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var position by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

/**
 * Makes this the content behind the glass. Glass must not be inside it: it
 * would show itself.
 */
fun Modifier.glassBackdrop(backdrop: GlassBackdrop): Modifier = this
    .onGloballyPositioned { backdrop.position = it.positionOnScreen() }
    .drawWithContent {
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
    }

/** The look of the glass in one theme. */
@Immutable
private data class GlassStyle(
    /** The glass's own color; its alpha is how much of the backdrop it hides. */
    val tint: Color,
    /** The hairline around it, on the upright edges and on the level ones. */
    val rimSide: Color,
    val rimLevel: Color,
    val shadow: Color,
)

private val BlurRadius = 3.dp
private val ThickBlurRadius = 8.dp
private const val ThickTint = 0.6f
/** How far in from the edge the glass bends what is behind it, and how much. */
private val BendBand = 16.dp
private val BendAmount = 30.dp

/**
 * A pane of glass over [backdrop]: slightly blurred, bent toward the edges as
 * by a lens, with a hairline that catches the light and a soft shadow. A
 * [cornerRadius] beyond half the height makes a capsule. A [thick] pane, for a
 * card with text of its own, blurs what is behind it past reading.
 *
 * Bending needs Android 13; Android 12 has the blur alone. Before that, and
 * with no [backdrop], the pane is nearly opaque.
 */
@Composable
fun Modifier.glass(
    backdrop: GlassBackdrop?,
    cornerRadius: Dp = 1000.dp,
    thick: Boolean = false,
    /** What dims the backdrop between it and the glass. */
    scrim: Color = Color.Transparent,
): Modifier {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val tintAlpha = if (thick) ThickTint else 0.78f
    val style = if (dark) {
        GlassStyle(
            tint = lerp(colors.background, Color.White, 0.12f).copy(alpha = tintAlpha),
            rimSide = Color.White.copy(alpha = 0.10f),
            rimLevel = Color.White.copy(alpha = 0.26f),
            shadow = Color.Black.copy(alpha = 0.25f),
        )
    } else {
        GlassStyle(
            tint = lerp(colors.background, Color.White, 0.3f).copy(alpha = tintAlpha),
            rimSide = Color.Black.copy(alpha = 0.32f),
            rimLevel = Color.Black.copy(alpha = 0.10f),
            shadow = Color.Black.copy(alpha = 0.07f),
        )
    }
    val seeThrough = backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val pane = rememberGraphicsLayer()
    val lens = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Lens() else null }
    var position by remember { mutableStateOf(Offset.Zero) }
    val base = colors.background

    return this
        .onGloballyPositioned { position = it.positionOnScreen() }
        .drawWithCache {
            val radius = minOf(cornerRadius.toPx(), size.minDimension / 2)
            val outline = Path().apply {
                addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
            }
            val shadowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = style.shadow.toArgb()
                maskFilter = BlurMaskFilter(6.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
            if (seeThrough) {
                val blur = (if (thick) ThickBlurRadius else BlurRadius).toPx()
                pane.renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    lens!!.effect(size, radius, BendBand.toPx(), BendAmount.toPx(), 1.dp.toPx(), blur, style)
                } else {
                    RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP)
                }.asComposeRenderEffect()
            }
            onDrawBehind {
                // Outside the pane only, or it would show through it.
                clipPath(outline, ClipOp.Difference) {
                    drawIntoCanvas {
                        it.nativeCanvas.save()
                        it.nativeCanvas.translate(0f, 2.dp.toPx())
                        it.nativeCanvas.drawPath(outline.asAndroidPath(), shadowPaint)
                        it.nativeCanvas.restore()
                    }
                }
                if (seeThrough) {
                    val offset = backdrop!!.position - position
                    pane.record(size = IntSize(size.width.toInt(), size.height.toInt())) {
                        drawRect(base)
                        translate(offset.x, offset.y) { drawLayer(backdrop.layer) }
                        drawRect(scrim)
                    }
                }
                if (seeThrough && lens != null) {
                    drawLayer(pane)
                } else {
                    if (seeThrough) clipPath(outline) { drawLayer(pane) }
                    drawPath(outline, style.tint.copy(alpha = if (seeThrough) style.tint.alpha else 0.97f))
                    drawPath(outline, style.rimLevel, style = Stroke(1.dp.toPx()))
                }
            }
        }
}

/** The pane's shader: the bend, the tint and the hairline. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class Lens {
    private val shader = RuntimeShader(SOURCE)

    fun effect(
        size: Size, radius: Float, band: Float, bend: Float, rim: Float, blur: Float, style: GlassStyle,
    ): RenderEffect {
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("band", minOf(band, size.minDimension / 2))
        shader.setFloatUniform("bend", bend)
        shader.setFloatUniform("rim", rim)
        shader.setFloatUniform("tint", style.tint.red, style.tint.green, style.tint.blue, style.tint.alpha)
        shader.setFloatUniform("rimSide", style.rimSide.red, style.rimSide.green, style.rimSide.blue, style.rimSide.alpha)
        shader.setFloatUniform("rimLevel", style.rimLevel.red, style.rimLevel.green, style.rimLevel.blue, style.rimLevel.alpha)
        return RenderEffect.createChainEffect(
            RenderEffect.createRuntimeShaderEffect(shader, "content"),
            RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP),
        )
    }

    private companion object {
        const val SOURCE = """
            uniform shader content;
            uniform float2 size;
            uniform float radius;
            uniform float band;
            uniform float bend;
            uniform float rim;
            uniform float4 tint;
            uniform float4 rimSide;
            uniform float4 rimLevel;

            half4 main(float2 at) {
                float2 middle = size * 0.5;
                float2 p = at - middle;
                float2 q = abs(p) - middle + radius;
                // Below zero inside the pane.
                float distance = min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
                if (distance > 0.5) return half4(0.0);

                float2 out_ = q.x > 0.0 && q.y > 0.0 ? normalize(q)
                    : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
                out_ *= float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);

                // The rounded edge of the glass: it shows what lies further in,
                // more so toward the rim, where the picture turns over.
                float t = clamp(1.0 + distance / band, 0.0, 1.0);
                float shift = bend * (1.0 - sqrt(1.0 - t * t));
                float3 color = content.eval(clamp(at - out_ * shift, float2(0.5), size - 0.5)).rgb;

                color = mix(color, tint.rgb, tint.a);
                float4 line = mix(rimLevel, rimSide, out_.x * out_.x);
                color = mix(color, line.rgb, line.a * (1.0 - smoothstep(0.0, rim, -distance)));

                float cover = clamp(0.5 - distance, 0.0, 1.0);
                return half4(half3(color) * cover, cover);
            }
        """
    }
}
