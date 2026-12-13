package com.looker.droidify.ui.appList

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.R
import com.looker.droidify.databinding.UpdatesHeaderBinding
import com.looker.droidify.network.DataSize
import com.looker.droidify.widget.showProgress

private const val PAYLOAD_REFRESH = "refresh"

/** The large title of the Updates list, with the number of updates and their total size. */
class UpdatesHeaderAdapter : RecyclerView.Adapter<UpdatesHeaderAdapter.ViewHolder>() {

    class ViewHolder(val binding: UpdatesHeaderBinding) : RecyclerView.ViewHolder(binding.root)

    /** Number of updates and their total size in bytes, or null while the list is loading. */
    var summary: Pair<Int, Long>? = null
        set(value) {
            if (field != value) {
                field = value
                // A payload lets the item animator reuse the header in place: without it the
                // header cross-fades (flashes) at every progress update.
                notifyItemChanged(0, PAYLOAD_REFRESH)
            }
        }

    /** The updates that are downloading or installing, or null when none are. */
    var activity: UpdatesActivity? = null
        set(value) {
            if (field != value) {
                field = value
                // A payload lets the item animator reuse the header in place: without it the
                // header cross-fades (flashes) at every progress update.
                notifyItemChanged(0, PAYLOAD_REFRESH)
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
        val activity = activity
        holder.binding.updatesActivity.isVisible = activity != null
        if (activity != null) {
            holder.binding.updatesActivityTitle.text = holder.itemView.resources.getQuantityString(
                R.plurals.updating_apps,
                activity.count,
                activity.count,
            )
            holder.binding.updatesActivityProgress.showProgress(activity.current?.percent)
        }
    }
}
