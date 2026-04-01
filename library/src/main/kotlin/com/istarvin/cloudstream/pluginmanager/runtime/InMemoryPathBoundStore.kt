package com.istarvin.cloudstream.pluginmanager.runtime

import com.istarvin.cloudstream.pluginmanager.contracts.ClassLoaderStore
import com.istarvin.cloudstream.pluginmanager.contracts.PathBoundStore
import com.istarvin.cloudstream.pluginmanager.contracts.PluginRuntimeStore
import com.lagradost.cloudstream3.plugins.BasePlugin
import java.net.URLClassLoader
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

open class InMemoryPathBoundStore<T> : PathBoundStore<T> {
    private val loaded = ConcurrentHashMap<Path, T & Any>()

    override fun put(path: Path, value: T & Any) {
        loaded[path] = value
    }

    override fun get(path: Path): T? = loaded[path]

    override fun remove(path: Path): T? = loaded.remove(path)

    override fun entries(): Map<Path, T> = loaded.toMap()
}

class InMemoryClassLoaderStore : InMemoryPathBoundStore<URLClassLoader>(), ClassLoaderStore
class InMemoryPluginRuntimeStore : InMemoryPathBoundStore<BasePlugin>(), PluginRuntimeStore
