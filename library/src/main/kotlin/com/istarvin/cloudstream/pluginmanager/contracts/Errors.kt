package com.istarvin.cloudstream.pluginmanager.contracts

import java.nio.file.Path

/**
 * Base exception for all typed errors in the plugin manager.
 * Each subclass carries context about what went wrong so callers
 * (and ultimately HTTP responses) can report precise diagnostics.
 */
sealed class PluginManagerException(
    override val message: String,
    override val cause: Throwable? = null
) : Exception(message, cause) {

    /** The short error code used for structured responses (e.g. "url_resolution_error"). */
    abstract val errorCode: String
}

// ── URL Resolution ──

class UrlResolutionError(
    val input: String,
    val reason: String
) : PluginManagerException("Failed to resolve URL '$input': $reason") {
    override val errorCode = "url_resolution_error"
}

// ── Network ──

class NetworkError(
    val url: String,
    override val cause: Throwable? = null
) : PluginManagerException("Network request to '$url' failed: ${cause?.message ?: "unknown error"}", cause) {
    override val errorCode = "network_error"
}

// ── Manifest / Index Fetching ──

class ManifestFetchError(
    val url: String,
    val reason: String,
    override val cause: Throwable? = null
) : PluginManagerException("Failed to fetch repository manifest from '$url': $reason", cause) {
    override val errorCode = "manifest_fetch_error"
}

class PluginIndexFetchError(
    val url: String,
    val reason: String,
    override val cause: Throwable? = null
) : PluginManagerException("Failed to fetch plugin index from '$url': $reason", cause) {
    override val errorCode = "plugin_index_fetch_error"
}

// ── Plugin Download ──

class PluginDownloadError(
    val url: String,
    override val cause: Throwable? = null
) : PluginManagerException(
    "Failed to download plugin binary from '$url': ${cause?.message ?: "unknown error"}",
    cause
) {
    override val errorCode = "plugin_download_error"
}

// ── Security ──

class SecurityRejectedError(
    val pluginName: String,
    val reason: String
) : PluginManagerException("Security policy rejected plugin '$pluginName': $reason") {
    override val errorCode = "security_rejected"
}

// ── Plugin Not Found ──

class PluginNotFoundError(
    val repositoryUrl: String,
    val internalName: String
) : PluginManagerException("Plugin '$internalName' not found in repository '$repositoryUrl'") {
    override val errorCode = "plugin_not_found"
}

// ── Manifest Reading (ZIP) ──

class ManifestReadError(
    val pluginFile: Path,
    val reason: String,
    override val cause: Throwable? = null
) : PluginManagerException("Failed to read manifest from '${pluginFile.fileName}': $reason", cause) {
    override val errorCode = "manifest_read_error"
}

// ── Plugin Loading ──

class PluginLoadError(
    val pluginFile: Path,
    val reason: String,
    override val cause: Throwable? = null
) : PluginManagerException("Failed to load plugin '${pluginFile.fileName}': $reason", cause) {
    override val errorCode = "plugin_load_error"
}

// ── Storage ──

class StorageError(
    val operation: String,
    override val cause: Throwable? = null
) : PluginManagerException("Storage operation '$operation' failed: ${cause?.message ?: "unknown error"}", cause) {
    override val errorCode = "storage_error"
}

// ── Plugin Not Installed ──

class PluginNotInstalledError(
    val filePath: String
) : PluginManagerException("No installed plugin found at '$filePath'") {
    override val errorCode = "plugin_not_installed"
}
