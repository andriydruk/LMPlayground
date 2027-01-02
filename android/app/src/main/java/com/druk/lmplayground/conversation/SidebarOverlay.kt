package com.druk.lmplayground.conversation

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.druk.lmplayground.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** The chat's blur when the sidebar is open. */
private val BlurRadius = 30.dp

/** How far the sidebar's rows travel as they come in. */
private val Slide = 44.dp

/** A quick start and a long settle. */
private val Settle = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * Whether the phone sidebar is open. Two parts move: the veil over the chat
 * (its blur and tint) and the sidebar's rows. Opening, the veil comes fast
 * and the rows settle after it; closing, the rows go first and the chat
 * clears more slowly.
 */
@Stable
class SidebarState(initiallyOpen: Boolean = false) {
    internal val veil = Animatable(if (initiallyOpen) 1f else 0f)
    internal val reveal = Animatable(if (initiallyOpen) 1f else 0f)

    /** Whether it is open or on its way there. */
    var isOpen by mutableStateOf(initiallyOpen)
        private set

    /** On its way out: its rows are gone before the veil is. */
    internal var isClosing by mutableStateOf(false)
        private set

    /** 0 closed … 1 open: the furthest either part is in. */
    val progress: Float get() = maxOf(veil.value, reveal.value)

    suspend fun open() = coroutineScope {
        isOpen = true
        isClosing = false
        launch { veil.animateTo(1f, tween(150, easing = LinearOutSlowInEasing)) }
        reveal.animateTo(1f, tween(350, easing = Settle))
    }

    suspend fun close() = coroutineScope {
        isOpen = false
        isClosing = true
        launch { reveal.animateTo(0f, tween(100, easing = LinearOutSlowInEasing)) }
        veil.animateTo(0f, tween(300, easing = CubicBezierEasing(0.3f, 0f, 0.2f, 1f)))
    }

    /** Both parts follow the finger. */
    internal suspend fun snapTo(value: Float) {
        isClosing = false
        veil.snapTo(value)
        reveal.snapTo(value)
    }

    companion object {
        /** Keeps it open as the activity is made again. */
        val Saver = Saver<SidebarState, Boolean>(save = { it.isOpen }, restore = { SidebarState(it) })
    }
}

/**
 * The phone sidebar, over a chat that stays where it is.
 * As it opens the whole chat blurs and goes dark under a tint, a raised grey
 * where the rows are deepening to the background on the far side,
 * and the rows fade in with a short slide. A tap on the chat or a drag back
 * closes it; a drag toward the right opens it. Below Android 12, which has
 * no blur, the tint is drawn nearly opaque instead.
 */
@Composable
fun SidebarOverlay(
    state: SidebarState,
    modifier: Modifier = Modifier,
    /** How far a drag travels between closed and open. */
    dragDistance: Dp = 300.dp,
    sidebar: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val widthPx = with(density) { dragDistance.toPx() }
    val slidePx = with(density) { Slide.toPx() }
    // Toward the open side is positive.
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val direction = if (mirrored) -1f else 1f
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    // Where the finger is; the state follows a moment later.
    val dragged = remember { mutableFloatStateOf(0f) }
    val start = remember { mutableFloatStateOf(0f) }
    val following = remember { mutableStateOf<Job?>(null) }
    val dragState = rememberDraggableState { delta ->
        dragged.floatValue = (dragged.floatValue + direction * delta / widthPx).coerceIn(0f, 1f)
        following.value?.cancel()
        following.value = scope.launch { state.snapTo(dragged.floatValue) }
    }
    val settle: suspend CoroutineScope.(Float) -> Unit = { velocity ->
        // A late step of a quick flick must not cut the animation short.
        following.value?.cancelAndJoin()
        // In sidebar widths per second.
        val speed = direction * velocity / widthPx
        // A short way is enough to go on: a flick can end within the
        // sidebar's first frame, too soon to have a speed.
        val enough = if (start.floatValue < 0.5f) 0.15f else 0.85f
        if (speed > 1.5f || (speed > -1.5f && dragged.floatValue > enough)) state.open() else state.close()
    }

    val visible by remember(state) { derivedStateOf { state.progress > 0f } }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(visible) { if (visible) focusManager.clearFocus() }
    BackHandler(enabled = visible) { scope.launch { state.close() } }

    val colors = MaterialTheme.colorScheme
    val veilBrush = remember(colors.surfaceContainer, colors.background, canBlur, mirrored) {
        val strong = if (canBlur) 0.92f else 0.98f
        val stops = listOf(
            0f to colors.surfaceContainer.copy(alpha = strong),
            0.45f to colors.surfaceContainer.copy(alpha = strong - 0.06f),
            1f to colors.background.copy(alpha = if (canBlur) 0.7f else 0.96f),
        )
        // The rows' side is the right one in a right-to-left language.
        val placed = if (mirrored) stops.map { (at, color) -> 1f - at to color }.reversed() else stops
        Brush.horizontalGradient(*placed.toTypedArray())
    }

    Box(
        modifier
            .fillMaxSize()
            // From anywhere: the edge itself belongs to the system's Back.
            .draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                onDragStarted = {
                    start.floatValue = state.progress
                    dragged.floatValue = state.progress
                },
                onDragStopped = settle,
            )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                // Under the sidebar, out of reach of TalkBack and the keyboard.
                .then(if (state.isOpen) Modifier.clearAndSetSemantics {} else Modifier)
                .focusProperties { onEnter = { if (state.isOpen) cancelFocusChange() } }
                .focusGroup()
                // Read while drawing, so a step of the drag redraws the chat
                // and composes nothing.
                .graphicsLayer {
                    val radius = BlurRadius.toPx() * state.veil.value
                    val blurred = canBlur && radius > 0f
                    renderEffect = if (blurred) BlurEffect(radius, radius, TileMode.Clamp) else null
                    clip = blurred
                }
        ) { content() }

        if (visible) {
            val title = stringResource(R.string.conversations)
            // Around the sidebar, which spans the screen: it takes the taps
            // its rows and buttons don't.
            Box(
                Modifier
                    .fillMaxSize()
                    .semantics {
                        paneTitle = title
                        dismiss {
                            scope.launch { state.close() }
                            true
                        }
                    }
                    .pointerInput(Unit) { detectTapGestures { scope.launch { state.close() } } }
            ) {
                // The tint.
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = state.veil.value }
                        .background(veilBrush)
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val reveal = state.reveal.value
                            alpha = reveal
                            translationX = -direction * slidePx * (1f - reveal)
                        }
                ) {
                    sidebar()
                }
                // The rows fade out first; a tap must not find one that's gone.
                if (state.isClosing) {
                    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures {} })
                }
            }
        }
    }
}
