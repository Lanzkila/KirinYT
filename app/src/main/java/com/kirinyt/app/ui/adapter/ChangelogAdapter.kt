package com.kirinyt.app.ui.adapter

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.kirinyt.app.R
import com.kirinyt.app.ui.more.settings.updating.ChangelogRelease
import com.google.android.material.card.MaterialCardView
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
        val buildBadge: TextView = itemView.findViewById(R.id.badge_build)
        val typeBadge: TextView = itemView.findViewById(R.id.badge_type)
        val notesDivider: View = itemView.findViewById(R.id.notes_divider)
        val content: TextView = itemView.findViewById(R.id.content)
        val assetsTitle: TextView = itemView.findViewById(R.id.assets_title)
        val assets: GridLayout = itemView.findViewById(R.id.assets)
    }

    fun setLatestReleaseTag(tag: String?) {
        if (latestReleaseTag != tag) {
            latestReleaseTag = tag
            if (itemCount > 0) notifyItemRangeChanged(0, itemCount)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.changelog_item, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val release = getItem(position)
        holder.version.text = release.displayVersion
        holder.date.text = SimpleDateFormat(
            DateFormat.getBestDateTimePattern(Locale.getDefault(), "ddMMMyyyy"),
            Locale.getDefault()
        ).format(release.releaseDate)

        holder.latestBadge.visibility =
            if (release.tag_name == latestReleaseTag) View.VISIBLE else View.GONE
        release.legacyBuildNumber?.let { build ->
            holder.buildBadge.text = activity.getString(R.string.changelog_build_badge, build)
            holder.buildBadge.visibility = View.VISIBLE
        } ?: run {
            holder.buildBadge.visibility = View.GONE
        }
        holder.typeBadge.setText(
            if (release.prerelease) R.string.changelog_release_prerelease
            else R.string.changelog_release_stable
        )

        val showReleaseNotes = !release.prerelease
        holder.notesDivider.visibility = if (showReleaseNotes) View.VISIBLE else View.GONE
        holder.content.visibility = if (showReleaseNotes) View.VISIBLE else View.GONE
        if (showReleaseNotes) {
            markwon.setMarkdown(
                holder.content,
                release.body.orEmpty().ifBlank {
                    activity.getString(R.string.changelog_no_notes)
                }
            )
        }

        bindAssets(holder, release)

    }

    private fun bindAssets(holder: ViewHolder, release: ChangelogRelease) {
        holder.assets.removeAllViews()
        val assets = release.assets.orEmpty()
        val apkCount = assets.count { it.name.endsWith(".apk", ignoreCase = true) }
        val featuredApkIndex = if (apkCount % 2 == 1) {
            assets.indexOfFirst { it.name.endsWith(".apk", ignoreCase = true) }
        } else {
            -1
        }

        assets.forEachIndexed { index, asset ->
            val isApk = asset.name.endsWith(".apk", ignoreCase = true)
            val title = assetLabel(asset.name)
            val size = asset.size.takeIf { it > 0L }
                ?.let { Formatter.formatFileSize(activity, it) }
                .orEmpty()
            val card = LayoutInflater.from(activity)
                .inflate(R.layout.changelog_asset_card, holder.assets, false) as MaterialCardView

            card.findViewById<TextView>(R.id.asset_title).text = title
            card.findViewById<TextView>(R.id.asset_size).apply {
                text = size
                isVisible = size.isNotBlank()
            }
            card.contentDescription = listOf(title, size)
                .filter { it.isNotBlank() }
                .joinToString(", ")
            card.setOnClickListener { openUrl(asset.browser_download_url) }

            val span = if (!isApk || index == featuredApkIndex) 2 else 1
            val params = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED),
                GridLayout.spec(GridLayout.UNDEFINED, span, GridLayout.FILL, 1f)
            ).apply {
                width = 0
                height = ViewGroup.LayoutParams.WRAP_CONTENT
                val margin = dp(5)
                setMargins(margin, margin, margin, margin)
            }
            holder.assets.addView(card, params)
        }

        val hasAssets = assets.isNotEmpty()
        holder.assetsTitle.isVisible = hasAssets
        holder.assets.isVisible = hasAssets
    }

    private fun dp(value: Int): Int =
        (value * activity.resources.displayMetrics.density + 0.5f).toInt()

    private fun assetLabel(fileName: String): String {
        val name = fileName.lowercase(Locale.ROOT)
        if (name.endsWith(".apk")) {
            return when {
                "arm64-v8a" in name -> "ARM64 APK"
                "armeabi-v7a" in name -> "ARMv7 APK"
                "x86_64" in name -> "x86_64 APK"
                "universal" in name -> "Universal APK"
                "x86" in name -> "x86 APK"
                else -> "APK"
            }
        }
        if ("sha256" in name || "checksum" in name) {
            return activity.getString(R.string.changelog_asset_checksums)
        }
        return fileName.substringAfterLast('/').take(28)
    }

    private fun openUrl(url: String) {
        val uri = runCatching { Uri.parse(url) }.getOrNull()
        val scheme = uri?.scheme
        if (uri == null || scheme == null || scheme !in VALID_LINK_SCHEMES || uri.host.isNullOrBlank()) {
            Toast.makeText(activity, R.string.no_browser_found, Toast.LENGTH_SHORT).show()
            return
        }

        try {
            ContextCompat.startActivity(
                activity,
                Intent(Intent.ACTION_VIEW, uri),
                null
            )
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(activity, R.string.no_browser_found, Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(activity, R.string.no_browser_found, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private val VALID_LINK_SCHEMES = setOf("http", "https")

        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<ChangelogRelease>() {
            override fun areItemsTheSame(
                oldItem: ChangelogRelease,
                newItem: ChangelogRelease
            ): Boolean = oldItem.tag_name == newItem.tag_name

            override fun areContentsTheSame(
                oldItem: ChangelogRelease,
                newItem: ChangelogRelease
            ): Boolean = oldItem == newItem
        }
    }
}
