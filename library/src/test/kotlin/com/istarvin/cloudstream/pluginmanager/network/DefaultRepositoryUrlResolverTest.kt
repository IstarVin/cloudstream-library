package com.istarvin.cloudstream.pluginmanager.network

import com.istarvin.cloudstream.pluginmanager.contracts.UrlResolutionError
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DefaultRepositoryUrlResolverTest {

    private val resolver = DefaultRepositoryUrlResolver()

    @Test
    fun `throws UrlResolutionError for blank input`() = runTest {
        assertFailsWith<UrlResolutionError> { resolver.resolve("") }
        assertFailsWith<UrlResolutionError> { resolver.resolve("   ") }
    }

    @Test
    fun `throws UrlResolutionError for non-http input`() = runTest {
        assertFailsWith<UrlResolutionError> { resolver.resolve("ftp://example.com") }
        assertFailsWith<UrlResolutionError> { resolver.resolve("not-a-url") }
        assertFailsWith<UrlResolutionError> { resolver.resolve("file:///tmp/foo") }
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
