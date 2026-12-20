package com.looker.droidify.ui.tabsFragment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.looker.droidify.database.Database
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.datastore.get
import com.looker.droidify.datastore.model.InstallerType
import com.looker.droidify.datastore.model.Theme
import com.looker.droidify.utility.common.extension.asStateFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@HiltViewModel
class TabsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    /** Number of available updates, for the badge of the Updates tab. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val updatesCount = settingsRepository
        .get { ignoreSignature }
        .flatMapLatest { Database.ProductAdapter.getUpdatesStream(it) }
        .map { it.size }
        .catch { it.printStackTrace() }
        .asStateFlow(0)

    val isSearchActionItemExpanded = MutableStateFlow(false)

    fun setTheme(theme: Theme) {
        viewModelScope.launch { settingsRepository.setTheme(theme) }
    }

    suspend fun installerType(): InstallerType = settingsRepository.getInitial().installerType

    fun setDefaultInstaller() {
        viewModelScope.launch { settingsRepository.setInstallerType(InstallerType.Default) }
    }
}
