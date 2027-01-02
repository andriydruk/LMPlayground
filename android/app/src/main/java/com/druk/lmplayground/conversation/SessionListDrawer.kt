package com.druk.lmplayground.conversation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.druk.lmplayground.R
import com.druk.lmplayground.theme.glass
import com.druk.lmplayground.data.ChatSessionEntity

/** The main action's colour: the sidebar's New button, and Send. */
internal val ActionBlue = Color(0xFF1A8CFF)

/**
 * The phone sidebar's content, for [SidebarOverlay], which draws the blur
 * behind it: models on top, the chats under them, and New and Settings
 * floating at the bottom.
 */
@Composable
fun SessionListDrawer(
    sessions: List<ChatSessionEntity>,
    currentSessionId: String?,
    onSessionSelected: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onRenameSession: (String, String) -> Unit,
    onPinSession: (String, Boolean) -> Unit,
    onSettingsClicked: () -> Unit,
    onNewChat: () -> Unit = {},
    onModelsClicked: () -> Unit = {},
) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))) {
            SessionListContent(
                sessions = sessions,
                currentSessionId = currentSessionId,
                onSessionSelected = onSessionSelected,
                onDeleteSession = onDeleteSession,
                onRenameSession = onRenameSession,
                onPinSession = onPinSession,
                onSettingsClicked = onSettingsClicked,
                onNewChat = onNewChat,
                onModelsClicked = onModelsClicked,
                listWidth = 300.dp,
            )
        }
    }
}

/**
 * The tablet sidebar, always shown beside the chat: the same content on a
 * panel one tonal step off the chat background.
 */
@Composable
fun PermanentSessionList(
    sessions: List<ChatSessionEntity>,
    currentSessionId: String?,
    onSessionSelected: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onRenameSession: (String, String) -> Unit,
    onPinSession: (String, Boolean) -> Unit,
    onSettingsClicked: () -> Unit,
    onNewChat: () -> Unit = {},
    onModelsClicked: () -> Unit = {},
    width: Dp = 320.dp
) {
    PermanentDrawerSheet(
        modifier = Modifier.width(width),
        drawerShape = RectangleShape,
        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        drawerTonalElevation = 0.dp,
    ) {
        SessionListContent(
            sessions = sessions,
            currentSessionId = currentSessionId,
            onSessionSelected = onSessionSelected,
            onDeleteSession = onDeleteSession,
            onRenameSession = onRenameSession,
            onPinSession = onPinSession,
            onSettingsClicked = onSettingsClicked,
            onNewChat = onNewChat,
            onModelsClicked = onModelsClicked,
            highlightsCurrent = true,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionListContent(
    sessions: List<ChatSessionEntity>,
    currentSessionId: String?,
    onSessionSelected: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onRenameSession: (String, String) -> Unit,
    onPinSession: (String, Boolean) -> Unit,
    onSettingsClicked: () -> Unit,
    onNewChat: () -> Unit,
    onModelsClicked: () -> Unit,
    // The rows' width; the buttons at the bottom span the whole sidebar.
    listWidth: Dp = Dp.Unspecified,
    // Beside the chat it shows which one is open.
    highlightsCurrent: Boolean = false,
) {
    // A phone on its side: the list has little height and the buttons little
    // width, so New is its icon alone.
    val iconOnly = LocalConfiguration.current.screenHeightDp < 480
    var contextMenuSessionId by remember { mutableStateOf<String?>(null) }
    var renameDialogSession by remember { mutableStateOf<ChatSessionEntity?>(null) }
    val listState = rememberLazyListState()

    // A new chat (sent, or branched) is inserted at the top, but the list
    // keeps its first visible row anchored by key, so the new row lands just
    // above the viewport. Bring the current chat into view when it changes
    // or the list's head does.
    LaunchedEffect(currentSessionId, sessions.firstOrNull()?.id) {
        val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == currentSessionId }?.index
            ?: run {
                // Not drawn: count the rows above it (Models, the headings).
                val pinned = sessions.filter { it.pinned }
                val others = sessions.filterNot { it.pinned }
                val inPinned = pinned.indexOfFirst { it.id == currentSessionId }
                val inOthers = others.indexOfFirst { it.id == currentSessionId }
                when {
                    inPinned >= 0 -> 2 + inPinned
                    inOthers >= 0 -> 1 + (if (pinned.isEmpty()) 0 else pinned.size + 1) + 1 + inOthers
                    else -> return@LaunchedEffect
                }
            }
        val layout = listState.layoutInfo
        val row = layout.visibleItemsInfo.firstOrNull { it.index == item }
        val fullyVisible = row != null &&
            row.offset >= layout.viewportStartOffset &&
            row.offset + row.size <= layout.viewportEndOffset
        if (!fullyVisible) listState.animateScrollToItem(item)
    }

    Box(modifier = Modifier.fillMaxHeight()) {
        LazyColumn(
            state = listState,
            // Clear of the floating buttons at the bottom.
            contentPadding = PaddingValues(top = 24.dp, bottom = 88.dp),
            // .imePadding() so the list shrinks when the soft keyboard
            // opens — otherwise its bottom items are unreachable.
            modifier = Modifier
                .fillMaxHeight()
                .then(if (listWidth != Dp.Unspecified) Modifier.width(listWidth) else Modifier.fillMaxWidth())
                .imePadding()
                // The last rows fade out as they pass under the buttons.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val fade = 96.dp.toPx()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Black,
                            1f to Color.Transparent,
                            startY = size.height - fade,
                            endY = size.height,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                }
        ) {
            item(key = "models") {
                SidebarAction(
                    icon = Icons.Outlined.GridView,
                    label = stringResource(R.string.models),
                    onClick = onModelsClicked,
                )
            }
            val pinned = sessions.filter { it.pinned }
            val others = sessions.filterNot { it.pinned }
            if (pinned.isNotEmpty()) {
                item(key = "pinnedHeader") { SectionHeader(stringResource(R.string.pinned_label)) }
                items(pinned, key = { it.id }) { session ->
                    SessionRow(
                        session = session,
                        isCurrent = session.id == currentSessionId,
                        highlighted = highlightsCurrent && session.id == currentSessionId,
                        menuOpen = contextMenuSessionId == session.id,
                        onClick = { onSessionSelected(session.id) },
                        onLongClick = { contextMenuSessionId = session.id },
                        onDismissMenu = { contextMenuSessionId = null },
                        onPin = { onPinSession(session.id, !session.pinned) },
                        onRename = { renameDialogSession = session },
                        onDelete = { onDeleteSession(session.id) },
                    )
                }
            }
            if (others.isNotEmpty()) {
                item(key = "chatsHeader") { SectionHeader(stringResource(R.string.conversations)) }
                items(others, key = { it.id }) { session ->
                    SessionRow(
                        session = session,
                        isCurrent = session.id == currentSessionId,
                        highlighted = highlightsCurrent && session.id == currentSessionId,
                        menuOpen = contextMenuSessionId == session.id,
                        onClick = { onSessionSelected(session.id) },
                        onLongClick = { contextMenuSessionId = session.id },
                        onDismissMenu = { contextMenuSessionId = null },
                        onPin = { onPinSession(session.id, !session.pinned) },
                        onRename = { renameDialogSession = session },
                        onDelete = { onDeleteSession(session.id) },
                    )
                }
            }
        }

        // New and Settings float over the bottom of the list.
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                // Gives way to Settings when its name is long.
                modifier = Modifier.weight(1f, fill = false),
                onClick = onNewChat,
                shape = CircleShape,
                color = ActionBlue,
                contentColor = Color.White,
                shadowElevation = 4.dp,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .height(52.dp)
                        .padding(start = if (iconOnly) 15.dp else 18.dp, end = if (iconOnly) 15.dp else 22.dp)
                ) {
                    Icon(
                        imageVector = ChatIcons.Compose,
                        contentDescription = if (iconOnly) stringResource(R.string.new_conversation) else null,
                        modifier = Modifier.size(22.dp)
                    )
                    if (!iconOnly) {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.new_conversation),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Surface(
                onClick = onSettingsClicked,
                shape = CircleShape,
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.glass(backdrop = null),
            ) {
                Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.settings),
                    )
                }
            }
        }
    }

    renameDialogSession?.let { session ->
        var text by remember(session.id) { mutableStateOf(session.title) }
        AlertDialog(
            onDismissRequest = { renameDialogSession = null },
            title = { Text(stringResource(R.string.rename_conversation)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameSession(session.id, text.trim())
                        renameDialogSession = null
                    },
                    enabled = text.isNotBlank()
                ) {
                    Text(stringResource(R.string.rename))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameDialogSession = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

/** A small heading over a group of chats. */
@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 24.dp, top = 24.dp, bottom = 6.dp)
    )
}

/** One chat: its title on a line; a long press opens its menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionRow(
    session: ChatSessionEntity,
    isCurrent: Boolean,
    highlighted: Boolean,
    menuOpen: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDismissMenu: () -> Unit,
    onPin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    Box {
        Text(
            text = session.title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(CircleShape)
                .background(if (highlighted) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                .semantics { if (isCurrent) selected = true }
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .heightIn(min = 48.dp)
                .wrapContentHeight(Alignment.CenterVertically)
                .padding(horizontal = 12.dp)
        )
        SessionMenu(
            expanded = menuOpen,
            pinned = session.pinned,
            onDismiss = onDismissMenu,
            onPin = onPin,
            onRename = onRename,
            onDelete = onDelete,
        )
    }
}

/** A sidebar destination above the chats: an icon and a label. */
@Composable
private fun SidebarAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(26.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Pin, rename and delete, on a long press of a chat. */
@Composable
private fun SessionMenu(
    expanded: Boolean,
    pinned: Boolean,
    onDismiss: () -> Unit,
    onPin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(if (pinned) R.string.unpin else R.string.pin)) },
            onClick = { onPin(); onDismiss() },
            leadingIcon = { Icon(Icons.Outlined.PushPin, contentDescription = null) }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.rename)) },
            onClick = { onRename(); onDismiss() },
            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.delete)) },
            onClick = { onDelete(); onDismiss() },
            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) }
        )
    }
}
