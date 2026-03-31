package com.istarvin.cloudstream.pluginmanager.runtime

import com.istarvin.cloudstream.pluginmanager.contracts.ExtractorRegistry
import com.istarvin.cloudstream.pluginmanager.contracts.PluginContext
import com.istarvin.cloudstream.pluginmanager.contracts.ProviderRegistry
import com.lagradost.cloudstream3.MainAPI

class DefaultPluginContext(
    override val sourcePluginId: String,
    private val providerRegistry: ProviderRegistry,
    private val extractorRegistry: ExtractorRegistry
) : PluginContext {
    override fun registerProvider(provider: MainAPI) {
        providerRegistry.add(provider, sourcePluginId)
    }

    override fun registerExtractor(extractor: MainAPI) {
        extractorRegistry.add(extractor, sourcePluginId)
    }
}
