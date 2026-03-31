package com.example.pluginsystem

import java.nio.file.Path

sealed class InstallResult {
    data class Success(val plugin: InstalledPlugin, val loaded: Boolean) : InstallResult()
    data class NotFound(val repositoryUrl: String, val internalName: String) : InstallResult()
    data class Rejected(val reason: String) : InstallResult()
}

class PluginOrchestrator(
    private val repositoryUrlResolver: RepositoryUrlResolver,
    private val repositoryGateway: RepositoryGateway,
    private val repositoryStore: RepositoryStore,
    private val pluginIndexStore: PluginIndexStore,
    private val installedPluginStore: InstalledPluginStore,
    private val pluginBinaryStore: PluginBinaryStore,
    private val pluginSecurityPolicy: PluginSecurityPolicy,
    private val pluginManifestReader: PluginManifestReader,
    private val pluginClassFactory: PluginClassFactory,
    private val pluginRuntimeStore: PluginRuntimeStore,
    private val providerRegistry: ProviderRegistry,
    private val extractorRegistry: ExtractorRegistry
) {

    suspend fun addRepository(input: String, customName: String? = null): RepositoryRecord? {
        val resolved = repositoryUrlResolver.resolve(input) ?: return null
        val manifest = repositoryGateway.fetchRepositoryManifest(resolved) ?: return null

        val record = RepositoryRecord(
            name = customName?.takeIf { it.isNotBlank() } ?: manifest.name,
            url = resolved,
            iconUrl = manifest.iconUrl
        )

        repositoryStore.upsert(record)
        refreshRepositoryCatalog(resolved)
        return record
    }

    suspend fun refreshAllRepositoryCatalogs(): Int {
        var totalEntries = 0
        repositoryStore.list().forEach { repo ->
            totalEntries += refreshRepositoryCatalog(repo.url).size
        }
        return totalEntries
    }

    suspend fun refreshRepositoryCatalog(repositoryUrl: String): List<PluginIndexEntry> {
        val manifest = repositoryGateway.fetchRepositoryManifest(repositoryUrl) ?: return emptyList()
        val merged = mutableListOf<PluginIndexEntry>()

        manifest.pluginLists.forEach { pluginListUrl ->
            val list = repositoryGateway.fetchPluginIndex(pluginListUrl)
            merged += list.map { entry ->
                if (entry.repositoryUrl.isNullOrBlank()) {
                    entry.copy(repositoryUrl = repositoryUrl)
                } else {
                    entry
                }
            }
        }

        val deduped = merged.distinctBy { it.url }
        pluginIndexStore.put(repositoryUrl, deduped)
        return deduped
    }

    suspend fun installPlugin(
        repositoryUrl: String,
        internalName: String,
        loadAfterInstall: Boolean = true
    ): InstallResult {
        val entry = pluginIndexStore.find(repositoryUrl, internalName)
            ?: return InstallResult.NotFound(repositoryUrl, internalName)

        val binary = repositoryGateway.downloadPluginBinary(entry.url)
        val trusted = pluginSecurityPolicy.verify(entry, binary)
        if (!trusted) {
            return InstallResult.Rejected("Plugin security policy rejected download")
        }

        val targetPath = pluginBinaryStore.pathFor(repositoryUrl, internalName)
        pluginBinaryStore.write(targetPath, binary)

        val installed = InstalledPlugin(
            internalName = internalName,
            pluginUrl = entry.url,
            repositoryUrl = repositoryUrl,
            source = InstallSource.ONLINE,
            filePath = targetPath,
            version = entry.version,
            enabled = true
        )
        installedPluginStore.upsert(installed)

        val canLoad = loadAfterInstall && RemotePluginStatus.fromCode(entry.status) != RemotePluginStatus.DOWN
        val loaded = if (canLoad) loadPlugin(installed) else false

        return InstallResult.Success(installed, loaded)
    }

    suspend fun startupLoadInstalledPlugins() {
        installedPluginStore.list().forEach { installed ->
            if (pluginBinaryStore.exists(installed.filePath)) {
                loadPlugin(installed)
            }
        }
    }

    suspend fun uninstallPlugin(path: Path): Boolean {
        unloadPlugin(path)
        pluginBinaryStore.delete(path)
        installedPluginStore.removeByPath(path)
        return true
    }

    fun unloadPlugin(path: Path) {
        val sourceId = path.toString()

        pluginRuntimeStore.remove(path)?.let { plugin ->
            runCatching { plugin.beforeUnload() }
        }

        providerRegistry.removeBySource(sourceId)
        extractorRegistry.removeBySource(sourceId)
    }

    private suspend fun loadPlugin(installed: InstalledPlugin): Boolean {
        val manifest = pluginManifestReader.readManifest(installed.filePath) ?: return false

        val instance = pluginClassFactory.create(installed.filePath, manifest.pluginClassName)
            ?: return false

        unloadPlugin(installed.filePath)

        val sourceId = installed.filePath.toString()
        val context = DefaultPluginContext(sourceId, providerRegistry, extractorRegistry)

        instance.onLoad(context)
        pluginRuntimeStore.put(installed.filePath, instance)
        return true
    }
}

private class DefaultPluginContext(
    override val sourcePluginId: String,
    private val providerRegistry: ProviderRegistry,
    private val extractorRegistry: ExtractorRegistry
) : PluginContext {
    override fun registerProvider(provider: Provider) {
        provider.sourcePluginId = sourcePluginId
        providerRegistry.add(provider)
    }

    override fun registerExtractor(extractor: Extractor) {
        extractor.sourcePluginId = sourcePluginId
        extractorRegistry.add(extractor)
    }
}
