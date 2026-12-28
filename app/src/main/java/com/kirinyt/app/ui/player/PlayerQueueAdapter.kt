package com.kirinyt.app.ui.player

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.recyclerview.widget.RecyclerView
import com.kirinyt.app.R

class PlayerQueueAdapter(
    private val onItemClick: (Int) -> Unit
) : RecyclerView.Adapter<PlayerQueueAdapter.QueueViewHolder>() {

    private var items: List<MediaItem> = emptyList()
    private var currentIndex: Int = -1

    fun submitItems(newItems: List<MediaItem>, playingIndex: Int) {
        items = newItems.toList()
        currentIndex = playingIndex
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): QueueViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.player_queue_item, parent, false)
        return QueueViewHolder(view)
    }

    override fun onBindViewHolder(holder: QueueViewHolder, position: Int) {
        val item = items[position]
        val title = item.mediaMetadata.title?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: holder.itemView.context.getString(R.string.player_track_number, position + 1)

        holder.title.text = title
        holder.subtitle.text = item.mediaMetadata.artist?.toString().orEmpty()
        holder.subtitle.visibility = if (holder.subtitle.text.isBlank()) View.GONE else View.VISIBLE
        holder.itemView.isSelected = position == currentIndex
        holder.itemView.contentDescription = if (position == currentIndex) {
            holder.itemView.context.getString(R.string.player_now_playing, title)
        } else {
            title
        }
        holder.itemView.setOnClickListener {
            val adapterPosition = holder.bindingAdapterPosition
            if (adapterPosition != RecyclerView.NO_POSITION) onItemClick(adapterPosition)
        }
    }

    override fun getItemCount(): Int = items.size

    class QueueViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.player_queue_title)
        val subtitle: TextView = view.findViewById(R.id.player_queue_subtitle)
    }
}