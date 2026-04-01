@file:Suppress("UNUSED")

package com.istarvin.cloudstream.pluginmanager

import com.istarvin.cloudstream.pluginmanager.contracts.*
import com.istarvin.cloudstream.pluginmanager.network.DefaultRepositoryGateway
import com.istarvin.cloudstream.pluginmanager.network.DefaultRepositoryUrlResolver
import com.istarvin.cloudstream.pluginmanager.orchestrator.PluginOrchestrator
import com.istarvin.cloudstream.pluginmanager.runtime.Dex2JarPluginFactory
import com.istarvin.cloudstream.pluginmanager.runtime.InMemoryClassLoaderStore
import com.istarvin.cloudstream.pluginmanager.runtime.InMemoryPluginRuntimeStore
import com.istarvin.cloudstream.pluginmanager.runtime.ZipManifestReader
import com.istarvin.cloudstream.pluginmanager.storage.FileSystemPluginBinaryStore
import com.istarvin.cloudstream.pluginmanager.storage.InMemoryPluginIndexStore
import com.istarvin.cloudstream.pluginmanager.storage.JsonInstalledPluginStore
import com.istarvin.cloudstream.pluginmanager.storage.JsonRepositoryStore
import com.lagradost.cloudstream3.*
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

    private val orchestrator: PluginOrchestrator

    init {
        val baseDir = config.baseDir

        val repositoryStore = JsonRepositoryStore(baseDir.resolve("repositories.json"))
        val installedPluginStore = JsonInstalledPluginStore(baseDir.resolve("installed.json"))
        val pluginIndexStore = InMemoryPluginIndexStore()
        val pluginBinaryStore = FileSystemPluginBinaryStore(baseDir.resolve("plugins"))
        val pluginRuntimeStore = InMemoryPluginRuntimeStore()
        val classLoaderStore = InMemoryClassLoaderStore()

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
            pluginClassFactory = Dex2JarPluginFactory(),
            pluginRuntimeStore = pluginRuntimeStore,
            classLoaderStore = classLoaderStore
        )
    }

    // ── Repository Management ──

    /** Add a repository by URL. Fetches its manifest and warms the plugin catalog cache.
     * @throws UrlResolutionError if the URL is invalid
     * @throws ManifestFetchError if the manifest cannot be fetched
     */
    suspend fun addRepository(url: String, customName: String? = null): RepositoryRecord {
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

    /** Install a plugin from a repository. Optionally, load it immediately. */
    suspend fun installPlugin(
        repositoryUrl: String, internalName: String, loadAfterInstall: Boolean = true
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

    /** Load the installed plugin by the file path.
     * @throws PluginNotInstalledError if no installed plugin found at the path
     * @throws ManifestReadError if the plugin manifest is unreadable
     * @throws PluginLoadError if the plugin class cannot be loaded
     */
    suspend fun loadPlugin(filePath: String) = orchestrator.loadPlugin(filePath)


    /** Unload a single plugin by file path. Cleans up its registered providers/extractors. */
    fun unloadPlugin(filePath: String) = orchestrator.unloadPlugin(filePath)


    // ── Provider Access ──

    /** Get all currently loaded providers registered by plugins. */
    fun listProviders(): List<MainAPI> {
        return APIHolder.apis
    }

    /** Find a loaded provider by name. */
    fun getProvider(name: String): MainAPI? {
        return APIHolder.getApiFromNameNull(name)
    }
}

suspend fun MainAPI.getMainPage(page: Int, data: MainPageData): HomePageResponse? =
    this.getMainPage(page, MainPageRequest(data.name, data.data, data.horizontalImages))
