package com.kirinyt.app.ui.more.settings.appearance

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.setContent
import androidx.fragment.app.Fragment
import com.kirinyt.app.R
import com.kirinyt.app.ui.more.settings.SettingsActivity
import com.kirinyt.app.ui.theme.KirinTheme

class ThemeSettingsFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            setContent {
                KirinTheme {
                    ThemeSettingsScreen()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (activity as? SettingsActivity)?.changeTopAppbarTitle(getString(R.string.app_theme))
    }
}
