package com.istarvin.cloudstream.pluginmanager.storage

import com.istarvin.cloudstream.pluginmanager.contracts.RepositoryRecord
import com.istarvin.cloudstream.pluginmanager.contracts.StorageError
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class JsonRepositoryStoreTest {

    @get:Rule
    val tmpDir = TemporaryFolder()

    private lateinit var file: Path

    @Before
    fun setUp() {
        file = tmpDir.root.toPath().resolve("repositories.json")
    }

    private fun store() = JsonRepositoryStore(file)

    @Test
    fun `starts empty when file does not exist`() = runTest {
        assertTrue(store().list().isEmpty())
    }

    @Test
    fun `upsert and list round-trip`() = runTest {
        val s = store()
        s.upsert(RepositoryRecord("Repo A", "https://a.example.com"))
        s.upsert(RepositoryRecord("Repo B", "https://b.example.com"))
        val list = s.list()
        assertEquals(2, list.size)
        assertEquals("Repo A", list[0].name)
        assertEquals("Repo B", list[1].name)
    }

    @Test
    fun `upsert updates existing record by url`() = runTest {
        val s = store()
        s.upsert(RepositoryRecord("V1", "https://a.example.com"))
        s.upsert(RepositoryRecord("V2", "https://a.example.com"))
        val list = s.list()
        assertEquals(1, list.size)
        assertEquals("V2", list[0].name)
    }

    @Test
    fun `removeByUrl removes record`() = runTest {
        val s = store()
        s.upsert(RepositoryRecord("Repo", "https://a.example.com"))
        s.removeByUrl("https://a.example.com")
        assertTrue(s.list().isEmpty())
    }

    @Test
    fun `data persists across store instances`() = runTest {
        store().upsert(RepositoryRecord("Persisted", "https://p.example.com"))
        val list = store().list()
        assertEquals(1, list.size)
        assertEquals("Persisted", list[0].name)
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
        file.toFile().writeText("{invalid json!!")
        assertFailsWith<StorageError> { store() }
    }
}
