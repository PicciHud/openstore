package com.looker.droidify.ui.appList

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.R
import com.looker.droidify.databinding.ListHeaderBinding

/**
 * Header of the Explore and Installed lists: the name of the fixed order of the list. The tab name
 * is the title of the toolbar.
 */
class ListHeaderAdapter(
    private val orderName: String,
) : RecyclerView.Adapter<ListHeaderAdapter.ViewHolder>() {

    class ViewHolder(val binding: ListHeaderBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemCount(): Int = 1

    // The lists share view types with AppListAdapter (ConcatAdapter without isolated view types,
    // so its recycled view pool settings keep working): the layout id cannot clash with them.
    override fun getItemViewType(position: Int): Int = R.layout.list_header

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return ViewHolder(ListHeaderBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.binding.root.text = orderName
    }
}
