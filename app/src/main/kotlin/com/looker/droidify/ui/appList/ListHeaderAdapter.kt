package com.looker.droidify.ui.appList

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.R
import com.looker.droidify.databinding.ListHeaderBinding
import com.looker.droidify.datastore.extension.sortOrderName
import com.looker.droidify.datastore.model.SortOrder

/**
 * Header of the Explore and Installed lists: the large title of the tab, then the name of the
 * active sort order and See all, which opens the choice of the sort order.
 */
class ListHeaderAdapter(
    private val title: String,
    private val onSortClick: () -> Unit,
) : RecyclerView.Adapter<ListHeaderAdapter.ViewHolder>() {

    class ViewHolder(val binding: ListHeaderBinding) : RecyclerView.ViewHolder(binding.root)

    var sortOrder: SortOrder? = null
        set(value) {
            if (field != value) {
                field = value
                notifyItemChanged(0)
            }
        }

    override fun getItemCount(): Int = 1

    // The lists share view types with AppListAdapter (ConcatAdapter without isolated view types,
    // so its recycled view pool settings keep working): the layout id cannot clash with them.
    override fun getItemViewType(position: Int): Int = R.layout.list_header

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return ViewHolder(ListHeaderBinding.inflate(inflater, parent, false)).apply {
            binding.seeAll.setOnClickListener { onSortClick() }
            // On short screens (phones in landscape) the title only repeats the selected tab.
            binding.listTitle.isVisible = parent.resources.getBoolean(R.bool.list_title_visible)
        }
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.binding.listTitle.text = title
        holder.binding.sortName.text = holder.itemView.context.sortOrderName(sortOrder ?: return)
    }
}
