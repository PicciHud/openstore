package com.looker.droidify.ui.tabsFragment

import androidx.lifecycle.ViewModel
import com.looker.droidify.database.Database
import com.looker.droidify.model.ProductFilter
import com.looker.droidify.model.Repository
import com.looker.droidify.utility.common.extension.asStateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

/**
 * The filter of Explore and its choices. Scoped to the activity, because opening a page over the
 * tabs destroys TabsFragment and its view models. Kept in memory only, never in a
 * SavedStateHandle: the filter survives rotation and is gone when the app starts again.
 */
class ExploreFilterViewModel : ViewModel() {

    data class Options(
        val categories: List<String> = emptyList(),
        val repositories: List<Repository> = emptyList(),
    )

    private val _filter = MutableStateFlow(ProductFilter.NONE)
    val filter: StateFlow<ProductFilter> = _filter.asStateFlow()

    /** The categories and the enabled repositories. A filter on a missing one is dropped. */
    val options = combine(
        Database.CategoryAdapter.getAllStream(),
        Database.RepositoryAdapter.getEnabledStream(),
    ) { categories, repositories ->
        val repositoryIds = repositories.mapTo(mutableSetOf()) { it.id }
        _filter.update { it.retain(categories, repositoryIds) }
        Options(categories.sorted(), repositories)
    }.catch { it.printStackTrace() }
        .asStateFlow(Options())

    fun setCategories(categories: Set<String>) {
        _filter.update { it.copy(categories = categories) }
    }

    fun setRepository(id: Long?) {
        _filter.update { it.copy(repositoryId = id) }
    }

    fun clear() {
        _filter.value = ProductFilter.NONE
    }
}
