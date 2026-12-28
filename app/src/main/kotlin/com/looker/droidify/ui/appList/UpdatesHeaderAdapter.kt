package com.looker.droidify.ui.appList

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.R
import com.looker.droidify.databinding.UpdatesHeaderBinding
import com.looker.droidify.model.ProductItem
import com.looker.droidify.network.DataSize
import com.looker.droidify.widget.showProgress

private const val PAYLOAD_REFRESH = "refresh"
private const val SIGNER_NAMES_SHOWN = 3

/** The first app names, then an ellipsis when there are more. */
internal fun signerNames(names: List<String>): String {
    val shown = names.take(SIGNER_NAMES_SHOWN).joinToString(", ")
    return if (names.size > SIGNER_NAMES_SHOWN) "$shown, …" else shown
}

/**
 * Header of the Updates list: the number of updates and their total size, the
 * updates in progress, and the updates hidden because their signer changed.
 */
class UpdatesHeaderAdapter(
    private val onSignerMismatchesClick: (List<ProductItem>) -> Unit,
) : RecyclerView.Adapter<UpdatesHeaderAdapter.ViewHolder>() {

    class ViewHolder(val binding: UpdatesHeaderBinding) : RecyclerView.ViewHolder(binding.root)

    /** Number of updates and their total size in bytes, or null while the list is loading. */
    var summary: Pair<Int, Long>? = null
        set(value) {
            if (field != value) {
                field = value
                // A payload lets the item animator reuse the header in place: without it the
                // header cross-fades (flashes) at every progress update.
                if (!searching) notifyItemChanged(0, PAYLOAD_REFRESH)
            }
        }

    /** The updates that are downloading or installing, or null when none are. */
    var activity: UpdatesActivity? = null
        set(value) {
            if (field != value) {
                field = value
                // A payload lets the item animator reuse the header in place: without it the
                // header cross-fades (flashes) at every progress update.
                if (!searching) notifyItemChanged(0, PAYLOAD_REFRESH)
            }
        }

    /** Updates hidden because their signer is not the signer of the installed app. */
    var signerMismatches: List<ProductItem> = emptyList()
        set(value) {
            if (field != value) {
                field = value
                if (!searching) notifyItemChanged(0, PAYLOAD_REFRESH)
            }
        }

    var searching = false
        set(value) {
            if (field == value) return
            field = value
            if (value) notifyItemRemoved(0) else notifyItemInserted(0)
        }

    override fun getItemCount(): Int = if (searching) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return ViewHolder(UpdatesHeaderBinding.inflate(inflater, parent, false)).apply {
            binding.signerChanged.setOnClickListener { onSignerMismatchesClick(signerMismatches) }
        }
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val (count, size) = summary ?: (0 to 0L)
        holder.binding.updatesSummary.isVisible = count > 0
        if (count > 0) {
            holder.binding.updatesSummary.text = holder.itemView.resources.getQuantityString(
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
        val mismatches = signerMismatches
        holder.binding.updatesHeaderContent.isVisible =
            count > 0 || activity != null || mismatches.isNotEmpty()
        holder.binding.signerChanged.isVisible = mismatches.isNotEmpty()
        if (mismatches.isNotEmpty()) {
            val resources = holder.itemView.resources
            holder.binding.signerChangedTitle.text = resources.getQuantityString(
                R.plurals.signer_changed_title,
                mismatches.size,
                mismatches.size,
            )
            holder.binding.signerChangedBody.text = resources.getString(
                R.string.signer_changed_body,
                signerNames(mismatches.map { it.name }),
            )
        }
    }
}
