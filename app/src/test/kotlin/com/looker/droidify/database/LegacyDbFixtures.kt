package com.looker.droidify.database

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.model.Product
import com.looker.droidify.model.Release
import com.looker.droidify.model.Repository
import java.util.concurrent.atomic.AtomicLong

/**
 * Makes the legacy database available to a test.
 *
 * Under Robolectric the app class (Droidify) opens the database for every test and starts
 * collectors on it, so tests must use that connection: opening or closing another one makes
 * SQLite report "database busy" or breaks those collectors.
 */
internal fun initLegacyDatabase() {
    if (!Database.isInitialized) {
        Database.init(ApplicationProvider.getApplicationContext<Context>())
    }
}

private val nextRepositoryId = AtomicLong(10_000)

/**
 * Stores a new enabled repository with an id that no other test in this JVM uses.
 *
 * Every test gets a fresh database, so auto-increment ids repeat, while the cleanup collectors
 * started by earlier tests keep running. A late cleanup for a repository disabled in an earlier
 * test would otherwise delete the products of the current test's repository.
 */
internal fun putTestRepository(address: String): Repository = Database.RepositoryAdapter.put(
    Repository.newRepository(address = address, fingerprint = "", authentication = "")
        .copy(id = nextRepositoryId.getAndIncrement()),
)

/** Minimal model objects for tests of the legacy database. */
internal fun testRelease(versionCode: Long, signature: String) = Release(
    selected = true,
    version = "v$versionCode",
    versionCode = versionCode,
    added = 0,
    size = 1,
    minSdkVersion = 0,
    targetSdkVersion = 0,
    maxSdkVersion = 0,
    source = "",
    release = "app_$versionCode.apk",
    hash = "hash$versionCode$signature",
    hashType = "sha256",
    signature = signature,
    obbMain = "",
    obbMainHash = "",
    obbMainHashType = "",
    obbPatch = "",
    obbPatchHash = "",
    obbPatchHashType = "",
    permissions = emptyList(),
    features = emptyList(),
    platforms = emptyList(),
    incompatibilities = emptyList(),
)

internal fun testProduct(repositoryId: Long, packageName: String, releases: List<Release>) = Product(
    repositoryId = repositoryId,
    packageName = packageName,
    name = packageName,
    summary = "",
    description = "",
    whatsNew = "",
    icon = "",
    metadataIcon = "",
    author = Product.Author("", "", ""),
    source = "",
    changelog = "",
    web = "",
    tracker = "",
    added = 0,
    updated = 0,
    suggestedVersionCode = 0,
    categories = emptyList(),
    antiFeatures = emptyList(),
    licenses = emptyList(),
    donates = emptyList(),
    screenshots = emptyList(),
    releases = releases,
)
