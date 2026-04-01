package com.istarvin.cloudstream.pluginmanager.orchestrator

import com.istarvin.cloudstream.pluginmanager.contracts.*
import com.istarvin.cloudstream.pluginmanager.fakes.*
import com.lagradost.cloudstream3.APIHolder
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.*

class PluginOrchestratorTest {

    // ── Fakes ──
    private lateinit var urlResolver: FakeRepositoryUrlResolver
    private lateinit var gateway: FakeRepositoryGateway
    private lateinit var repoStore: FakeRepositoryStore
    private lateinit var indexStore: FakePluginIndexStore
    private lateinit var installedStore: FakeInstalledPluginStore
    private lateinit var binaryStore: FakePluginBinaryStore
    private lateinit var securityPolicy: FakePluginSecurityPolicy
    private lateinit var manifestReader: FakePluginManifestReader
    private lateinit var classFactory: FakePluginClassFactory
    private lateinit var runtimeStore: FakePluginRuntimeStore

    private lateinit var orchestrator: PluginOrchestrator

    // ── Constants ──
    private val repoUrl = "https://repo.example.com/repo.json"
    private val pluginListUrl = "https://repo.example.com/plugins.json"
    private val pluginBinaryUrl = "https://cdn.example.com/TestPlugin.cs3"

    private val repoManifest = RepositoryManifest(
        name = "Test Repo",
        description = "A test repository",
        manifestVersion = 1,
        pluginLists = listOf(pluginListUrl)
    )

    private fun pluginEntry(
        name: String = "TestPlugin",
        status: Int = 1,
        version: Int = 1,
        url: String = pluginBinaryUrl,
        repoUrl: String? = null
    ) = PluginIndexEntry(
        url = url,
        status = status,
        version = version,
        apiVersion = 1,
        name = name,
        internalName = name,
        authors = listOf("Author"),
        repositoryUrl = repoUrl
    )

    @Before
    fun setUp() {
        urlResolver = FakeRepositoryUrlResolver()
        gateway = FakeRepositoryGateway()
        repoStore = FakeRepositoryStore()
        indexStore = FakePluginIndexStore()
        installedStore = FakeInstalledPluginStore()
        binaryStore = FakePluginBinaryStore()
        securityPolicy = FakePluginSecurityPolicy(accept = true)
        manifestReader = FakePluginManifestReader()
        classFactory = FakePluginClassFactory()
        runtimeStore = FakePluginRuntimeStore()

        orchestrator = PluginOrchestrator(
            repositoryUrlResolver = urlResolver,
            repositoryGateway = gateway,
            repositoryStore = repoStore,
            pluginIndexStore = indexStore,
            installedPluginStore = installedStore,
            pluginBinaryStore = binaryStore,
            pluginSecurityPolicy = securityPolicy,
            pluginManifestReader = manifestReader,
            pluginClassFactory = classFactory,
            pluginRuntimeStore = runtimeStore
        )

        // Clear global state
        APIHolder.apis = mutableListOf()
    }

    @After
    fun tearDown() {
        APIHolder.apis = mutableListOf()
    }

    // ═══════════════════════════════════════════
    // addRepository
    // ═══════════════════════════════════════════

    @Test
    fun `addRepository happy path`() = runTest {
        urlResolver.willResolve(repoUrl, repoUrl)
        gateway.setManifest(repoUrl, repoManifest)
        gateway.setIndex(pluginListUrl, listOf(pluginEntry()))

        val record = orchestrator.addRepository(repoUrl)
        assertNotNull(record)
        assertEquals("Test Repo", record.name)
        assertEquals(repoUrl, record.url)

        // Repo should be stored
        assertEquals(1, repoStore.list().size)

        // Catalog should be populated
        assertEquals(1, indexStore.get(repoUrl).size)
    }

    @Test
    fun `addRepository uses custom name when provided`() = runTest {
        urlResolver.willResolve(repoUrl, repoUrl)
        gateway.setManifest(repoUrl, repoManifest)
        gateway.setIndex(pluginListUrl, emptyList())

        val record = orchestrator.addRepository(repoUrl, customName = "My Custom Name")
        assertNotNull(record)
        assertEquals("My Custom Name", record.name)
    }

    @Test
    fun `addRepository throws UrlResolutionError when URL resolve fails`() = runTest {
        urlResolver.willResolve(repoUrl, null)
        assertFailsWith<UrlResolutionError> {
            orchestrator.addRepository(repoUrl)
        }
    }

    @Test
    fun `addRepository throws ManifestFetchError when manifest fetch fails`() = runTest {
        urlResolver.willResolve(repoUrl, repoUrl)
        gateway.setManifest(repoUrl, null)
        assertFailsWith<ManifestFetchError> {
            orchestrator.addRepository(repoUrl)
        }
    }

    // ═══════════════════════════════════════════
    // removeRepository
    // ═══════════════════════════════════════════

    @Test
    fun `removeRepository removes repo and uninstalls its plugins`() = runTest {
        // Set up an installed plugin from this repo
        val path = binaryStore.pathFor(repoUrl, "TestPlugin")
        binaryStore.write(path, byteArrayOf(1, 2, 3))
        installedStore.upsert(
            InstalledPlugin(
                internalName = "TestPlugin",
                repositoryUrl = repoUrl,
                source = InstallSource.ONLINE,
                filePath = path.toString(),
                version = 1
            )
        )
        repoStore.upsert(RepositoryRecord("Repo", repoUrl))

        orchestrator.removeRepository(repoUrl)

        assertTrue(repoStore.list().isEmpty())
        assertTrue(installedStore.list().isEmpty())
    }

    // ═══════════════════════════════════════════
    // refreshRepositoryCatalog
    // ═══════════════════════════════════════════

    @Test
    fun `refreshRepositoryCatalog populates index`() = runTest {
        gateway.setManifest(repoUrl, repoManifest)
        gateway.setIndex(pluginListUrl, listOf(
            pluginEntry("A", url = "https://cdn.example.com/A.cs3"),
            pluginEntry("B", url = "https://cdn.example.com/B.cs3")
        ))

        val entries = orchestrator.refreshRepositoryCatalog(repoUrl)
        assertEquals(2, entries.size)
        assertEquals(2, indexStore.get(repoUrl).size)
    }

    @Test
    fun `refreshRepositoryCatalog stamps repositoryUrl when blank`() = runTest {
        gateway.setManifest(repoUrl, repoManifest)
        gateway.setIndex(pluginListUrl, listOf(pluginEntry("A", repoUrl = null)))

        val entries = orchestrator.refreshRepositoryCatalog(repoUrl)
        assertEquals(repoUrl, entries[0].repositoryUrl)
    }

    @Test
    fun `refreshRepositoryCatalog preserves existing repositoryUrl`() = runTest {
        gateway.setManifest(repoUrl, repoManifest)
        gateway.setIndex(pluginListUrl, listOf(pluginEntry("A", repoUrl = "https://other.com")))

        val entries = orchestrator.refreshRepositoryCatalog(repoUrl)
        assertEquals("https://other.com", entries[0].repositoryUrl)
    }

    @Test
    fun `refreshRepositoryCatalog deduplicates by URL`() = runTest {
        val manifest = repoManifest.copy(pluginLists = listOf(pluginListUrl, pluginListUrl))
        gateway.setManifest(repoUrl, manifest)
        gateway.setIndex(pluginListUrl, listOf(pluginEntry("A")))

        val entries = orchestrator.refreshRepositoryCatalog(repoUrl)
        assertEquals(1, entries.size)
    }

    @Test
    fun `refreshRepositoryCatalog throws ManifestFetchError when manifest fetch fails`() = runTest {
        gateway.setManifest(repoUrl, null)
        assertFailsWith<ManifestFetchError> {
            orchestrator.refreshRepositoryCatalog(repoUrl)
        }
    }

    // ═══════════════════════════════════════════
    // syncInstalledPluginsWithCatalog (via refresh)
    // ═══════════════════════════════════════════

    @Test
    fun `refresh auto-updates installed plugin on version change`() = runTest {
        // Pre-install a plugin at version 1
        val path = binaryStore.pathFor(repoUrl, "TestPlugin")
        binaryStore.write(path, byteArrayOf(1))
        installedStore.upsert(
            InstalledPlugin(
                internalName = "TestPlugin",
                pluginUrl = pluginBinaryUrl,
                repositoryUrl = repoUrl,
                source = InstallSource.ONLINE,
                filePath = path.toString(),
                version = 1
            )
        )

        // Catalog has version 2
        gateway.setManifest(repoUrl, repoManifest)
        gateway.setIndex(pluginListUrl, listOf(pluginEntry("TestPlugin", version = 2)))
        gateway.setBinary(pluginBinaryUrl, byteArrayOf(2, 2))

        orchestrator.refreshRepositoryCatalog(repoUrl)

        val updated = installedStore.findByPath(path.toString())
        assertNotNull(updated)
        assertEquals(2, updated.version)
    }

    @Test
    fun `refresh skips update when security rejects binary`() = runTest {
        val path = binaryStore.pathFor(repoUrl, "TestPlugin")
        binaryStore.write(path, byteArrayOf(1))
        installedStore.upsert(
            InstalledPlugin(
                internalName = "TestPlugin",
                pluginUrl = pluginBinaryUrl,
                repositoryUrl = repoUrl,
                source = InstallSource.ONLINE,
                filePath = path.toString(),
                version = 1
            )
        )

        securityPolicy.setAccept(false)
        gateway.setManifest(repoUrl, repoManifest)
        gateway.setIndex(pluginListUrl, listOf(pluginEntry("TestPlugin", version = 2)))
        gateway.setBinary(pluginBinaryUrl, byteArrayOf(2))

        orchestrator.refreshRepositoryCatalog(repoUrl)

        // Version should remain 1
        val plugin = installedStore.findByPath(path.toString())
        assertEquals(1, plugin?.version)
    }

    // ═══════════════════════════════════════════
    // installPlugin
    // ═══════════════════════════════════════════

    @Test
    fun `installPlugin returns NotFound when entry missing from index`() = runTest {
        val result = orchestrator.installPlugin(repoUrl, "Missing")
        assertIs<InstallResult.NotFound>(result)
        assertEquals(repoUrl, result.repositoryUrl)
        assertEquals("Missing", result.internalName)
    }

    @Test
    fun `installPlugin returns Rejected when security fails`() = runTest {
        indexStore.put(repoUrl, listOf(pluginEntry("TestPlugin")))
        gateway.setBinary(pluginBinaryUrl, byteArrayOf(1, 2, 3))
        securityPolicy.setAccept(false)

        val result = orchestrator.installPlugin(repoUrl, "TestPlugin")
        assertIs<InstallResult.Rejected>(result)
    }

    @Test
    fun `installPlugin happy path stores binary and record`() = runTest {
        indexStore.put(repoUrl, listOf(pluginEntry("TestPlugin")))
        gateway.setBinary(pluginBinaryUrl, byteArrayOf(1, 2, 3))

        val result = orchestrator.installPlugin(repoUrl, "TestPlugin", loadAfterInstall = false)
        assertIs<InstallResult.Success>(result)
        assertEquals("TestPlugin", result.plugin.internalName)
        assertEquals(InstallSource.ONLINE, result.plugin.source)
        assertFalse(result.loaded) // loadAfterInstall = false

        // Binary was written
        assertTrue(binaryStore.exists(result.plugin.resolvedPath()))

        // Installed record was stored
        assertNotNull(installedStore.findByPath(result.plugin.filePath))
    }

    @Test
    fun `installPlugin with DOWN status skips loading`() = runTest {
        indexStore.put(repoUrl, listOf(pluginEntry("TestPlugin", status = 0))) // DOWN
        gateway.setBinary(pluginBinaryUrl, byteArrayOf(1))

        val result = orchestrator.installPlugin(repoUrl, "TestPlugin", loadAfterInstall = true)
        assertIs<InstallResult.Success>(result)
        assertFalse(result.loaded)
    }

    // ═══════════════════════════════════════════
    // uninstallPlugin
    // ═══════════════════════════════════════════

    @Test
    fun `uninstallPlugin removes binary and record`() = runTest {
        val path = binaryStore.pathFor(repoUrl, "TestPlugin")
        binaryStore.write(path, byteArrayOf(1, 2))
        installedStore.upsert(
            InstalledPlugin(
                internalName = "TestPlugin",
                repositoryUrl = repoUrl,
                source = InstallSource.ONLINE,
                filePath = path.toString(),
                version = 1
            )
        )

        val result = orchestrator.uninstallPlugin(path.toString())
        assertTrue(result)
        assertFalse(binaryStore.exists(path))
        assertNull(installedStore.findByPath(path.toString()))
    }

    @Test
    fun `uninstallPlugin calls beforeUnload on loaded plugin`() = runTest {
        val path = binaryStore.pathFor(repoUrl, "TestPlugin")
        val stub = StubBasePlugin("test")
        runtimeStore.put(path, stub)

        installedStore.upsert(
            InstalledPlugin(
                internalName = "TestPlugin",
                repositoryUrl = repoUrl,
                source = InstallSource.ONLINE,
                filePath = path.toString(),
                version = 1
            )
        )

        orchestrator.uninstallPlugin(path.toString())
        assertTrue(stub.unloaded)
        assertNull(runtimeStore.get(path))
    }

    // ═══════════════════════════════════════════
    // startupLoadInstalledPlugins
    // ═══════════════════════════════════════════

    @Test
    fun `startupLoad skips disabled plugins`() = runTest {
        val path = binaryStore.pathFor(repoUrl, "TestPlugin")
        binaryStore.write(path, byteArrayOf(1))
        installedStore.upsert(
            InstalledPlugin(
                internalName = "TestPlugin",
                repositoryUrl = repoUrl,
                source = InstallSource.ONLINE,
                filePath = path.toString(),
                version = 1,
                enabled = false
            )
        )

        orchestrator.startupLoadInstalledPlugins()

        // Plugin should NOT be in runtime store since it's disabled
        assertNull(runtimeStore.get(path))
    }

    @Test
    fun `startupLoad skips plugins with missing binary`() = runTest {
        val path = binaryStore.pathFor(repoUrl, "TestPlugin")
        // Don't write binary
        installedStore.upsert(
            InstalledPlugin(
                internalName = "TestPlugin",
                repositoryUrl = repoUrl,
                source = InstallSource.ONLINE,
                filePath = path.toString(),
                version = 1,
                enabled = true
            )
        )

        orchestrator.startupLoadInstalledPlugins()

        assertNull(runtimeStore.get(path))
    }

    // ═══════════════════════════════════════════
    // unloadPlugin
    // ═══════════════════════════════════════════

    @Test
    fun `unloadPlugin removes from runtime store`() {
        val path = binaryStore.pathFor(repoUrl, "TestPlugin")
        val stub = StubBasePlugin()
        runtimeStore.put(path, stub)

        orchestrator.unloadPlugin(path.toString())

        assertNull(runtimeStore.get(path))
        assertTrue(stub.unloaded)
    }

    @Test
    fun `unloadPlugin cleans APIHolder entries by sourcePlugin`() {
        val path = binaryStore.pathFor(repoUrl, "TestPlugin")
        runtimeStore.put(path, StubBasePlugin())

        orchestrator.unloadPlugin(path.toString())

        // After unload, no apis should reference this plugin path
        val remaining = APIHolder.apis.filter { it.sourcePlugin == path.toString() }
        assertTrue(remaining.isEmpty())
    }

    @Test
    fun `unloadPlugin tolerates unloading non-loaded plugin`() {
        // Should not throw
        orchestrator.unloadPlugin("/nonexistent/plugin.cs3")
    }

    // ═══════════════════════════════════════════
    // List delegation methods
    // ═══════════════════════════════════════════

    @Test
    fun `listRepositories delegates to store`() = runTest {
        repoStore.upsert(RepositoryRecord("A", "https://a.com"))
        repoStore.upsert(RepositoryRecord("B", "https://b.com"))
        assertEquals(2, orchestrator.listRepositories().size)
    }

    @Test
    fun `listInstalledPlugins delegates to store`() = runTest {
        installedStore.upsert(
            InstalledPlugin("A", source = InstallSource.ONLINE, filePath = "/a", version = 1)
        )
        assertEquals(1, orchestrator.listInstalledPlugins().size)
    }

    @Test
    fun `listAvailablePlugins delegates to index store`() = runTest {
        indexStore.put(repoUrl, listOf(pluginEntry("A"), pluginEntry("B")))
        assertEquals(2, orchestrator.listAvailablePlugins(repoUrl).size)
    }

    @Test
    fun `listAllAvailablePlugins aggregates across repos`() = runTest {
        repoStore.upsert(RepositoryRecord("R1", "https://r1.com"))
        repoStore.upsert(RepositoryRecord("R2", "https://r2.com"))
        indexStore.put("https://r1.com", listOf(pluginEntry("A")))
        indexStore.put("https://r2.com", listOf(pluginEntry("B")))

        assertEquals(2, orchestrator.listAllAvailablePlugins().size)
    }

    // ═══════════════════════════════════════════
    // listAvailablePluginsEnriched
    // ═══════════════════════════════════════════

    @Test
    fun `listAvailablePluginsEnriched marks not-installed not-loaded`() = runTest {
        indexStore.put(repoUrl, listOf(pluginEntry("TestPlugin", repoUrl = repoUrl)))

        val result = orchestrator.listAvailablePluginsEnriched(repoUrl)
        assertEquals(1, result.size)
        assertFalse(result[0].installed)
        assertFalse(result[0].loaded)
    }

    @Test
    fun `listAvailablePluginsEnriched marks installed but not loaded`() = runTest {
        indexStore.put(repoUrl, listOf(pluginEntry("TestPlugin", repoUrl = repoUrl)))
        val path = binaryStore.pathFor(repoUrl, "TestPlugin")
        installedStore.upsert(
            InstalledPlugin(
                internalName = "TestPlugin",
                repositoryUrl = repoUrl,
                source = InstallSource.ONLINE,
                filePath = path.toString(),
                version = 1
            )
        )

        val result = orchestrator.listAvailablePluginsEnriched(repoUrl)
        assertEquals(1, result.size)
        assertTrue(result[0].installed)
        assertFalse(result[0].loaded)
    }

    @Test
    fun `listAvailablePluginsEnriched marks installed and loaded`() = runTest {
        indexStore.put(repoUrl, listOf(pluginEntry("TestPlugin", repoUrl = repoUrl)))
        val path = binaryStore.pathFor(repoUrl, "TestPlugin")
        installedStore.upsert(
            InstalledPlugin(
                internalName = "TestPlugin",
                repositoryUrl = repoUrl,
                source = InstallSource.ONLINE,
                filePath = path.toString(),
                version = 1
            )
        )
        runtimeStore.put(path, StubBasePlugin("TestPlugin"))

        val result = orchestrator.listAvailablePluginsEnriched(repoUrl)
        assertEquals(1, result.size)
        assertTrue(result[0].installed)
        assertTrue(result[0].loaded)
    }

    @Test
    fun `listAllAvailablePluginsEnriched aggregates across repos`() = runTest {
        repoStore.upsert(RepositoryRecord("R1", "https://r1.com"))
        repoStore.upsert(RepositoryRecord("R2", "https://r2.com"))
        indexStore.put("https://r1.com", listOf(pluginEntry("A", repoUrl = "https://r1.com")))
        indexStore.put("https://r2.com", listOf(pluginEntry("B", repoUrl = "https://r2.com")))

        val path = binaryStore.pathFor("https://r1.com", "A")
        installedStore.upsert(
            InstalledPlugin(
                internalName = "A",
                repositoryUrl = "https://r1.com",
                source = InstallSource.ONLINE,
                filePath = path.toString(),
                version = 1
            )
        )

        val result = orchestrator.listAllAvailablePluginsEnriched()
        assertEquals(2, result.size)
        val pluginA = result.first { it.plugin.internalName == "A" }
        val pluginB = result.first { it.plugin.internalName == "B" }
        assertTrue(pluginA.installed)
        assertFalse(pluginA.loaded)
        assertFalse(pluginB.installed)
        assertFalse(pluginB.loaded)
    }

    @Test
    fun `refreshAllRepositoryCatalogs refreshes all repos`() = runTest {
        repoStore.upsert(RepositoryRecord("R1", "https://r1.com"))
        repoStore.upsert(RepositoryRecord("R2", "https://r2.com"))

        val manifest1 = RepositoryManifest("R1", manifestVersion = 1, pluginLists = listOf("https://r1.com/list"))
        val manifest2 = RepositoryManifest("R2", manifestVersion = 1, pluginLists = listOf("https://r2.com/list"))
        gateway.setManifest("https://r1.com", manifest1)
        gateway.setManifest("https://r2.com", manifest2)
        gateway.setIndex("https://r1.com/list", listOf(pluginEntry("A", url = "https://cdn/A.cs3")))
        gateway.setIndex("https://r2.com/list", listOf(pluginEntry("B", url = "https://cdn/B.cs3")))

        val total = orchestrator.refreshAllRepositoryCatalogs()
        assertEquals(2, total)
    }
}
