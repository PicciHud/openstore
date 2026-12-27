package com.looker.droidify.installer

import com.looker.droidify.data.model.PackageName
import com.looker.droidify.installer.model.InstallItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InstallQueueTest {
    private val queue = InstallQueue()
    private val items = Channel<InstallItem>(Channel.UNLIMITED)
    private val a = InstallItem(PackageName("a"), "a.apk")
    private val b = InstallItem(PackageName("b"), "b.apk")

    @Test
    fun `only the matching prompt releases the queue and the package stays reserved`() = runTest {
        val started = mutableListOf<InstallItem>()
        val finishA = CompletableDeferred<Unit>()
        val finishB = CompletableDeferred<Unit>()
        launch {
            queue.consume(items, {}) { item, created ->
                started += item
                if (item == a) {
                    created(11)
                    finishA.await()
                } else if (item == b) {
                    created(22)
                    finishB.await()
                }
            }
        }
        items.send(a)
        items.send(b)
        runCurrent()
        queue.awaitingConfirmation(99)
        runCurrent()
        assertEquals(listOf(a), started)

        queue.awaitingConfirmation(11)
        runCurrent()
        assertEquals(listOf(a, b), started)
        items.send(InstallItem(a.packageName, "another.apk"))
        val c = InstallItem(PackageName("c"), "c.apk")
        items.send(c)
        queue.awaitingConfirmation(11)
        runCurrent()
        assertEquals(listOf(a, b), started)

        finishB.complete(Unit)
        runCurrent()
        assertEquals(listOf(a, b, c), started)
        finishA.complete(Unit)
        runCurrent()
        items.send(a)
        items.close()
        runCurrent()
        assertEquals(listOf(a, b, c, a), started)
    }

    @Test
    fun `without a prompt installs stay serial and a finished package can be queued again`() = runTest {
        val started = mutableListOf<InstallItem>()
        val finish = CompletableDeferred<Unit>()
        launch {
            queue.consume(items, {}) { item, _ ->
                started += item
                if (item == a) finish.await()
            }
        }
        items.send(a)
        items.send(b)
        runCurrent()
        assertEquals(listOf(a), started)
        finish.complete(Unit)
        runCurrent()
        items.send(b)
        items.close()
        runCurrent()
        assertEquals(listOf(a, b, b), started)
    }
}
