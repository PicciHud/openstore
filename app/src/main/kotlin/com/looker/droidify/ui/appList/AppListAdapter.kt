package com.looker.droidify.ui.appList

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.imageview.ShapeableImageView
import com.looker.droidify.R
import com.looker.droidify.database.Database
import com.looker.droidify.model.ProductItem
import com.looker.droidify.model.Repository
import com.looker.droidify.utility.common.extension.corneredBackground
import com.looker.droidify.utility.common.extension.dp
import com.looker.droidify.utility.common.extension.getColorFromAttr
import com.looker.droidify.utility.common.extension.inflate
import com.looker.droidify.utility.common.extension.loadAppIcon
import com.looker.droidify.utility.common.extension.performTickFeedback
import com.looker.droidify.utility.common.extension.sameIconSource
import com.looker.droidify.utility.common.log
import com.looker.droidify.utility.common.nullIfEmpty
import com.looker.droidify.utility.extension.resources.TypefaceExtra
import com.looker.droidify.widget.CursorRecyclerAdapter
import com.looker.droidify.widget.Segment
import com.looker.droidify.widget.applySegment
import com.looker.droidify.widget.showProgress
import kotlin.system.measureTimeMillis
import com.google.android.material.R as MaterialR

private const val PAYLOAD_PROGRESS = "progress"
private const val PAYLOAD_SYNCING = "syncing"

class AppListAdapter(
    private val source: AppListFragment.Source,
    private val onClick: (packageName: String) -> Unit,
    private val onUpdate: (packageName: String) -> Unit = {},
    private val onCancel: (packageName: String) -> Unit = {},
    private val onCheckForUpdates: () -> Unit = {},
) : CursorRecyclerAdapter<AppListAdapter.ViewType, RecyclerView.ViewHolder>() {

    // New types go last, so the ordinals of the other types stay the same.
    enum class ViewType { PRODUCT, LOADING, EMPTY, UPDATE, UP_TO_DATE }

    // Positions inside this adapter: the Updates list also shows a header (ConcatAdapter).
    private inner class ProductViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val name = itemView.findViewById<TextView>(R.id.name)!!
        val status = itemView.findViewById<TextView>(R.id.status)!!
        val summary = itemView.findViewById<TextView>(R.id.summary)!!
        val icon = itemView.findViewById<ShapeableImageView>(R.id.icon)!!

        init {
            itemView.setOnClickListener {
                log(measureTimeMillis { onClick(getPackageName(bindingAdapterPosition)) }, "Bench")
            }
        }
    }

    private inner class UpdateViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val name = itemView.findViewById<TextView>(R.id.name)!!
        val version = itemView.findViewById<TextView>(R.id.version)!!
        val icon = itemView.findViewById<ShapeableImageView>(R.id.icon)!!
        val update = itemView.findViewById<MaterialButton>(R.id.update)!!
        val status = itemView.findViewById<TextView>(R.id.update_status)!!
        val cancel = itemView.findViewById<MaterialButton>(R.id.cancel)!!
        val progress = itemView.findViewById<LinearProgressIndicator>(R.id.progress)!!
        val whatsNew = itemView.findViewById<TextView>(R.id.whats_new)!!
        val newPermissions = itemView.findViewById<TextView>(R.id.new_permissions)!!

        init {
            itemView.setOnClickListener { onClick(getPackageName(bindingAdapterPosition)) }
            update.setOnClickListener { onUpdate(getPackageName(bindingAdapterPosition)) }
            cancel.setOnClickListener { onCancel(getPackageName(bindingAdapterPosition)) }
            whatsNew.setOnClickListener {
                val packageName = getPackageName(bindingAdapterPosition)
                if (!expandedChanges.remove(packageName)) expandedChanges += packageName
                notifyItemChanged(bindingAdapterPosition)
            }
        }
    }

    /** New version, size and changes of each update, by package name (Updates list only).
     *  Set before the cursor in onCursorData(): the cursor setter triggers the rebind,
     *  so this setter must NOT call notifyDataSetChanged() (would cause a double refresh). */
    var updateInfos: Map<String, UpdateInfo> = emptyMap()
        set(value) {
            field = value
        }

    private val expandedChanges = mutableSetOf<String>()

    /** Apps of the Updates list that are being updated, by package name. */
    private var progress: Map<String, UpdateProgress> = emptyMap()

    /** Adapter-relative position of each package, built once per cursor change. */
    private var packagePositions: Map<String, Int> = emptyMap()

    /** Builds the package→position map. Called after the cursor is set. */
    fun buildPackagePositions() {
        val cursor = cursor ?: run { packagePositions = emptyMap(); return }
        val map = mutableMapOf<String, Int>()
        for (pos in 0 until cursor.count) {
            cursor.moveToPosition(pos)
            map[Database.ProductAdapter.transformPackageName(cursor)] = pos
        }
        packagePositions = map
    }

    /** Rebinds only the progress part of the rows whose progress changed. */
    fun setProgress(value: Map<String, UpdateProgress>) {
        if (value == progress) return
        val changed = (progress.keys + value.keys).filterTo(HashSet()) { progress[it] != value[it] }
        progress = value
        if (isEmpty || source != AppListFragment.Source.UPDATES) return
        for (pkg in changed) {
            val position = packagePositions[pkg] ?: continue
            notifyItemChanged(position, PAYLOAD_PROGRESS)
        }
    }

    override fun onBindViewHolder(
        holder: RecyclerView.ViewHolder,
        position: Int,
        payloads: MutableList<Any>,
    ) {
        if (holder is UpdateViewHolder && payloads.isNotEmpty() &&
            payloads.all { it == PAYLOAD_PROGRESS }
        ) {
            bindProgress(holder, getProductItem(position))
        } else {
            onBindViewHolder(holder, position)
        }
    }

    private fun bindProgress(holder: UpdateViewHolder, productItem: ProductItem) {
        val info = updateInfos[productItem.packageName]
        val state = progress[productItem.packageName]
        val resources = holder.itemView.resources
        holder.update.isVisible = state == null
        holder.cancel.isVisible =
            state == UpdateProgress.Queued || state is UpdateProgress.Downloading
        holder.status.isVisible =
            state == UpdateProgress.Queued || state == UpdateProgress.Installing
        holder.status.text = when (state) {
            UpdateProgress.Queued -> resources.getString(R.string.queued)
            UpdateProgress.Installing -> resources.getString(R.string.installing)
            else -> ""
        }
        when (state) {
            is UpdateProgress.Downloading -> holder.progress.showProgress(state.percent)
            UpdateProgress.Installing -> holder.progress.showProgress(null)
            else -> holder.progress.isVisible = false
        }
        val installed = productItem.installedVersion
        holder.version.text = when {
            info == null -> productItem.version
            state is UpdateProgress.Downloading && state.total != null ->
                info.downloadLine(installed, state.read, state.total)

            else -> {
                val note = when {
                    info.manual -> resources.getString(R.string.manual_update)
                    info.needsConfirmation -> resources.getString(R.string.needs_confirmation)
                    else -> null
                }
                val line = info.versionLine(installed)
                if (note != null) "$line · $note" else line
            }
        }
    }

    private class LoadingViewHolder(context: Context) :
        RecyclerView.ViewHolder(FrameLayout(context)) {
        init {
            with(itemView as FrameLayout) {
                addView(
                    ProgressBar(context),
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { gravity = Gravity.CENTER },
                )
                layoutParams = RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT,
                    RecyclerView.LayoutParams.MATCH_PARENT,
                )
            }
        }
    }

    private class EmptyViewHolder(context: Context) :
        RecyclerView.ViewHolder(TextView(context)) {
        val text: TextView
            get() = itemView as TextView

        init {
            with(itemView as TextView) {
                gravity = Gravity.CENTER
                setPadding(20.dp, 20.dp, 20.dp, 20.dp)
                typeface = TypefaceExtra.regular(context)
                setTextColor(context.getColorFromAttr(android.R.attr.colorPrimary))
                textSize = 20f
                layoutParams = RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT,
                    RecyclerView.LayoutParams.MATCH_PARENT,
                )
            }
        }
    }

    /** The Updates list without updates: an icon or the sync indicator, a text and a button. */
    private inner class UpToDateViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val icon = itemView.findViewById<View>(R.id.updates_empty_icon)!!
        private val indicator = itemView.findViewById<View>(R.id.updates_empty_indicator)!!
        private val text = itemView.findViewById<TextView>(R.id.updates_empty_text)!!
        private val check = itemView.findViewById<MaterialButton>(R.id.check_for_updates)!!

        init {
            check.setOnClickListener {
                it.performTickFeedback()
                onCheckForUpdates()
            }
        }

        fun bind() {
            icon.isVisible = !syncing
            indicator.isVisible = syncing
            text.setText(if (syncing) R.string.syncing else R.string.no_updates_available)
            check.isEnabled = !syncing
        }
    }

    /** True while the repositories sync: the empty Updates list shows it. */
    var syncing: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                // The payload keeps the same views, and with them the accessibility focus.
                if (itemCount == 1 && getItemEnumViewType(0) == ViewType.UP_TO_DATE) {
                    notifyItemChanged(0, PAYLOAD_SYNCING)
                }
            }
        }

    /** True when an empty list means that there are no updates, not an unmatched search. */
    var upToDate: Boolean = false
        @SuppressLint("NotifyDataSetChanged")
        set(value) {
            if (field != value) {
                field = value
                if (isEmpty) notifyDataSetChanged()
            }
        }

    var repositories: Map<Long, Repository> = emptyMap()
        set(value) {
            val changed = field.size != value.size || value.any { (id, repo) ->
                field[id]?.sameIconSource(repo) != true
            }
            field = value
            if (!changed) return
            notifyDataSetChanged()
        }

    var emptyText: String = ""
        @SuppressLint("NotifyDataSetChanged")
        set(value) {
            if (field != value) {
                field = value
                if (isEmpty) {
                    notifyDataSetChanged()
                }
            }
        }

    override val viewTypeClass: Class<ViewType>
        get() = ViewType::class.java

    private val isEmpty: Boolean
        get() = super.getItemCount() == 0

    /** False also while the list shows its loading or empty state, which is a row too. */
    val hasApps: Boolean
        get() = !isEmpty

    override fun getItemCount(): Int = if (isEmpty) 1 else super.getItemCount()
    override fun getItemId(position: Int): Long = if (isEmpty) -1 else super.getItemId(position)

    override fun getItemEnumViewType(position: Int): ViewType {
        return when {
            !isEmpty && source == AppListFragment.Source.UPDATES -> ViewType.UPDATE
            !isEmpty -> ViewType.PRODUCT
            cursor == null -> ViewType.LOADING
            upToDate -> ViewType.UP_TO_DATE
            else -> ViewType.EMPTY
        }
    }

    private fun getPackageName(position: Int): String {
        return Database.ProductAdapter.transformPackageName(moveTo(position.coerceAtLeast(0)))
    }

    private fun getProductItem(position: Int): ProductItem {
        return Database.ProductAdapter.transformItem(moveTo(position.coerceAtLeast(0)))
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: ViewType,
    ): RecyclerView.ViewHolder {
        return when (viewType) {
            ViewType.PRODUCT -> ProductViewHolder(parent.inflate(R.layout.product_item))
            ViewType.UPDATE -> UpdateViewHolder(parent.inflate(R.layout.update_item))
            ViewType.LOADING -> LoadingViewHolder(parent.context)
            ViewType.EMPTY -> EmptyViewHolder(parent.context)
            ViewType.UP_TO_DATE -> UpToDateViewHolder(parent.inflate(R.layout.updates_empty))
        }
    }

    private var updateBackground: ColorStateList? = null
    private var updateForeground: ColorStateList? = null
    private var installedBackground: ColorStateList? = null
    private var installedForeground: ColorStateList? = null
    private var defaultForeground: ColorStateList? = null

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (getItemEnumViewType(position)) {
            ViewType.PRODUCT -> {
                holder as ProductViewHolder
                val productItem = getProductItem(position)
                holder.itemView.applySegment(Segment.of(position, super.getItemCount()))
                holder.name.text = productItem.name
                holder.summary.text = productItem.summary
                holder.summary.isVisible = productItem.summary.isNotEmpty() &&
                    productItem.name != productItem.summary
                holder.icon.loadAppIcon(productItem, repositories[productItem.repositoryId])
                with(holder.status) {
                    val versionText = if (source == AppListFragment.Source.UPDATES) {
                        productItem.version
                    } else {
                        productItem.installedVersion.nullIfEmpty() ?: productItem.version
                    }
                    text = versionText
                    val isInstalled = productItem.installedVersion.nullIfEmpty() != null
                    when {
                        productItem.canUpdate -> {
                            if (updateBackground == null) {
                                updateBackground =
                                    context.getColorFromAttr(MaterialR.attr.colorTertiaryContainer)
                            }
                            if (updateForeground == null) {
                                updateForeground =
                                    context.getColorFromAttr(MaterialR.attr.colorOnTertiaryContainer)
                            }
                            backgroundTintList = updateBackground
                            setTextColor(updateForeground)
                        }

                        isInstalled -> {
                            if (installedBackground == null) {
                                installedBackground =
                                    context.getColorFromAttr(MaterialR.attr.colorSecondaryContainer)
                            }
                            if (installedForeground == null) {
                                installedForeground =
                                    context.getColorFromAttr(MaterialR.attr.colorOnSecondaryContainer)
                            }
                            backgroundTintList = installedBackground
                            setTextColor(installedForeground)
                        }

                        else -> {
                            setPadding(0, 0, 0, 0)
                            if (defaultForeground == null) {
                                defaultForeground =
                                    context.getColorFromAttr(MaterialR.attr.colorOnBackground)
                            }
                            setTextColor(defaultForeground)
                            background = null
                            return@with
                        }
                    }
                    background = context.corneredBackground
                    6.dp.let { setPadding(it, it, it, it) }
                }
                val enabled = productItem.compatible || productItem.installedVersion.isNotEmpty()
                holder.name.isEnabled = enabled
                holder.status.isEnabled = enabled
                holder.summary.isEnabled = enabled
            }

            ViewType.UPDATE -> {
                holder as UpdateViewHolder
                val productItem = getProductItem(position)
                val info = updateInfos[productItem.packageName]
                holder.itemView.applySegment(Segment.of(position, super.getItemCount()))
                holder.name.text = productItem.name
                bindProgress(holder, productItem)
                holder.icon.loadAppIcon(productItem, repositories[productItem.repositoryId])
                val newPermissions = info?.newPermissions.orEmpty()
                holder.newPermissions.isVisible = newPermissions.isNotEmpty()
                if (newPermissions.isNotEmpty()) {
                    holder.newPermissions.text = holder.itemView.resources.getString(
                        R.string.new_permissions,
                        newPermissions.joinToString(", "),
                    )
                }
                val whatsNew = info?.whatsNew.orEmpty()
                holder.whatsNew.isVisible = whatsNew.isNotEmpty()
                holder.whatsNew.text = whatsNew
                holder.whatsNew.maxLines =
                    if (productItem.packageName in expandedChanges) Int.MAX_VALUE else 3
            }

            ViewType.LOADING -> {
                // Do nothing
            }

            ViewType.EMPTY -> {
                holder as EmptyViewHolder
                holder.text.text = emptyText
            }

            ViewType.UP_TO_DATE -> {
                holder as UpToDateViewHolder
                holder.bind()
            }
        }
    }
}
