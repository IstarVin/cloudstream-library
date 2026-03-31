package com.istarvin.cloudstream.pluginmanager.storage

import com.istarvin.cloudstream.pluginmanager.contracts.PluginIndexEntry
import com.istarvin.cloudstream.pluginmanager.contracts.PluginIndexStore
import java.util.concurrent.ConcurrentHashMap

class InMemoryPluginIndexStore : PluginIndexStore {
    private val byRepo = ConcurrentHashMap<String, List<PluginIndexEntry>>()

    override suspend fun put(repositoryUrl: String, entries: List<PluginIndexEntry>) {
        byRepo[repositoryUrl] = entries
    }

    override suspend fun get(repositoryUrl: String): List<PluginIndexEntry> {
        return byRepo[repositoryUrl].orEmpty()
    }

    override suspend fun find(repositoryUrl: String, internalName: String): PluginIndexEntry? {
        return byRepo[repositoryUrl].orEmpty().firstOrNull { it.internalName == internalName }
    }
}
