package com.looker.droidify.database

import com.looker.droidify.model.InstalledItem
import com.looker.droidify.model.Product
import com.looker.droidify.model.Release
import com.looker.droidify.model.Repository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Characterization tests for update detection in the legacy database
 * (Database.ProductAdapter.getUpdates). They record today's behavior.
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class ProductUpdatesQueryTest {

    private lateinit var repository: Repository

    @Before
    fun setUp() {
        initLegacyDatabase()
        repository = putTestRepository("https://example.org/fdroid/repo")
    }

    private fun release(versionCode: Long, signature: String) = Release(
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

    private fun product(packageName: String, releases: List<Release>) = Product(
        repositoryId = repository.id,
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

    private fun sync(vararg products: Product) {
        Database.UpdaterAdapter.createTemporaryTable()
        Database.UpdaterAdapter.putTemporary(products.toList())
        Database.UpdaterAdapter.finishTemporary(repository, true)
    }

    private fun install(packageName: String, versionCode: Long, signature: String) {
        Database.InstalledAdapter.put(InstalledItem(packageName, "v$versionCode", versionCode, signature))
    }

    private fun updates(skipSignatureCheck: Boolean = false): List<String> = runBlocking {
        Database.ProductAdapter.getUpdates(skipSignatureCheck).map { it.packageName }
    }

    private fun signerMismatches(): List<String> = runBlocking {
        Database.ProductAdapter.getSignerMismatches().map { it.packageName }
    }

    @Test
    fun `newer release with another signer is a signer mismatch`() {
        sync(product("com.example.other", listOf(release(2, "bbbb"))))
        install("com.example.other", 1, "aaaa")
        assertEquals(listOf("com.example.other"), signerMismatches())
    }

    @Test
    fun `update with the installed signer is not a signer mismatch`() {
        sync(product("com.example.single", listOf(release(2, "aaaa"))))
        install("com.example.single", 1, "aaaa")
        assertEquals(emptyList<String>(), signerMismatches())
    }

    @Test
    fun `same version with another signer is not a signer mismatch`() {
        sync(product("com.example.same", listOf(release(2, "bbbb"))))
        install("com.example.same", 2, "aaaa")
        assertEquals(emptyList<String>(), signerMismatches())
    }

    @Test
    fun `newer release with the installed signer is an update`() {
        sync(product("com.example.single", listOf(release(2, "aaaa"))))
        install("com.example.single", 1, "aaaa")
        assertEquals(listOf("com.example.single"), updates())
    }

    @Test
    fun `same version is not an update`() {
        sync(product("com.example.same", listOf(release(2, "aaaa"))))
        install("com.example.same", 2, "aaaa")
        assertEquals(emptyList<String>(), updates())
    }

    @Test
    fun `different signer is not an update unless signatures are skipped`() {
        sync(product("com.example.other", listOf(release(2, "bbbb"))))
        install("com.example.other", 1, "aaaa")
        assertEquals(emptyList<String>(), updates())
        assertEquals(listOf("com.example.other"), updates(skipSignatureCheck = true))
    }

    @Test
    fun `not installed is not an update`() {
        sync(product("com.example.absent", listOf(release(2, "aaaa"))))
        assertEquals(emptyList<String>(), updates())
    }

    // R-35: the signer list is stored as ".aaaa.bbbb.", so every signer matches.
    @Test
    fun `multi signer product matches the last signer`() {
        sync(product("com.example.multi", listOf(release(2, "aaaa"), release(2, "bbbb"))))
        install("com.example.multi", 1, "bbbb")
        assertEquals(listOf("com.example.multi"), updates())
    }

    @Test
    fun `multi signer product matches the first signer`() {
        sync(product("com.example.multi", listOf(release(2, "aaaa"), release(2, "bbbb"))))
        install("com.example.multi", 1, "aaaa")
        assertEquals(listOf("com.example.multi"), updates())
    }

    @Test
    fun `part of a signer does not match`() {
        sync(product("com.example.multi", listOf(release(2, "aaaa"), release(2, "bbbb"))))
        install("com.example.multi", 1, "aa")
        assertEquals(emptyList<String>(), updates())
    }
}
