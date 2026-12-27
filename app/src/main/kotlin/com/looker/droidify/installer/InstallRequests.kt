package com.looker.droidify.installer

import com.looker.droidify.datastore.model.InstallerType
import com.looker.droidify.installer.model.InstallItem
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** One process-local request per package. Only the original item may enter the install queue. */
internal class InstallRequests {
    private class Request(val item: InstallItem, val installer: InstallerType) {
        val token = UUID.randomUUID().toString()
    }

    private val pending = ConcurrentHashMap<String, Request>()

    fun publish(item: InstallItem, installer: InstallerType): String {
        val request = Request(item, installer)
        pending[item.packageName.name] = request
        return request.token
    }

    fun forget(packageName: String) {
        pending.remove(packageName)
    }

    fun hasPending(packageName: String): Boolean = pending.containsKey(packageName)

    fun resolve(packageName: String, token: String): InstallItem? =
        pending[packageName]?.takeIf { it.token == token }?.item

    fun isCurrent(item: InstallItem): Boolean = pending[item.packageName.name]?.item === item

    fun claim(item: InstallItem, installer: InstallerType): Boolean {
        val name = item.packageName.name
        val request = pending[name] ?: return false
        return request.item === item && request.installer == installer && pending.remove(name, request)
    }
}
