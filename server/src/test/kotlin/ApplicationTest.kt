package com.istarvin

import com.istarvin.cloudstream.pluginmanager.contracts.AvailablePlugin
import com.istarvin.cloudstream.pluginmanager.contracts.InstallResult
import com.istarvin.cloudstream.pluginmanager.contracts.InstalledPlugin
import com.istarvin.cloudstream.pluginmanager.contracts.InstallSource
import com.istarvin.cloudstream.pluginmanager.contracts.PluginIndexEntry
import com.istarvin.cloudstream.pluginmanager.contracts.RepositoryRecord
import com.istarvin.services.PluginService
import com.lagradost.cloudstream3.MainAPI
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ApplicationTest {

    private fun testWithService(
        service: PluginService = FakePluginService(),
        block: suspend ApplicationTestBuilder.() -> Unit
    ) = testApplication {
        application {
            module(service)
        }
        block()
    }

    @Test
    fun testListRepositories() = testWithService {
        client.get("/api/repositories").apply {
            assertEquals(HttpStatusCode.OK, status)
        }
    }

    @Test
    fun testListInstalledPlugins() = testWithService {
        client.get("/api/plugins/installed").apply {
            assertEquals(HttpStatusCode.OK, status)
        }
    }

    @Test
    fun testListProviders() = testWithService {
        client.get("/api/providers").apply {
            assertEquals(HttpStatusCode.OK, status)
            val body = bodyAsText()
            assertTrue(body.startsWith("["))
        }
    }

    @Test
    fun testProviderNotFound() = testWithService {
        client.get("/api/providers/NonExistent").apply {
            assertEquals(HttpStatusCode.NotFound, status)
            val body = bodyAsText()
            assertTrue(body.contains("Provider not found"))
            assertTrue(body.contains("NonExistent"))
        }
    }

    @Test
    fun testAddRepositoryRejectsBlankUrl() = testWithService {
        client.post("/api/repositories") {
            contentType(ContentType.Application.Json)
            setBody("""{"url":"","name":"Repo"}""")
        }.apply {
            assertEquals(HttpStatusCode.BadRequest, status)
            assertTrue(bodyAsText().contains("Missing required field"))
            assertTrue(bodyAsText().contains("url"))
        }
    }

    @Test
    fun testInstallRejectsBlankFields() = testWithService {
        client.post("/api/plugins/install") {
            contentType(ContentType.Application.Json)
            setBody("""{"repositoryUrl":"","internalName":""}""")
        }.apply {
            assertEquals(HttpStatusCode.BadRequest, status)
            assertTrue(bodyAsText().contains("Missing required fields"))
            assertTrue(bodyAsText().contains("repositoryUrl"))
            assertTrue(bodyAsText().contains("internalName"))
        }
    }

    @Test
    fun testUninstallRejectsMissingFilePath() = testWithService {
        client.delete("/api/plugins/installed").apply {
            assertEquals(HttpStatusCode.BadRequest, status)
            assertTrue(bodyAsText().contains("filePath"))
        }
    }

    @Test
    fun testLoadRejectsMissingFilePath() = testWithService {
        client.post("/api/plugins/load").apply {
            assertEquals(HttpStatusCode.BadRequest, status)
            assertTrue(bodyAsText().contains("filePath"))
        }
    }

    @Test
    fun testProviderSearchRejectsMissingQuery() = testWithService(
        service = FakePluginService(providers = listOf(demoProvider()))
    ) {
        client.get("/api/providers/Demo/search").apply {
            assertEquals(HttpStatusCode.BadRequest, status)
            assertTrue(bodyAsText().contains("query"))
        }
    }

    @Test
    fun testRepositoryRefreshAllUsesServiceCounts() = testWithService(
        service = FakePluginService(refreshCount = 7)
    ) {
        client.post("/api/repositories/refresh").apply {
            assertEquals(HttpStatusCode.OK, status)
            assertTrue(bodyAsText().contains("7 plugin(s)"))
        }
    }

    @Test
    fun testAvailablePluginsContainsInstalledAndLoadedFields() = testWithService(
        service = FakePluginService(
            availablePlugins = listOf(
                AvailablePlugin(
                    plugin = PluginIndexEntry(
                        url = "https://cdn.example.com/A.cs3",
                        status = 1, version = 1, apiVersion = 1,
                        name = "PluginA", internalName = "PluginA",
                        authors = listOf("Author"), repositoryUrl = "https://repo.example.com"
                    ),
                    installed = true,
                    loaded = true
                ),
                AvailablePlugin(
                    plugin = PluginIndexEntry(
                        url = "https://cdn.example.com/B.cs3",
                        status = 1, version = 2, apiVersion = 1,
                        name = "PluginB", internalName = "PluginB",
                        authors = listOf("Author"), repositoryUrl = "https://repo.example.com"
                    ),
                    installed = false,
                    loaded = false
                )
            )
        )
    ) {
        client.get("/api/plugins/available").apply {
            assertEquals(HttpStatusCode.OK, status)
            val body = bodyAsText()
            assertTrue(body.contains("\"installed\":true"))
            assertTrue(body.contains("\"loaded\":true"))
            assertTrue(body.contains("\"installed\":false"))
            assertTrue(body.contains("\"loaded\":false"))
            assertTrue(body.contains("PluginA"))
            assertTrue(body.contains("PluginB"))
        }
    }

    private class FakePluginService(
        private val refreshCount: Int = 0,
        private val repositories: List<RepositoryRecord> = emptyList(),
        private val installedPlugins: List<InstalledPlugin> = emptyList(),
        private val availablePlugins: List<AvailablePlugin> = emptyList(),
        private val providers: List<MainAPI> = emptyList()
    ) : PluginService {
        override suspend fun addRepository(url: String, customName: String?): RepositoryRecord {
            return RepositoryRecord(name = customName ?: url, url = url)
        }

        override suspend fun removeRepository(url: String) {
        }

        override suspend fun listRepositories(): List<RepositoryRecord> {
            return repositories
        }

        override suspend fun refreshCatalogs(): Int {
            return refreshCount
        }

        override suspend fun refreshCatalog(repositoryUrl: String): List<PluginIndexEntry> {
            return availablePlugins.map { it.plugin }
        }

        override suspend fun listAvailablePlugins(repositoryUrl: String?): List<AvailablePlugin> {
            return availablePlugins
        }

        override suspend fun installPlugin(
            repositoryUrl: String,
            internalName: String,
            loadAfterInstall: Boolean
        ): InstallResult {
            return InstallResult.Success(
                plugin = InstalledPlugin(
                    internalName = internalName,
                    repositoryUrl = repositoryUrl,
                    source = InstallSource.ONLINE,
                    filePath = "/tmp/$internalName.cs3",
                    version = 1,
                    enabled = true
                ),
                loaded = loadAfterInstall
            )
        }

        override suspend fun uninstallPlugin(filePath: String): Boolean {
            return true
        }

        override suspend fun listInstalledPlugins(): List<InstalledPlugin> {
            return installedPlugins
        }

        override suspend fun listLoadedPlugins(): List<InstalledPlugin> {
            return installedPlugins
        }

        override suspend fun loadAllPlugins() {
        }

        override suspend fun loadPlugin(filePath: String) {
        }

        override fun unloadPlugin(filePath: String) {
        }

        override fun listProviders(): List<MainAPI> {
            return providers
        }

        override fun getProvider(name: String): MainAPI? {
            return providers.firstOrNull { it.name == name }
        }
    }

    companion object {
        private fun demoProvider() = object : MainAPI() {
            init {
                name = "Demo"
                mainUrl = "https://example.com"
            }
        }
    }
}
