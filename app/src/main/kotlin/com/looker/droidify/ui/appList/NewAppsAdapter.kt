package com.looker.droidify.ui.appList

import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.R
import com.looker.droidify.databinding.NewAppsHeaderBinding
import com.looker.droidify.databinding.NewAppsHeadingBinding
import com.looker.droidify.databinding.ProductItemBinding
import com.looker.droidify.model.ProductFilter
import com.looker.droidify.utility.common.extension.loadAppIcon
import com.looker.droidify.widget.Segment
import com.looker.droidify.widget.applySegment
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal data class NewAppsSelection(val filter: ProductFilter, val query: String, val oldest: Boolean)

internal sealed interface NewAppsRow {
    data class Header(val count: Int, val selection: NewAppsSelection) : NewAppsRow
    data class Heading(@StringRes val title: Int, val empty: Boolean = false) : NewAppsRow
    data class App(val app: NewApp, val segment: Segment) : NewAppsRow
}

/** Use local calendar days even across daylight saving changes. The query returns newest first. */
internal fun newAppsRows(
    result: NewAppsResult,
    oldest: Boolean,
    zone: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zone),
): List<NewAppsRow> = buildList {
    val selection = NewAppsSelection(result.filter, result.query, oldest)
    add(NewAppsRow.Header(result.apps.size, selection))
    if (result.apps.isEmpty()) {
        val message = when {
            result.query.isNotEmpty() -> R.string.no_matching_applications_found
            result.filter.isActive -> R.string.no_new_apps_filtered
            else -> R.string.no_new_apps
        }
        add(NewAppsRow.Heading(message, empty = true))
    }
    val ordered = if (oldest) result.apps.asReversed() else result.apps
    val groups = ordered.groupBy {
        val date = Instant.ofEpochMilli(it.added).atZone(zone).toLocalDate()
        when (ChronoUnit.DAYS.between(date, today)) {
            0L -> R.string.new_apps_today
            1L -> R.string.new_apps_yesterday
            in 2L..6L -> R.string.new_apps_days
            else -> R.string.new_apps_week
        }
    }
    for ((title, apps) in groups) {
        add(NewAppsRow.Heading(title))
        apps.forEachIndexed { index, app ->
            add(NewAppsRow.App(app, Segment.of(index, apps.size)))
        }
    }
}

internal class NewAppsAdapter(
    private val toggleOrder: () -> Unit,
    private val open: (String) -> Unit,
) : ListAdapter<NewAppsRow, RecyclerView.ViewHolder>(Diff) {
    private class Header(val binding: NewAppsHeaderBinding) : RecyclerView.ViewHolder(binding.root)
    private class Heading(val title: TextView) : RecyclerView.ViewHolder(title)
    private class Row(val binding: ProductItemBinding) : RecyclerView.ViewHolder(binding.root)

    val hasApps get() = currentList.lastOrNull() is NewAppsRow.App

    override fun getItemViewType(position: Int) = when (getItem(position)) {
        is NewAppsRow.Header -> R.layout.new_apps_header
        is NewAppsRow.Heading -> R.layout.new_apps_heading
        is NewAppsRow.App -> R.layout.product_item
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            R.layout.new_apps_header -> Header(NewAppsHeaderBinding.inflate(inflater, parent, false)).apply {
                binding.sortOrder.apply {
                    // Measure both translations once per header, using the themed button's
                    // padding, font scale and XML maxWidth, including any wrapped lines.
                    val spec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
                    setText(R.string.new_apps_newest)
                    measure(spec, spec)
                    val newestWidth = measuredWidth
                    val newestHeight = measuredHeight
                    setText(R.string.new_apps_oldest)
                    measure(spec, spec)
                    minWidth = maxOf(newestWidth, measuredWidth)
                    minHeight = maxOf(newestHeight, measuredHeight)
                    setOnClickListener { toggleOrder() }
                }
            }
            R.layout.new_apps_heading -> Heading(NewAppsHeadingBinding.inflate(inflater, parent, false).root)
            else -> Row(ProductItemBinding.inflate(inflater, parent, false)).apply {
                binding.status.isVisible = false
                for (text in listOf(binding.name, binding.summary)) {
                    text.setSingleLine(false)
                    text.maxLines = 2
                    text.ellipsize = TextUtils.TruncateAt.END
                }
                itemView.isFocusable = true
            }
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: List<Any>) {
        // Reversing the order often changes only the corners of a row.
        if (holder is Row && payloads.isNotEmpty()) {
            holder.itemView.applySegment((getItem(position) as NewAppsRow.App).segment)
        } else {
            onBindViewHolder(holder, position)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is NewAppsRow.Header -> with((holder as Header).binding) {
                val filtered = row.selection.filter.isActive || row.selection.query.isNotEmpty()
                val plural = if (filtered) R.plurals.new_apps_filtered_count else R.plurals.new_apps_count
                count.text = root.resources.getQuantityString(plural, row.count, row.count)
                sortOrder.setText(
                    if (row.selection.oldest) R.string.new_apps_oldest else R.string.new_apps_newest,
                )
            }
            is NewAppsRow.Heading -> with((holder as Heading).title) {
                setText(row.title)
                ViewCompat.setAccessibilityHeading(this, !row.empty)
            }
            is NewAppsRow.App -> with((holder as Row).binding) {
                val app = row.app
                val item = app.item
                root.applySegment(row.segment)
                name.text = item.name
                summary.text = item.summary
                summary.isVisible = item.summary.isNotBlank()
                icon.loadAppIcon(item, app.repository)
                root.setOnClickListener { open(item.packageName) }
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<NewAppsRow>() {
        override fun areItemsTheSame(oldItem: NewAppsRow, newItem: NewAppsRow) = when (oldItem) {
            is NewAppsRow.Header -> newItem is NewAppsRow.Header
            is NewAppsRow.Heading -> newItem is NewAppsRow.Heading && oldItem.title == newItem.title
            is NewAppsRow.App -> newItem is NewAppsRow.App &&
                oldItem.app.item.packageName == newItem.app.item.packageName
        }

        override fun getChangePayload(oldItem: NewAppsRow, newItem: NewAppsRow): Any? =
            if (oldItem is NewAppsRow.App && newItem is NewAppsRow.App && oldItem.app.sameRow(newItem.app)) {
                newItem.segment
            } else {
                null
            }

        override fun areContentsTheSame(oldItem: NewAppsRow, newItem: NewAppsRow) =
            if (oldItem is NewAppsRow.App && newItem is NewAppsRow.App) {
                oldItem.segment == newItem.segment && oldItem.app.sameRow(newItem.app)
            } else {
                oldItem == newItem
            }
    }
}
