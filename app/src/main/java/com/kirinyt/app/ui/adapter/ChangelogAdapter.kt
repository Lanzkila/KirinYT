package com.kirinyt.app.ui.adapter

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.kirinyt.app.R
import com.kirinyt.app.ui.more.settings.updating.ChangelogRelease
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import io.noties.markwon.AbstractMarkwonPlugin
import io.noties.markwon.Markwon
import io.noties.markwon.MarkwonConfiguration
import java.text.SimpleDateFormat
import java.util.Locale

class ChangelogAdapter(
    private val activity: Activity
) : ListAdapter<ChangelogRelease, ChangelogAdapter.ViewHolder>(DIFF_CALLBACK) {

    private var latestReleaseTag: String? = null

    private val markwon: Markwon by lazy(LazyThreadSafetyMode.NONE) {
        Markwon.builder(activity)
            .usePlugin(object : AbstractMarkwonPlugin() {
                override fun configureConfiguration(builder: MarkwonConfiguration.Builder) {
                    builder.linkResolver { _, link ->
                        openUrl(link)
                    }
                }
            })
            .build()
    }

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val version: TextView = itemView.findViewById(R.id.version)
        val date: TextView = itemView.findViewById(R.id.date)
        val latestBadge: TextView = itemView.findViewById(R.id.badge_latest)
        val typeBadge: TextView = itemView.findViewById(R.id.badge_type)
        val content: TextView = itemView.findViewById(R.id.content)
        val assetsTitle: TextView = itemView.findViewById(R.id.assets_title)
        val assets: ChipGroup = itemView.findViewById(R.id.assets)
    }

    fun setLatestReleaseTag(tag: String?) {
        if (latestReleaseTag != tag) {
            latestReleaseTag = tag
            notifyItemRangeChanged(0, itemCount)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.changelog_item, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val release = getItem(position)
        holder.version.text = release.tag_name
        holder.date.text = SimpleDateFormat(
            DateFormat.getBestDateTimePattern(Locale.getDefault(), "ddMMMyyyy"),
            Locale.getDefault()
        ).format(release.published_at)

        holder.latestBadge.visibility =
            if (release.tag_name == latestReleaseTag) View.VISIBLE else View.GONE
        holder.typeBadge.setText(
            if (release.prerelease) R.string.changelog_release_beta
            else R.string.changelog_release_stable
        )

        // Display the complete release notes without extra expand/collapse controls.
        markwon.setMarkdown(holder.content, release.body.orEmpty())

        // Keep the existing downloadable asset chips from the original changelog.
        holder.assets.removeAllViews()
        release.assets.forEach { asset ->
            val chip = Chip(activity).apply {
                text = assetLabel(asset.name)
                contentDescription = asset.name
                isCheckable = false
                isClickable = true
                isFocusable = true
                setEnsureMinTouchTargetSize(false)
                setOnClickListener { openUrl(asset.browser_download_url) }
            }
            holder.assets.addView(chip)
        }
        val hasAssets = release.assets.isNotEmpty()
        holder.assetsTitle.visibility = if (hasAssets) View.VISIBLE else View.GONE
        holder.assets.visibility = if (hasAssets) View.VISIBLE else View.GONE
    }

    private fun assetLabel(fileName: String): String {
        val name = fileName.lowercase(Locale.ROOT)
        if (name.endsWith(".apk")) {
            return when {
                "arm64-v8a" in name -> "ARM64 APK"
                "armeabi-v7a" in name -> "ARMv7 APK"
                "x86_64" in name -> "x86_64 APK"
                "x86" in name -> "x86 APK"
                "universal" in name -> "Universal APK"
                else -> "APK"
            }
        }
        if ("sha256" in name || "checksum" in name) {
            return activity.getString(R.string.changelog_asset_checksums)
        }
        return fileName.substringAfterLast('/').take(28)
    }

    private fun openUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            ContextCompat.startActivity(activity, intent, null)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(activity, R.string.no_browser_found, Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(activity, R.string.no_browser_found, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<ChangelogRelease>() {
            override fun areItemsTheSame(
                oldItem: ChangelogRelease,
                newItem: ChangelogRelease
            ): Boolean = oldItem.html_url == newItem.html_url

            override fun areContentsTheSame(
                oldItem: ChangelogRelease,
                newItem: ChangelogRelease
            ): Boolean = oldItem == newItem
        }
    }
}
