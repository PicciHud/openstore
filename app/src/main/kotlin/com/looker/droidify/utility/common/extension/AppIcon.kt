package com.looker.droidify.utility.common.extension

import android.widget.ImageView
import coil3.dispose
import coil3.load
import coil3.request.allowHardware
import coil3.request.error
import coil3.request.transformations
import coil3.size.Scale
import com.looker.droidify.R
import com.looker.droidify.model.ProductItem
import com.looker.droidify.model.Repository
import com.looker.droidify.widget.CatalogIconTransformation

fun ImageView.loadAppIcon(item: ProductItem, repository: Repository?) {
    val url = repository?.let { item.icon(this, it) }
    loadCatalogIcon(url, repository, item)
}

fun ImageView.loadRepositoryIcon(repository: Repository) {
    loadCatalogIcon(repository.address + "/icons/icon.png", repository)
}

/** Resolve the fallback in the view's theme, even when the image loader outlives the activity. */
private fun ImageView.loadCatalogIcon(url: String?, repository: Repository?, item: ProductItem? = null) {
    val fallback = R.drawable.ic_app_fallback
    if (repository == null || url == null) {
        // A request from a recycled row must not replace the missing icon later.
        dispose()
        setImageResource(fallback)
        return
    }
    load(url) {
        authentication(repository.authentication)
        if (item != null) {
            memoryCacheKeyExtra("package", item.packageName)
            memoryCacheKeyExtra("version", item.version)
        }
        scale(Scale.FIT)
        allowHardware(false)
        transformations(CatalogIconTransformation)
        error(fallback)
    }
}
