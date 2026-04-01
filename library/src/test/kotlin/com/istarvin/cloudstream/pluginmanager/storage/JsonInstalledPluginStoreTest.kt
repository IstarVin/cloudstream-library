package com.istarvin.cloudstream.pluginmanager.storage

import com.istarvin.cloudstream.pluginmanager.contracts.InstallSource
import com.istarvin.cloudstream.pluginmanager.contracts.InstalledPlugin
import com.istarvin.cloudstream.pluginmanager.contracts.StorageError
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JsonInstalledPluginStoreTest {

    @get:Rule
    val tmpDir = TemporaryFolder()

    private lateinit var file: Path

    @Before
    fun setUp() {
        file = tmpDir.root.toPath().resolve("installed.json")
    }

    private fun store() = JsonInstalledPluginStore(file)

    private fun plugin(name: String, path: String = "/plugins/$name.cs3", version: Int = 1) =
        InstalledPlugin(
            internalName = name,
            pluginUrl = "https://cdn.example.com/$name.cs3",
            repositoryUrl = "https://repo.example.com",
            source = InstallSource.ONLINE,
            filePath = path,
            version = version
        )

    @Test
    fun `starts empty when file does not exist`() = runTest {
        assertTrue(store().list().isEmpty())
    }

    @Test
    fun `upsert and list round-trip`() = runTest {
        val s = store()
        s.upsert(plugin("Alpha"))
        s.upsert(plugin("Beta"))
        val list = s.list()
        assertEquals(2, list.size)
        assertEquals("Alpha", list[0].internalName)
        assertEquals("Beta", list[1].internalName)
    }

    @Test
    fun `upsert updates existing plugin by filePath`() = runTest {
        val s = store()
        s.upsert(plugin("A", path = "/p/a.cs3", version = 1))
        s.upsert(plugin("A", path = "/p/a.cs3", version = 2))
        val list = s.list()
        assertEquals(1, list.size)
        assertEquals(2, list[0].version)
    }

    @Test
    fun `findByPath returns correct plugin`() = runTest {
        val s = store()
        s.upsert(plugin("A", path = "/p/a.cs3"))
        val found = s.findByPath("/p/a.cs3")
        assertEquals("A", found?.internalName)
    }

    @Test
    fun `findByPath returns null when not found`() = runTest {
        assertNull(store().findByPath("/nonexistent"))
    }

    @Test
    fun `removeByPath removes plugin`() = runTest {
        val s = store()
        s.upsert(plugin("A", path = "/p/a.cs3"))
        s.removeByPath("/p/a.cs3")
        assertTrue(s.list().isEmpty())
    }

    @Test
    fun `data persists across store instances`() = runTest {
        store().upsert(plugin("Persisted"))
        val list = store().list()
        assertEquals(1, list.size)
        assertEquals("Persisted", list[0].internalName)
    }

    @Test
    fun `throws StorageError for empty file`() = runTest {
        file.toFile().parentFile.mkdirs()
        file.toFile().writeText("")
        assertFailsWith<StorageError> { store() }
    }

    @Test
    fun `throws StorageError for malformed JSON`() = runTest {
        file.toFile().parentFile.mkdirs()
        file.toFile().writeText("{bad json")
        assertFailsWith<StorageError> { store() }
    }
}
