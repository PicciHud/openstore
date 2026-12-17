package com.looker.droidify.model

/**
 * Filter of the Explore list: the apps of any of the [categories] that are also in the repository
 * [repositoryId]. No categories and a null repository mean no limit.
 */
data class ProductFilter(
    val categories: Set<String> = emptySet(),
    val repositoryId: Long? = null,
) {
    val isActive: Boolean
        get() = categories.isNotEmpty() || repositoryId != null

    /** Drops what no longer exists, for example after a repository was disabled. */
    fun retain(categories: Set<String>, repositoryIds: Set<Long>) = ProductFilter(
        categories = this.categories intersect categories,
        repositoryId = repositoryId?.takeIf { it in repositoryIds },
    )

    companion object {
        val NONE = ProductFilter()
    }
}
