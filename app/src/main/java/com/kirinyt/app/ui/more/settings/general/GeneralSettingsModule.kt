package com.kirinyt.app.ui.more.settings.general

import android.content.ComponentName
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.text.InputType
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceManager
import androidx.preference.SwitchPreferenceCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.kirinyt.app.R
import com.kirinyt.app.database.repository.CustomHomeFeedSources
import com.kirinyt.app.database.viewmodel.ResultViewModel
import com.kirinyt.app.databinding.NavOptionsItemBinding
import com.kirinyt.app.ui.adapter.IconsSheetAdapter
import com.kirinyt.app.ui.adapter.NavBarOptionsAdapter
import com.kirinyt.app.ui.more.settings.SettingHost
import com.kirinyt.app.ui.more.settings.SettingModule
import com.kirinyt.app.util.NavbarUtil
import com.kirinyt.app.util.ThemeUtil
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.collections.forEach

object GeneralSettingsModule : SettingModule {
    override fun bindLogic(
        pref: Preference,
        host: SettingHost
    ) {
        val context = pref.context
        val preferences = PreferenceManager.getDefaultSharedPreferences(context)
        if (preferences.contains("api_key")) {
            preferences.edit().remove("api_key").apply()
        }
        var activeDownloadCount = 0
        WorkManager.getInstance(context).getWorkInfosByTagLiveData("download").observe(host.hostLifecycleOwner){
            activeDownloadCount = 0
            it.forEach {w ->
                if (w.state == WorkInfo.State.RUNNING) activeDownloadCount++
            }
        }

        val resultViewModel = ViewModelProvider(host.hostViewModelStoreOwner)[ResultViewModel::class.java]

        when(pref.key) {
            "app_language" -> {
                (pref as ListPreference).apply {
                    value = Locale.getDefault().language
                    summary = Locale.getDefault().displayLanguage

                    setOnPreferenceChangeListener { _, newValue ->
                        if (newValue == "system") {
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(null))
                        }else{
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(newValue.toString()))
                        }
                        summary = Locale.getDefault().displayLanguage
                        host.refreshUI()
                        true
                    }
                }
            }
            "label_visibility" -> {
                pref.apply {
                    isVisible = !context.resources.getBoolean(R.bool.uses_side_nav)
                    setOnPreferenceChangeListener { _, _ ->
                        ThemeUtil.recreateMain()
                        host.refreshUI()
                        true
                    }
                }
            }
            "navigation_bar" -> {
                pref.apply {
                    NavbarUtil.init(context)

                    isVisible = !context.resources.getBoolean(R.bool.uses_side_nav)
                    if (isVisible) {
                        summary = NavbarUtil.getNavBarItems(context).filter { it.isVisible }.map { it.title }.joinToString(", ")
                    }
                    setOnPreferenceClickListener {
                        val binding = host.getHostContext().layoutInflater.inflate(R.layout.simple_options_recycler, null)
                        val options = NavbarUtil.getNavBarItems(context)

                        val optionsRecycler = binding.findViewById<RecyclerView>(R.id.options_recycler)
                        val adapter : NavBarOptionsAdapter?

                        val onItemClick = object: NavBarOptionsAdapter.OnItemClickListener {
                            override fun onNavBarOptionDeselected(item: NavOptionsItemBinding) {
                                optionsRecycler.findViewHolderForLayoutPosition(0)?.apply {
                                    (this as NavBarOptionsAdapter.NavBarOptionsViewHolder).apply {
                                        this.binding.home.performClick()
                                    }
                                }
                            }
                        }

                        adapter = NavBarOptionsAdapter(
                            options.toMutableList(),
                            NavbarUtil.getStartFragmentId(context),
                            onItemClick
                        )

                        val itemTouchCallback = object : ItemTouchHelper.Callback() {
                            override fun getMovementFlags(
                                recyclerView: RecyclerView,
                                viewHolder: RecyclerView.ViewHolder
                            ): Int {
                                val dragFlags = ItemTouchHelper.UP or ItemTouchHelper.DOWN
                                return makeMovementFlags(dragFlags, 0)
                            }

                            override fun onMove(
                                recyclerView: RecyclerView,
                                viewHolder: RecyclerView.ViewHolder,
                                target: RecyclerView.ViewHolder
                            ): Boolean {
                                val itemToMove = adapter.items[viewHolder.absoluteAdapterPosition]
                                adapter.items.remove(itemToMove)
                                adapter.items.add(target.absoluteAdapterPosition, itemToMove)

                                adapter.notifyItemMoved(
                                    viewHolder.absoluteAdapterPosition,
                                    target.absoluteAdapterPosition
                                )
                                return true
                            }

                            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                                // do nothing
                            }
                        }


                        optionsRecycler.layoutManager = LinearLayoutManager(context)
                        optionsRecycler.adapter = adapter

                        val itemTouchHelper = ItemTouchHelper(itemTouchCallback)
                        itemTouchHelper.attachToRecyclerView(optionsRecycler)

                        MaterialAlertDialogBuilder(host.getHostContext())
                            .setTitle(R.string.navigation_bar)
                            .setView(binding)
                            .setPositiveButton(R.string.ok) { _, _ ->
                                NavbarUtil.setNavBarItems(adapter.items, context)
                                NavbarUtil.setStartFragment(adapter.selectedHomeTabId)
                                summary = adapter.items.filter { it.isVisible }.map { it.title }.joinToString(", ")
                                ThemeUtil.recreateMain()
                                host.refreshUI()
                            }
                            .setNegativeButton(R.string.cancel, null)
                            .show()
                        true
                    }
                }
            }
            // Legacy theme ListPreference popup; retained as a comment and no longer invoked.
            /*
            "kirinyt_theme" -> {
                (pref as ListPreference).apply {
                    summary = entry
                    setOnPreferenceChangeListener { _, newValue ->
                        val dialog = MaterialAlertDialogBuilder(host.getHostContext())
                        dialog.setTitle(context.getString(R.string.app_icon_change))
                        dialog.setNegativeButton(context.getString(R.string.cancel)) { dialogInterface: DialogInterface, _: Int -> dialogInterface.cancel() }
                        dialog.setPositiveButton(context.getString(R.string.ok)) { _: DialogInterface?, _: Int ->
                            summary = when(newValue){
                                "System" -> {
                                    context.getString(R.string.system)
                                }

                                "Dark" -> {
                                    context.getString(R.string.dark)
                                }

                                else -> {
                                    context.getString(R.string.light)
                                }
                            }
                            preferences.edit(commit = true){
                                putString(pref.key, newValue.toString())
                            }
                            ThemeUtil.updateThemes()
                            host.refreshUI()
                        }
                        dialog.show()
                        false
                    }
                }
            }
            */
            "app_theme" -> {
                val themeMode = when (preferences.getString("kirinyt_theme", "System")) {
                    "Dark" -> context.getString(R.string.dark)
                    "Light" -> context.getString(R.string.light)
                    else -> context.getString(R.string.system)
                }
                val accent = when (preferences.getString("theme_accent", "blue")) {
                    "Default" -> context.getString(R.string.material_you)
                    "red" -> context.getString(R.string.red)
                    "green" -> context.getString(R.string.green)
                    "purple" -> context.getString(R.string.purple)
                    "yellow" -> context.getString(R.string.yellow)
                    "orange" -> context.getString(R.string.orange)
                    "monochrome" -> context.getString(R.string.monochrome)
                    else -> context.getString(R.string.blue)
                }
                val summary = mutableListOf(themeMode, accent)
                if (preferences.getBoolean("high_contrast", false)) {
                    summary.add(context.getString(R.string.high_contrast))
                }
                pref.summary = summary.joinToString(" • ")
                pref.setOnPreferenceClickListener {
                    host.requestNavigate(R.id.action_appearanceSettingsFragment_to_themeSettingsFragment)
                    true
                }
            }
            "kirinyt_icon" -> {
                pref.apply {
                    val currentValue = preferences.getString("kirinyt_icon", "default")
                    ThemeUtil.availableIcons.firstOrNull { it.activityAlias == currentValue }?.let {
                        summary = context.getString(it.nameResource)
                    }

                    setOnPreferenceClickListener {
                        val bottomSheet = BottomSheetDialog(host.getHostContext())
                        bottomSheet.requestWindowFeature(Window.FEATURE_NO_TITLE)
                        bottomSheet.setContentView(R.layout.generic_list)

                        val recycler = bottomSheet.findViewById<RecyclerView>(R.id.download_recyclerview)!!
                        recycler.layoutManager = GridLayoutManager(context, 3)
                        recycler.adapter = IconsSheetAdapter(host)

                        bottomSheet.show()
                        val displayMetrics = DisplayMetrics()
                        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                        wm.defaultDisplay.getMetrics(displayMetrics)
                        bottomSheet.behavior.peekHeight = displayMetrics.heightPixels
                        bottomSheet.window!!.setLayout(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        false
                    }
                }
            }
            // Legacy accent and contrast popup handlers; now managed by the Material 3 theme page.
            /*
            "theme_accent" -> {
                (pref as ListPreference).apply {
                    summary = entry
                    setOnPreferenceChangeListener { _, _ ->
                        ThemeUtil.updateThemes()
                        host.refreshUI()
                        true
                    }
                }
            }
            "high_contrast" -> {
                (pref as SwitchPreferenceCompat).apply {
                    setOnPreferenceChangeListener { _, _ ->
                        ThemeUtil.updateThemes()
                        host.refreshUI()
                        true
                    }
                }
            }
            */
            "show_terminal" -> {
                (pref as SwitchPreferenceCompat).apply {
                    setOnPreferenceChangeListener { pref, _ ->
                        val packageManager = context.packageManager
                        val aliasComponentName =
                            ComponentName(context, "com.kirinyt.app.terminalShareAlias")
                        if ((pref as SwitchPreferenceCompat).isChecked){
                            packageManager.setComponentEnabledSetting(aliasComponentName,
                                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                PackageManager.DONT_KILL_APP)
                        }else{
                            packageManager.setComponentEnabledSetting(aliasComponentName,
                                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                                PackageManager.DONT_KILL_APP)
                        }
                        host.refreshUI()
                        true
                    }
                }
            }
            "show_quick_download_share" -> {
                (pref as SwitchPreferenceCompat).apply {
                    setOnPreferenceChangeListener { pref, _ ->
                        val packageManager = context.packageManager
                        val aliasComponentName =
                            ComponentName(context, "com.kirinyt.app.quickDownloadShareAlias")
                        if ((pref as SwitchPreferenceCompat).isChecked){
                            packageManager.setComponentEnabledSetting(aliasComponentName,
                                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                PackageManager.DONT_KILL_APP)
                        }else{
                            packageManager.setComponentEnabledSetting(aliasComponentName,
                                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                                PackageManager.DONT_KILL_APP)
                        }
                        host.refreshUI()
                        true
                    }
                }
            }
            "display_over_apps" -> {
                (pref as SwitchPreferenceCompat).apply {
                    isChecked = Settings.canDrawOverlays(context)
                    setOnPreferenceChangeListener { _, _ ->
                        runCatching {
                            val i = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + context.packageName)
                            )
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            host.getHostContext().startActivity(i)
                            host.activityResultDelegate.launch(i) {
                                host.refreshUI()
                            }
                        }
                        true
                    }
                }
            }
            "ignore_battery" -> {
                pref.apply {
                    setOnPreferenceClickListener {
                        val intent = Intent()
                        intent.action = Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
                        intent.data = Uri.parse("package:" + context.packageName)
                        host.getHostContext().startActivity(intent)
                        true
                    }
                }
            }
            "hide_thumbnails" -> {
                (pref as MultiSelectListPreference).apply {
                    values.filter { it.isNotBlank() }.apply {
                        summary = joinToString(", ") { entries[entryValues.indexOf(it)] }
                    }
                    setOnPreferenceChangeListener { _, newValues ->
                        (newValues as Set<*>).map { it as String }.filter { it.isNotBlank() }.apply {
                            summary = joinToString(", ") { entries[entryValues.indexOf(it)] }
                        }
                        host.refreshUI()
                        true
                    }
                }
            }
            "modify_download_card" -> {
                (pref as MultiSelectListPreference).apply {
                    values.filter { it.isNotBlank() }.apply {
                        summary = joinToString(", ") { entries[entryValues.indexOf(it)] }
                    }
                    setOnPreferenceChangeListener { _, newValues ->
                        (newValues as Set<*>).map { it as String }.filter { it.isNotBlank() }.apply {
                            summary = joinToString(", ") { entries[entryValues.indexOf(it)] }
                        }
                        host.refreshUI()
                        true
                    }
                }
            }
            "recommendations_home" -> {
                (pref as ListPreference).apply {
                    val s = context.getString(R.string.video_recommendations_summary)
                    summary = if (value.isNullOrBlank()) {
                        s
                    }else {
                        "${s}\n[${entries[entryValues.indexOf(value)]}]"
                    }
                    setOnPreferenceChangeListener { _, newValue ->
                        val selectedValue = newValue as? String ?: ""
                        resultViewModel.invalidateHomeFeedCache()
                        host.findPref("custom_home_recommendation_url")?.isVisible = selectedValue == "custom"
                        summary = if (selectedValue.isBlank()) {
                            s
                        } else {
                            "${s}\n[${entries.getOrNull(entryValues.indexOf(selectedValue)) ?: selectedValue}]"
                        }
                        host.refreshUI()
                        true
                    }
                }
            }
            "custom_home_recommendation_url" -> {
                (pref as EditTextPreference).apply {
                    title = "[${context.getString(R.string.video_recommendations)}] ${context.getString(R.string.custom)}"
                    dialogTitle = title
                    dialogMessage = context.getString(R.string.custom_home_recommendation_input_hint)
                    isVisible = preferences.getString("recommendations_home", "") == "custom"

                    setOnBindEditTextListener { editText ->
                        editText.inputType = InputType.TYPE_CLASS_TEXT or
                            InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                            InputType.TYPE_TEXT_VARIATION_URI
                        editText.setSingleLine(false)
                        editText.minLines = 4
                        editText.maxLines = 10
                        editText.gravity = Gravity.TOP or Gravity.START
                        editText.hint = context.getString(R.string.custom_home_recommendation_input_hint)
                    }

                    fun updateSourcesSummary(rawValue: String?) {
                        val sourceCount = CustomHomeFeedSources.parse(rawValue).size
                        summary = if (sourceCount == 0) {
                            context.getString(R.string.custom_home_recommendation_no_sources)
                        } else {
                            context.resources.getQuantityString(
                                R.plurals.custom_home_recommendation_sources_count,
                                sourceCount,
                                sourceCount
                            )
                        }
                    }

                    updateSourcesSummary(preferences.getString(key, ""))

                    setOnPreferenceChangeListener { _, newValue ->
                        updateSourcesSummary(newValue as? String)
                        resultViewModel.invalidateHomeFeedCache()
                        host.refreshUI()
                        true
                    }
                }
            }
            "search_engine" -> {
                (pref as ListPreference).apply {
                    val s = context.getString(R.string.preferred_search_engine_summary)
                    summary = if (value.isNullOrBlank()) {
                        s
                    }else {
                        "${s}\n[${entries[entryValues.indexOf(value)]}]"
                    }
                    setOnPreferenceChangeListener { _, newValue ->
                        summary = if ((newValue as String).isBlank()) {
                            s
                        }else {
                            "${s}\n[${entries[entryValues.indexOf(newValue)]}]"
                        }
                        host.refreshUI()
                        true
                    }
                }
            }
            "swipe_gesture" -> {
                (pref as MultiSelectListPreference).apply {
                    val s = context.getString(R.string.swipe_gestures_summary)
                    if (values.size == entries.size) {
                        summary = "${s}\n[${context.getString(R.string.all)}]"
                    }else if (values.size > 0) {
                        val indexes = entryValues.mapIndexed { index, _ -> index }
                        summary = "${s}\n[${entries.filterIndexed { index, _ -> indexes.contains(index) }.joinToString(", ")}]"
                    }else{
                        summary = s
                    }
                    setOnPreferenceChangeListener { _, newValue ->
                        val newValues = newValue as Set<*>
                        if (newValues.size == entries.size) {
                            summary = "${s}\n[${context.getString(R.string.all)}]"
                        }else if (newValues.isNotEmpty()) {
                            val indexes = List(newValues.size) { index -> index }
                            summary = "${s}\n[${entries.filterIndexed { index, _ -> indexes.contains(index) }.joinToString(", ")}]"
                        }else{
                            summary = s
                        }
                        host.refreshUI()
                        true
                    }
                }
            }
        }
    }
}