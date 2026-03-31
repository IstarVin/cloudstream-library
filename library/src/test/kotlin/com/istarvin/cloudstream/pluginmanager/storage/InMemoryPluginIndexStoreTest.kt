package com.istarvin.cloudstream.pluginmanager.storage

import com.istarvin.cloudstream.pluginmanager.contracts.PluginIndexEntry
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InMemoryPluginIndexStoreTest {

    private fun entry(name: String, repoUrl: String = "https://repo.example.com") = PluginIndexEntry(
        url = "https://cdn.example.com/$name.cs3",
        status = 1,
        version = 1,
        apiVersion = 1,
        name = name,
        internalName = name,
        authors = listOf("Author"),
        repositoryUrl = repoUrl
    )

    private val store = InMemoryPluginIndexStore()

    @Test
    fun `put and get round-trip`() = runTest {
        val entries = listOf(entry("A"), entry("B"))
        store.put("https://repo.example.com", entries)
        assertEquals(entries, store.get("https://repo.example.com"))
    }

    @Test
    fun `get returns empty for unknown repo`() = runTest {
        assertEquals(emptyList(), store.get("https://unknown.example.com"))
    }

    @Test
    fun `find returns matching entry`() = runTest {
        val entries = listOf(entry("Alpha"), entry("Beta"))
        store.put("https://repo.example.com", entries)
        assertEquals(entry("Beta"), store.find("https://repo.example.com", "Beta"))
    }

    @Test
    fun `find returns null when not present`() = runTest {
        store.put("https://repo.example.com", listOf(entry("Alpha")))
        assertNull(store.find("https://repo.example.com", "Missing"))
    }

    @Test
    fun `put overwrites previous entries for same repo`() = runTest {
        store.put("https://repo.example.com", listOf(entry("Old")))
        store.put("https://repo.example.com", listOf(entry("New")))
        assertEquals(1, store.get("https://repo.example.com").size)
        assertEquals("New", store.get("https://repo.example.com").first().name)
    }
}
