package com.looker.droidify.ui.appList

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.R
import com.looker.droidify.databinding.ExploreHeaderBinding
import com.looker.droidify.databinding.ListHeaderBinding
import com.looker.droidify.utility.common.extension.performTickFeedback
import kotlinx.coroutines.CoroutineScope

/** Explore includes the rail above its sort order. Installed only needs the order label. */
internal class ListHeaderAdapter(
    private val scope: CoroutineScope,
    private val lifecycle: Lifecycle,
    private val open: (NewApp) -> Unit,
    private val seeAll: () -> Unit,
    private val orderName: String,
    private val onFilterClick: (() -> Unit)? = null,
) : RecyclerView.Adapter<ListHeaderAdapter.ViewHolder>() {

    class ViewHolder(
        val binding: ListHeaderBinding,
        root: ViewGroup,
        val rail: NewAppsRail?,
    ) : RecyclerView.ViewHolder(root)

    var page = 0

    // A mid-list restore still has a temporary top layout while its rows load.
    // Keep the latest apps, but do not bind the rail until the saved position is restored.
    var deferAppsUntilRestore = false
        set(value) {
            if (field == value) return
            field = value
            if (!searching) notifyItemChanged(0, Unit)
        }

    var searching = false
        set(value) {
            if (field == value) return
            field = value
            if (value) notifyItemRemoved(0) else notifyItemInserted(0)
        }

    var apps: List<NewApp>? = null
        set(value) {
            if (field == value) return
            if (!field.isNullOrEmpty() && field?.firstOrNull()?.item?.packageName != value?.firstOrNull()?.item?.packageName) {
                page = 0
            }
            field = value
            if (!searching) notifyItemChanged(0, Unit)
        }

    /** Colors the filter button, so a filtered list is not mistaken for the whole catalog. */
    var filterActive: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            // With a payload the same view is updated, without the fade of a changed item.
            if (!searching) notifyItemChanged(0, Unit)
        }

    override fun getItemCount(): Int = if (searching) 0 else 1

    // The lists share view types with AppListAdapter (ConcatAdapter without isolated view types,
    // so its recycled view pool settings keep working): the layout id cannot clash with them.
    override fun getItemViewType(position: Int): Int = R.layout.list_header

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val explore = if (onFilterClick != null) ExploreHeaderBinding.inflate(inflater, parent, false) else null
        val binding = explore?.heading ?: ListHeaderBinding.inflate(inflater, parent, false)
        val rail = explore?.let { NewAppsRail(it, scope, lifecycle, open, seeAll) { index -> page = index } }
        onFilterClick?.let { onClick ->
            binding.filter.isVisible = true
            binding.filter.setOnClickListener {
                it.performTickFeedback()
                onClick()
            }
        }
        return ViewHolder(binding, explore?.root ?: binding.root, rail)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        if (holder.rail == null) holder.binding.orderName.text = orderName
        holder.rail?.bind(if (deferAppsUntilRestore) null else apps, filterActive, page)
        val filter = holder.binding.filter
        filter.isActivated = filterActive
        ViewCompat.setStateDescription(
            filter,
            if (filterActive) filter.context.getString(R.string.filter_active) else null,
        )
    }
}
