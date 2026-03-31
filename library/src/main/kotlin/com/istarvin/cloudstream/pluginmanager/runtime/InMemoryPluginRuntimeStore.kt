package com.istarvin.cloudstream.pluginmanager.runtime

import com.istarvin.cloudstream.pluginmanager.contracts.PluginRuntimeStore
import com.lagradost.cloudstream3.plugins.BasePlugin
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

class InMemoryPluginRuntimeStore : PluginRuntimeStore {
    private val loaded = ConcurrentHashMap<Path, BasePlugin>()

    override fun put(path: Path, plugin: BasePlugin) {
        loaded[path] = plugin
    }

    override fun get(path: Path): BasePlugin? = loaded[path]

    override fun remove(path: Path): BasePlugin? = loaded.remove(path)

    override fun entries(): Map<Path, BasePlugin> = loaded.toMap()
}
