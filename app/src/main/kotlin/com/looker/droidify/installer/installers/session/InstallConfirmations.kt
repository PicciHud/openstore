package com.looker.droidify.installer.installers.session

import android.content.Intent
import android.content.pm.PackageInstaller
import com.looker.droidify.MainActivity
import com.looker.droidify.utility.common.getInstallPackageName
import java.util.UUID
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Main-thread only. The exported activity never launches an intent supplied by its caller. */
internal class InstallConfirmations {
    class Request(
        val id: Int,
        val packageName: String,
        val prompt: Intent,
        val token: String = UUID.randomUUID().toString(),
    )

    private val pending = mutableMapOf<Int, Request>()
    private val arrivals = MutableSharedFlow<Request>(extraBufferCapacity = 1)
    val newRequests = arrivals.asSharedFlow()

    fun register(id: Int, packageName: String, prompt: Intent): Request? {
        if (prompt.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, id) != id) return null
        val request = Request(id, packageName, Intent(prompt))
        pending[id] = request
        // No replay on Home, rotation or returning from the installer.
        arrivals.tryEmit(request)
        return request
    }

    fun resolve(intent: Intent): Request? {
        if (intent.action != MainActivity.ACTION_INSTALL_DETAILS) return null
        val id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        return pending[id]?.takeIf {
            it.packageName == intent.getInstallPackageName && it.token == intent.getStringExtra(EXTRA_TOKEN)
        }
    }

    fun isPending(request: Request) = pending[request.id] === request

    fun finish(id: Int) {
        pending.remove(id)
    }

    companion object {
        const val EXTRA_TOKEN = "confirmation_token"
    }
}
