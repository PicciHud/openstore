package com.looker.droidify.model

/**
 * Per-app choices. [excludeFromAutoUpdate] keeps the app out of automatic updates: its updates
 * are still listed and notified, and are installed only by hand.
 */
data class ProductPreference(
    val ignoreUpdates: Boolean,
    val ignoreVersionCode: Long,
    val excludeFromAutoUpdate: Boolean = false,
) {
    fun shouldIgnoreUpdate(versionCode: Long): Boolean {
        return ignoreUpdates || ignoreVersionCode == versionCode
    }
}
