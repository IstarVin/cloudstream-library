package com.istarvin.cloudstream.pluginmanager.network

import com.istarvin.cloudstream.pluginmanager.contracts.PluginIndexEntry
import com.istarvin.cloudstream.pluginmanager.contracts.RepositoryGateway
import com.istarvin.cloudstream.pluginmanager.contracts.RepositoryManifest
import com.lagradost.cloudstream3.app
import kotlinx.serialization.json.Json

class DefaultRepositoryGateway(
    private val json: Json = Json { ignoreUnknownKeys = true }
) : RepositoryGateway {

    override suspend fun fetchRepositoryManifest(repositoryUrl: String): RepositoryManifest? {
        return runCatching {
            val response = app.get(repositoryUrl)
            if (!response.isSuccessful) return null
            json.decodeFromString<RepositoryManifest>(response.text)
        }.getOrNull()
    }

    override suspend fun fetchPluginIndex(pluginListUrl: String): List<PluginIndexEntry> {
        return runCatching {
            val response = app.get(pluginListUrl)
            if (!response.isSuccessful) return emptyList()
            json.decodeFromString<List<PluginIndexEntry>>(response.text)
        }.getOrElse { emptyList() }
    }

    override suspend fun downloadPluginBinary(pluginUrl: String): ByteArray {
        val response = app.get(pluginUrl)
        return response.body.bytes()
    }
}
