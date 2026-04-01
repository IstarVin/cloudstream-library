package com.istarvin.cloudstream.pluginmanager.runtime

import com.istarvin.cloudstream.pluginmanager.contracts.ManifestReadError
import com.istarvin.cloudstream.pluginmanager.contracts.PluginArchiveManifest
import com.istarvin.cloudstream.pluginmanager.contracts.PluginManifestReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.nio.file.Path
import java.util.zip.ZipFile

class ZipManifestReader(
    private val json: Json = Json { ignoreUnknownKeys = true }
) : PluginManifestReader {
    override suspend fun readManifest(pluginFile: Path): PluginArchiveManifest = withContext(Dispatchers.IO) {
        val file = pluginFile.toFile()
        if (!file.exists()) throw ManifestReadError(pluginFile, "Plugin file does not exist")

        try {
            ZipFile(file).use { zip ->
                val manifestEntry = zip.getEntry("manifest.json")
                    ?: throw ManifestReadError(pluginFile, "No manifest.json found in archive")
                val text = zip.getInputStream(manifestEntry).bufferedReader().use { it.readText() }
                json.decodeFromString<PluginArchiveManifest>(text)
            }
        } catch (e: ManifestReadError) {
            throw e
        } catch (e: Exception) {
            throw ManifestReadError(pluginFile, "Failed to parse manifest.json", e)
        }
    }
}
