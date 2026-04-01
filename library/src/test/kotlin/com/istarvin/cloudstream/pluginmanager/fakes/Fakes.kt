package com.istarvin.cloudstream.pluginmanager.fakes

import com.istarvin.cloudstream.pluginmanager.contracts.*
import com.lagradost.cloudstream3.plugins.BasePlugin
import java.net.URLClassLoader
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

// ── Repository Layer Fakes ──

class FakeRepositoryUrlResolver(
    private val mapping: MutableMap<String, String> = mutableMapOf()
) : RepositoryUrlResolver {
    private val failures: MutableSet<String> = mutableSetOf()

    fun willResolve(input: String, output: String?) {
        if (output != null) mapping[input] = output else failures.add(input)
    }

    override suspend fun resolve(input: String): String {
        if (input in failures || input !in mapping) {
            throw UrlResolutionError(input, "No resolution configured for '$input'")
        }
        return mapping[input]!!
    }
}

class FakeRepositoryGateway : RepositoryGateway {
    private val manifests = mutableMapOf<String, RepositoryManifest?>()
    private val indices = mutableMapOf<String, List<PluginIndexEntry>>()
    private val binaries = mutableMapOf<String, ByteArray>()

    fun setManifest(url: String, manifest: RepositoryManifest?) { manifests[url] = manifest }
    fun setIndex(url: String, entries: List<PluginIndexEntry>) { indices[url] = entries }
    fun setBinary(url: String, bytes: ByteArray) { binaries[url] = bytes }

    override suspend fun fetchRepositoryManifest(repositoryUrl: String): RepositoryManifest =
        manifests[repositoryUrl] ?: throw ManifestFetchError(repositoryUrl, "No manifest staged")

    override suspend fun fetchPluginIndex(pluginListUrl: String): List<PluginIndexEntry> =
        indices[pluginListUrl] ?: throw PluginIndexFetchError(pluginListUrl, "No index staged")

    override suspend fun downloadPluginBinary(pluginUrl: String): ByteArray =
        binaries[pluginUrl] ?: throw PluginDownloadError(pluginUrl, RuntimeException("No binary staged for $pluginUrl"))
}

class FakeRepositoryStore : RepositoryStore {
    private val byUrl = linkedMapOf<String, RepositoryRecord>()

    override suspend fun list(): List<RepositoryRecord> = byUrl.values.sortedBy { it.name }
    override suspend fun upsert(record: RepositoryRecord) { byUrl[record.url] = record }
    override suspend fun removeByUrl(url: String) { byUrl.remove(url) }
}

// ── Plugin Index Fake ──

class FakePluginIndexStore : PluginIndexStore {
    private val byRepo = ConcurrentHashMap<String, List<PluginIndexEntry>>()

    override suspend fun put(repositoryUrl: String, entries: List<PluginIndexEntry>) {
        byRepo[repositoryUrl] = entries
    }
    override suspend fun get(repositoryUrl: String): List<PluginIndexEntry> =
        byRepo[repositoryUrl].orEmpty()
    override suspend fun find(repositoryUrl: String, internalName: String): PluginIndexEntry? =
        byRepo[repositoryUrl].orEmpty().firstOrNull { it.internalName == internalName }
}

// ── Installed Plugin Fake ──

class FakeInstalledPluginStore : InstalledPluginStore {
    private val byPath = linkedMapOf<String, InstalledPlugin>()

    override suspend fun list(): List<InstalledPlugin> = byPath.values.sortedBy { it.internalName }
    override suspend fun upsert(plugin: InstalledPlugin) { byPath[plugin.filePath] = plugin }
    override suspend fun findByPath(filePath: String): InstalledPlugin? = byPath[filePath]
    override suspend fun removeByPath(filePath: String) { byPath.remove(filePath) }
}

// ── Binary Store Fake ──

class FakePluginBinaryStore : PluginBinaryStore {
    private val store = ConcurrentHashMap<Path, ByteArray>()

    override fun pathFor(repositoryUrl: String, internalName: String): Path =
        PluginPathing.deterministicPath(Path.of("fake-plugins"), repositoryUrl, internalName)

    override suspend fun write(path: Path, bytes: ByteArray) { store[path] = bytes }
    override suspend fun exists(path: Path): Boolean = store.containsKey(path)
    override suspend fun delete(path: Path) { store.remove(path) }
}

// ── Security Policy Fake ──

class FakePluginSecurityPolicy(private var accept: Boolean = true) : PluginSecurityPolicy {
    fun setAccept(v: Boolean) { accept = v }
    override suspend fun verify(entry: PluginIndexEntry, binary: ByteArray): Boolean = accept
}

// ── Runtime Fakes ──

class FakePluginManifestReader : PluginManifestReader {
    private val manifests = mutableMapOf<Path, PluginArchiveManifest?>()

    fun setManifest(path: Path, manifest: PluginArchiveManifest?) { manifests[path] = manifest }

    override suspend fun readManifest(pluginFile: Path): PluginArchiveManifest =
        manifests[pluginFile] ?: throw ManifestReadError(pluginFile, "No manifest staged")
}

class StubBasePlugin(val id: String = "stub") : BasePlugin() {
    var unloaded = false
    override fun beforeUnload() { unloaded = true }
}

class FakePluginClassFactory : PluginClassFactory {
    private val plugins = mutableMapOf<Path, Pair<BasePlugin?, URLClassLoader?>>()

    fun setPlugin(path: Path, plugin: BasePlugin?, classLoader: URLClassLoader? = URLClassLoader(emptyArray())) {
        plugins[path] = plugin to classLoader
    }

    override suspend fun create(pluginFile: Path, pluginClassName: String): Pair<BasePlugin, URLClassLoader> {
        val (plugin, classLoader) = plugins[pluginFile] ?: throw PluginLoadError(pluginFile, "No plugin staged")
        if (plugin == null || classLoader == null) throw PluginLoadError(pluginFile, "Plugin or classloader is null")
        return plugin to classLoader
    }
}

class FakePluginRuntimeStore : PluginRuntimeStore {
    private val loaded = ConcurrentHashMap<Path, BasePlugin>()

    override fun put(path: Path, value: BasePlugin) { loaded[path] = value }
    override fun get(path: Path): BasePlugin? = loaded[path]
    override fun remove(path: Path): BasePlugin? = loaded.remove(path)
    override fun entries(): Map<Path, BasePlugin> = loaded.toMap()
}
