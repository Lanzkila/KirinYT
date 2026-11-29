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
import com.kirinyt.app.database.models.GithubRelease
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import io.noties.markwon.AbstractMarkwonPlugin
import io.noties.markwon.Markwon
import io.noties.markwon.MarkwonConfiguration
import java.text.SimpleDateFormat
import java.util.Locale

class ChangelogAdapter(
    private val activity: Activity
) : ListAdapter<GithubRelease, ChangelogAdapter.ViewHolder>(DIFF_CALLBACK) {

    private var latestReleaseTag: String? = null
    private val expandedTags = mutableSetOf<String>()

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
        val expandButton: MaterialButton = itemView.findViewById(R.id.expand_button)
        val assetsTitle: TextView = itemView.findViewById(R.id.assets_title)
        val assets: ChipGroup = itemView.findViewById(R.id.assets)
        val openReleaseButton: MaterialButton = itemView.findViewById(R.id.open_release_button)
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

        val body = release.body.orEmpty()
        markwon.setMarkdown(holder.content, body)
        val canExpand = body.length > 360 || body.count { it == '\n' } >= 5
        val isExpanded = expandedTags.contains(release.tag_name)
        holder.content.maxLines = if (isExpanded) Int.MAX_VALUE else 8
        holder.content.ellipsize = if (canExpand && !isExpanded) android.text.TextUtils.TruncateAt.END else null
        holder.expandButton.visibility = if (canExpand) View.VISIBLE else View.GONE
        holder.expandButton.setText(
            if (isExpanded) R.string.changelog_show_less else R.string.changelog_show_more
        )
        holder.expandButton.setIconResource(
            if (isExpanded) R.drawable.baseline_expand_less_24
            else R.drawable.baseline_expand_more_24
        )
        holder.expandButton.setOnClickListener {
            if (isExpanded) expandedTags.remove(release.tag_name)
            else expandedTags.add(release.tag_name)
            notifyItemChanged(holder.bindingAdapterPosition)
        }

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

        holder.openReleaseButton.setOnClickListener {
            openUrl(release.html_url)
        }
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
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<GithubRelease>() {
            override fun areItemsTheSame(
                oldItem: GithubRelease,
                newItem: GithubRelease
            ): Boolean = oldItem.html_url == newItem.html_url

            override fun areContentsTheSame(
                oldItem: GithubRelease,
                newItem: GithubRelease
            ): Boolean = oldItem == newItem
        }
    }
}
