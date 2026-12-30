package com.kirinyt.app.ui.adapter

import android.app.Activity
import android.content.SharedPreferences
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.paging.PagingDataAdapter
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.kirinyt.app.database.enums.DownloadType
import com.kirinyt.app.database.models.ResultItem
import com.kirinyt.app.ui.home.KirinResultCard
import com.kirinyt.app.ui.theme.KirinTheme

class HomeAdapter(
    private val onItemClickListener: OnItemClickListener,
    activity: Activity
) : PagingDataAdapter<ResultItem, HomeAdapter.ViewHolder>(DIFF_CALLBACK) {

    val checkedItems: MutableSet<Long> = mutableSetOf()
    var inverted: Boolean = false
    private val sharedPreferences: SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(activity)

    class ViewHolder(val composeView: ComposeView) : RecyclerView.ViewHolder(composeView)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val composeView = ComposeView(parent.context).apply {
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool
            )
        }
        return ViewHolder(composeView)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position) ?: return
        val itemPosition = holder.bindingAdapterPosition
        val selected = isSelected(item.id)
        val hideThumbnail = sharedPreferences
            .getStringSet("hide_thumbnails", emptySet())
            ?.contains("home") == true

        holder.composeView.setContent {
            KirinTheme {
                KirinResultCard(
                    item = item,
                    selected = selected,
                    hideThumbnail = hideThumbnail,
                    onOpen = {
                        val currentPosition = holder.bindingAdapterPosition
                        if (currentPosition == RecyclerView.NO_POSITION) return@KirinResultCard
                        if (selected || checkedItems.isNotEmpty() || inverted) {
                            toggleSelection(item.id, item, currentPosition)
                        } else {
                            onItemClickListener.onCardDetailsClick(item)
                        }
                    },
                    onLongPress = {
                        val currentPosition = holder.bindingAdapterPosition
                        if (currentPosition != RecyclerView.NO_POSITION) {
                            toggleSelection(item.id, item, currentPosition)
                        }
                    },
                    onDownloadAudio = {
                        onItemClickListener.onButtonClick(item, DownloadType.audio)
                    },
                    onLongDownloadAudio = {
                        onItemClickListener.onLongButtonClick(item, DownloadType.audio)
                    },
                    onDownloadVideo = {
                        onItemClickListener.onButtonClick(item, DownloadType.video)
                    },
                    onLongDownloadVideo = {
                        onItemClickListener.onLongButtonClick(item, DownloadType.video)
                    }
                )
            }
        }
    }

    private fun isSelected(itemId: Long): Boolean {
        return if (inverted) !checkedItems.contains(itemId) else checkedItems.contains(itemId)
    }

    private fun toggleSelection(itemId: Long, item: ResultItem, position: Int) {
        val wasSelected = isSelected(itemId)
        val nowSelected = !wasSelected

        if (inverted) {
            if (nowSelected) checkedItems.remove(itemId) else checkedItems.add(itemId)
        } else {
            if (nowSelected) checkedItems.add(itemId) else checkedItems.remove(itemId)
        }

        onItemClickListener.onCardClick(item, nowSelected)
        notifyItemChanged(position)
    }

    interface OnItemClickListener {
        fun onButtonClick(item: ResultItem, type: DownloadType?)
        fun onLongButtonClick(item: ResultItem, type: DownloadType?)
        fun onCardClick(item: ResultItem, isChecked: Boolean)
        fun onCardDetailsClick(item: ResultItem)
    }

    fun checkAll() {
        checkedItems.clear()
        inverted = true
        notifyDataSetChanged()
    }

    fun checkMultipleItems(list: List<Long>) {
        checkedItems.clear()
        inverted = false
        checkedItems.addAll(list)
        notifyDataSetChanged()
    }

    fun invertSelected() {
        inverted = !inverted
        notifyDataSetChanged()
    }

    fun getSelectedObjectsCount(totalSize: Int): Int {
        return if (inverted) totalSize - checkedItems.size else checkedItems.size
    }

    fun clearCheckedItems() {
        inverted = false
        checkedItems.clear()
        notifyDataSetChanged()
    }

    companion object {
        private val DIFF_CALLBACK: DiffUtil.ItemCallback<ResultItem> =
            object : DiffUtil.ItemCallback<ResultItem>() {
                override fun areItemsTheSame(oldItem: ResultItem, newItem: ResultItem): Boolean {
                    return oldItem.id == newItem.id
                }

                override fun areContentsTheSame(oldItem: ResultItem, newItem: ResultItem): Boolean {
                    return oldItem.url == newItem.url &&
                        oldItem.title == newItem.title &&
                        oldItem.author == newItem.author
                }
            }
    }
}
