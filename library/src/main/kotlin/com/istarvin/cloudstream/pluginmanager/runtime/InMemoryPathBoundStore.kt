package com.istarvin.cloudstream.pluginmanager.runtime

import com.istarvin.cloudstream.pluginmanager.contracts.PathBoundStore
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

open class InMemoryPathBoundStore<T> : PathBoundStore<T> {
    private val loaded = ConcurrentHashMap<Path, T>()

    override fun put(path: Path, value: T) {
        loaded[path] = value
    }

    override fun get(path: Path): T? = loaded[path]

    override fun remove(path: Path): T? = loaded.remove(path)

    override fun entries(): Map<Path, T> = loaded.toMap()
}