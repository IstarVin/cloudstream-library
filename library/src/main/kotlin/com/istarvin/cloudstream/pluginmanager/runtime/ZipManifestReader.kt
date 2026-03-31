package com.istarvin.cloudstream.pluginmanager.runtime

import com.istarvin.cloudstream.pluginmanager.contracts.PluginArchiveManifest
import com.istarvin.cloudstream.pluginmanager.contracts.PluginManifestReader
import kotlinx.serialization.json.Json
import java.nio.file.Path
import java.util.zip.ZipFile

class ZipManifestReader(
    private val json: Json = Json { ignoreUnknownKeys = true }
) : PluginManifestReader {
    override suspend fun readManifest(pluginFile: Path): PluginArchiveManifest? {
        val file = pluginFile.toFile()
        if (!file.exists()) return null

        return runCatching {
            ZipFile(file).use { zip ->
                val manifestEntry = zip.getEntry("manifest.json") ?: return null
                val text = zip.getInputStream(manifestEntry).bufferedReader().use { it.readText() }
                json.decodeFromString<PluginArchiveManifest>(text)
            }
        }.getOrNull()
    }
}
