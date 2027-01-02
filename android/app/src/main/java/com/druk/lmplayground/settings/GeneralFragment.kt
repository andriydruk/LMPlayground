package com.druk.lmplayground.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.druk.lmplayground.R
import com.druk.lmplayground.theme.PlaygroundTheme

/** Settings → General. The view model is shared with [SettingsFragment]. */
class GeneralFragment : Fragment() {

    private val viewModel: GeneralSettingsViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(inflater.context).apply {
        layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
        setContent {
            PlaygroundTheme {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                GeneralScreen(
                    settings = settings,
                    onChange = { viewModel.update(it) },
                    onLanguageClick = {
                        // A second tap can land after the first has navigated.
                        val navController = findNavController()
                        if (navController.currentDestination?.id == R.id.nav_general) {
                            navController.navigate(R.id.action_general_to_language)
                        }
                    },
                    onBackClick = { findNavController().popBackStack() },
                )
            }
        }
    }
}
