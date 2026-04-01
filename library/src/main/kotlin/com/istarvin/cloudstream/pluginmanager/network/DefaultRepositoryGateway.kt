package com.istarvin.cloudstream.pluginmanager.network

import com.istarvin.cloudstream.pluginmanager.contracts.*
import com.lagradost.cloudstream3.app
import kotlinx.serialization.json.Json

class DefaultRepositoryGateway(
    private val json: Json = Json { ignoreUnknownKeys = true }
) : RepositoryGateway {

    override suspend fun fetchRepositoryManifest(repositoryUrl: String): RepositoryManifest {
        val response = try {
            app.get(repositoryUrl)
        } catch (e: Exception) {
            throw ManifestFetchError(repositoryUrl, "Network request failed", e)
        }
        if (!response.isSuccessful) {
            throw ManifestFetchError(repositoryUrl, "HTTP ${response.code}")
        }
        return try {
            json.decodeFromString<RepositoryManifest>(response.text)
        } catch (e: Exception) {
            throw ManifestFetchError(repositoryUrl, "Invalid manifest JSON", e)
        }
    }

    override suspend fun fetchPluginIndex(pluginListUrl: String): List<PluginIndexEntry> {
        val response = try {
            app.get(pluginListUrl)
        } catch (e: Exception) {
            throw PluginIndexFetchError(pluginListUrl, "Network request failed", e)
        }
        if (!response.isSuccessful) {
            throw PluginIndexFetchError(pluginListUrl, "HTTP ${response.code}")
        }
        return try {
            json.decodeFromString<List<PluginIndexEntry>>(response.text)
        } catch (e: Exception) {
            throw PluginIndexFetchError(pluginListUrl, "Invalid plugin index JSON", e)
        }
    }

    override suspend fun downloadPluginBinary(pluginUrl: String): ByteArray {
        val response = try {
            app.get(pluginUrl)
        } catch (e: Exception) {
            throw PluginDownloadError(pluginUrl, e)
        }
        if (!response.isSuccessful) {
            throw PluginDownloadError(pluginUrl, RuntimeException("HTTP ${response.code}"))
        }
        return try {
            response.body.bytes()
        } catch (e: Exception) {
            throw PluginDownloadError(pluginUrl, e)
        }
    }
}
