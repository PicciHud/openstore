package com.looker.droidify.data.encryption

import java.io.ByteArrayInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class Sha256Test {

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    @Test
    fun `sha256 of empty string matches known value`() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            sha256("").toHex(),
        )
    }

    @Test
    fun `sha256 of abc matches known value`() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            sha256("abc").toHex(),
        )
    }

    @Test
    fun `sha256 of byte array matches string variant`() {
        val text = "OpenStore test data"
        assertEquals(sha256(text).toHex(), sha256(text.toByteArray()).toHex())
    }

    @Test
    fun `sha256 of input stream matches byte array variant`() {
        val data = "OpenStore stream test data".toByteArray()
        val expected = sha256(data).toHex()
        val actual = sha256(ByteArrayInputStream(data)).toHex()
        assertEquals(expected, actual)
    }

    @Test
    fun `concurrent calls produce correct independent hashes`() {
        val threadCount = 8
        val callsPerThread = 50
        val executor = Executors.newFixedThreadPool(threadCount)
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(threadCount)
        val failures = mutableListOf<String>()
        val lock = Any()

        // Each thread hashes a different known input and verifies the result.
        val inputs = (0 until threadCount).map { "thread-$it-input-data" }
        val expected = inputs.map { sha256(it).toHex() }

        repeat(threadCount) { threadIndex ->
            executor.submit {
                startLatch.await()
                repeat(callsPerThread) {
                    val actual = sha256(inputs[threadIndex]).toHex()
                    if (actual != expected[threadIndex]) {
                        synchronized(lock) {
                            failures += "thread $threadIndex: expected ${expected[threadIndex]}, got $actual"
                        }
                    }
                }
                doneLatch.countDown()
            }
        }

        startLatch.countDown()
        assertTrue(doneLatch.await(30, TimeUnit.SECONDS), "Threads did not finish in time")
        executor.shutdown()
        assertTrue(failures.isEmpty(), "Concurrent hash failures: ${failures.take(5)}")
    }
}
