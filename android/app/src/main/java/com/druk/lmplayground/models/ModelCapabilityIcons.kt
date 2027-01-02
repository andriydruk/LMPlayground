package com.druk.lmplayground.models

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.druk.lmplayground.R

/** What a model can do beyond chat: its badges, and the model list's filters. */
enum class ModelCapability(val icon: ImageVector, @param:StringRes val label: Int) {
    VISION(Icons.Outlined.Image, R.string.cd_supports_vision),
    TOOLS(Icons.Outlined.Build, R.string.cd_supports_tools),
    THINKING(Icons.Outlined.Lightbulb, R.string.cd_supports_thinking),
}

/** The badges the model's row shows; see [ModelCapabilityIcons] for [vision]. */
fun ModelInfo.capabilities(vision: Boolean = isVision): Set<ModelCapability> = buildSet {
    if (vision) add(ModelCapability.VISION)
    if (supportsTools) add(ModelCapability.TOOLS)
    if (supportsThinking) add(ModelCapability.THINKING)
}

/**
 * Trailing capability icons for a model row: an image glyph for vision (image
 * input), a hammer for tool calling and a lightbulb for thinking. Renders
 * nothing when the model has none. The tool/thinking flags come from
 * [ModelInfo] — static catalog values corrected by real, template-detected
 * capabilities once a model has been loaded (see [resolveCapabilities]). The
 * [vision] flag is passed explicitly so callers can reflect whether the image
 * module is actually present (e.g. hide it when the mmproj is missing).
 */
@Composable
fun ModelCapabilityIcons(
    model: ModelInfo,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconSize: Dp = 18.dp,
    vision: Boolean = model.isVision,
) {
    val capabilities = model.capabilities(vision)
    if (capabilities.isEmpty()) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        capabilities.forEach { capability ->
            Icon(
                imageVector = capability.icon,
                contentDescription = stringResource(capability.label),
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
