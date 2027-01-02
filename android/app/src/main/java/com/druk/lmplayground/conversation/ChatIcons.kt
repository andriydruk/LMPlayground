package com.druk.lmplayground.conversation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Line icons for the chat chrome that Material Icons doesn't have, drawn as
 * 2dp strokes on the 24dp grid so they sit with the outlined set. The stroke
 * colour is replaced by the Icon's tint.
 */
internal object ChatIcons {

    /** The sidebar button: two lines, the lower one shorter. */
    val Menu: ImageVector by lazy {
        stroked("ChatMenu") {
            moveTo(4f, 9f)
            lineTo(20f, 9f)
            moveTo(4f, 15f)
            lineTo(14f, 15f)
        }
    }

    /** New chat: a pencil over an open rounded square. */
    val Compose: ImageVector by lazy {
        stroked("ChatCompose") {
            // The square, open at the top-right corner where the pencil sits.
            moveTo(11f, 4f)
            horizontalLineTo(7f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 4f, y1 = 7f)
            verticalLineTo(17f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 7f, y1 = 20f)
            horizontalLineTo(17f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 20f, y1 = 17f)
            verticalLineTo(13f)
            // The pencil.
            moveTo(17.6f, 3.4f)
            arcTo(2.1f, 2.1f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 20.6f, y1 = 6.4f)
            lineTo(12f, 15f)
            lineTo(8f, 16f)
            lineTo(9f, 12f)
            close()
        }
    }

    private fun stroked(name: String, block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        ).build()
}
