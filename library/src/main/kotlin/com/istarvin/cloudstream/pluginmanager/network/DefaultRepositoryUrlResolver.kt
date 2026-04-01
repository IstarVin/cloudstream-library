package com.istarvin.cloudstream.pluginmanager.network

import com.istarvin.cloudstream.pluginmanager.contracts.RepositoryUrlResolver
import com.istarvin.cloudstream.pluginmanager.contracts.UrlResolutionError

class DefaultRepositoryUrlResolver : RepositoryUrlResolver {
    override suspend fun resolve(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isBlank()) throw UrlResolutionError(input, "URL is blank")

        // Ensure it's a valid URL
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            throw UrlResolutionError(input, "URL must start with http:// or https://")
        }

        return trimmed
    }
}
