package com.looker.droidify.ui.tabsFragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.looker.droidify.R
import com.looker.droidify.databinding.FilterSheetBinding
import com.looker.droidify.model.CategoryGroup
import com.looker.droidify.utility.common.extension.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.looker.droidify.R.string as stringRes

/**
 * Filters of Explore: one category group and one repository, each in a section that opens on a
 * tap and closes the other one. A tap on a choice filters the list behind the sheet at once, a
 * second tap removes it, and Reset removes both filters.
 * Back, a drag down or a tap outside close the sheet.
 */
class FilterSheet : BottomSheetDialogFragment() {

    private enum class Section(@StringRes val titleResId: Int, @DrawableRes val iconResId: Int) {
        CATEGORIES(stringRes.categories, R.drawable.ic_category),
        REPOSITORIES(stringRes.repositories, R.drawable.ic_storage),
    }

    private sealed interface Item {
        data class Header(val section: Section, val expanded: Boolean) : Item
        data class Group(val group: CategoryGroup, val selected: Boolean) : Item
        data class Repository(val id: Long, val name: String, val selected: Boolean) : Item
    }

    private val exploreFilter: ExploreFilterViewModel by activityViewModels()

    /** The open section: none when the sheet opens, kept on rotation. */
    private val expanded = MutableStateFlow<Section?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        expanded.value = savedInstanceState?.getString(STATE_EXPANDED)?.let(Section::valueOf)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val binding = FilterSheetBinding.inflate(inflater, container, false)
        val adapter = FilterAdapter(::onItemClick)
        val configuration = resources.configuration
        val columns = filterColumns(configuration.screenWidthDp, configuration.fontScale)
        binding.filters.layoutManager = GridLayoutManager(requireContext(), columns).apply {
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int): Int =
                    if (adapter.getItemViewType(position) == R.layout.filter_section) columns else 1
            }
        }
        binding.filters.adapter = adapter
        // The sheet takes its new height at once, while the animator still draws the rows at their old
        // place: closing Categories would hide the title of Repositories for a moment.
        binding.filters.itemAnimator = null
        binding.reset.setOnClickListener { exploreFilter.clear() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    exploreFilter.filter.collect { binding.reset.isEnabled = it.isActive }
                }
                combine(exploreFilter.options, exploreFilter.filter, expanded) { options, filter, open ->
                    buildList<Item> {
                        if (options.groups.isNotEmpty()) {
                            add(Item.Header(Section.CATEGORIES, open == Section.CATEGORIES))
                        }
                        if (open == Section.CATEGORIES) {
                            options.groups.mapTo(this) { Item.Group(it, it == filter.group) }
                        }
                        if (options.repositories.isNotEmpty()) {
                            add(Item.Header(Section.REPOSITORIES, open == Section.REPOSITORIES))
                        }
                        if (open == Section.REPOSITORIES) {
                            options.repositories.mapTo(this) {
                                Item.Repository(it.id, it.name, it.id == filter.repositoryId)
                            }
                        }
                    }
                }.collect { adapter.submitList(it) }
            }
        }
        return binding.root
    }

    override fun onStart() {
        super.onStart()
        // Always at full height: half open, the sheet would hide the section just opened.
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_EXPANDED
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_EXPANDED, expanded.value?.name)
    }

    private fun onItemClick(item: Item) {
        when (item) {
            is Item.Header -> expanded.update { open -> item.section.takeIf { it != open } }
            is Item.Group -> exploreFilter.setGroup(item.group.takeUnless { item.selected })
            is Item.Repository -> exploreFilter.setRepository(item.id.takeUnless { item.selected })
        }
    }

    private class FilterAdapter(
        private val onClick: (Item) -> Unit,
    ) : ListAdapter<Item, RecyclerView.ViewHolder>(ItemCallback) {

        private class HeaderViewHolder(val title: TextView) : RecyclerView.ViewHolder(title)

        private class ChipViewHolder(val chip: MaterialButton) : RecyclerView.ViewHolder(chip)

        override fun getItemViewType(position: Int): Int =
            if (getItem(position) is Item.Header) R.layout.filter_section else R.layout.filter_chip

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(viewType, parent, false)
            val holder = if (viewType == R.layout.filter_section) {
                HeaderViewHolder(view as TextView)
            } else {
                // The same height for every chip: two lines of text, whatever the font size.
                val chip = view as MaterialButton
                val textHeight = with(chip) { lineHeight * 2 + 16.dp }
                chip.updateLayoutParams { height = maxOf(height, textHeight) }
                ChipViewHolder(chip)
            }
            view.setOnClickListener {
                val position = holder.bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) onClick(getItem(position))
            }
            return holder
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val item = getItem(position)) {
                is Item.Header -> bindHeader((holder as HeaderViewHolder).title, item)
                is Item.Group -> bindChip(
                    chip = (holder as ChipViewHolder).chip,
                    name = holder.chip.context.getString(item.group.titleResId),
                    iconResId = item.group.iconResId,
                    selected = item.selected,
                )
                is Item.Repository -> bindChip(
                    chip = (holder as ChipViewHolder).chip,
                    name = item.name,
                    iconResId = R.drawable.ic_storage,
                    selected = item.selected,
                )
            }
        }

        private fun bindHeader(title: TextView, item: Item.Header) {
            title.setText(item.section.titleResId)
            title.setCompoundDrawablesRelativeWithIntrinsicBounds(
                item.section.iconResId,
                0,
                if (item.expanded) R.drawable.ic_remove else R.drawable.ic_add,
                0,
            )
            ViewCompat.setStateDescription(
                title,
                title.context.getString(if (item.expanded) stringRes.expanded else stringRes.collapsed),
            )
        }

        /** A selected chip has a check mark besides the color. TalkBack reads its checked state. */
        private fun bindChip(
            chip: MaterialButton,
            name: String,
            @DrawableRes iconResId: Int,
            selected: Boolean,
        ) {
            chip.text = name
            chip.isChecked = selected
            chip.setIconResource(if (selected) R.drawable.ic_check else iconResId)
        }
    }

    private object ItemCallback : DiffUtil.ItemCallback<Item>() {
        override fun areItemsTheSame(oldItem: Item, newItem: Item): Boolean = when (oldItem) {
            is Item.Header -> newItem is Item.Header && oldItem.section == newItem.section
            is Item.Group -> newItem is Item.Group && oldItem.group == newItem.group
            is Item.Repository -> newItem is Item.Repository && oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Item, newItem: Item): Boolean = oldItem == newItem

        // Updates the same view, without the fade of a changed item.
        override fun getChangePayload(oldItem: Item, newItem: Item): Any = Unit
    }

    companion object {
        const val TAG = "FilterSheet"
        private const val STATE_EXPANDED = "expanded"
    }
}

private const val SHEET_MAX_WIDTH_DP = 640
private const val SHEET_PADDING_DP = 24

/** Margins, padding and icon of a chip. */
private const val CHIP_FIXED_WIDTH_DP = 54

/** The longest word of the category groups at the default font size. */
private const val CHIP_TEXT_WIDTH_DP = 100

/** As many equal columns as leave room for the longest word: two on most phones. */
internal fun filterColumns(screenWidthDp: Int, fontScale: Float): Int {
    val width = minOf(screenWidthDp, SHEET_MAX_WIDTH_DP) - SHEET_PADDING_DP
    val chipWidth = CHIP_FIXED_WIDTH_DP + CHIP_TEXT_WIDTH_DP * fontScale
    return (width / chipWidth).toInt().coerceAtLeast(1)
}
