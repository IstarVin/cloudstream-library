package com.istarvin.cloudstream.pluginmanager.orchestrator

import android.content.Context
import com.istarvin.cloudstream.pluginmanager.contracts.*
import com.istarvin.cloudstream.pluginmanager.runtime.InMemoryClassLoaderStore
import com.istarvin.cloudstream.pluginmanager.runtime.MockAndroidContext
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.extractorApis
import java.nio.file.Path
import kotlin.io.path.deleteExisting
import kotlin.io.path.exists
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension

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
    private val classLoaderStore: ClassLoaderStore = InMemoryClassLoaderStore()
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
        syncInstalledPluginsWithCatalog(repositoryUrl, deduped)
        return deduped
    }

    private suspend fun syncInstalledPluginsWithCatalog(
        repositoryUrl: String, entries: List<PluginIndexEntry>
    ) {
        if (entries.isEmpty()) return

        val latestByInternalName = entries.associateBy { it.internalName }

        installedPluginStore.list().asSequence()
            .filter { it.source == InstallSource.ONLINE && it.repositoryUrl == repositoryUrl }.forEach { installed ->
                val latest = latestByInternalName[installed.internalName] ?: return@forEach
                if (latest.version == installed.version) return@forEach

                runCatching {
                    updateInstalledPluginFromCatalog(installed, latest)
                }
            }
    }

    private suspend fun updateInstalledPluginFromCatalog(
        installed: InstalledPlugin, entry: PluginIndexEntry
    ) {
        val binary = repositoryGateway.downloadPluginBinary(entry.url)
        val trusted = pluginSecurityPolicy.verify(entry, binary)
        if (!trusted) return

        pluginBinaryStore.write(installed.resolvedPath(), binary)

        val updated = installed.copy(
            pluginUrl = entry.url, version = entry.version
        )
        installedPluginStore.upsert(updated)

        val canLoad = updated.enabled && RemotePluginStatus.fromCode(entry.status) != RemotePluginStatus.DOWN
        if (canLoad) {
            val pluginPath = updated.resolvedPath()
            val jarCachePath = pluginPath.resolveSibling("${pluginPath.nameWithoutExtension}.jar")
            if (jarCachePath.exists()) jarCachePath.deleteExisting()

            loadPlugin(updated)
        }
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

        classLoaderStore.remove(path)?.let { classLoader ->
            runCatching { classLoader.close() }
        }

        synchronized(APIHolder.apis) {
            APIHolder.apis.filter { it.sourcePlugin == filePath }.forEach { APIHolder.removePluginMapping(it) }
        }

        synchronized(APIHolder.allProviders) {
            APIHolder.allProviders.removeIf { provider -> provider.sourcePlugin == path.name }
        }

        extractorApis.removeIf { provider: ExtractorApi -> provider.sourcePlugin == filePath }
    }

    suspend fun listInstalledPlugins(): List<InstalledPlugin> {
        return installedPluginStore.list()
    }

    suspend fun loadPlugin(filePath: String): Boolean {
        val installed = installedPluginStore.findByPath(filePath) ?: return false
        return loadPlugin(installed)
    }

    private suspend fun loadPlugin(installed: InstalledPlugin): Boolean {
        val manifest = pluginManifestReader.readManifest(installed.resolvedPath()) ?: return false

        val (instance, classLoader) = pluginClassFactory.create(installed.resolvedPath(), manifest.pluginClassName)
        if (instance == null || classLoader == null) return false

        instance.filename = installed.filePath

        // Unload any previous version first
        unloadPlugin(installed.filePath)

        val load = instance.javaClass.getMethod("load", Context::class.java)
        load.invoke(instance, MockAndroidContext())

        pluginRuntimeStore.put(installed.resolvedPath(), instance)
        classLoaderStore.put(installed.resolvedPath(), classLoader)
        return true
    }
}
