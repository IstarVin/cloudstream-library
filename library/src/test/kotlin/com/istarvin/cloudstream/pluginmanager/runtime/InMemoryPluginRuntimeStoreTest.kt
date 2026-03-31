package com.istarvin.cloudstream.pluginmanager.runtime

import com.lagradost.cloudstream3.plugins.BasePlugin
import org.junit.Before
import org.junit.Test
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InMemoryPluginRuntimeStoreTest {

    private lateinit var store: InMemoryPluginRuntimeStore

    private val pathA = Path.of("/plugins/a.cs3")
    private val pathB = Path.of("/plugins/b.cs3")

    private class TestPlugin : BasePlugin()

    @Before
    fun setUp() {
        store = InMemoryPluginRuntimeStore()
    }

    @Test
    fun `put and get round-trip`() {
        val plugin = TestPlugin()
        store.put(pathA, plugin)
        assertEquals(plugin, store.get(pathA))
    }

    @Test
    fun `get returns null for unknown path`() {
        assertNull(store.get(pathA))
    }

    @Test
    fun `remove returns plugin and clears it`() {
        val plugin = TestPlugin()
        store.put(pathA, plugin)
        val removed = store.remove(pathA)
        assertEquals(plugin, removed)
        assertNull(store.get(pathA))
    }

    @Test
    fun `remove returns null for unknown path`() {
        assertNull(store.remove(pathA))
    }

    @Test
    fun `entries returns all loaded plugins`() {
        val p1 = TestPlugin()
        val p2 = TestPlugin()
        store.put(pathA, p1)
        store.put(pathB, p2)
        val entries = store.entries()
        assertEquals(2, entries.size)
        assertEquals(p1, entries[pathA])
        assertEquals(p2, entries[pathB])
    }

    @Test
    fun `entries returns snapshot not live reference`() {
        val plugin = TestPlugin()
        store.put(pathA, plugin)
        val snapshot = store.entries()
        store.remove(pathA)
        // snapshot should still contain the entry
        assertTrue(snapshot.containsKey(pathA))
    }
}
