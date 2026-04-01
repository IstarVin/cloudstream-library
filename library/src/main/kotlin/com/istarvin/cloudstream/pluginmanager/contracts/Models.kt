package com.istarvin.cloudstream.pluginmanager.contracts

import kotlinx.serialization.Serializable
import java.nio.file.Path
import java.security.MessageDigest

@Serializable
data class RepositoryRecord(
    val name: String,
    val url: String,
    val iconUrl: String? = null
)

@Serializable
data class RepositoryManifest(
    val name: String,
    val iconUrl: String? = null,
    val description: String? = null,
    val manifestVersion: Int,
    val pluginLists: List<String>
)

@Serializable
data class PluginIndexEntry(
    val url: String,
    val status: Int,
    val version: Int,
    val apiVersion: Int,
    val name: String,
    val internalName: String,
    val authors: List<String>,
    val description: String? = null,
    val repositoryUrl: String? = null,
    val tvTypes: List<String>? = null,
    val language: String? = null,
    val iconUrl: String? = null,
    val fileSize: Long? = null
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

@Suppress("unused")
@Serializable
enum class InstallSource {
    ONLINE,
    LOCAL
}

@Serializable
data class InstalledPlugin(
    val internalName: String,
    val pluginUrl: String? = null,
    val repositoryUrl: String? = null,
    val source: InstallSource,
    val filePath: String,
    val version: Int,
    val enabled: Boolean = true
) {
    fun resolvedPath(): Path = Path.of(filePath)
}

@Serializable
data class PluginArchiveManifest(
    val name: String? = null,
    val pluginClassName: String,
    val version: Int? = null,
    val requiresResources: Boolean = false
)

data class AvailablePlugin(
    val plugin: PluginIndexEntry,
    val installed: Boolean,
    val loaded: Boolean
)

sealed class InstallResult {
    data class Success(val plugin: InstalledPlugin, val loaded: Boolean) : InstallResult()
    data class NotFound(val repositoryUrl: String, val internalName: String) : InstallResult()
    data class Rejected(val reason: String) : InstallResult()
    data class Error(val error: PluginManagerException) : InstallResult()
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
