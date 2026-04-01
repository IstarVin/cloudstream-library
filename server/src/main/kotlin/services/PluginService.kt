package com.istarvin.services

import com.istarvin.cloudstream.pluginmanager.PluginManager
import com.istarvin.cloudstream.pluginmanager.contracts.AvailablePlugin
import com.istarvin.cloudstream.pluginmanager.contracts.InstallResult
import com.istarvin.cloudstream.pluginmanager.contracts.InstalledPlugin
import com.istarvin.cloudstream.pluginmanager.contracts.PluginIndexEntry
import com.istarvin.cloudstream.pluginmanager.contracts.RepositoryRecord
import com.lagradost.cloudstream3.MainAPI

interface PluginService {
    suspend fun addRepository(url: String, customName: String? = null): RepositoryRecord
    suspend fun removeRepository(url: String)
    suspend fun listRepositories(): List<RepositoryRecord>
    suspend fun refreshCatalogs(): Int
    suspend fun refreshCatalog(repositoryUrl: String): List<PluginIndexEntry>
    suspend fun listAvailablePlugins(repositoryUrl: String? = null): List<AvailablePlugin>
    suspend fun installPlugin(
        repositoryUrl: String,
        internalName: String,
        loadAfterInstall: Boolean = true
    ): InstallResult

    suspend fun uninstallPlugin(filePath: String): Boolean
    suspend fun listInstalledPlugins(): List<InstalledPlugin>
    suspend fun listLoadedPlugins(): List<InstalledPlugin>
    suspend fun loadAllPlugins()
    suspend fun loadPlugin(filePath: String)
    fun unloadPlugin(filePath: String)
    fun listProviders(): List<MainAPI>
    fun getProvider(name: String): MainAPI?
}

class DefaultPluginService(
    private val pluginManager: PluginManager
) : PluginService {
    override suspend fun addRepository(url: String, customName: String?): RepositoryRecord {
        return pluginManager.addRepository(url, customName)
    }

    override suspend fun removeRepository(url: String) {
        pluginManager.removeRepository(url)
    }

    override suspend fun listRepositories(): List<RepositoryRecord> {
        return pluginManager.listRepositories()
    }

    override suspend fun refreshCatalogs(): Int {
        return pluginManager.refreshCatalogs()
    }

    override suspend fun refreshCatalog(repositoryUrl: String): List<PluginIndexEntry> {
        return pluginManager.refreshCatalog(repositoryUrl)
    }

    override suspend fun listAvailablePlugins(repositoryUrl: String?): List<AvailablePlugin> {
        return if (repositoryUrl.isNullOrBlank()) {
            pluginManager.listAvailablePluginsEnriched()
        } else {
            pluginManager.listAvailablePluginsEnriched(repositoryUrl)
        }
    }

    override suspend fun installPlugin(
        repositoryUrl: String,
        internalName: String,
        loadAfterInstall: Boolean
    ): InstallResult {
        return pluginManager.installPlugin(repositoryUrl, internalName, loadAfterInstall)
    }

    override suspend fun uninstallPlugin(filePath: String): Boolean {
        return pluginManager.uninstallPlugin(filePath)
    }

    override suspend fun listInstalledPlugins(): List<InstalledPlugin> {
        return pluginManager.listInstalledPlugins()
    }

    override suspend fun listLoadedPlugins(): List<InstalledPlugin> {
        return pluginManager.listLoadedPlugins()
    }

    override suspend fun loadAllPlugins() {
        pluginManager.loadAllPlugins()
    }

    override suspend fun loadPlugin(filePath: String) {
        pluginManager.loadPlugin(filePath)
    }

    override fun unloadPlugin(filePath: String) {
        pluginManager.unloadPlugin(filePath)
    }

    override fun listProviders(): List<MainAPI> {
        return pluginManager.listProviders()
    }

    override fun getProvider(name: String): MainAPI? {
        return pluginManager.getProvider(name)
    }
}