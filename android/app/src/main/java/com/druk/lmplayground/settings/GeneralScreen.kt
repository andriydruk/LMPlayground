@file:OptIn(ExperimentalMaterial3Api::class)

package com.druk.lmplayground.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.druk.lmplayground.R
import com.druk.lmplayground.storage.Appearance
import java.util.Locale

@Composable
fun GeneralScreen(
    settings: GeneralSettings,
    onChange: (GeneralSettings) -> Unit,
    onLanguageClick: () -> Unit,
    onBackClick: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.general)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        GeneralContent(
            settings = settings,
            onChange = onChange,
            onLanguageClick = onLanguageClick,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        )
    }
}

@Composable
fun GeneralContent(
    settings: GeneralSettings,
    onChange: (GeneralSettings) -> Unit,
    onLanguageClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        SettingsRadioGroup(
            title = stringResource(R.string.first_screen),
            options = listOf(
                false to stringResource(R.string.new_conversation),
                true to stringResource(R.string.last_opened_chat),
            ),
            selected = settings.openLastChat,
            onSelect = { onChange(settings.copy(openLastChat = it)) },
        )

        SettingsRadioGroup(
            title = stringResource(R.string.appearance),
            options = listOf(
                Appearance.SYSTEM to stringResource(R.string.appearance_system),
                Appearance.LIGHT to stringResource(R.string.appearance_light),
                Appearance.DARK to stringResource(R.string.appearance_dark),
            ),
            selected = settings.appearance,
            onSelect = { onChange(settings.copy(appearance = it)) },
        )

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

        // Language row
        val currentTag = currentLanguageTag()
        val languageSubtitle = if (currentTag == null) {
            stringResource(R.string.language_system_default)
        } else {
            Locale.forLanguageTag(currentTag).let { locale ->
                locale.getDisplayName(locale)
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
            }
        }
        SettingsRow(
            icon = Icons.Outlined.Language,
            title = stringResource(R.string.app_language),
            subtitle = languageSubtitle,
            onClick = onLanguageClick
        )

        SettingsSwitchRow(
            icon = Icons.Outlined.Vibration,
            title = stringResource(R.string.haptic_feedback),
            checked = settings.haptics,
            onCheckedChange = { onChange(settings.copy(haptics = it)) },
        )

        SettingsSwitchRow(
            icon = Icons.Outlined.VolumeUp,
            title = stringResource(R.string.sound_on_completion_title),
            subtitle = stringResource(R.string.sound_on_completion_desc),
            checked = settings.completionSound,
            onCheckedChange = { onChange(settings.copy(completionSound = it)) },
        )
    }
}
