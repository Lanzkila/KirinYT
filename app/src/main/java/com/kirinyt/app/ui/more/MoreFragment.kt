package com.kirinyt.app.ui.more

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import androidx.appcompat.app.AlertDialog
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceManager
import com.kirinyt.app.MainActivity
import com.kirinyt.app.R
import com.kirinyt.app.database.viewmodel.DownloadViewModel
import com.kirinyt.app.ui.more.settings.SettingsActivity
import com.kirinyt.app.ui.more.terminal.TerminalActivity
// import com.kirinyt.app.ui.player.KirinPlayerActivity
import com.kirinyt.app.ui.theme.KirinBrand
import com.kirinyt.app.ui.theme.KirinTheme
import com.kirinyt.app.util.NavbarUtil
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import kotlin.system.exitProcess

class MoreFragment : Fragment() {
    private lateinit var mainSharedPreferences: SharedPreferences
    private lateinit var mainSharedPreferencesEditor: SharedPreferences.Editor
    private lateinit var mainActivity: MainActivity
    private lateinit var downloadViewModel: DownloadViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mainActivity = activity as MainActivity
        downloadViewModel = ViewModelProvider(requireActivity())[DownloadViewModel::class.java]
        mainSharedPreferences = PreferenceManager.getDefaultSharedPreferences(requireContext())
        mainSharedPreferencesEditor = mainSharedPreferences.edit()

        val navItems = NavbarUtil.getNavBarItems(requireContext())
        val showTerminal = navItems.none { it.itemId == R.id.terminalActivity && it.isVisible }
        val showDownloads = navItems.none { it.itemId == R.id.historyFragment && it.isVisible }
        val showQueue = navItems.none { it.itemId == R.id.downloadQueueMainFragment && it.isVisible }
        val navController = findNavController()

        val sections = listOf(
//             KirinMoreSection(
//                 title = getString(R.string.kirin_player),
//                 subtitle = "Playback",
//                 actions = listOf(
//                     KirinMoreAction(
//                         title = getString(R.string.kirin_player),
//                         description = "Play local audio and video with the Kirin player.",
//                         iconResource = R.drawable.ic_music,
//                         accent = KirinBrand.Jade
//                     ) {
//                         startActivity(Intent(requireContext(), KirinPlayerActivity::class.java))
//                     }
//                 )
//             ),
            KirinMoreSection(
                title = getString(R.string.downloads),
                subtitle = "Manage your media tasks and completed files.",
                actions = buildList {
                    if (showDownloads) add(
                        KirinMoreAction(
                            title = getString(R.string.downloads),
                            description = "Browse completed downloads and playback history.",
                            iconResource = R.drawable.ic_history,
                            accent = KirinBrand.Ember
                        ) { navController.navigate(R.id.historyFragment) }
                    )
                    if (showQueue) add(
                        KirinMoreAction(
                            title = getString(R.string.download_queue),
                            description = "View running, queued, scheduled and saved tasks.",
                            iconResource = R.drawable.ic_downloads,
                            accent = KirinBrand.Jade
                        ) { navController.navigate(R.id.downloadQueueMainFragment) }
                    )
                }
            ),
            KirinMoreSection(
                title = "Tools",
                subtitle = "Advanced controls and source management.",
                actions = buildList {
                    if (showTerminal) add(
                        KirinMoreAction(
                            title = getString(R.string.terminal),
                            description = "Run custom yt-dlp commands in a terminal.",
                            iconResource = R.drawable.ic_terminal,
                            accent = KirinBrand.Gold
                        ) { startActivity(Intent(requireContext(), TerminalActivity::class.java)) }
                    )
                    add(
                        KirinMoreAction(
                            title = getString(R.string.logs),
                            description = "Inspect recent download and processing logs.",
                            iconResource = R.drawable.ic_baseline_file_open_24,
                            accent = KirinBrand.Ember
                        ) { navController.navigate(R.id.downloadLogListFragment) }
                    )
                    add(
                        KirinMoreAction(
                            title = getString(R.string.command_templates),
                            description = "Save and reuse your custom command presets.",
                            iconResource = R.drawable.ic_code,
                            accent = KirinBrand.Jade
                        ) { navController.navigate(R.id.commandTemplatesFragment) }
                    )
                    add(
                        KirinMoreAction(
                            title = getString(R.string.cookies),
                            description = "Manage browser cookies for supported websites.",
                            iconResource = R.drawable.baseline_cookie_24,
                            accent = KirinBrand.Gold
                        ) { navController.navigate(R.id.cookiesFragment) }
                    )
                    add(
                        KirinMoreAction(
                            title = getString(R.string.observe_sources),
                            description = "Monitor configured sources for new media.",
                            iconResource = R.drawable.baseline_source_24,
                            accent = KirinBrand.Ember
                        ) { navController.navigate(R.id.observeSourcesFragment) }
                    )
                }
            ),
            KirinMoreSection(
                title = getString(R.string.settings),
                subtitle = "Application preferences and maintenance.",
                actions = listOf(
                    KirinMoreAction(
                        title = getString(R.string.settings),
                        description = "Appearance, downloads, storage and app behavior.",
                        iconResource = R.drawable.ic_settings,
                        accent = KirinBrand.Jade
                    ) { startActivity(Intent(requireContext(), SettingsActivity::class.java)) },
                    KirinMoreAction(
                        title = getString(R.string.kill_app),
                        description = getString(R.string.confirm_terminate),
                        iconResource = R.drawable.ic_power,
                        accent = Color(0xFFE06D59),
                        onLongClick = { showTerminateConfirmationDialog(skipPreference = true) }
                    ) { showTerminateConfirmationDialog() }
                )
            )
        )

        (view as ComposeView).setContent {
            KirinTheme {
                KirinMoreScreen(sections)
            }
        }
    }

    private fun showTerminateConfirmationDialog(skipPreference: Boolean = false) {
        val shouldAskToTerminate = mainSharedPreferences.getBoolean("ask_terminate_app", true)
        if (!shouldAskToTerminate && !skipPreference) {
            terminateApp()
            return
        }

        var doNotShowAgainFinalState = !shouldAskToTerminate
        val dialogView = layoutInflater.inflate(R.layout.dialog_terminate_app, null)
        val checkbox = dialogView.findViewById<CheckBox>(R.id.doNotShowAgain)
        checkbox.isChecked = doNotShowAgainFinalState
        checkbox.setOnCheckedChangeListener { _, isChecked ->
            doNotShowAgainFinalState = isChecked
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.kill_app))
            .setView(dialogView)
            .setNegativeButton(getString(R.string.cancel)) { dialogInterface, _ ->
                dialogInterface.cancel()
            }
            .setPositiveButton(getString(R.string.ok), null)
            .show()

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            dialog.setCanceledOnTouchOutside(false)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).isEnabled = false
            mainSharedPreferencesEditor.putBoolean("ask_terminate_app", !doNotShowAgainFinalState).commit()
            terminateApp()
        }
    }

    private fun terminateApp() {
        lifecycleScope.launch {
            downloadViewModel.pauseAllDownloads()
            mainActivity.finishAndRemoveTask()
            mainActivity.finishAffinity()
            exitProcess(0)
        }
    }

    companion object {
        const val TAG = "MoreFragment"
    }
}
