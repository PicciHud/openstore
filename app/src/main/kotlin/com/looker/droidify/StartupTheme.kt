package com.looker.droidify

import android.view.View
import android.view.ViewTreeObserver
import com.looker.droidify.datastore.Settings
import com.looker.droidify.datastore.model.Theme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEmpty
import kotlinx.coroutines.flow.stateIn

internal data class StartupTheme(val theme: Theme = Theme.SYSTEM, val dynamic: Boolean = false)

/** Null means DataStore has not answered yet. A handled read error can end the flow empty. */
internal fun Flow<Settings>.startupTheme(scope: CoroutineScope): StateFlow<StartupTheme?> =
    map { StartupTheme(it.theme, it.dynamicTheme) }
        .onEmpty { emit(StartupTheme()) }
        .stateIn(scope, SharingStarted.Eagerly, null)

/** Keep the launch screen until the inflated views match the first settings value. */
internal fun View.awaitStartupTheme(themes: StateFlow<StartupTheme?>, applied: StartupTheme) {
    viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
        override fun onPreDraw(): Boolean {
            if (themes.value != applied) return false
            viewTreeObserver.removeOnPreDrawListener(this)
            return true
        }
    })
}
