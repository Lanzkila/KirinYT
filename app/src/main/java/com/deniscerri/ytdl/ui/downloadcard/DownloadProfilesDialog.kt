package com.kirinyt.app.ui.downloadcard

import android.app.Activity
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.widget.AutoCompleteTextView
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.kirinyt.app.R
import com.kirinyt.app.database.models.DownloadItem
import com.kirinyt.app.database.models.DownloadProfile
import com.kirinyt.app.util.DownloadProfilesStore
import com.kirinyt.app.util.Extensions.createBadge
import com.kirinyt.app.util.FileUtil
import java.io.File

object DownloadProfilesDialog {
    fun show(activity: Activity, item: DownloadItem, onApplied: () -> Unit) {
        val profiles = DownloadProfilesStore.getProfiles(activity, item.type)
        val entries = arrayOf(activity.getString(R.string.save_current_profile)) +
            profiles.map { it.name }.toTypedArray()

        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.download_profiles)
            .setItems(entries) { _, index ->
                if (index == 0) promptSave(activity, item)
                else showProfileActions(activity, item, profiles[index - 1], onApplied)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun promptSave(activity: Activity, item: DownloadItem) {
        val nameInput = EditText(activity).apply {
            hint = activity.getString(R.string.profile_name)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            filters = arrayOf(InputFilter.LengthFilter(32))
            maxLines = 1
        }

        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.save_current_profile)
            .setMessage(R.string.profile_replace_confirmation)
            .setView(nameInput)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save_profile, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = nameInput.text?.toString()?.trim().orEmpty()
                if (name.isBlank()) {
                    nameInput.error = activity.getString(R.string.profile_name_required)
                    return@setOnClickListener
                }

                when (DownloadProfilesStore.save(
                    activity,
                    DownloadProfile.fromDownloadItem(name, item)
                )) {
                    DownloadProfilesStore.SaveResult.SAVED,
                    DownloadProfilesStore.SaveResult.REPLACED -> {
                        Toast.makeText(activity, R.string.profile_saved, Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    }
                    DownloadProfilesStore.SaveResult.LIMIT_REACHED -> {
                        nameInput.error = activity.getString(R.string.profiles_limit)
                    }
                }
            }
        }
        dialog.show()
    }

    private fun showProfileActions(
        activity: Activity,
        item: DownloadItem,
        profile: DownloadProfile,
        onApplied: () -> Unit
    ) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(profile.name)
            .setMessage(R.string.apply_profile_description)
            .setPositiveButton(R.string.apply_profile) { _, _ ->
                runCatching {
                    profile.applyTo(item)
                    onApplied()
                    Toast.makeText(activity, R.string.profile_applied, Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(
                        activity,
                        it.message ?: activity.getString(R.string.profile_type_mismatch),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .setNeutralButton(R.string.delete_profile) { _, _ ->
                MaterialAlertDialogBuilder(activity)
                    .setTitle(R.string.delete_profile)
                    .setMessage(R.string.profile_delete_confirmation)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.delete_profile) { _, _ ->
                        if (DownloadProfilesStore.delete(activity, profile.id)) {
                            Toast.makeText(activity, R.string.profile_deleted, Toast.LENGTH_SHORT).show()
                        }
                    }
                    .show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    fun refreshAudioUi(view: View, activity: Activity, item: DownloadItem) {
        view.findViewById<AutoCompleteTextView>(R.id.container_textview)
            .setText(item.container.ifBlank { activity.getString(R.string.defaultValue) }, false)
        view.findViewById<Chip>(R.id.thumbnail).createBadge(
            activity,
            listOf(item.audioPreferences.embedThumb, item.audioPreferences.cropThumb == true).count { it }
        )
        view.findViewById<Chip>(R.id.split_by_chapters).isChecked = item.audioPreferences.splitByChapters
        view.findViewById<Chip>(R.id.audio_bitrate).text =
            if (item.audioPreferences.bitrate.isBlank()) activity.getString(R.string.bitrate)
            else activity.getString(R.string.bitrate) + " (${item.audioPreferences.bitrate})"
        view.findViewById<Chip>(R.id.sponsorblock_filters)
            .createBadge(activity, item.audioPreferences.sponsorBlockFilters.count { it.isNotBlank() })
        view.findViewById<Chip>(R.id.extra_commands)
            .createBadge(activity, if (item.extraCommands.isBlank()) 0 else 1)
        view.findViewById<Chip>(R.id.cut).createBadge(activity, 0)
        refreshOutputPath(view, activity, item)
    }

    fun refreshVideoUi(view: View, activity: Activity, item: DownloadItem) {
        view.findViewById<AutoCompleteTextView>(R.id.container_textview)
            .setText(item.container.ifBlank { activity.getString(R.string.defaultValue) }, false)
        view.findViewById<View>(R.id.downloadContainer).isEnabled =
            !item.videoPreferences.compatibilityMode
        view.findViewById<Chip>(R.id.thumbnail).createBadge(
            activity,
            listOf(item.SaveThumb, item.videoPreferences.embedThumbnail).count { it }
        )
        view.findViewById<Chip>(R.id.chapters).createBadge(
            activity,
            listOf(item.videoPreferences.addChapters, item.videoPreferences.splitByChapters).count { it }
        )
        view.findViewById<Chip>(R.id.adjust_subtitles).createBadge(
            activity,
            listOf(
                item.videoPreferences.embedSubs,
                item.videoPreferences.writeSubs,
                item.videoPreferences.writeAutoSubs
            ).count { it }
        )
        view.findViewById<Chip>(R.id.remove_audio).isChecked = item.videoPreferences.removeAudio
        view.findViewById<Chip>(R.id.sponsorblock_filters)
            .createBadge(activity, item.videoPreferences.sponsorBlockFilters.count { it.isNotBlank() })
        view.findViewById<Chip>(R.id.extra_commands)
            .createBadge(activity, if (item.extraCommands.isBlank()) 0 else 1)
        view.findViewById<Chip>(R.id.cut).createBadge(activity, 0)
        refreshOutputPath(view, activity, item)
    }

    private fun refreshOutputPath(view: View, activity: Activity, item: DownloadItem) {
        view.findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.outputPath)
            .editText?.setText(FileUtil.formatPath(item.downloadPath), TextView.BufferType.EDITABLE)
        val free = FileUtil.convertFileSize(File(FileUtil.formatPath(item.downloadPath)).freeSpace)
        view.findViewById<TextView>(R.id.freespace).apply {
            text = activity.getString(R.string.freespace) + ": " + free
            visibility = if (free == "?") View.GONE else View.VISIBLE
        }
    }
}