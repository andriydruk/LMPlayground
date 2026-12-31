package com.druk.lmplayground.settings

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.AndroidViewModel
import com.druk.lmplayground.storage.Appearance
import com.druk.lmplayground.storage.StoragePreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Settings → General. */
data class GeneralSettings(
    val openLastChat: Boolean = false,
    val appearance: Appearance = Appearance.SYSTEM,
    val haptics: Boolean = true,
    val completionSound: Boolean = true,
)

/** Backs those settings; they are read from [StoragePreferences] where they apply. */
class GeneralSettingsViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = StoragePreferences(app)

    private val _settings = MutableStateFlow(
        GeneralSettings(
            openLastChat = prefs.openLastChat,
            appearance = prefs.appearance,
            haptics = prefs.hapticOnGeneration,
            completionSound = prefs.soundOnCompletion,
        )
    )
    val settings: StateFlow<GeneralSettings> = _settings

    fun update(new: GeneralSettings) {
        val old = _settings.value
        prefs.openLastChat = new.openLastChat
        prefs.appearance = new.appearance
        prefs.hapticOnGeneration = new.haptics
        prefs.soundOnCompletion = new.completionSound
        _settings.update { new }
        // Recreates the activity when the look changes.
        if (new.appearance != old.appearance) {
            AppCompatDelegate.setDefaultNightMode(new.appearance.nightMode)
        }
    }
}
