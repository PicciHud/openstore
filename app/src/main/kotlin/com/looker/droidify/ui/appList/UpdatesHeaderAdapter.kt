package com.looker.droidify.ui.appList

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.R
import com.looker.droidify.databinding.UpdatesHeaderBinding
import com.looker.droidify.network.DataSize

/** The large title of the Updates list, with the number of updates and their total size. */
class UpdatesHeaderAdapter : RecyclerView.Adapter<UpdatesHeaderAdapter.ViewHolder>() {

    class ViewHolder(val binding: UpdatesHeaderBinding) : RecyclerView.ViewHolder(binding.root)

    /** Number of updates and their total size in bytes, or null while the list is loading. */
    var summary: Pair<Int, Long>? = null
        set(value) {
            if (field != value) {
                field = value
                notifyItemChanged(0)
            }
        }

    override fun getItemCount(): Int = 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return ViewHolder(UpdatesHeaderBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val (count, size) = summary ?: (0 to 0L)
        holder.binding.updatesSummary.text = if (count == 0) {
            ""
        } else {
            holder.itemView.resources.getQuantityString(
                R.plurals.updates_summary,
                count,
                count,
                DataSize(size).toString(),
            )
        }
    }
}
