package com.istarvin.cloudstream.pluginmanager.orchestrator

import android.content.Context
import com.istarvin.cloudstream.pluginmanager.contracts.*
import com.istarvin.cloudstream.pluginmanager.runtime.MockAndroidContext
import com.lagradost.cloudstream3.APIHolder
import java.nio.file.Path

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
    private val pluginRuntimeStore: PluginRuntimeStore
) {

    // ── Repository Management ──

    suspend fun addRepository(input: String, customName: String? = null): RepositoryRecord? {
        val resolved = repositoryUrlResolver.resolve(input) ?: return null
        val manifest = repositoryGateway.fetchRepositoryManifest(resolved) ?: return null

        val record = RepositoryRecord(name = customName?.takeIf { it.isNotBlank() } ?: manifest.name,
            url = resolved,
            iconUrl = manifest.iconUrl)

        repositoryStore.upsert(record)
        refreshRepositoryCatalog(resolved)
        return record
    }

    suspend fun removeRepository(url: String) {
        // Uninstall all plugins from this repository
        installedPluginStore.list().filter { it.repositoryUrl == url }.forEach { uninstallPlugin(it.filePath) }

        repositoryStore.removeByUrl(url)
    }

    suspend fun listRepositories(): List<RepositoryRecord> {
        return repositoryStore.list()
    }

    // ── Catalog Refresh ──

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

    // ── Plugin Catalog Query ──

    suspend fun listAvailablePlugins(repositoryUrl: String): List<PluginIndexEntry> {
        return pluginIndexStore.get(repositoryUrl)
    }

    suspend fun listAllAvailablePlugins(): List<PluginIndexEntry> {
        return repositoryStore.list().flatMap { pluginIndexStore.get(it.url) }
    }

    // ── Install / Uninstall ──

    suspend fun installPlugin(
        repositoryUrl: String, internalName: String, loadAfterInstall: Boolean = true
    ): InstallResult {
        val entry = pluginIndexStore.find(repositoryUrl, internalName) ?: return InstallResult.NotFound(
            repositoryUrl, internalName
        )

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
            filePath = targetPath.toString(),
            version = entry.version,
            enabled = true
        )
        installedPluginStore.upsert(installed)

        val canLoad = loadAfterInstall && RemotePluginStatus.fromCode(entry.status) != RemotePluginStatus.DOWN
        val loaded = if (canLoad) loadPlugin(installed) else false

        return InstallResult.Success(installed, loaded)
    }

    suspend fun uninstallPlugin(filePath: String): Boolean {
        val path = Path.of(filePath)
        unloadPlugin(filePath)
        pluginBinaryStore.delete(path)
        installedPluginStore.removeByPath(filePath)
        return true
    }

    // ── Load / Unload ──

    suspend fun startupLoadInstalledPlugins() {
        installedPluginStore.list().forEach { installed ->
            if (installed.enabled && pluginBinaryStore.exists(installed.resolvedPath())) {
                loadPlugin(installed)
            }
        }
    }

    fun unloadPlugin(filePath: String) {
        val path = Path.of(filePath)

        pluginRuntimeStore.remove(path)?.let { plugin ->
            runCatching { plugin.beforeUnload() }
        }

        APIHolder.apis.filter { it.sourcePlugin == filePath }
            .forEach { APIHolder.removePluginMapping(it) }
    }

    suspend fun listInstalledPlugins(): List<InstalledPlugin> {
        return installedPluginStore.list()
    }

    private suspend fun loadPlugin(installed: InstalledPlugin): Boolean {
        val manifest = pluginManifestReader.readManifest(installed.resolvedPath()) ?: return false

        val instance = pluginClassFactory.create(installed.resolvedPath(), manifest.pluginClassName) ?: return false

        // Unload any previous version first
        unloadPlugin(installed.filePath)

        val apisBefore = APIHolder.apis.toSet()

        val load = instance.javaClass.getMethod("load", Context::class.java)
        load.invoke(instance, MockAndroidContext())

        // Tag any newly registered providers with their source plugin path so unload works
        APIHolder.apis.filter { it !in apisBefore && it.sourcePlugin == null }
            .forEach { it.sourcePlugin = installed.filePath }

        pluginRuntimeStore.put(installed.resolvedPath(), instance)
        return true
    }
}
