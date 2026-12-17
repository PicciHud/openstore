package com.looker.droidify.ui.appList

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.R
import com.looker.droidify.databinding.ListHeaderBinding
import com.looker.droidify.utility.common.extension.performTickFeedback

/**
 * Header of the Explore and Installed lists: the name of the fixed order of the list, and the
 * filter button when there is an [onFilterClick] (Explore). The tab name is the title of the
 * toolbar.
 */
class ListHeaderAdapter(
    private val orderName: String,
    private val onFilterClick: (() -> Unit)? = null,
) : RecyclerView.Adapter<ListHeaderAdapter.ViewHolder>() {

    class ViewHolder(val binding: ListHeaderBinding) : RecyclerView.ViewHolder(binding.root)

    /** Colors the filter button, so a filtered list is not mistaken for the whole catalog. */
    var filterActive: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            // With a payload the same view is updated, without the fade of a changed item.
            notifyItemChanged(0, Unit)
        }

    override fun getItemCount(): Int = 1

    // The lists share view types with AppListAdapter (ConcatAdapter without isolated view types,
    // so its recycled view pool settings keep working): the layout id cannot clash with them.
    override fun getItemViewType(position: Int): Int = R.layout.list_header

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val binding = ListHeaderBinding.inflate(inflater, parent, false)
        onFilterClick?.let { onClick ->
            binding.filter.isVisible = true
            binding.filter.setOnClickListener {
                it.performTickFeedback()
                onClick()
            }
        }
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.binding.orderName.text = orderName
        val filter = holder.binding.filter
        filter.isActivated = filterActive
        ViewCompat.setStateDescription(
            filter,
            if (filterActive) filter.context.getString(R.string.filter_active) else null,
        )
    }
}
