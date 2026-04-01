package com.istarvin.cloudstream.pluginmanager.runtime

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.istarvin.cloudstream.pluginmanager.contracts.ManifestReadError
import com.istarvin.cloudstream.pluginmanager.contracts.PluginArchiveManifest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ZipManifestReaderTest {

    @get:Rule
    val tmpDir = TemporaryFolder()

    private val reader = ZipManifestReader()
    private val json = Json { ignoreUnknownKeys = true }

    private fun createZip(entries: Map<String, String>): Path {
        val file = tmpDir.newFile("test.cs3")
        ZipOutputStream(file.outputStream()).use { zos ->
            entries.forEach { (name, content) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray())
                zos.closeEntry()
            }
        }
        return file.toPath()
    }

    @Test
    fun `reads manifest from valid zip`() = runTest {
        val manifest = PluginArchiveManifest(
            name = "TestPlugin",
            pluginClassName = "com.example.TestPlugin",
            version = 3
        )
        val zipPath = createZip(mapOf("manifest.json" to json.encodeToString(manifest)))
        val result = reader.readManifest(zipPath)
        assertNotNull(result)
        assertEquals("TestPlugin", result.name)
        assertEquals("com.example.TestPlugin", result.pluginClassName)
        assertEquals(3, result.version)
    }

    @Test
    fun `throws ManifestReadError when manifest entry is missing`() = runTest {
        val zipPath = createZip(mapOf("classes.dex" to "binary-data"))
        assertFailsWith<ManifestReadError> { reader.readManifest(zipPath) }
    }

    @Test
    fun `throws ManifestReadError when file does not exist`() = runTest {
        val fakePath = tmpDir.root.toPath().resolve("nonexistent.cs3")
        assertFailsWith<ManifestReadError> { reader.readManifest(fakePath) }
    }

    @Test
    fun `throws ManifestReadError for corrupt zip`() = runTest {
        val file = tmpDir.newFile("corrupt.cs3")
        file.writeText("this is not a zip file")
        assertFailsWith<ManifestReadError> { reader.readManifest(file.toPath()) }
    }

    @Test
    fun `handles manifest with only required fields`() = runTest {
        val minimalJson = """{"pluginClassName":"com.example.Minimal"}"""
        val zipPath = createZip(mapOf("manifest.json" to minimalJson))
        val result = reader.readManifest(zipPath)
        assertNotNull(result)
        assertNull(result.name)
        assertEquals("com.example.Minimal", result.pluginClassName)
        assertNull(result.version)
        assertEquals(false, result.requiresResources)
    }

    @Test
    fun `ignores unknown keys in manifest`() = runTest {
        val jsonStr = """{"pluginClassName":"com.example.X","unknownField":"ignored"}"""
        val zipPath = createZip(mapOf("manifest.json" to jsonStr))
        val result = reader.readManifest(zipPath)
        assertNotNull(result)
        assertEquals("com.example.X", result.pluginClassName)
    }
}
