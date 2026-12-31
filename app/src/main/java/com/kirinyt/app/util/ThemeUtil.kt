package com.kirinyt.app.util

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Build
import android.text.Spanned
import android.util.TypedValue
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.text.HtmlCompat
import androidx.core.text.parseAsHtml
import androidx.preference.PreferenceManager
import com.kirinyt.app.MainActivity
import com.kirinyt.app.R
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions


object ThemeUtil {

    private val activities = mutableListOf<Activity>()

    fun init(app: Application) {
        app.registerActivityLifecycleCallbacks(object: Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(p0: Activity, p1: Bundle?) {
                activities.add(p0)
            }

            override fun onActivityStarted(p0: Activity) {

            }

            override fun onActivityResumed(p0: Activity) {

            }

            override fun onActivityPaused(p0: Activity) {

            }

            override fun onActivityStopped(p0: Activity) {

            }

            override fun onActivitySaveInstanceState(p0: Activity, p1: Bundle) {

            }

            override fun onActivityDestroyed(p0: Activity) {
                activities.remove(p0)
            }
        })

    }

    sealed class AppIcon(
        @StringRes val nameResource: Int,
        @DrawableRes val iconResource: Int,
        val activityAlias: String
    ) {
        object Default : AppIcon(R.string.defaultValue, R.mipmap.ic_launcher, "Default")
        object Fox : AppIcon(R.string.icon_fox, R.mipmap.ic_launcher_light, "LightIcon")
        object Phoenix : AppIcon(R.string.icon_phoenix, R.mipmap.ic_launcher_dark, "DarkIcon")
        object Koi : AppIcon(R.string.icon_koi, R.mipmap.ic_launcher_blue, "BlueIcon")
        object GuardianLion : AppIcon(R.string.icon_guardian_lion, R.mipmap.ic_launcher_green, "GreenIcon")
        object Serpent : AppIcon(R.string.icon_serpent, R.mipmap.ic_launcher_serpent, "SerpentIcon")
    }

    val availableIcons = listOf(
        AppIcon.Default,
        AppIcon.Fox,
        AppIcon.Phoenix,
        AppIcon.Koi,
        AppIcon.GuardianLion,
        AppIcon.Serpent,
    )

    fun recreateMain() {
        activities.firstOrNull { it.javaClass == MainActivity::class.java }?.recreate()
    }

    fun recreateAllActivities() {
        activities.forEach {
            it.recreate()
        }
    }

    fun updateThemes() {
        activities.forEach {
            updateTheme(it)
            it.recreate()
        }
    }

    fun updateTheme(activity: Activity) {
        val sharedPreferences = PreferenceManager.getDefaultSharedPreferences(activity)

        val theme = sharedPreferences.getString("kirinyt_theme", "System")!!
        val nightMode = when (theme) {
            "Light" -> AppCompatDelegate.MODE_NIGHT_NO
            "Dark" -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        // Resolve the selected mode before reading accent resources from values/values-night.
        AppCompatDelegate.setDefaultNightMode(nightMode)

        when (sharedPreferences.getString("theme_accent", "blue")) {
            "Default" -> {
                DynamicColors.applyToActivityIfAvailable(activity)
                activity.setTheme(R.style.BaseTheme)
            }
            "custom" -> {
                activity.setTheme(R.style.BaseTheme)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val customSeed = sharedPreferences.getInt(
                        "custom_theme_color",
                        0xFF6750A4.toInt()
                    )
                    DynamicColors.applyToActivityIfAvailable(
                        activity,
                        DynamicColorsOptions.Builder()
                            .setContentBasedSource(customSeed)
                            .build()
                    )
                } else {
                    activity.setTheme(R.style.Theme_Blue)
                }
            }
            "blue" -> activity.setTheme(R.style.Theme_Blue)
            "red" -> activity.setTheme(R.style.Theme_Red)
            "green" -> activity.setTheme(R.style.Theme_Green)
            "purple" -> activity.setTheme(R.style.Theme_Purple)
            "yellow" -> activity.setTheme(R.style.Theme_Yellow)
            "orange" -> activity.setTheme(R.style.Theme_Orange)
            "monochrome" -> activity.setTheme(R.style.Theme_Monochrome)
        }

        if (sharedPreferences.getBoolean("high_contrast", false)) {
            activity.theme.applyStyle(R.style.Pure, true)
        }


        val iconMode = sharedPreferences.getString("kirinyt_icon", "Default")!!
        updateAppIcon(activity,theme, iconMode)
    }

    fun getThemeColor(context: Context, colorCode: Int): Int {
        val sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
        val accent = sharedPreferences.getString("theme_accent", "blue")
        return if (accent == "blue"){
            "d43c3b".toInt(16)
        }else{
            val value = TypedValue()
            context.theme.resolveAttribute(colorCode, value, true)
            value.data
        }

    }

    /**
     * Get the styled app name
     */
    fun getStyledAppName(context: Context): Spanned {
        val colorPrimary = getThemeColor(context, androidx.appcompat.R.attr.colorPrimaryDark)
        val hexColor = "#%06X".format(0xFFFFFF and colorPrimary)
        return "<span style='color:$hexColor';>Kirin</span>YT"
            .parseAsHtml(HtmlCompat.FROM_HTML_MODE_COMPACT)
    }


    fun updateAppIcon(activity: Activity, theme: String, appIconMode: String) {
        val targetAlias = when (appIconMode.lowercase()) {
            "lighticon" -> "LightIcon"
            "darkicon" -> "DarkIcon"
            "blueicon" -> "BlueIcon"
            "greenicon" -> "GreenIcon"
            "serpenticon" -> "SerpentIcon"
            else -> "Default"
        }

        val packageManager = activity.packageManager

        packageManager.setComponentEnabledSetting(
            ComponentName(activity.packageName, "com.kirinyt.app.$targetAlias"),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )

        availableIcons.forEach { appIcon ->
            if (appIcon.activityAlias == targetAlias) return@forEach
            packageManager.setComponentEnabledSetting(
                ComponentName(activity.packageName, "com.kirinyt.app.${appIcon.activityAlias}"),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }}