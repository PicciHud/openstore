package com.looker.droidify.ui.favourites

import androidx.lifecycle.ViewModel
import com.looker.droidify.database.Database
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.datastore.get
import com.looker.droidify.model.ProductItem
import com.looker.droidify.model.Repository
import com.looker.droidify.utility.common.extension.asStateFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest

data class FavouriteApp(val item: ProductItem, val repository: Repository)

@HiltViewModel
class FavouritesViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val favouriteApps: StateFlow<List<FavouriteApp>> = settingsRepository
        .get { this.favouriteApps.toList() to ignoreSignature }
        .flatMapLatest { (packages, skip) ->
            Database.ProductAdapter.getFavouritesStream(packages, skip)
        }
        .combine(Database.RepositoryAdapter.getEnabledStream()) { items, repositories ->
            val byId = repositories.associateBy { it.id }
            items.mapNotNull { item ->
                byId[item.repositoryId]?.let { FavouriteApp(item, it) }
            }
        }
        .asStateFlow(emptyList())
}
