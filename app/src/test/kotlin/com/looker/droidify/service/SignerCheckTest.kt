package com.looker.droidify.service

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Signer check of downloaded APKs (R-02). */
class SignerCheckTest {

    private val signerA = "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90"
    private val signerB = "ffeeddccbbaa99887766554433221100ffeeddccbbaa99887766554433221100"

    @Test
    fun `apk signed by the index signer is accepted`() {
        assertTrue(isSignerAccepted(signerA, listOf(signerA)))
    }

    @Test
    fun `signer comparison ignores case`() {
        assertTrue(isSignerAccepted(signerA.uppercase(), listOf(signerA)))
    }

    @Test
    fun `apk signed by another key is rejected`() {
        assertFalse(isSignerAccepted(signerA, listOf(signerB)))
    }

    @Test
    fun `rotated key whose lineage contains the index signer is accepted`() {
        assertTrue(isSignerAccepted(signerA, listOf(signerB, signerA)))
    }

    @Test
    fun `index without signer accepts any usable signer`() {
        assertTrue(isSignerAccepted("", listOf(signerB)))
    }

    @Test
    fun `apk without a usable signer is rejected`() {
        assertFalse(isSignerAccepted("", emptyList()))
        assertFalse(isSignerAccepted(signerA, emptyList()))
        assertFalse(isSignerAccepted(signerA, listOf("")))
    }
}
