package com.looker.droidify.ui.repository

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.looker.droidify.R
import com.looker.droidify.databinding.RepositoriesHeaderBinding

/** The large title of the Repositories screen and the number of enabled repositories. */
class RepositoriesHeaderAdapter : RecyclerView.Adapter<RepositoriesHeaderAdapter.ViewHolder>() {

    class ViewHolder(val binding: RepositoriesHeaderBinding) : RecyclerView.ViewHolder(binding.root)

    var activeCount: Int? = null
        set(value) {
            if (field != value) {
                field = value
                notifyItemChanged(0)
            }
        }

    override fun getItemCount(): Int = 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return ViewHolder(RepositoriesHeaderBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val count = activeCount
        holder.binding.repositoriesActive.text = if (count == null) {
            ""
        } else {
            holder.itemView.resources.getQuantityString(R.plurals.repositories_active, count, count)
        }
    }
}
