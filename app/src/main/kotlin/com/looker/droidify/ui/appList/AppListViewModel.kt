package com.looker.droidify.ui.appList

import androidx.lifecycle.ViewModel
import com.looker.droidify.database.Database
import com.looker.droidify.database.CursorOwner.Request.Available
import com.looker.droidify.database.CursorOwner.Request.Installed
import com.looker.droidify.database.CursorOwner.Request.Updates
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.datastore.get
import com.looker.droidify.datastore.model.InstallerType
import com.looker.droidify.installer.InstallManager
import com.looker.droidify.model.ProductFilter
import com.looker.droidify.model.ProductItem
import com.looker.droidify.model.Repository
import com.looker.droidify.utility.common.extension.asStateFlow
import com.looker.droidify.utility.common.extension.sameIconSource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

@HiltViewModel
class AppListViewModel
@Inject constructor(
    private val settingsRepository: SettingsRepository,
    installManager: InstallManager,
) : ViewModel() {

    /** Install state of every app being installed, for the Updates list. */
    val installStates = installManager.state

    /** Signature checks are always on: the option to ignore them has been removed. */
    private val skipSignatureStream = flowOf(false)

    val state = skipSignatureStream
        .map { AppListState(skipSignatureCheck = it) }
        .asStateFlow(AppListState())

    val reposStream = Database.RepositoryAdapter
        .getAllStream()
        .asStateFlow(emptyList())

    private val newAppsCache = NewAppsResultCache()

    internal fun cachedNewApps(
        filter: ProductFilter,
        query: String,
        limit: Int?,
    ): NewAppsResult? = newAppsCache.get(filter, query, limit)

    internal fun newApps(
        filter: Flow<ProductFilter>,
        limit: Int? = null,
        search: Flow<String> = flowOf(""),
    ): Flow<NewAppsResult> = combine(
        filter,
        search,
        skipSignatureStream,
        Database.flowCollection(Database.Subject.Products, emitInitial = true).conflate(),
    ) { selection, query, skip, _ ->
        val items = Database.ProductAdapter.newApps(selection, skip, limit, searchQuery = query)
        Triple(selection, query, items)
    }.combine(reposStream) { (selection, query, items), repositories ->
        // The initial empty repository list must not consume a saved scroll position.
        if (items.isNotEmpty() && repositories.isEmpty()) return@combine null
        val byId = repositories.associateBy { it.id }
        val apps = items.mapNotNull { (item, added) ->
            byId[item.repositoryId]?.let { NewApp(item, added, it) }
        }
        NewAppsResult(selection, query, apps)
    }.filterNotNull().distinctUntilChanged { old, new ->
        old.filter == new.filter && old.query == new.query &&
            old.apps.size == new.apps.size && old.apps.indices.all { old.apps[it].sameRow(new.apps[it]) }
    }.onEach { newAppsCache.put(it, limit) }
        .flowOn(Dispatchers.IO)

    @OptIn(ExperimentalCoroutinesApi::class)
    val showUpdateAllButton = skipSignatureStream.flatMapLatest { skip ->
        Database.ProductAdapter
            .getUpdatesStream(skip)
            .map { it.isNotEmpty() }
    }.asStateFlow(false)

    /**
     * Automatic updates run with the session installer: an update that would ask for confirmation
     * stops there, so the Updates list points those out.
     */
    val checkSilentUpdates = combine(
        settingsRepository.get { autoUpdate },
        settingsRepository.get { installerType },
    ) { autoUpdate, installer -> autoUpdate && installer == InstallerType.SESSION }
        .asStateFlow(false)

    /** Updates hidden because the signer changed; none when signatures are ignored. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val signerMismatches = skipSignatureStream.flatMapLatest { skip ->
        if (skip) flowOf(emptyList()) else Database.ProductAdapter.getSignerMismatchesStream()
    }.asStateFlow(emptyList())
}

internal data class NewAppsResult(val filter: ProductFilter, val query: String, val apps: List<NewApp>)

/** The owning fragment ViewModel retains this in-memory entry across configuration recreation. */
internal class NewAppsResultCache {
    private data class Key(val filter: ProductFilter, val query: String, val limit: Int?)
    private data class Entry(val key: Key, val result: NewAppsResult)

    @Volatile
    private var entry: Entry? = null

    fun put(result: NewAppsResult, limit: Int?) {
        entry = Entry(Key(result.filter, result.query, limit), result)
    }

    fun get(filter: ProductFilter, query: String, limit: Int?): NewAppsResult? =
        entry?.takeIf { it.key == Key(filter, query, limit) }?.result
}

internal data class NewApp(val item: ProductItem, val added: Long, val repository: Repository)

/** A repository sync timestamp alone does not affect a tile or a row. */
internal fun NewApp?.sameRow(other: NewApp?): Boolean {
    if (this == null || other == null) return this == other
    // Installation status, match rank and repository labels are not displayed in New apps.
    val next = other.item
    return added == other.added && item.packageName == next.packageName &&
        item.name == next.name && item.summary == next.summary && item.version == next.version &&
        item.icon == next.icon && item.metadataIcon == next.metadataIcon &&
        item.repositoryId == next.repositoryId && repository.sameIconSource(other.repository)
}

data class AppListState(
    val skipSignatureCheck: Boolean = false,
) {
    /** The [filter] applies to Explore only. */
    fun toRequest(
        source: AppListFragment.Source,
        searchQuery: String,
        filter: ProductFilter,
        checkSilent: Boolean = false,
        exclusionRevision: Long = 0L,
    ) = when (source) {
        AppListFragment.Source.AVAILABLE -> Available(
            searchQuery = searchQuery,
            filter = filter,
            order = source.order,
            skipSignatureCheck = skipSignatureCheck,
        )

        AppListFragment.Source.INSTALLED -> Installed(
            searchQuery = searchQuery,
            order = source.order,
            skipSignatureCheck = skipSignatureCheck,
        )

        AppListFragment.Source.UPDATES -> Updates(
            searchQuery = searchQuery,
            order = source.order,
            skipSignatureCheck = skipSignatureCheck,
            checkSilent = checkSilent,
            exclusionRevision = exclusionRevision,
        )
    }
}
