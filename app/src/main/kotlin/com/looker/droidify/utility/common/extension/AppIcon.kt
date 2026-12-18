package com.looker.droidify.utility.common.extension

import android.widget.ImageView
import coil3.dispose
import coil3.load
import coil3.request.error
import com.looker.droidify.R
import com.looker.droidify.model.ProductItem
import com.looker.droidify.model.Repository

/** Resolve the fallback in the view's theme, even when the image loader outlives the activity. */
fun ImageView.loadAppIcon(item: ProductItem, repository: Repository?) {
    val fallback = R.drawable.ic_app_fallback
    val url = repository?.let { item.icon(this, it) }
    if (repository == null || url == null) {
        // A request from a recycled row must not replace the missing icon later.
        dispose()
        setImageResource(fallback)
        return
    }
    load(url) {
        authentication(repository.authentication)
        error(fallback)
    }
}
