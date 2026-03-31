package com.istarvin.cloudstream.pluginmanager.network

import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DefaultRepositoryUrlResolverTest {

    private val resolver = DefaultRepositoryUrlResolver()

    @Test
    fun `returns null for blank input`() = runTest {
        assertNull(resolver.resolve(""))
        assertNull(resolver.resolve("   "))
    }

    @Test
    fun `returns null for non-http input`() = runTest {
        assertNull(resolver.resolve("ftp://example.com"))
        assertNull(resolver.resolve("not-a-url"))
        assertNull(resolver.resolve("file:///tmp/foo"))
    }

    @Test
    fun `returns https URL as-is`() = runTest {
        val url = "https://example.com/repo.json"
        assertEquals(url, resolver.resolve(url))
    }

    @Test
    fun `returns http URL as-is`() = runTest {
        val url = "http://example.com/repo.json"
        assertEquals(url, resolver.resolve(url))
    }

    @Test
    fun `trims whitespace from input`() = runTest {
        val url = "https://example.com/repo"
        assertEquals(url, resolver.resolve("  $url  "))
    }
}
