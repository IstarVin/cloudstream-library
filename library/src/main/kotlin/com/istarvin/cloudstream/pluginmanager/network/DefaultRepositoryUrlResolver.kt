package com.istarvin.cloudstream.pluginmanager.network

import com.istarvin.cloudstream.pluginmanager.contracts.RepositoryUrlResolver

class DefaultRepositoryUrlResolver : RepositoryUrlResolver {
    override suspend fun resolve(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return null

        // Ensure it's a valid URL
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return null
        }

        // Normalize: strip trailing slash, then ensure the URL points to the base (not repo.json itself)
//        var url = trimmed.trimEnd('/')
//        if (url.endsWith("/repo.json")) {
//            url = url.removeSuffix("/repo.json")
//        }

        return trimmed
    }
}
