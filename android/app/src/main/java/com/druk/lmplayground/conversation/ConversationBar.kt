@file:OptIn(ExperimentalMaterial3Api::class)

package com.druk.lmplayground.conversation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.druk.lmplayground.R
import com.druk.lmplayground.theme.GlassBackdrop
import com.druk.lmplayground.theme.PlaygroundTheme
import com.druk.lmplayground.theme.glass

const val ConversationBarTestTag = "ConversationBarTestTag"

@Composable
fun ConversationBar(
    modifier: Modifier = Modifier,
    colors: TopAppBarColors? = null,
    /** The chat, seen through the buttons. */
    backdrop: GlassBackdrop? = null,
    showNavIcon: Boolean = true,
    /**
     * Tablet landscape, where vertical space is the constrained dimension:
     * the bar shrinks from the Material 3 default (64dp) to 56dp.
     */
    compact: Boolean = false,
    onNavIconPressed: () -> Unit = { },
    onNewSessionPressed: () -> Unit = { },
    /** Opens the generation parameters; null hides the item. */
    onGenerationParams: (() -> Unit)? = null,
    /** The open chat's title; null when the chat isn't saved yet. */
    chatTitle: String? = null,
    onRenameChat: () -> Unit = { },
    onDeleteChat: () -> Unit = { },
) {
    // No title, the menu on a circle on the left and a
    // capsule with new chat and the chat's menu on the right. The model is
    // chosen in the message field.
    TopAppBar(
        modifier = modifier.testTag(ConversationBarTestTag),
        colors = colors ?: TopAppBarDefaults.topAppBarColors(),
        expandedHeight = if (compact) 56.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
        navigationIcon = {
            if (showNavIcon) {
                IconButton(
                    onClick = onNavIconPressed,
                    modifier = Modifier.padding(start = 8.dp).size(48.dp).glass(backdrop),
                ) {
                    Icon(
                        imageVector = ChatIcons.Menu,
                        contentDescription = stringResource(R.string.navigation_drawer_open),
                    )
                }
            }
        },
        title = { },
        actions = {
            var menuOpen by remember { mutableStateOf(false) }
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 8.dp).glass(backdrop),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onNewSessionPressed) {
                        Icon(
                            imageVector = ChatIcons.Compose,
                            contentDescription = stringResource(R.string.new_conversation),
                        )
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(
                                imageVector = Icons.Filled.MoreHoriz,
                                contentDescription = stringResource(R.string.more_options),
                            )
                        }
                        ChatMenu(
                            expanded = menuOpen,
                            onDismiss = { menuOpen = false },
                            onNewChat = onNewSessionPressed,
                            onGenerationParams = onGenerationParams,
                            chatTitle = chatTitle,
                            onRename = onRenameChat,
                            onDelete = onDeleteChat,
                        )
                    }
                }
            }
        }
    )
}

/**
 * New chat and the generation parameters, then, for a saved chat, its title
 * over Rename and Delete.
 */
@Composable
private fun ChatMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onNewChat: () -> Unit,
    onGenerationParams: (() -> Unit)?,
    chatTitle: String?,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, shape = RoundedCornerShape(20.dp)) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.new_conversation)) },
            leadingIcon = { Icon(ChatIcons.Compose, contentDescription = null) },
            onClick = { onDismiss(); onNewChat() },
        )
        if (onGenerationParams != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.generation_parameters)) },
                leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                onClick = { onDismiss(); onGenerationParams() },
            )
        }
        if (chatTitle != null) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text = chatTitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 220.dp).padding(horizontal = 16.dp, vertical = 6.dp),
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.rename)) },
                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                onClick = { onDismiss(); onRename() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                },
                onClick = { onDismiss(); onDelete() },
            )
        }
    }
}

@Preview
@Composable
fun ChannelBarPreview() {
    PlaygroundTheme {
        ConversationBar(chatTitle = "Chat title")
    }
}
