package com.istarvin.cloudstream.pluginmanager.runtime

import com.istarvin.cloudstream.pluginmanager.contracts.ExtractorRegistry
import com.lagradost.cloudstream3.MainAPI

class ExtractorRegistryImpl : ExtractorRegistry {
    private val extractors = mutableListOf<MainAPI>()
    private val sourceMap = mutableMapOf<MainAPI, String>()

    override fun add(extractor: MainAPI, sourcePluginId: String) {
        synchronized(extractors) {
            extractors += extractor
            sourceMap[extractor] = sourcePluginId
        }
    }

    override fun removeBySource(sourcePluginId: String) {
        synchronized(extractors) {
            val toRemove = extractors.filter { sourceMap[it] == sourcePluginId }
            extractors.removeAll(toRemove)
            toRemove.forEach { sourceMap.remove(it) }
        }
    }

    override fun snapshot(): List<MainAPI> {
        synchronized(extractors) {
            return extractors.toList()
        }
    }

    override fun findByName(name: String): MainAPI? {
        synchronized(extractors) {
            return extractors.firstOrNull { it.name == name }
        }
    }
}
