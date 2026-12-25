package com.kidsmod.tv.launcher

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.kidsmod.tv.R

class AppAdapter(
    private val selectable: Boolean,
    private val onAppClick: (AppEntry) -> Unit
) : RecyclerView.Adapter<AppAdapter.AppViewHolder>() {

    private val items = mutableListOf<AppEntry>()
    private val selectedPackages = LinkedHashSet<String>()

    fun submitList(newItems: List<AppEntry>, selected: Set<String> = emptySet()) {
        items.clear()
        items.addAll(newItems)
        selectedPackages.clear()
        selectedPackages.addAll(selected)
        notifyDataSetChanged()
    }

    fun toggleSelection(packageName: String): Boolean {
        val added = if (selectedPackages.contains(packageName)) {
            selectedPackages.remove(packageName)
            false
        } else {
            selectedPackages.add(packageName)
            true
        }
        val index = items.indexOfFirst { it.packageName == packageName }
        if (index >= 0) {
            notifyItemChanged(index)
        }
        return added
    }

    fun getSelectedPackages(): Set<String> = selectedPackages.toSet()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_app_tile, parent, false)
        return AppViewHolder(view)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val entry = items[position]
        val isSelected = selectable && selectedPackages.contains(entry.packageName)
        holder.bind(entry, isSelected, onAppClick)
    }

    override fun getItemCount(): Int = items.size

    class AppViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivAppIcon: ImageView = itemView.findViewById(R.id.ivAppIcon)
        private val tvAppLabel: TextView = itemView.findViewById(R.id.tvAppLabel)
        private val ivSelectedBadge: ImageView = itemView.findViewById(R.id.ivSelectedBadge)

        private val bannerHeightPx = dpToPx(72)
        private val iconSizePx = itemView.resources.getDimensionPixelSize(R.dimen.app_tile_icon_size)

        init {
            itemView.setOnFocusChangeListener { view, hasFocus ->
                val targetScale = if (hasFocus) FOCUS_SCALE else 1.0f
                val targetElevation = if (hasFocus) FOCUS_ELEVATION_PX else 0f
                view.elevation = targetElevation
                view.animate()
                    .scaleX(targetScale)
                    .scaleY(targetScale)
                    .setDuration(FOCUS_ANIM_DURATION_MS)
                    .start()
            }
        }

        fun bind(entry: AppEntry, isSelected: Boolean, onAppClick: (AppEntry) -> Unit) {
            tvAppLabel.text = entry.label
            ivAppIcon.setImageDrawable(entry.icon)

            val lp = ivAppIcon.layoutParams
            if (entry.isBanner) {
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = bannerHeightPx
            } else {
                lp.width = iconSizePx
                lp.height = iconSizePx
            }
            ivAppIcon.layoutParams = lp

            itemView.isSelected = isSelected
            ivSelectedBadge.visibility = if (isSelected) View.VISIBLE else View.GONE

            // Synchronize scale and elevation for recycled views.
            val focused = itemView.isFocused
            itemView.animate().cancel()
            itemView.scaleX = if (focused) FOCUS_SCALE else 1.0f
            itemView.scaleY = if (focused) FOCUS_SCALE else 1.0f
            itemView.elevation = if (focused) FOCUS_ELEVATION_PX else 0f

            itemView.setOnClickListener { onAppClick(entry) }
        }

        private fun dpToPx(dp: Int): Int {
            return (dp * itemView.resources.displayMetrics.density).toInt()
        }
    }

    companion object {
        private const val FOCUS_SCALE = 1.05f
        private const val FOCUS_ELEVATION_PX = 8f
        private const val FOCUS_ANIM_DURATION_MS = 120L
    }
}
