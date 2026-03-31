package com.istarvin.cloudstream.pluginmanager.runtime

import com.istarvin.cloudstream.pluginmanager.contracts.PluginClassFactory
import com.istarvin.cloudstream.pluginmanager.contracts.RuntimePlugin
import java.net.URLClassLoader
import java.nio.file.Path

class UrlClassPluginFactory : PluginClassFactory {
    override suspend fun create(pluginFile: Path, pluginClassName: String): RuntimePlugin? {
        val file = pluginFile.toFile()
        if (!file.exists()) return null

        return runCatching {
            val classLoader = URLClassLoader(
                arrayOf(file.toURI().toURL()),
                javaClass.classLoader
            )
            val pluginClass = Class.forName(pluginClassName, true, classLoader)
            val instance = pluginClass.getDeclaredConstructor().newInstance()
            instance as? RuntimePlugin
        }.getOrThrow()
    }
}
