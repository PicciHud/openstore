package com.looker.droidify.ui.appDetail

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.ViewGroup
import android.widget.ImageView.ScaleType
import androidx.recyclerview.widget.RecyclerView
import coil3.asImage
import coil3.dispose
import coil3.load
import coil3.request.placeholder
import coil3.size.Dimension
import coil3.size.Scale
import com.google.android.material.imageview.ShapeableImageView
import com.looker.droidify.R
import com.looker.droidify.databinding.VideoButtonBinding
import com.looker.droidify.graphics.PaddingDrawable
import com.looker.droidify.model.Product
import com.looker.droidify.model.Repository
import com.looker.droidify.utility.common.extension.aspectRatio
import com.looker.droidify.utility.common.extension.authentication
import com.looker.droidify.utility.common.extension.camera
import com.looker.droidify.utility.common.extension.dp
import com.looker.droidify.utility.common.extension.getColorFromAttr
import com.looker.droidify.utility.common.extension.layoutInflater
import com.looker.droidify.utility.common.extension.selectableBackground
import com.looker.droidify.widget.StableRecyclerAdapter
import com.google.android.material.R as MaterialR
import com.looker.droidify.R.dimen as dimenRes

class ScreenshotsAdapter(
    private val onScreenshotClick: (position: Int) -> Unit,
    private val onVideoClick: (url: String) -> Unit,
    packageName: String,
    repository: Repository,
    screenshots: List<Product.Screenshot>,
) : StableRecyclerAdapter<ScreenshotsAdapter.ViewType, RecyclerView.ViewHolder>() {

    enum class ViewType { SCREENSHOT, VIDEO }

    private val items = screenshots.map {
        if (it.type == Product.Screenshot.Type.VIDEO) {
            Item.VideoItem(it.path)
        } else {
            Item.ScreenshotItem(repository, packageName, it)
        }
    }

    // The catalog has no pixel dimensions. Keep measured ratios when holders are recycled.
    private val ratios = FloatArray(items.size)
    internal fun aspectRatio(position: Int): Float = ratios.getOrNull(position) ?: 0f

    private val screenshotCount = items.count { it is Item.ScreenshotItem }

    private class VideoViewHolder(
        binding: VideoButtonBinding,
    ) : RecyclerView.ViewHolder(binding.root) {
        val button = binding.videoButton

        init {
            // ScreenshotPageLayoutManager sets the size of the cell.
            with(button) {
                layoutParams = RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.WRAP_CONTENT,
                    RecyclerView.LayoutParams.WRAP_CONTENT,
                ).apply {
                    marginStart = CELL_MARGIN_DP.dp
                    marginEnd = CELL_MARGIN_DP.dp
                }
            }
        }
    }

    private class ScreenshotViewHolder(
        context: Context,
    ) : RecyclerView.ViewHolder(ShapeableImageView(context)) {
        val image = itemView as ShapeableImageView
        val placeholderColor = context.getColorFromAttr(MaterialR.attr.colorPrimaryContainer)
        val radius = context.resources.getDimension(dimenRes.shape_small_corner)

        val imageShapeModel = image.shapeAppearanceModel.toBuilder()
            .setAllCornerSizes(radius)
            .build()
        val cameraIcon = context.camera.apply { setTintList(placeholderColor) }
        val placeholder: Drawable = PaddingDrawable(cameraIcon, 3f, context.aspectRatio)

        init {
            with(image) {
                shapeAppearanceModel = imageShapeModel
                background = context.selectableBackground
                isFocusable = true
                scaleType = ScaleType.FIT_CENTER
            }
            // ScreenshotPageLayoutManager sets the size of the cell.
            with(itemView) {
                layoutParams = RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.WRAP_CONTENT,
                    RecyclerView.LayoutParams.WRAP_CONTENT,
                ).apply {
                    marginStart = CELL_MARGIN_DP.dp
                    marginEnd = CELL_MARGIN_DP.dp
                }
            }
        }
    }

    override val viewTypeClass: Class<ViewType> get() = ViewType::class.java
    override fun getItemCount(): Int = items.size
    override fun getItemEnumViewType(position: Int) = items[position].viewType
    override fun getItemDescriptor(position: Int): String = items[position].descriptor

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: ViewType,
    ): RecyclerView.ViewHolder {
        return when (viewType) {
            ViewType.VIDEO -> VideoViewHolder(VideoButtonBinding.inflate(parent.context.layoutInflater))
            ViewType.SCREENSHOT -> ScreenshotViewHolder(parent.context)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (getItemEnumViewType(position)) {
            ViewType.SCREENSHOT -> {
                holder as ScreenshotViewHolder
                val item = items[position] as Item.ScreenshotItem
                with(holder.image) {
                    setImageDrawable(null)
                    contentDescription = context.getString(
                        R.string.screenshot_description,
                        items.subList(0, position + 1).count { it is Item.ScreenshotItem },
                        screenshotCount,
                    )
                    val previewHeight = MAX_CELL_HEIGHT_DP.dp
                    load(item.screenshot.url(item.repository, item.packageName)) {
                        authentication(item.repository.authentication)
                        // The placeholder width must not limit landscape image resolution.
                        size(Dimension.Undefined, Dimension(previewHeight))
                        scale(Scale.FIT)
                        placeholder(holder.placeholder)
                        error(holder.placeholder.asImage())
                        listener(
                            onSuccess = { _, result ->
                                val image = result.image
                                if (image.width > 0 && image.height > 0) {
                                    val ratio = image.width.toFloat() / image.height
                                    if (ratios[position] != ratio) {
                                        ratios[position] = ratio
                                        holder.image.requestLayout()
                                    }
                                }
                            },
                        )
                    }
                    setOnClickListener { onScreenshotClick(position) }
                }
            }

            ViewType.VIDEO -> {
                holder as VideoViewHolder
                val item = items[position] as Item.VideoItem
                holder.button.setOnClickListener { onVideoClick(item.videoUrl) }
            }
        }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        super.onViewRecycled(holder)
        if (holder is ScreenshotViewHolder) {
            holder.image.dispose()
            holder.image.setImageDrawable(null)
        }
    }

    private companion object {
        const val CELL_MARGIN_DP = 4
    }

    private sealed interface Item {

        val descriptor: String
        val viewType: ViewType

        class ScreenshotItem(
            val repository: Repository,
            val packageName: String,
            val screenshot: Product.Screenshot,
        ) : Item {
            override val viewType: ViewType get() = ViewType.SCREENSHOT
            override val descriptor: String
                get() = "screenshot.${repository.id}.${screenshot.identifier}"
        }

        class VideoItem(val videoUrl: String) : Item {
            override val viewType: ViewType get() = ViewType.VIDEO
            override val descriptor: String get() = "video"
        }
    }
}
