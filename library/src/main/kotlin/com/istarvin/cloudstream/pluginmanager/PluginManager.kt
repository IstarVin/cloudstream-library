@file:Suppress("UNUSED")

package com.istarvin.cloudstream.pluginmanager

import com.istarvin.cloudstream.pluginmanager.contracts.*
import com.istarvin.cloudstream.pluginmanager.internal.PluginManagerComposition
import com.istarvin.cloudstream.pluginmanager.orchestrator.PluginOrchestrator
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

    private val orchestrator: PluginOrchestrator = PluginManagerComposition(config.baseDir).createOrchestrator()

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

    /** List all available plugins enriched with installed/loaded status across all repositories. */
    suspend fun listAvailablePluginsEnriched(): List<AvailablePlugin> {
        return orchestrator.listAllAvailablePluginsEnriched()
    }

    /** List available plugins enriched with installed/loaded status for a specific repository. */
    suspend fun listAvailablePluginsEnriched(repositoryUrl: String): List<AvailablePlugin> {
        return orchestrator.listAvailablePluginsEnriched(repositoryUrl)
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

    /** List all currently loaded plugins. */
    suspend fun listLoadedPlugins(): List<InstalledPlugin> {
        return orchestrator.listLoadedPlugins()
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
