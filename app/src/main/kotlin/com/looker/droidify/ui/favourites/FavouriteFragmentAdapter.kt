package com.looker.droidify.ui.favourites

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.databinding.ProductItemBinding
import com.looker.droidify.utility.common.extension.corneredBackground
import com.looker.droidify.utility.common.extension.dp
import com.looker.droidify.utility.common.extension.getColorFromAttr
import com.looker.droidify.utility.common.extension.loadAppIcon
import com.looker.droidify.utility.common.nullIfEmpty
import com.google.android.material.R as MaterialR

class FavouriteFragmentAdapter(
    private val onProductClick: (String) -> Unit,
) : ListAdapter<FavouriteApp, FavouriteFragmentAdapter.ViewHolder>(Diff) {

    class ViewHolder(binding: ProductItemBinding) : RecyclerView.ViewHolder(binding.root) {
        val icon = binding.icon
        val name = binding.name
        val summary = binding.summary
        val version = binding.status
    }

    private object Diff : DiffUtil.ItemCallback<FavouriteApp>() {
        override fun areItemsTheSame(oldItem: FavouriteApp, newItem: FavouriteApp) =
            oldItem.item.packageName == newItem.item.packageName

        override fun areContentsTheSame(oldItem: FavouriteApp, newItem: FavouriteApp): Boolean {
            // A new sync timestamp alone does not change the row or the icon request.
            val old = oldItem.repository
            val new = newItem.repository
            return oldItem.item == newItem.item && old.address == new.address &&
                old.version == new.version && old.authentication == new.authentication
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(
            ProductItemBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            ),
        ).apply {
            itemView.setOnClickListener {
                val position = bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onProductClick(getItem(position).item.packageName)
                }
            }
        }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val (item, repository) = getItem(position)
        val context = holder.itemView.context
        val installedVersion = item.installedVersion.nullIfEmpty()

        holder.name.text = item.name
        holder.summary.isVisible = item.summary.isNotEmpty()
        holder.summary.text = item.summary

        holder.icon.loadAppIcon(item, repository)

        holder.version.apply {
            text = installedVersion ?: item.version
            val isInstalled = installedVersion != null
            when {
                item.canUpdate -> {
                    backgroundTintList =
                        context.getColorFromAttr(MaterialR.attr.colorSecondaryContainer)
                    setTextColor(context.getColorFromAttr(MaterialR.attr.colorOnSecondaryContainer))
                }

                isInstalled -> {
                    backgroundTintList =
                        context.getColorFromAttr(MaterialR.attr.colorPrimaryContainer)
                    setTextColor(context.getColorFromAttr(MaterialR.attr.colorOnPrimaryContainer))
                }

                else -> {
                    setPadding(0, 0, 0, 0)
                    setTextColor(context.getColorFromAttr(MaterialR.attr.colorOnBackground))
                    background = null
                    return@apply
                }
            }
            background = context.corneredBackground
            6.dp.let { setPadding(it, it, it, it) }
        }
    }
}
