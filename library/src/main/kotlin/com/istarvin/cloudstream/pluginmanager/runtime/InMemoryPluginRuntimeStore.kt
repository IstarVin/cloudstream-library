package com.istarvin.cloudstream.pluginmanager.runtime

import com.istarvin.cloudstream.pluginmanager.contracts.PluginRuntimeStore
import com.istarvin.cloudstream.pluginmanager.contracts.RuntimePlugin
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

class InMemoryPluginRuntimeStore : PluginRuntimeStore {
    private val loaded = ConcurrentHashMap<Path, RuntimePlugin>()

    override fun put(path: Path, plugin: RuntimePlugin) {
        loaded[path] = plugin
    }

    override fun get(path: Path): RuntimePlugin? = loaded[path]

    override fun remove(path: Path): RuntimePlugin? = loaded.remove(path)

    override fun entries(): Map<Path, RuntimePlugin> = loaded.toMap()
}
