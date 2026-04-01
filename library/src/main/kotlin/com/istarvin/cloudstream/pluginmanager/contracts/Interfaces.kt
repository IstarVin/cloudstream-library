package com.istarvin.cloudstream.pluginmanager.contracts

import com.lagradost.cloudstream3.plugins.BasePlugin
import java.net.URLClassLoader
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
    suspend fun create(pluginFile: Path, pluginClassName: String): Pair<BasePlugin?, URLClassLoader?>
}

interface PathBoundStore<T> {
    fun put(path: Path, value: T)
    fun get(path: Path): T?
    fun remove(path: Path): T?
    fun entries(): Map<Path, T>
}

interface PluginRuntimeStore : PathBoundStore<BasePlugin>

interface ClassLoaderStore : PathBoundStore<URLClassLoader>