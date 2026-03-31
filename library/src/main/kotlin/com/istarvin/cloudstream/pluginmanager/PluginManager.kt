package com.istarvin.cloudstream.pluginmanager

import com.istarvin.cloudstream.pluginmanager.contracts.*
import com.istarvin.cloudstream.pluginmanager.network.DefaultRepositoryGateway
import com.istarvin.cloudstream.pluginmanager.network.DefaultRepositoryUrlResolver
import com.istarvin.cloudstream.pluginmanager.orchestrator.PluginOrchestrator
import com.istarvin.cloudstream.pluginmanager.runtime.*
import com.istarvin.cloudstream.pluginmanager.storage.FileSystemPluginBinaryStore
import com.istarvin.cloudstream.pluginmanager.storage.InMemoryPluginIndexStore
import com.istarvin.cloudstream.pluginmanager.storage.JsonInstalledPluginStore
import com.istarvin.cloudstream.pluginmanager.storage.JsonRepositoryStore
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.ExtractorLink
import java.nio.file.Path

/**
 * Configuration for constructing a [PluginManager].
 *
 * @param baseDir Root directory for all plugin manager data (plugins, config files).
 */
data class PluginManagerConfig(
    val baseDir: Path
)

/**
 * Top-level entry point for the plugin system.
 *
 * Manages repositories, plugin catalogs, installation, loading, and provides
 * seamless access to loaded [MainAPI] providers for scraping operations.
 *
 * Usage:
 * ```kotlin
 * val pm = PluginManager(PluginManagerConfig(Path.of("data/plugins")))
 * pm.addRepository("https://example.com/repo")
 * pm.refreshCatalogs()
 * pm.installPlugin("https://example.com/repo", "MyPlugin")
 * val provider = pm.getProvider("MyPlugin")
 * val mainPage = provider?.getMainPage(page = 1, request = ...)
 * ```
 */
class PluginManager(config: PluginManagerConfig) {

    private val providerRegistry: ProviderRegistry = ProviderRegistryImpl()
    private val extractorRegistry: ExtractorRegistry = ExtractorRegistryImpl()

    private val orchestrator: PluginOrchestrator

    init {
        val baseDir = config.baseDir

        val repositoryStore = JsonRepositoryStore(baseDir.resolve("repositories.json"))
        val installedPluginStore = JsonInstalledPluginStore(baseDir.resolve("installed.json"))
        val pluginIndexStore = InMemoryPluginIndexStore()
        val pluginBinaryStore = FileSystemPluginBinaryStore(baseDir.resolve("plugins"))
        val pluginRuntimeStore = InMemoryPluginRuntimeStore()

        val securityPolicy = object : PluginSecurityPolicy {
            override suspend fun verify(entry: PluginIndexEntry, binary: ByteArray): Boolean = true
        }

        orchestrator = PluginOrchestrator(
            repositoryUrlResolver = DefaultRepositoryUrlResolver(),
            repositoryGateway = DefaultRepositoryGateway(),
            repositoryStore = repositoryStore,
            pluginIndexStore = pluginIndexStore,
            installedPluginStore = installedPluginStore,
            pluginBinaryStore = pluginBinaryStore,
            pluginSecurityPolicy = securityPolicy,
            pluginManifestReader = ZipManifestReader(),
            pluginClassFactory = UrlClassPluginFactory(),
            pluginRuntimeStore = pluginRuntimeStore,
            providerRegistry = providerRegistry,
            extractorRegistry = extractorRegistry
        )
    }

    // ── Repository Management ──

    /** Add a repository by URL. Fetches its manifest and warms the plugin catalog cache. */
    suspend fun addRepository(url: String, customName: String? = null): RepositoryRecord? {
        return orchestrator.addRepository(url, customName)
    }

    /** Remove a repository and uninstall all plugins from it. */
    suspend fun removeRepository(url: String) {
        orchestrator.removeRepository(url)
    }

    /** List all saved repositories. */
    suspend fun listRepositories(): List<RepositoryRecord> {
        return orchestrator.listRepositories()
    }

    /** Refresh plugin catalogs for all repositories. Returns total number of catalog entries. */
    suspend fun refreshCatalogs(): Int {
        return orchestrator.refreshAllRepositoryCatalogs()
    }

    /** Refresh plugin catalog for a single repository. */
    suspend fun refreshCatalog(repositoryUrl: String): List<PluginIndexEntry> {
        return orchestrator.refreshRepositoryCatalog(repositoryUrl)
    }

    // ── Plugin Catalog ──

    /** List all available (remote) plugins across all repositories. */
    suspend fun listAvailablePlugins(): List<PluginIndexEntry> {
        return orchestrator.listAllAvailablePlugins()
    }

    /** List available (remote) plugins for a specific repository. */
    suspend fun listAvailablePlugins(repositoryUrl: String): List<PluginIndexEntry> {
        return orchestrator.listAvailablePlugins(repositoryUrl)
    }

    // ── Plugin Installation ──

    /** Install a plugin from a repository. Optionally load it immediately. */
    suspend fun installPlugin(
        repositoryUrl: String,
        internalName: String,
        loadAfterInstall: Boolean = true
    ): InstallResult {
        return orchestrator.installPlugin(repositoryUrl, internalName, loadAfterInstall)
    }

    /** Uninstall a plugin by its file path and remove it from disk. */
    suspend fun uninstallPlugin(filePath: String): Boolean {
        return orchestrator.uninstallPlugin(filePath)
    }

    /** List all installed plugins. */
    suspend fun listInstalledPlugins(): List<InstalledPlugin> {
        return orchestrator.listInstalledPlugins()
    }

    // ── Plugin Loading ──

    /** Load all installed and enabled plugins on startup. */
    suspend fun loadAllPlugins() {
        orchestrator.startupLoadInstalledPlugins()
    }

    /** Unload a single plugin by file path. Cleans up its registered providers/extractors. */
    fun unloadPlugin(filePath: String) {
        orchestrator.unloadPlugin(filePath)
    }

    // ── Provider Access ──

    /** Get all currently loaded providers. */
    fun listProviders(): List<MainAPI> {
        return providerRegistry.snapshot()
    }

    /** Find a loaded provider by name. */
    fun getProvider(name: String): MainAPI? {
        return providerRegistry.findByName(name)
    }

    // ── Extractor Access ──

    /** Get all currently loaded extractors. */
    fun listExtractors(): List<MainAPI> {
        return extractorRegistry.snapshot()
    }

    /** Find a loaded extractor by name. */
    fun getExtractor(name: String): MainAPI? {
        return extractorRegistry.findByName(name)
    }

    // ── Convenience: Direct Provider Operations ──

    /**
     * Get main page content from a named provider.
     * Delegates to [MainAPI.getMainPage].
     */
    suspend fun getMainPage(providerName: String, page: Int, request: MainPageRequest): HomePageResponse? {
        return getProvider(providerName)?.getMainPage(page, request)
    }

    /**
     * Search for content via a named provider.
     * Delegates to [MainAPI.search].
     */
    suspend fun search(providerName: String, query: String): List<SearchResponse>? {
        return getProvider(providerName)?.search(query)
    }

    /**
     * Load full content details from a named provider.
     * Delegates to [MainAPI.load].
     */
    suspend fun load(providerName: String, url: String): LoadResponse? {
        return getProvider(providerName)?.load(url)
    }

    /**
     * Extract playable links from a named provider.
     * Delegates to [MainAPI.loadLinks].
     */
    suspend fun loadLinks(
        providerName: String,
        data: String,
        isCasting: Boolean = false,
        subtitleCallback: (SubtitleFile) -> Unit = {},
        callback: (ExtractorLink) -> Unit = {}
    ): Boolean {
        return getProvider(providerName)?.loadLinks(data, isCasting, subtitleCallback, callback) ?: false
    }
}
