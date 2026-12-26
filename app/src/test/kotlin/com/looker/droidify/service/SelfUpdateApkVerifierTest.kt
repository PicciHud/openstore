package com.looker.droidify.service

import com.looker.droidify.model.SelfUpdateRelease
import com.looker.droidify.service.SelfUpdateApkVerifier.Result
import io.mockk.mockk
import java.io.File
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class SelfUpdateApkVerifierTest {

    private fun release(tag: String = "v0.7.8-openstore.32") = SelfUpdateRelease(tagName = tag)

    private fun decide(
        packageName: String? = SelfUpdateApkVerifier.RELEASE_PACKAGE_NAME,
        versionCode: Long = 1_000_032L,
        signerHashes: List<String> = listOf(SelfUpdateApkVerifier.RELEASE_CERT_SHA256),
        release: SelfUpdateRelease = release(),
    ) = SelfUpdateApkVerifier.decide(packageName, versionCode, signerHashes, release)

    @Test
    fun `matching metadata is valid`() {
        assertIs<Result.Valid>(decide())
    }

    @Test
    fun `the certificate comparison ignores case`() {
        val result = decide(
            signerHashes = listOf(SelfUpdateApkVerifier.RELEASE_CERT_SHA256.uppercase()),
        )
        assertIs<Result.Valid>(result)
    }

    @Test
    fun `a different package name is rejected`() {
        assertIs<Result.Invalid.PackageName>(decide(packageName = "com.example.other"))
    }

    @Test
    fun `the debug package name is rejected`() {
        assertIs<Result.Invalid.PackageName>(decide(packageName = "com.dado.openstore.debug"))
    }

    @Test
    fun `a different version code is rejected`() {
        assertIs<Result.Invalid.VersionCode>(decide(versionCode = 1_000_031L))
    }

    @Test
    fun `a release without version code is rejected`() {
        assertIs<Result.Invalid.VersionCode>(decide(release = release("not-a-version-tag")))
    }

    @Test
    fun `a different signer is rejected`() {
        assertIs<Result.Invalid.Signature>(decide(signerHashes = listOf("aaaa1111bbbb2222")))
    }

    @Test
    fun `no signers is rejected`() {
        assertIs<Result.Invalid.Signature>(decide(signerHashes = emptyList()))
    }

    @Test
    fun `the release package name derives from the build config`() {
        assertEquals("com.dado.openstore", SelfUpdateApkVerifier.RELEASE_PACKAGE_NAME)
    }

    @Test
    fun `verify fails closed when the release asset has no digest`() {
        val verifier = SelfUpdateApkVerifier(mockk(relaxed = true))
        val file = File.createTempFile("update", ".apk").apply { writeText("apk") }

        // release() carries no assets, so apkSha256 is null: rejected before parsing the APK.
        val result = verifier.verify(file, release())

        assertIs<Result.Invalid.Hash>(result)
        file.delete()
    }

    @Test
    fun `verify rejects a file whose hash differs from the digest`() {
        val verifier = SelfUpdateApkVerifier(mockk(relaxed = true))
        val file = File.createTempFile("update", ".apk").apply { writeText("apk") }
        val withDigest = SelfUpdateRelease(
            tagName = "v0.7.8-openstore.32",
            assets = listOf(
                SelfUpdateRelease.Asset(
                    name = "OpenStore-0.7.8-openstore.32.apk",
                    downloadUrl = "https://objects.githubusercontent.com/openstore/app.apk",
                    digest = "sha256:" + "0".repeat(64),
                ),
            ),
        )

        val result = verifier.verify(file, withDigest)

        assertIs<Result.Invalid.Hash>(result)
        file.delete()
    }
}
