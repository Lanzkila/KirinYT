package com.kirinyt.app.util

import android.content.Context
import androidx.preference.PreferenceManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.kirinyt.app.database.enums.DownloadType
import com.kirinyt.app.database.models.DownloadProfile

object DownloadProfilesStore {
    private const val KEY_PROFILES = "kirinyt_download_profiles_v1"
    private const val MAX_PROFILES = 30
    private val lock = Any()
    private val listType = object : TypeToken<List<DownloadProfile>>() {}.type
    private val gson = Gson()

    fun getProfiles(context: Context, type: DownloadType): List<DownloadProfile> =
        readAll(context)
            .filter { it.type == type && it.name.isNotBlank() }
            .sortedByDescending { it.createdAt }

    fun save(context: Context, profile: DownloadProfile): SaveResult {
        synchronized(lock) {
            val profiles = readAll(context).toMutableList()
            val existingIndex = profiles.indexOfFirst {
                it.type == profile.type && it.name.equals(profile.name, ignoreCase = true)
            }

            if (existingIndex < 0 && profiles.size >= MAX_PROFILES) {
                return SaveResult.LIMIT_REACHED
            }

            if (existingIndex >= 0) {
                profiles[existingIndex] = profile.copy(
                    id = profiles[existingIndex].id,
                    createdAt = System.currentTimeMillis()
                )
            } else {
                profiles.add(0, profile)
            }

            writeAll(context, profiles)
            return if (existingIndex >= 0) SaveResult.REPLACED else SaveResult.SAVED
        }
    }

    fun delete(context: Context, profileId: String): Boolean {
        synchronized(lock) {
            val profiles = readAll(context).toMutableList()
            val changed = profiles.removeAll { it.id == profileId }
            if (changed) writeAll(context, profiles)
            return changed
        }
    }

    private fun readAll(context: Context): List<DownloadProfile> {
        val json = PreferenceManager.getDefaultSharedPreferences(context)
            .getString(KEY_PROFILES, null) ?: return emptyList()

        return runCatching {
            gson.fromJson<List<DownloadProfile>>(json, listType).orEmpty()
                .filter { it.id.isNotBlank() && it.name.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun writeAll(context: Context, profiles: List<DownloadProfile>) {
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putString(KEY_PROFILES, gson.toJson(profiles))
            .apply()
    }

    enum class SaveResult { SAVED, REPLACED, LIMIT_REACHED }
}