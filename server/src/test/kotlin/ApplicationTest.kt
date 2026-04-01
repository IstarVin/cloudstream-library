package com.istarvin

import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ApplicationTest {

    @Test
    fun testListRepositories() = testApplication {
        application {
            module()
        }
        client.get("/api/repositories").apply {
            assertEquals(HttpStatusCode.OK, status)
        }
    }

    @Test
    fun testListInstalledPlugins() = testApplication {
        application {
            module()
        }
        client.get("/api/plugins/installed").apply {
            assertEquals(HttpStatusCode.OK, status)
        }
    }

    @Test
    fun testListProviders() = testApplication {
        application {
            module()
        }
        client.get("/api/providers").apply {
            assertEquals(HttpStatusCode.OK, status)
            val body = bodyAsText()
            assertTrue(body.startsWith("["))
        }
    }

    @Test
    fun testProviderNotFound() = testApplication {
        application {
            module()
        }
        client.get("/api/providers/NonExistent").apply {
            assertEquals(HttpStatusCode.NotFound, status)
            val body = bodyAsText()
            assertTrue(body.contains("Provider not found"))
            assertTrue(body.contains("NonExistent"))
        }
    }
}
