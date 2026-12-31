package com.kirinyt.app.ui.more.settings

import androidx.preference.Preference

/**
 * Backup actions are handled by BackupSettingsFragment because they require
 * document pickers and database operations.
 */
object BackupSettingsModule : SettingModule {
    override fun bindLogic(pref: Preference, host: SettingHost) = Unit
}
