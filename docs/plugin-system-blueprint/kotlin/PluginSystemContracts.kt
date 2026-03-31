package com.example.pluginsystem

import java.nio.file.Path
import java.security.MessageDigest

/** Repository metadata saved by the app. */
data class RepositoryRecord(
    val name: String,
    val url: String,
    val iconUrl: String? = null
)

/** Parsed repo.json contract. */
data class RepositoryManifest(
    val iconUrl: String?,
    val name: String,
    val description: String?,
    val manifestVersion: Int,
    val pluginLists: List<String>
)

/** Parsed plugins.json entry. */
data class PluginIndexEntry(
    val url: String,
    val status: Int,
    val version: Int,
    val apiVersion: Int,
    val name: String,
    val internalName: String,
    val authors: List<String>,
    val description: String?,
    val repositoryUrl: String?,
    val tvTypes: List<String>?,
    val language: String?,
    val iconUrl: String?,
    val fileSize: Long?
)

enum class RemotePluginStatus(val code: Int) {
    DOWN(0),
    OK(1),
    SLOW(2),
    BETA_ONLY(3);

    companion object {
        fun fromCode(code: Int): RemotePluginStatus =
            entries.firstOrNull { it.code == code } ?: OK
    }
}

enum class InstallSource {
    ONLINE,
    LOCAL
}

/** Installed plugin record persisted by the app. */
data class InstalledPlugin(
    val internalName: String,
    val pluginUrl: String?,
    val repositoryUrl: String?,
    val source: InstallSource,
    val filePath: Path,
    val version: Int,
    val enabled: Boolean = true
)

/** Parsed manifest.json inside plugin archive. */
data class PluginArchiveManifest(
    val name: String?,
    val pluginClassName: String,
    val version: Int?,
    val requiresResources: Boolean = false
)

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

interface InstalledPluginStore {
    suspend fun list(): List<InstalledPlugin>
    suspend fun upsert(plugin: InstalledPlugin)
    suspend fun findByPath(path: Path): InstalledPlugin?
    suspend fun removeByPath(path: Path)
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

/** Anything registry-managed should carry sourcePluginId for unload cleanup. */
interface SourcedComponent {
    var sourcePluginId: String?
}

interface Provider : SourcedComponent {
    val name: String
}

interface Extractor : SourcedComponent {
    val name: String
}

interface ProviderRegistry {
    fun add(provider: Provider)
    fun removeBySource(sourcePluginId: String)
    fun snapshot(): List<Provider>
}

interface ExtractorRegistry {
    fun add(extractor: Extractor)
    fun removeBySource(sourcePluginId: String)
    fun snapshot(): List<Extractor>
}

interface PluginContext {
    val sourcePluginId: String
    fun registerProvider(provider: Provider)
    fun registerExtractor(extractor: Extractor)
}

interface RuntimePlugin {
    fun onLoad(context: PluginContext)
    fun beforeUnload()
}

object PluginPathing {
    fun deterministicPath(
        baseDir: Path,
        repositoryUrl: String,
        internalName: String,
        extension: String = "cs3"
    ): Path {
        val repoKey = "${sanitize(repositoryUrl)}.${shortHash(repositoryUrl)}"
        val pluginKey = "${sanitize(internalName)}.${shortHash(internalName)}"
        return baseDir.resolve(repoKey).resolve("$pluginKey.$extension")
    }

    private fun sanitize(value: String): String {
        val sanitized = value.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return sanitized.take(90).ifBlank { "plugin" }
    }

    private fun shortHash(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(12)
    }
}
