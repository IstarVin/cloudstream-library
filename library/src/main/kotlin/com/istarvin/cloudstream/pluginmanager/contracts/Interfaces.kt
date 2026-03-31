package com.istarvin.cloudstream.pluginmanager.contracts

import com.lagradost.cloudstream3.MainAPI
import java.nio.file.Path

// ── Repository Layer ──

interface RepositoryUrlResolver {
    suspend fun resolve(input: String): String?
}

interface RepositoryGateway {
    suspend fun fetchRepositoryManifest(repositoryUrl: String): RepositoryManifest?
    suspend fun fetchPluginIndex(pluginListUrl: String): List<PluginIndexEntry>
    suspend fun downloadPluginBinary(pluginUrl: String): ByteArray
}

interface RepositoryStore {
    suspend fun list(): List<RepositoryRecord>
    suspend fun upsert(record: RepositoryRecord)
    suspend fun removeByUrl(url: String)
}

interface PluginIndexStore {
    suspend fun put(repositoryUrl: String, entries: List<PluginIndexEntry>)
    suspend fun get(repositoryUrl: String): List<PluginIndexEntry>
    suspend fun find(repositoryUrl: String, internalName: String): PluginIndexEntry?
}

// ── Install Layer ──

interface InstalledPluginStore {
    suspend fun list(): List<InstalledPlugin>
    suspend fun upsert(plugin: InstalledPlugin)
    suspend fun findByPath(filePath: String): InstalledPlugin?
    suspend fun removeByPath(filePath: String)
}

interface PluginBinaryStore {
    fun pathFor(repositoryUrl: String, internalName: String): Path
    suspend fun write(path: Path, bytes: ByteArray)
    suspend fun exists(path: Path): Boolean
    suspend fun delete(path: Path)
}

interface PluginSecurityPolicy {
    suspend fun verify(entry: PluginIndexEntry, binary: ByteArray): Boolean
}

// ── Runtime Layer ──

interface PluginManifestReader {
    suspend fun readManifest(pluginFile: Path): PluginArchiveManifest?
}

interface PluginClassFactory {
    suspend fun create(pluginFile: Path, pluginClassName: String): RuntimePlugin?
}

interface PluginRuntimeStore {
    fun put(path: Path, plugin: RuntimePlugin)
    fun get(path: Path): RuntimePlugin?
    fun remove(path: Path): RuntimePlugin?
    fun entries(): Map<Path, RuntimePlugin>
}

// ── Plugin Contracts ──

interface PluginContext {
    val sourcePluginId: String
    fun registerProvider(provider: MainAPI)
    fun registerExtractor(extractor: MainAPI)
}

interface RuntimePlugin {
    fun onLoad(context: PluginContext)
    fun beforeUnload()
}

// ── Registries ──

interface ProviderRegistry {
    fun add(provider: MainAPI, sourcePluginId: String)
    fun removeBySource(sourcePluginId: String)
    fun snapshot(): List<MainAPI>
    fun findByName(name: String): MainAPI?
}

interface ExtractorRegistry {
    fun add(extractor: MainAPI, sourcePluginId: String)
    fun removeBySource(sourcePluginId: String)
    fun snapshot(): List<MainAPI>
    fun findByName(name: String): MainAPI?
}
