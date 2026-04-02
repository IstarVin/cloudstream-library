package com.istarvin.services

import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.toJavaDuration

data class LinksCacheKey(
    val providerName: String,
    val data: String,
    val isCasting: Boolean
)

data class CachedLinksResult(
    val links: List<String>,
    val subtitles: List<String>,
    val success: Boolean,
    val cachedAt: Instant = Instant.now()
)

class LinksCacheStore(private val ttl: Duration) {
    private val cache = ConcurrentHashMap<LinksCacheKey, CachedLinksResult>()

    fun get(key: LinksCacheKey): CachedLinksResult? {
        val entry = cache[key] ?: return null
        if (entry.cachedAt.plus(ttl.toJavaDuration()).isBefore(Instant.now())) {
            cache.remove(key)
            return null
        }
        return entry
    }

    fun put(key: LinksCacheKey, result: CachedLinksResult) {
        cache[key] = result
    }

    fun invalidate(key: LinksCacheKey) {
        cache.remove(key)
    }
}
