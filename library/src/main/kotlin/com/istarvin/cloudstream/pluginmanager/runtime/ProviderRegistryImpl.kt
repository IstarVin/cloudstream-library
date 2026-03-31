package com.istarvin.cloudstream.pluginmanager.runtime

import com.istarvin.cloudstream.pluginmanager.contracts.ProviderRegistry
import com.lagradost.cloudstream3.MainAPI

class ProviderRegistryImpl : ProviderRegistry {
    private val providers = mutableListOf<MainAPI>()
    private val sourceMap = mutableMapOf<MainAPI, String>()

    override fun add(provider: MainAPI, sourcePluginId: String) {
        synchronized(providers) {
            providers += provider
            sourceMap[provider] = sourcePluginId
        }
    }

    override fun removeBySource(sourcePluginId: String) {
        synchronized(providers) {
            val toRemove = providers.filter { sourceMap[it] == sourcePluginId }
            providers.removeAll(toRemove)
            toRemove.forEach { sourceMap.remove(it) }
        }
    }

    override fun snapshot(): List<MainAPI> {
        synchronized(providers) {
            return providers.toList()
        }
    }

    override fun findByName(name: String): MainAPI? {
        synchronized(providers) {
            return providers.firstOrNull { it.name == name }
        }
    }
}
