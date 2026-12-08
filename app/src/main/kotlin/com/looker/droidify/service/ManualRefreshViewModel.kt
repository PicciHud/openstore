package com.looker.droidify.service

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle

class ManualRefreshViewModel(
    application: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(application) {
    private companion object {
        const val PENDING = "pendingManualRefresh"
    }

    val pending = savedState.getStateFlow(PENDING, false)
    private var connection: Connection<SyncService.Binder, SyncService>? = null

    fun resumePendingRequest() {
        if (pending.value && connection == null) request()
    }

    fun request(): Boolean {
        if (connection != null) return true
        savedState[PENDING] = true
        val binding = Connection(
            serviceClass = SyncService::class.java,
            onBind = { _, binder ->
                try {
                    binder.sync(SyncService.SyncRequest.MANUAL)
                } finally {
                    finishRequest()
                }
            },
            onBindingFailed = ::finishRequest,
        )
        connection = binding
        if (binding.bind(getApplication())) return true
        finishRequest()
        return false
    }

    private fun finishRequest() {
        savedState[PENDING] = false
        connection?.unbind(getApplication())
        connection = null
    }

    override fun onCleared() {
        finishRequest()
        super.onCleared()
    }
}
