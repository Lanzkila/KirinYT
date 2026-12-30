package com.kirinyt.app.ui.more.settings

import android.annotation.SuppressLint
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import java.util.WeakHashMap
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.result.ActivityResultLauncher
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceGroupAdapter
import androidx.preference.PreferenceManager
import androidx.preference.PreferenceScreen
import androidx.core.graphics.drawable.DrawableCompat
import android.graphics.Color
import com.kirinyt.app.util.ApkInstallUtil



/**
 * Gives every Settings preference icon the same colored rounded-square treatment
 * used by the More action cards. Original icons are cached so repeated refreshes
 * never tint or wrap an already-styled drawable.
 */
internal object SettingsIconStyler {
    private val originalIcons = WeakHashMap<Preference, Drawable>()

    private val palette = intArrayOf(
        Color.rgb(76, 132, 231),
        Color.rgb(27, 160, 151),
        Color.rgb(231, 143, 57),
        Color.rgb(143, 105, 218),
        Color.rgb(211, 91, 118),
        Color.rgb(88, 157, 91),
        Color.rgb(56, 151, 196),
        Color.rgb(196, 143, 49),
        Color.rgb(164, 103, 173),
        Color.rgb(104, 143, 73),
        Color.rgb(74, 119, 171),
        Color.rgb(205, 108, 74),
    )

    fun apply(screen: PreferenceGroup, resources: Resources) {
        styleGroup(screen, resources)
    }

    private fun styleGroup(group: PreferenceGroup, resources: Resources) {
        for (index in 0 until group.preferenceCount) {
            val preference = group.getPreference(index)
            val identity = preference.key?.takeIf { it.isNotBlank() }
                ?: preference.title?.toString()?.takeIf { it.isNotBlank() }

            if (identity != null) {
                preference.icon?.let { currentIcon ->
                    val originalIcon = synchronized(originalIcons) {
                        originalIcons.getOrPut(preference) {
                            currentIcon.constantState?.newDrawable(resources)?.mutate()
                                ?: currentIcon.mutate()
                        }
                    }
                    val accent = palette[Math.floorMod(identity.hashCode(), palette.size)]
                    preference.icon = createIconTile(originalIcon, accent, resources)
                }
            }

            if (preference is PreferenceGroup) {
                styleGroup(preference, resources)
            }
        }
    }

    private fun createIconTile(
        originalIcon: Drawable,
        accent: Int,
        resources: Resources
    ): Drawable {
        val density = resources.displayMetrics.density
        val tileSize = (42f * density + 0.5f).toInt()
        val iconInset = (10f * density + 0.5f).toInt()
        val softAccent = (accent and 0x00FFFFFF) or (0x21 shl 24)

        val background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 13f * density
            setColor(softAccent)
            setSize(tileSize, tileSize)
        }

        val icon = DrawableCompat.wrap(
            originalIcon.constantState?.newDrawable(resources)?.mutate()
                ?: originalIcon.mutate()
        ).mutate()
        DrawableCompat.setTint(icon, accent)

        return LayerDrawable(arrayOf(background, icon)).apply {
            setLayerSize(0, tileSize, tileSize)
            setLayerSize(1, (21f * density + 0.5f).toInt(), (21f * density + 0.5f).toInt())
            setLayerInset(1, iconInset, iconInset, iconInset, iconInset)
            setLayerGravity(0, Gravity.CENTER)
            setLayerGravity(1, Gravity.CENTER)
        }
    }
}

abstract class BaseSettingsFragment : PreferenceFragmentCompat(), SettingHost {
    abstract val title: Int

    private lateinit var installLauncher: ActivityResultLauncher<Intent>

    override fun findPref(key: String) = findPreference<Preference>(key)
    @SuppressLint("NotifyDataSetChanged")
    override fun refreshUI() {
        applySettingsIconColors()
        listView.adapter?.notifyDataSetChanged()
    }
    override fun getHostContext() = requireActivity()
    override fun getAppInstallLauncher() = installLauncher
    override val activityResultDelegate = PreferenceActivityResultDelegate(this)
    override fun requestGetParentFragmentManager() = parentFragmentManager
    override fun requestRecreateActivity() = requireActivity().recreate()
    override fun requestNavigate(id: Int) = findNavController().navigate(id)
    override val hostViewModelStoreOwner by lazy {
        this
    }
    override val hostLifecycleOwner by lazy {
        this
    }
    override val hostView by lazy {
        view
    }
    override fun onStart() {
        super.onStart()
        (activity as? SettingsActivity)?.changeTopAppbarTitle(getString(title))
        applySettingsIconColors()
    }

    private fun applySettingsIconColors() {
        SettingsIconStyler.apply(preferenceScreen, resources)
    }

    fun getPreferences(p: Preference, list: MutableList<Preference>) : List<Preference> {
        if (p is PreferenceCategory || p is PreferenceScreen) {
            val pGroup: PreferenceGroup = p as PreferenceGroup
            val pCount: Int = pGroup.preferenceCount
            for (i in 0 until pCount) {
                getPreferences(pGroup.getPreference(i), list) // recursive call
            }
        } else {
            list.add(p)
        }
        return list
    }

    fun resetPreferences(editor: SharedPreferences.Editor, key: Int) {
        getPreferences(preferenceScreen, mutableListOf()).forEach {
            editor.remove(it.key)
        }
        editor.apply()
        PreferenceManager.setDefaultValues(requireActivity().applicationContext, key, true)
    }

    //Thanks libretube
    override fun onDisplayPreferenceDialog(preference: Preference) {
        val shownCustomDialog = DefaultPreferenceActions.onPreferenceDisplayDialog(requireActivity(), preference) {}
        if (!shownCustomDialog) {
            super.onDisplayPreferenceDialog(preference)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installLauncher = ApkInstallUtil.registerInstallLauncher(this)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        ViewCompat.setOnApplyWindowInsetsListener(listView) { v, insets ->
            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )


            v.setPadding(
                v.paddingLeft,
                v.paddingTop,
                v.paddingRight,
                v.paddingBottom + systemBars.bottom
            )

            insets
        }

        val keyToHighlight = arguments?.getString("highlight_key")
        if (keyToHighlight != null) {
            val adapter = listView.adapter as? PreferenceGroupAdapter
            val position = adapter?.getPreferenceAdapterPosition(keyToHighlight) ?: -1

            if (position != -1) {
                listView.postDelayed({
                    listView.smoothScrollToPosition(position + 1)

                    listView.postDelayed({
                        val holder = listView.findViewHolderForAdapterPosition(position)
                        holder?.itemView?.let { itemView ->
                            val originalColor = itemView.background
                            itemView.setBackgroundColor(requireContext().getColor(android.R.color.system_control_highlight_light))
                            itemView.postDelayed({
                                itemView.background = originalColor
                            }, 1000)
                        }
                    }, 300)
                }, 200)
            }
        }
    }
}