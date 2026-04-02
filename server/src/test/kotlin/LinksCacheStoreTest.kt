package com.istarvin

import com.istarvin.services.CachedLinksResult
import com.istarvin.services.LinksCacheKey
import com.istarvin.services.LinksCacheStore
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.milliseconds

class LinksCacheStoreTest {

    @Test
    fun testPutAndGet() {
        val store = LinksCacheStore(10.minutes)
        val key = LinksCacheKey("TestProvider", "episode-data", false)
        val result = CachedLinksResult(
            links = listOf("""{"url":"https://example.com/video.m3u8"}"""),
            subtitles = listOf("""{"lang":"English","url":"https://example.com/en.vtt"}"""),
            success = true
        )

        store.put(key, result)
        val cached = store.get(key)

        assertNotNull(cached)
        assertEquals(1, cached.links.size)
        assertEquals(1, cached.subtitles.size)
        assertEquals(true, cached.success)
    }

    @Test
    fun testGetReturnsNullForMissingKey() {
        val store = LinksCacheStore(10.minutes)
        val key = LinksCacheKey("Unknown", "data", false)

        assertNull(store.get(key))
    }

    @Test
    fun testExpiredEntryReturnsNull() {
        val store = LinksCacheStore(1.milliseconds)
        val key = LinksCacheKey("TestProvider", "data", false)
        val result = CachedLinksResult(
            links = listOf("""{"url":"https://example.com/video.m3u8"}"""),
            subtitles = emptyList(),
            success = true,
            cachedAt = Instant.now().minusSeconds(60)
        )

        store.put(key, result)
        assertNull(store.get(key))
    }

    @Test
    fun testInvalidateRemovesEntry() {
        val store = LinksCacheStore(10.minutes)
        val key = LinksCacheKey("TestProvider", "data", true)
        val result = CachedLinksResult(
            links = emptyList(),
            subtitles = emptyList(),
            success = true
        )

        store.put(key, result)
        assertNotNull(store.get(key))

        store.invalidate(key)
        assertNull(store.get(key))
    }

    @Test
    fun testDifferentIsCastingProducesDifferentCacheEntries() {
        val store = LinksCacheStore(10.minutes)
        val key1 = LinksCacheKey("TestProvider", "data", false)
        val key2 = LinksCacheKey("TestProvider", "data", true)

        val result1 = CachedLinksResult(listOf("link1"), emptyList(), true)
        val result2 = CachedLinksResult(listOf("link2"), emptyList(), true)

        store.put(key1, result1)
        store.put(key2, result2)

        assertEquals(listOf("link1"), store.get(key1)!!.links)
        assertEquals(listOf("link2"), store.get(key2)!!.links)
    }

    @Test
    fun testPutOverwritesPreviousEntry() {
        val store = LinksCacheStore(10.minutes)
        val key = LinksCacheKey("TestProvider", "data", false)

        store.put(key, CachedLinksResult(listOf("old"), emptyList(), true))
        store.put(key, CachedLinksResult(listOf("new"), emptyList(), false))

        val cached = store.get(key)
        assertNotNull(cached)
        assertEquals(listOf("new"), cached.links)
        assertEquals(false, cached.success)
    }
}
