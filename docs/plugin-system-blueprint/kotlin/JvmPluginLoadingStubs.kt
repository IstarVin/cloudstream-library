package com.example.pluginsystem

import java.net.URLClassLoader
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Small JSON abstraction so you can plug in Moshi, Jackson, kotlinx.serialization, etc.
 */
interface JsonCodec {
    fun <T : Any> decode(json: String, type: Class<T>): T?
}

/**
 * Reads manifest.json from plugin archive (.cs3/.zip) on a JVM runtime.
 *
 * Android adaptation:
 * - Keep manifest extraction logic.
 * - Replace class loading strategy with PathClassLoader or DexClassLoader.
 */
class ZipManifestReader(
    private val jsonCodec: JsonCodec
) : PluginManifestReader {
    override suspend fun readManifest(pluginFile: Path): PluginArchiveManifest? {
        if (!pluginFile.toFile().exists()) return null

        ZipFile(pluginFile.toFile()).use { zip ->
            val manifestEntry = zip.getEntry("manifest.json") ?: return null
            val text = zip.getInputStream(manifestEntry).bufferedReader().use { it.readText() }
            return jsonCodec.decode(text, PluginArchiveManifest::class.java)
        }
    }
}

/**
 * JVM-only class loading stub.
 *
 * Android adaptation:
 * - Use PathClassLoader(filePath, parentClassLoader).
 * - loadClass(manifest.pluginClassName).
 */
class UrlClassPluginFactory : PluginClassFactory {
    override suspend fun create(pluginFile: Path, pluginClassName: String): RuntimePlugin? {
        val file = pluginFile.toFile()
        if (!file.exists()) return null

        val classLoader = URLClassLoader(arrayOf(file.toURI().toURL()), javaClass.classLoader)
        val pluginClass = Class.forName(pluginClassName, true, classLoader)
        val instance = pluginClass.getDeclaredConstructor().newInstance()
        return instance as? RuntimePlugin
    }
}
