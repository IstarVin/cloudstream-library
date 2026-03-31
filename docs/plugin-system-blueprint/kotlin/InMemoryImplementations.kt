package com.example.pluginsystem

import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

class InMemoryRepositoryStore : RepositoryStore {
    private val byUrl = ConcurrentHashMap<String, RepositoryRecord>()

    override suspend fun list(): List<RepositoryRecord> = byUrl.values.sortedBy { it.name }

    override suspend fun upsert(record: RepositoryRecord) {
        byUrl[record.url] = record
    }

    override suspend fun removeByUrl(url: String) {
        byUrl.remove(url)
    }
}

class InMemoryPluginIndexStore : PluginIndexStore {
    private val byRepo = ConcurrentHashMap<String, List<PluginIndexEntry>>()

    override suspend fun put(repositoryUrl: String, entries: List<PluginIndexEntry>) {
        byRepo[repositoryUrl] = entries
    }

    override suspend fun get(repositoryUrl: String): List<PluginIndexEntry> {
        return byRepo[repositoryUrl].orEmpty()
    }

    override suspend fun find(repositoryUrl: String, internalName: String): PluginIndexEntry? {
        return byRepo[repositoryUrl].orEmpty().firstOrNull { it.internalName == internalName }
    }
}

class InMemoryInstalledPluginStore : InstalledPluginStore {
    private val byPath = ConcurrentHashMap<Path, InstalledPlugin>()

    override suspend fun list(): List<InstalledPlugin> = byPath.values.sortedBy { it.internalName }

    override suspend fun upsert(plugin: InstalledPlugin) {
        byPath[plugin.filePath] = plugin
    }

    override suspend fun findByPath(path: Path): InstalledPlugin? = byPath[path]

    override suspend fun removeByPath(path: Path) {
        byPath.remove(path)
    }
}

class FileSystemPluginBinaryStore(
    private val baseDir: Path
) : PluginBinaryStore {
    override fun pathFor(repositoryUrl: String, internalName: String): Path {
        return PluginPathing.deterministicPath(baseDir, repositoryUrl, internalName)
    }

    override suspend fun write(path: Path, bytes: ByteArray) {
        Files.createDirectories(path.parent)
        Files.write(path, bytes)
    }

    override suspend fun exists(path: Path): Boolean = Files.exists(path)

    override suspend fun delete(path: Path) {
        Files.deleteIfExists(path)
    }
}

class InMemoryPluginRuntimeStore : PluginRuntimeStore {
    private val loaded = ConcurrentHashMap<Path, RuntimePlugin>()

    override fun put(path: Path, plugin: RuntimePlugin) {
        loaded[path] = plugin
    }

    override fun get(path: Path): RuntimePlugin? = loaded[path]

    override fun remove(path: Path): RuntimePlugin? = loaded.remove(path)

    override fun entries(): Map<Path, RuntimePlugin> = loaded.toMap()
}

class InMemoryProviderRegistry : ProviderRegistry {
    private val providers = mutableListOf<Provider>()

    override fun add(provider: Provider) {
        synchronized(providers) {
            providers += provider
        }
    }

    override fun removeBySource(sourcePluginId: String) {
        synchronized(providers) {
            providers.removeIf { it.sourcePluginId == sourcePluginId }
        }
    }

    override fun snapshot(): List<Provider> {
        synchronized(providers) {
            return providers.toList()
        }
    }
}

class InMemoryExtractorRegistry : ExtractorRegistry {
    private val extractors = mutableListOf<Extractor>()

    override fun add(extractor: Extractor) {
        synchronized(extractors) {
            extractors += extractor
        }
    }

    override fun removeBySource(sourcePluginId: String) {
        synchronized(extractors) {
            extractors.removeIf { it.sourcePluginId == sourcePluginId }
        }
    }

    override fun snapshot(): List<Extractor> {
        synchronized(extractors) {
            return extractors.toList()
        }
    }
}

/**
 * Placeholder policy only. Replace with signature/hash verification in production.
 */
class AllowAllSecurityPolicy : PluginSecurityPolicy {
    override suspend fun verify(entry: PluginIndexEntry, binary: ByteArray): Boolean = true
}
