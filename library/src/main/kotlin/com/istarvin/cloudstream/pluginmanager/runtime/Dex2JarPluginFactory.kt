package com.istarvin.cloudstream.pluginmanager.runtime

import com.googlecode.d2j.dex.Dex2jar
import com.istarvin.cloudstream.pluginmanager.contracts.PluginClassFactory
import com.lagradost.cloudstream3.plugins.BasePlugin
import java.net.URLClassLoader
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension

/**
 * [PluginClassFactory] that handles Android DEX-format `.cs3` plugin files.
 *
 * `.cs3` files are ZIP archives (like APKs) containing `classes.dex` compiled for Dalvik/ART.
 * [URLClassLoader] cannot load DEX bytecode directly, so this factory first converts the `.cs3`
 * to a JVM-compatible JAR using dex2jar, then loads the resulting JAR normally.
 *
 * The converted JAR is cached alongside the original `.cs3` file (same path, `.jar` extension)
 * to avoid re-converting on every load.
 */
class Dex2JarPluginFactory : PluginClassFactory {
    override suspend fun create(pluginFile: Path, pluginClassName: String): BasePlugin? {
        val file = pluginFile.toFile()
        if (!file.exists()) return null

        val jarCachePath = pluginFile.resolveSibling("${pluginFile.nameWithoutExtension}.jar")

        if (!jarCachePath.exists()) {
            Dex2jar.from(file).skipDebug(true).to(jarCachePath)
        }

        return runCatching {
            val classLoader = URLClassLoader(
                arrayOf(jarCachePath.toUri().toURL()),
                javaClass.classLoader
            )
            val pluginClass = Class.forName(pluginClassName, true, classLoader)
            val instance = pluginClass.getDeclaredConstructor().newInstance()
            val plugin = instance as? BasePlugin ?: return@runCatching null
            plugin.filename = pluginFile.name
            plugin
        }.getOrThrow()
    }
}
