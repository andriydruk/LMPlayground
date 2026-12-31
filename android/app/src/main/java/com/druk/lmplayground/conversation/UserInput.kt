package com.druk.lmplayground.conversation

import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import coil.compose.AsyncImage
import com.druk.lmplayground.R
import com.druk.lmplayground.dictation.DictationState
import com.druk.lmplayground.theme.GlassBackdrop
import com.druk.lmplayground.theme.glass
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class UserInputStatus {
    IDLE,
    NOT_LOADED,
    GENERATING
}

@Preview
@Composable
fun UserInputPreview() {
    UserInput(onMessageSent = {})
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UserInput(
    /**
     * Tablet landscape, beside the permanent sidebar: tighter padding around
     * the field, since vertical space is the constrained dimension there.
     */
    integrateWithSurface: Boolean = false,
    modifier: Modifier = Modifier,
    /**
     * When supplied, the dock blurs the chat scrolling behind it: strongly at
     * the bottom edge, easing off toward the top, so the chat dissolves into
     * it. The blur spans the full dock, including the area behind the
     * navigation bar and keyboard, since their padding lives on the content.
     */
    hazeState: HazeState? = null,
    /** The chat, seen through the field. */
    backdrop: GlassBackdrop? = null,
    status: UserInputStatus = UserInputStatus.IDLE,
    focusRequester: FocusRequester = remember { FocusRequester() },
    supportsThinking: Boolean = false,
    thinkingEnabled: Boolean = true,
    onThinkingToggle: () -> Unit = {},
    supportsVision: Boolean = false,
    cameraAvailable: Boolean = false,
    attachedImageUri: Uri? = null,
    onAttachImage: () -> Unit = {},
    onTakePhoto: () -> Unit = {},
    onAttachDocument: () -> Unit = {},
    onClearImage: () -> Unit = {},
    onSwipeUp: () -> Unit = {},
    onMessageSent: (String) -> Unit,
    onCancelClicked: () -> Unit = {},
    resetScroll: () -> Unit = {},
    dictationState: DictationState = DictationState.Idle,
    /** 0..1 while the dictation model downloads, negative if queued, null if not. */
    dictationDownloadProgress: Float? = null,
    /** Whether the dictation toggle is on. */
    micOn: Boolean = false,
    /** True once the microphone is actually delivering audio. */
    micRecording: StateFlow<Boolean> = IdleMicRecording,
    /** Loudness 0..1 while recording, for the mic button's ring. */
    micLevel: StateFlow<Float> = IdleMicLevel,
    onMicClick: () -> Unit = {},
    /**
     * The user edited or sent the text while dictation was still writing into
     * it. The caller must stop dictation and deliver nothing more.
     */
    onDictationAbandoned: () -> Unit = {},
    /**
     * A finished transcript waiting to be inserted at the cursor. The composer
     * owns the text field, so the caller hands the text over and is told when
     * it landed via [onTranscriptConsumed].
     */
    pendingTranscript: String? = null,
    onTranscriptConsumed: () -> Unit = {},
    /** The loaded (or loading) model's name; null when none is. */
    modelName: String? = null,
    /** Its load progress; null once it is ready. */
    modelStatus: String? = null,
    /** 0..1 while a model loads, drawn around the field; 0 when none does. */
    loadingProgress: Float = 0f,
    /** Opens the model picker. */
    onModelClick: () -> Unit = {},
) {

    var textState by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }

    // Text the composer held before dictation began. Recognized words are
    // written on top of it as they arrive, so re-writing never compounds.
    // Null whenever dictation is not writing into the field.
    var dictationBase by remember { mutableStateOf<TextFieldValue?>(null) }

    LaunchedEffect(dictationState) {
        val listening = dictationState as? DictationState.Listening ?: return@LaunchedEffect
        val base = dictationBase ?: textState.also { dictationBase = it }
        textState = base.insertAtCursor(listening.text)
    }

    LaunchedEffect(pendingTranscript) {
        val transcript = pendingTranscript ?: return@LaunchedEffect
        // Terminal event: the final text replaces whatever was written live,
        // and an empty one (nothing heard) restores the base.
        textState = (dictationBase ?: textState).insertAtCursor(transcript)
        dictationBase = null
        onTranscriptConsumed()
    }

    // The field is the user's again the moment they change it: dictation
    // stops rather than rewriting their edit with a late tail of the phrase.
    fun releaseFromDictation() {
        if (dictationBase == null) return
        dictationBase = null
        onDictationAbandoned()
    }

    // Used to decide if the keyboard should be shown
    var textFieldFocusState by remember { mutableStateOf(false) }

    var dragAccumulator by remember { mutableStateOf(0f) }
    val swipeThreshold = -150f // negative = upward
    val draggableState = rememberDraggableState { delta ->
        dragAccumulator += delta
    }

    val frosted = hazeState != null
    Surface(
        // Frosted: paint nothing of our own and let the progressive blur show
        // the chat behind the dock. Otherwise the chat's own background.
        modifier = if (frosted) {
            Modifier.fillMaxWidth().progressiveFrost(
                hazeState = hazeState!!,
                edge = FrostEdge.Bottom,
                background = MaterialTheme.colorScheme.background,
            )
        } else {
            Modifier
        },
        color = if (frosted) Color.Transparent else MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = modifier.draggable(
                state = draggableState,
                orientation = Orientation.Vertical,
                onDragStarted = { dragAccumulator = 0f },
                onDragStopped = {
                    if (dragAccumulator < swipeThreshold) {
                        onSwipeUp()
                    }
                    dragAccumulator = 0f
                }
            )
        ) {
            // Room above the field for the blur to fade in.
            if (frosted) Spacer(Modifier.height(20.dp))
            Composer(
                status = status,
                focusRequester = focusRequester,
                supportsThinking = supportsThinking,
                thinkingEnabled = thinkingEnabled,
                onThinkingToggle = onThinkingToggle,
                supportsVision = supportsVision,
                cameraAvailable = cameraAvailable,
                attachedImageUri = attachedImageUri,
                onAttachImage = onAttachImage,
                onTakePhoto = onTakePhoto,
                onAttachDocument = onAttachDocument,
                onClearImage = onClearImage,
                micOn = micOn,
                micRecording = micRecording,
                micLevel = micLevel,
                onMicClick = onMicClick,
                dictationDownloadProgress = dictationDownloadProgress,
                textFieldValue = textState,
                onTextChanged = {
                    // Selection-only changes (moving the caret) keep
                    // dictation going; any change to the text ends it.
                    if (it.text != textState.text) releaseFromDictation()
                    textState = it
                },
                keyboardShown = textFieldFocusState,
                onTextFieldFocused = { focused ->
                    if (focused) {
                        resetScroll()
                    }
                    textFieldFocusState = focused
                },
                sendMessageEnabled = textState.text.isNotBlank(),
                onMessageSent = {
                    releaseFromDictation()
                    onMessageSent(textState.text)
                    // Reset text field and close keyboard
                    textState = TextFieldValue()
                    // Move scroll to bottom
                    resetScroll()
                },
                onCancelClicked = onCancelClicked,
                // Tablet landscape: less padding around the field, since
                // vertical space is the constrained dimension there.
                compact = integrateWithSurface,
                modelName = modelName,
                modelStatus = modelStatus,
                loadingProgress = loadingProgress,
                backdrop = backdrop,
                onModelClick = onModelClick,
            )
        }
    }
}

/**
 * Splice [text] in at the caret, replacing any selection, and leave the caret
 * after the inserted text. Spacing is normalized so dictating twice in a row
 * doesn't run words together.
 */
private fun TextFieldValue.insertAtCursor(text: String): TextFieldValue {
    if (text.isEmpty()) return this
    val start = selection.min.coerceIn(0, this.text.length)
    val end = selection.max.coerceIn(0, this.text.length)
    val before = this.text.substring(0, start)
    val after = this.text.substring(end)
    val separator = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
    val inserted = separator + text
    return TextFieldValue(
        text = before + inserted + after,
        selection = TextRange(start + inserted.length),
    )
}

@OptIn(ExperimentalLayoutApi::class)
fun Modifier.clearFocusOnKeyboardDismiss(): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    var keyboardAppearedSinceLastFocused by remember { mutableStateOf(false) }
    if (isFocused) {
        // Where the keyboard is heading, not where it is: the field folds as the
        // keyboard slides away rather than after it.
        val imeIsVisible = WindowInsets.imeAnimationTarget.getBottom(LocalDensity.current) > 0
        val focusManager = LocalFocusManager.current
        LaunchedEffect(imeIsVisible) {
            if (imeIsVisible) {
                keyboardAppearedSinceLastFocused = true
            } else if (keyboardAppearedSinceLastFocused) {
                focusManager.clearFocus()
            }
        }
    }
    onFocusEvent {
        if (isFocused != it.isFocused) {
            isFocused = it.isFocused
            if (isFocused) {
                keyboardAppearedSinceLastFocused = false
            }
        }
    }
}

val KeyboardShownKey = SemanticsPropertyKey<Boolean>("KeyboardShownKey")
var SemanticsPropertyReceiver.keyboardShownProperty by KeyboardShownKey

/** The level of a mic that is not recording, for callers that have none. */
private val IdleMicLevel: StateFlow<Float> = MutableStateFlow(0f)
private val IdleMicRecording: StateFlow<Boolean> = MutableStateFlow(false)

/**
 * The message field: one rounded field that sits on a single
 * line at rest (attach, the hint, the mic) and, once focused or holding
 * something, grows into the text on top with the controls in a row under it
 * (attach and the thinking chip on the left; mic and send on the right).
 *
 * The text field keeps its place in the composition across both shapes, so
 * the switch never takes its focus away.
 */
@Composable
private fun Composer(
    status: UserInputStatus,
    focusRequester: FocusRequester,
    supportsThinking: Boolean,
    thinkingEnabled: Boolean,
    onThinkingToggle: () -> Unit,
    supportsVision: Boolean,
    cameraAvailable: Boolean,
    attachedImageUri: Uri?,
    onAttachImage: () -> Unit,
    onTakePhoto: () -> Unit,
    onAttachDocument: () -> Unit,
    onClearImage: () -> Unit,
    micOn: Boolean,
    micRecording: StateFlow<Boolean>,
    micLevel: StateFlow<Float>,
    onMicClick: () -> Unit,
    dictationDownloadProgress: Float?,
    textFieldValue: TextFieldValue,
    onTextChanged: (TextFieldValue) -> Unit,
    keyboardShown: Boolean,
    onTextFieldFocused: (Boolean) -> Unit,
    sendMessageEnabled: Boolean,
    onMessageSent: () -> Unit,
    onCancelClicked: () -> Unit,
    compact: Boolean,
    modelName: String?,
    modelStatus: String?,
    loadingProgress: Float,
    backdrop: GlassBackdrop?,
    onModelClick: () -> Unit,
) {
    val a11ylabel = stringResource(id = R.string.textfield_desc)
    val generating = status == UserInputStatus.GENERATING
    // Attach and the mic wait for a model. Any model takes documents; the
    // photo entries in the attach menu are only for vision models.
    val hasModel = status != UserInputStatus.NOT_LOADED
    val expanded = keyboardShown || textFieldValue.text.isNotEmpty() || attachedImageUri != null

    val attach: @Composable () -> Unit = {
        AttachButton(
            enabled = hasModel && !generating,
            supportsVision = supportsVision,
            cameraAvailable = cameraAvailable,
            onAttachImage = onAttachImage,
            onTakePhoto = onTakePhoto,
            onAttachDocument = onAttachDocument,
        )
    }
    val mic: @Composable () -> Unit = {
        // A toggle: tap to start, tap to stop. While on it can always be
        // stopped, even if the model goes away.
        MicButton(
            micOn = micOn,
            enabled = (hasModel || micOn) && !generating,
            downloadProgress = dictationDownloadProgress,
            recording = micRecording,
            level = micLevel,
            onClick = onMicClick,
        )
    }

    val cornerRadius = if (expanded) 24.dp else 28.dp
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 8.dp)
            .loadingGlow(loadingProgress, cornerRadius)
            .glass(backdrop, cornerRadius),
        shape = RoundedCornerShape(cornerRadius),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(modifier = Modifier.animateContentSize()) {
            if (attachedImageUri != null) {
                AttachedImagePreview(uri = attachedImageUri, onClear = onClearImage)
            }
            Row(
                modifier = Modifier.heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!expanded) attach()
                Box(modifier = Modifier.weight(1f)) {
                    val fieldPadding = PaddingValues(
                        start = if (expanded) 16.dp else 0.dp,
                        end = if (expanded) 16.dp else 4.dp,
                        top = 12.dp,
                        bottom = if (expanded) 4.dp else 12.dp,
                    )
                    val showsModel = !expanded && status == UserInputStatus.NOT_LOADED
                    // Padded as one: the text, the caret and the hint.
                    Box(modifier = Modifier.fillMaxWidth().padding(fieldPadding)) {
                        UserInputTextField(
                            focusRequester = focusRequester,
                            textFieldValue = textFieldValue,
                            onTextChanged = onTextChanged,
                            onTextFieldFocused = onTextFieldFocused,
                            // The hint gives way to the model's text.
                            showsHint = !showsModel,
                            // Covered by the model's button, which speaks for both.
                            modifier = if (showsModel) Modifier.clearAndSetSemantics {} else Modifier.semantics {
                                contentDescription = a11ylabel
                                keyboardShownProperty = keyboardShown
                            }
                        )
                    }
                    if (showsModel) {
                        // Nothing to send to yet: the field offers the
                        // picker, or shows the model loading. All of the
                        // field takes the tap, not just the text.
                        ModelStatusText(
                            modelName = modelName,
                            modelStatus = modelStatus,
                            onClick = onModelClick,
                            contentPadding = fieldPadding,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }
                if (!expanded) {
                    if (modelName != null && status != UserInputStatus.NOT_LOADED) {
                        ModelChip(
                            name = modelName,
                            status = modelStatus,
                            enabled = !generating,
                            onClick = onModelClick,
                            modifier = Modifier.widthIn(max = 170.dp),
                        )
                    }
                    mic()
                    if (generating) {
                        StopButton(onClick = onCancelClicked)
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Spacer(Modifier.width(4.dp))
                    }
                }
            }
            if (expanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    attach()
                    // The model's name gives way first, so mic and send
                    // always fit.
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ModelChip(
                            name = modelName ?: stringResource(R.string.select_model),
                            status = if (modelName != null) modelStatus else null,
                            enabled = !generating,
                            onClick = onModelClick,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (supportsThinking) {
                            ThinkingChip(
                                enabled = thinkingEnabled,
                                clickable = !generating,
                                onClick = onThinkingToggle,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                    mic()
                    if (generating) {
                        StopButton(onClick = onCancelClicked)
                    } else if (sendMessageEnabled && status == UserInputStatus.IDLE) {
                        SendButton(onClick = onMessageSent)
                    }
                }
            }
        }
    }
}

/**
 * The + button. Vision models get a menu (camera, photos, document) that
 * opens above it; text-only models go straight to the document picker.
 */
@Composable
private fun AttachButton(
    enabled: Boolean,
    supportsVision: Boolean,
    cameraAvailable: Boolean,
    onAttachImage: () -> Unit,
    onTakePhoto: () -> Unit,
    onAttachDocument: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    Box {
        IconButton(
            onClick = { if (supportsVision) menuExpanded = true else onAttachDocument() },
            enabled = enabled,
            modifier = Modifier.padding(start = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.attach),
            )
        }
        if (menuExpanded) {
            // Material3 DropdownMenu's `offset` is ignored for the
            // upward-opening case, so we drive a Popup with an explicit
            // position: the menu's bottom sits a fixed gap above the button.
            val gapPx = with(density) { 16.dp.roundToPx() }
            val positionProvider = remember(gapPx) {
                object : PopupPositionProvider {
                    override fun calculatePosition(
                        anchorBounds: IntRect,
                        windowSize: IntSize,
                        layoutDirection: LayoutDirection,
                        popupContentSize: IntSize
                    ): IntOffset {
                        val x = anchorBounds.left
                            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
                        val y = (anchorBounds.top - gapPx - popupContentSize.height)
                            .coerceAtLeast(0)
                        return IntOffset(x, y)
                    }
                }
            }
            Popup(
                popupPositionProvider = positionProvider,
                onDismissRequest = { menuExpanded = false },
                properties = PopupProperties(focusable = true)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shadowElevation = 6.dp
                ) {
                    Column(modifier = Modifier.width(IntrinsicSize.Max).padding(vertical = 8.dp)) {
                        if (cameraAvailable) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.take_photo)) },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Outlined.PhotoCamera, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onTakePhoto()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.choose_from_library)) },
                            leadingIcon = {
                                Icon(imageVector = Icons.Outlined.Image, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onAttachImage()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.attach_document)) },
                            leadingIcon = {
                                Icon(imageVector = Icons.Outlined.Description, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onAttachDocument()
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * The model in the field's controls: its name and,
 * lighter, its load progress; a tap opens the picker.
 */
@Composable
private fun ModelChip(
    name: String,
    status: String?,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 8.dp)
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!status.isNullOrBlank()) {
            // The progress gives way before the name.
            Text(
                text = " $status",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/**
 * The resting field's text while no model is ready: the one loading and how
 * far, or an offer to choose one. A tap opens the picker.
 */
@Composable
private fun ModelStatusText(
    modelName: String?,
    modelStatus: String?,
    onClick: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Box(
        // No press highlight: it would be a box inside the rounded field.
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (modelName != null) {
                    listOfNotNull(modelName, modelStatus).joinToString("  ")
                } else {
                    stringResource(R.string.select_model)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (modelName == null) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 2.dp).size(20.dp),
                )
            }
        }
    }
}

/**
 * The thinking switch as a pill beside the + button: tinted while on, an
 * outline while off.
 */
@Composable
private fun ThinkingChip(
    enabled: Boolean,
    clickable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val content = if (enabled) colors.primary else colors.onSurfaceVariant
    val stateLabel = stringResource(if (enabled) R.string.thinking_on else R.string.thinking_off)
    Surface(
        onClick = onClick,
        enabled = clickable,
        shape = CircleShape,
        color = if (enabled) colors.primary.copy(alpha = 0.12f) else Color.Transparent,
        border = if (enabled) null else BorderStroke(1.dp, colors.outlineVariant),
        contentColor = content,
        modifier = modifier
            .heightIn(min = 34.dp)
            .semantics {
                contentDescription = stateLabel
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = 12.dp)
        ) {
            Icon(
                imageVector = if (enabled) Icons.Filled.Lightbulb else Icons.Outlined.Lightbulb,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.thinking),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** Send: a white arrow on a blue circle. */
@Composable
private fun SendButton(onClick: () -> Unit) {
    FilledCircleButton(
        onClick = onClick,
        enabled = true,
        container = ActionBlue,
        content = Color.White,
        icon = Icons.Filled.ArrowUpward,
        contentDescription = stringResource(R.string.send),
    )
}

/** Stop the reply: a square on a filled circle. */
@Composable
private fun StopButton(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FilledCircleButton(
        onClick = onClick,
        enabled = true,
        container = colors.onSurface,
        content = colors.surface,
        icon = Icons.Filled.Stop,
        contentDescription = stringResource(R.string.stop),
        iconSize = 18.dp,
    )
}

@Composable
private fun FilledCircleButton(
    onClick: () -> Unit,
    enabled: Boolean,
    container: Color,
    content: Color,
    icon: ImageVector,
    contentDescription: String,
    iconSize: Dp = 22.dp,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(container),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * The staged image, until the message is sent: a rounded thumbnail with a
 * remove button over its top-right corner.
 */
@Composable
private fun AttachedImagePreview(uri: Uri, onClear: () -> Unit) {
    Box(modifier = Modifier.padding(start = 12.dp, top = 10.dp)) {
        AsyncImage(
            model = uri,
            contentDescription = stringResource(R.string.attached_image),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                // inset from the Box top/end so the button can overlap the corner
                .padding(top = 6.dp, end = 6.dp)
                .size(72.dp)
                .clip(RoundedCornerShape(14.dp))
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(24.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.inverseSurface)
                .clickable(onClick = onClear),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.remove_image),
                tint = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun BoxScope.UserInputTextField(
    focusRequester: FocusRequester,
    textFieldValue: TextFieldValue,
    onTextChanged: (TextFieldValue) -> Unit,
    onTextFieldFocused: (Boolean) -> Unit,
    showsHint: Boolean,
    modifier: Modifier = Modifier
) {
    var lastFocusState by remember { mutableStateOf(false) }
    val textStyle = MaterialTheme.typography.bodyLarge
    BasicTextField(
        value = textFieldValue,
        onValueChange = { onTextChanged(it) },
        modifier = modifier
            .align(Alignment.CenterStart)
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .clearFocusOnKeyboardDismiss()
            .onFocusChanged { state ->
                if (lastFocusState != state.isFocused) {
                    onTextFieldFocused(state.isFocused)
                }
                lastFocusState = state.isFocused
            },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.None
        ),
        maxLines = 8,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
        textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface)
    )

    if (showsHint && textFieldValue.text.isEmpty()) {
        Text(
            modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth(),
            text = stringResource(R.string.textfield_hint),
            style = textStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
