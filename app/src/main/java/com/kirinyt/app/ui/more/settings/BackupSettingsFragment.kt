package com.kirinyt.app.ui.more.settings

import android.annotation.SuppressLint
import android.app.Activity
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.kirinyt.app.R
import com.kirinyt.app.database.models.BackupSettingsItem
import com.kirinyt.app.database.models.CommandTemplate
import com.kirinyt.app.database.models.CookieItem
import com.kirinyt.app.database.models.DownloadItem
import com.kirinyt.app.database.models.HistoryItem
import com.kirinyt.app.database.models.RestoreAppDataItem
import com.kirinyt.app.database.models.SearchHistoryItem
import com.kirinyt.app.database.models.TemplateShortcut
import com.kirinyt.app.database.models.observeSources.ObserveSourcesItem
import com.kirinyt.app.database.viewmodel.SettingsViewModel
import com.kirinyt.app.util.BackupFormatUtil
import com.kirinyt.app.util.FileUtil
import com.kirinyt.app.util.ThemeUtil
import com.kirinyt.app.util.UiUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BackupSettingsFragment : BaseSettingsFragment() {
    override val title: Int
        get() = R.string.backup_restore

    private lateinit var settingsViewModel: SettingsViewModel
    private var backupPath: Preference? = null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.backup_preferences, rootKey)
        SettingsRegistry.bindFragment(this, R.xml.backup_preferences)
        settingsViewModel = ViewModelProvider(this)[SettingsViewModel::class.java]

        val formatPreference = findPreference<ListPreference>("backup_format")
        if (formatPreference?.value.isNullOrBlank()) {
            formatPreference?.value = "kyt"
        }
        formatPreference?.summary = formatPreference?.entry ?: getString(R.string.backup_format_summary)
        formatPreference?.setOnPreferenceChangeListener { preference, newValue ->
            val listPreference = preference as? ListPreference
            val index = listPreference?.findIndexOfValue(newValue.toString()) ?: -1
            if (index >= 0) preference.summary = listPreference?.entries?.get(index)
            true
        }

        findPreference<Preference>("backup")?.setOnPreferenceClickListener {
            showBackupCategoryPicker()
            true
        }

        findPreference<Preference>("restore")?.setOnPreferenceClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            appRestoreResultLauncher.launch(intent)
            true
        }

        backupPath = findPreference("backup_path")
        backupPath?.apply {
            summary = FileUtil.formatPath(FileUtil.getBackupPath(requireContext()))
            setOnPreferenceClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                }
                backupPathResultLauncher.launch(intent)
                true
            }
        }
    }

    private fun showBackupCategoryPicker() {
        val values = resources.getStringArray(R.array.backup_category_values)
        val entries = resources.getStringArray(R.array.backup_category_entries)
        val checkedItems = BooleanArray(values.size) { true }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.select_backup_categories)
            .setMultiChoiceItems(entries, checkedItems) { _, which, isChecked ->
                checkedItems[which] = isChecked
            }
            .setPositiveButton(R.string.ok) { _, _ ->
                val selectedItems = values.filterIndexed { index, _ -> checkedItems[index] }
                if (selectedItems.isEmpty()) {
                    Snackbar.make(
                        requireView(),
                        R.string.select_backup_categories,
                        Snackbar.LENGTH_SHORT
                    ).show()
                    return@setPositiveButton
                }

                val format = PreferenceManager.getDefaultSharedPreferences(requireContext())
                    .getString("backup_format", "kyt") ?: "kyt"

                lifecycleScope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            settingsViewModel.backup(selectedItems, format)
                        }
                    }.getOrElse { Result.failure(it) }

                    result.onFailure { showError(it) }
                    result.onSuccess { path ->
                        Snackbar.make(
                            requireView(),
                            R.string.backup_created_successfully,
                            Snackbar.LENGTH_LONG
                        ).setAction(R.string.Open_File) {
                            FileUtil.openFileIntent(requireActivity(), path)
                        }.show()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private val backupPathResultLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: return@registerForActivityResult
            runCatching {
                requireActivity().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            backupPath?.summary = FileUtil.formatPath(uri.toString())
            PreferenceManager.getDefaultSharedPreferences(requireContext())
                .edit()
                .putString("backup_path", uri.toString())
                .apply()
        }
    }

    private val appRestoreResultLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: return@registerForActivityResult
            lifecycleScope.launch {
                runCatching {
                    val backupText = requireContext().contentResolver.openInputStream(uri)?.use {
                        BackupFormatUtil.decode(it)
                    } ?: error(getString(R.string.couldnt_parse_file))

                    val json = Gson().fromJson(backupText, JsonObject::class.java)
                        ?: error(getString(R.string.couldnt_parse_file))
                    require(json.get("app")?.asString == "KirinYT_backup") {
                        getString(R.string.couldnt_parse_file)
                    }
                    require(!json.has("backup_schema_version") ||
                        json.get("backup_schema_version").asInt <= 1
                    ) {
                        "This backup was created by a newer KirinYT version."
                    }

                    val restoredData = RestoreAppDataItem()
                    val parsedDataMessage = StringBuilder()

                    if (json.has("settings")) {
                        restoredData.settings = json.getAsJsonArray("settings").map {
                            Gson().fromJson(it, BackupSettingsItem::class.java)
                        }
                        parsedDataMessage.appendLine("${getString(R.string.settings)}: ${restoredData.settings!!.size}")
                    }
                    if (json.has("downloads")) {
                        restoredData.downloads = json.getAsJsonArray("downloads").map {
                            Gson().fromJson(it, HistoryItem::class.java).apply { id = 0L }
                        }
                        parsedDataMessage.appendLine("${getString(R.string.downloads)}: ${restoredData.downloads!!.size}")
                    }
                    if (json.has("queued")) {
                        restoredData.queued = json.getAsJsonArray("queued").map {
                            Gson().fromJson(it, DownloadItem::class.java).apply { id = 0L }
                        }
                        parsedDataMessage.appendLine("${getString(R.string.queue)}: ${restoredData.queued!!.size}")
                    }
                    if (json.has("scheduled")) {
                        restoredData.scheduled = json.getAsJsonArray("scheduled").map {
                            Gson().fromJson(it, DownloadItem::class.java).apply { id = 0L }
                        }
                        parsedDataMessage.appendLine("${getString(R.string.scheduled)}: ${restoredData.scheduled!!.size}")
                    }
                    if (json.has("cancelled")) {
                        restoredData.cancelled = json.getAsJsonArray("cancelled").map {
                            Gson().fromJson(it, DownloadItem::class.java).apply { id = 0L }
                        }
                        parsedDataMessage.appendLine("${getString(R.string.cancelled)}: ${restoredData.cancelled!!.size}")
                    }
                    if (json.has("errored")) {
                        restoredData.errored = json.getAsJsonArray("errored").map {
                            Gson().fromJson(it, DownloadItem::class.java).apply { id = 0L }
                        }
                        parsedDataMessage.appendLine("${getString(R.string.errored)}: ${restoredData.errored!!.size}")
                    }
                    if (json.has("saved")) {
                        restoredData.saved = json.getAsJsonArray("saved").map {
                            Gson().fromJson(it, DownloadItem::class.java).apply { id = 0L }
                        }
                        parsedDataMessage.appendLine("${getString(R.string.saved)}: ${restoredData.saved!!.size}")
                    }
                    if (json.has("cookies")) {
                        restoredData.cookies = json.getAsJsonArray("cookies").map {
                            Gson().fromJson(it, CookieItem::class.java).apply { id = 0L }
                        }
                        parsedDataMessage.appendLine("${getString(R.string.cookies)}: ${restoredData.cookies!!.size}")
                    }
                    if (json.has("templates")) {
                        restoredData.templates = json.getAsJsonArray("templates").map {
                            Gson().fromJson(it, CommandTemplate::class.java).apply { id = 0L }
                        }
                        parsedDataMessage.appendLine("${getString(R.string.command_templates)}: ${restoredData.templates!!.size}")
                    }
                    if (json.has("shortcuts")) {
                        restoredData.shortcuts = json.getAsJsonArray("shortcuts").map {
                            Gson().fromJson(it, TemplateShortcut::class.java).apply { id = 0L }
                        }
                        parsedDataMessage.appendLine("${getString(R.string.shortcuts)}: ${restoredData.shortcuts!!.size}")
                    }
                    if (json.has("search_history")) {
                        restoredData.searchHistory = json.getAsJsonArray("search_history").map {
                            Gson().fromJson(it, SearchHistoryItem::class.java).apply { id = 0L }
                        }
                        parsedDataMessage.appendLine("${getString(R.string.search_history)}: ${restoredData.searchHistory!!.size}")
                    }
                    if (json.has("observe_sources")) {
                        restoredData.observeSources = json.getAsJsonArray("observe_sources").map {
                            Gson().fromJson(it, ObserveSourcesItem::class.java).apply { id = 0L }
                        }
                        parsedDataMessage.appendLine("${getString(R.string.observe_sources)}: ${restoredData.observeSources!!.size}")
                    }

                    showAppRestoreInfoDialog(
                        onMerge = { restoreData(restoredData, parsedDataMessage.toString(), reset = false) },
                        onReset = { restoreData(restoredData, parsedDataMessage.toString(), reset = true) }
                    )
                }.onFailure {
                    showError(it)
                }
            }
        }
    }

    private fun restoreData(data: RestoreAppDataItem, message: String, reset: Boolean) {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                settingsViewModel.restoreData(data, requireContext(), reset)
            }
            if (result) {
                showRestoreFinishedDialog(data, message)
            } else {
                showError(IllegalStateException(getString(R.string.couldnt_parse_file)))
            }
        }
    }

    @SuppressLint("RestrictedApi")
    private fun showAppRestoreInfoDialog(onMerge: () -> Unit, onReset: () -> Unit) {
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.restore))
            .setMessage(getString(R.string.restore_info))
            .setNegativeButton(getString(R.string.cancel)) { dialogInterface: DialogInterface?, _ ->
                dialogInterface?.dismiss()
            }
            .setPositiveButton(R.string.restore) { dialogInterface: DialogInterface?, _ ->
                onMerge()
                dialogInterface?.dismiss()
            }
            .setNeutralButton(R.string.reset) { dialogInterface: DialogInterface?, _ ->
                onReset()
                dialogInterface?.dismiss()
            }
            .create()

        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).gravity = Gravity.START
    }

    private fun showRestoreFinishedDialog(data: RestoreAppDataItem, restoreDataMessage: String) {
        val preferences = PreferenceManager.getDefaultSharedPreferences(requireContext())
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.restore))
            .setMessage("${getString(R.string.restore_complete)}\n\n$restoreDataMessage")
            .setCancelable(false)
            .setPositiveButton(R.string.ok) { _, _ ->
                if (data.settings != null) {
                    val languageValue = preferences.getString("app_language", "en")
                    if (languageValue == "system") {
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(null))
                    } else {
                        AppCompatDelegate.setApplicationLocales(
                            LocaleListCompat.forLanguageTags(languageValue.toString())
                        )
                    }
                }
                ThemeUtil.recreateAllActivities()
            }
            .create()
        dialog.show()
    }

    private fun showError(error: Throwable) {
        val message = error.localizedMessage ?: getString(R.string.couldnt_parse_file)
        Snackbar.make(requireView(), message, Snackbar.LENGTH_LONG)
            .setAction(android.R.string.copy) {
                UiUtil.copyToClipboard(message, requireActivity())
            }
            .show()
    }
}
