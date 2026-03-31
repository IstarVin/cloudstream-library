package com.istarvin.cloudstream.pluginmanager.storage

import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Path
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FileSystemPluginBinaryStoreTest {

    @get:Rule
    val tmpDir = TemporaryFolder()

    private lateinit var store: FileSystemPluginBinaryStore
    private lateinit var baseDir: Path

    @Before
    fun setUp() {
        baseDir = tmpDir.root.toPath().resolve("plugins")
        store = FileSystemPluginBinaryStore(baseDir)
    }

    @Test
    fun `pathFor returns deterministic path under baseDir`() {
        val path = store.pathFor("https://repo.example.com", "TestPlugin")
        assertTrue(path.startsWith(baseDir))
        assertTrue(path.toString().endsWith(".cs3"))
    }

    @Test
    fun `write and exists round-trip`() = runTest {
        val path = store.pathFor("https://repo.example.com", "TestPlugin")
        store.write(path, "hello".toByteArray())
        assertTrue(store.exists(path))
    }

    @Test
    fun `exists returns false for missing file`() = runTest {
        val path = store.pathFor("https://repo.example.com", "Missing")
        assertFalse(store.exists(path))
    }

    @Test
    fun `delete removes file`() = runTest {
        val path = store.pathFor("https://repo.example.com", "TestPlugin")
        store.write(path, "hello".toByteArray())
        store.delete(path)
        assertFalse(store.exists(path))
    }

    @Test
    fun `delete tolerates missing file`() = runTest {
        val path = store.pathFor("https://repo.example.com", "Missing")
        store.delete(path) // should not throw
    }

    @Test
    fun `write creates parent directories`() = runTest {
        val path = store.pathFor("https://repo.example.com", "Deep")
        store.write(path, "data".toByteArray())
        assertTrue(path.toFile().exists())
    }

    @Test
    fun `written bytes match read bytes`() = runTest {
        val path = store.pathFor("https://repo.example.com", "TestPlugin")
        val content = byteArrayOf(1, 2, 3, 4, 5)
        store.write(path, content)
        val read = path.toFile().readBytes()
        assertTrue(content.contentEquals(read))
    }
}
