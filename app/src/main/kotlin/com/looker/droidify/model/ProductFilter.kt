package com.looker.droidify.model

/**
 * Filter of the Explore list: the apps with a category of the [group] that are also in the
 * repository [repositoryId]. Null means no limit.
 */
data class ProductFilter(
    val group: CategoryGroup? = null,
    val repositoryId: Long? = null,
) {
    val isActive: Boolean
        get() = group != null || repositoryId != null

    /** Drops what no longer exists, for example after a repository was disabled. */
    fun retain(groups: Collection<CategoryGroup>, repositoryIds: Set<Long>) = ProductFilter(
        group = group?.takeIf { it in groups },
        repositoryId = repositoryId?.takeIf { it in repositoryIds },
    )

    companion object {
        val NONE = ProductFilter()
    }
}
