package com.looker.droidify.ui.repository

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.R
import com.looker.droidify.database.Database
import com.looker.droidify.databinding.RepositoryItemBinding
import com.looker.droidify.model.Repository
import com.looker.droidify.utility.common.extension.getColorFromAttr
import com.looker.droidify.utility.common.extension.loadRepositoryIcon
import com.looker.droidify.widget.CursorRecyclerAdapter
import com.looker.droidify.widget.Segment
import com.looker.droidify.widget.applySegment
import com.google.android.material.R as MaterialR

class RepositoriesAdapter(
    private val navigate: (Repository) -> Unit,
    private val onSwitch: (repository: Repository, isEnabled: Boolean) -> Boolean,
) : CursorRecyclerAdapter<RepositoriesAdapter.ViewType, RecyclerView.ViewHolder>() {
    enum class ViewType { REPOSITORY }

    private class ViewHolder(itemView: RepositoryItemBinding) :
        RecyclerView.ViewHolder(itemView.root) {
        val repoIcon = itemView.repositoryIcon
        val repoName = itemView.repositoryName
        val repoAddress = itemView.repositoryAddress
        val repoState = itemView.repositoryState
        val repoSyncStatus = itemView.repositorySyncStatus
        val repoSyncText = itemView.repositorySyncText
    }

    override val viewTypeClass: Class<ViewType>
        get() = ViewType::class.java

    override fun getItemEnumViewType(position: Int): ViewType {
        return ViewType.REPOSITORY
    }

    private fun getRepository(position: Int): Repository {
        return Database.RepositoryAdapter.transform(moveTo(position.takeUnless { it < 0 } ?: 0))
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: ViewType,
    ): RecyclerView.ViewHolder {
        return ViewHolder(
            RepositoryItemBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            ),
        ).apply {
            // Positions inside this adapter: the list also shows a header (ConcatAdapter).
            itemView.setOnClickListener {
                navigate(getRepository(bindingAdapterPosition))
            }

            repoState.setOnClickListener {
                val repository = getRepository(bindingAdapterPosition)
                if (!onSwitch(repository, repoState.isChecked)) {
                    repoState.isChecked = repository.enabled
                }
            }
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        holder as ViewHolder
        val repository = getRepository(position)

        holder.itemView.applySegment(Segment.of(position, itemCount))
        holder.repoName.text = repository.name
        holder.repoAddress.text = displayAddress(repository.address)
        val status = RepositoryStateFormatter.status(repository)
        val statusColor = syncColor(holder.itemView.context, status)
        holder.repoSyncText.text = RepositoryStateFormatter.formatListStatus(
            holder.itemView.context,
            repository,
        )
        holder.repoSyncText.setTextColor(statusColor)
        holder.repoSyncStatus.setStrokeColor(ColorStateList.valueOf(statusColor))
        holder.repoState.isChecked = repository.enabled
        holder.repoState.contentDescription = repository.name

        holder.repoIcon.loadRepositoryIcon(repository)
    }

    companion object {
        internal fun syncColor(context: Context, status: RepositorySyncStatus): Int =
            when (status) {
                RepositorySyncStatus.NEVER ->
                    context.getColorFromAttr(MaterialR.attr.colorOnSurfaceVariant).defaultColor
                RepositorySyncStatus.SUCCESS ->
                    context.getColorFromAttr(R.attr.colorSyncSuccess).defaultColor
                RepositorySyncStatus.ERROR ->
                    context.getColorFromAttr(R.attr.colorError).defaultColor
            }

        /** The repository address without its scheme, as shown under the name. */
        internal fun displayAddress(address: String): String =
            address.removePrefix("https://").removePrefix("http://").trimEnd('/')
    }
}
