package com.istarvin.cloudstream.pluginmanager.internal

import com.istarvin.cloudstream.pluginmanager.contracts.PluginIndexEntry
import com.istarvin.cloudstream.pluginmanager.contracts.PluginSecurityPolicy
import com.istarvin.cloudstream.pluginmanager.network.DefaultRepositoryGateway
import com.istarvin.cloudstream.pluginmanager.network.DefaultRepositoryUrlResolver
import com.istarvin.cloudstream.pluginmanager.orchestrator.PluginOrchestrator
import com.istarvin.cloudstream.pluginmanager.runtime.Dex2JarPluginFactory
import com.istarvin.cloudstream.pluginmanager.runtime.InMemoryClassLoaderStore
import com.istarvin.cloudstream.pluginmanager.runtime.InMemoryPluginRuntimeStore
import com.istarvin.cloudstream.pluginmanager.runtime.ZipManifestReader
import com.istarvin.cloudstream.pluginmanager.storage.FileSystemPluginBinaryStore
import com.istarvin.cloudstream.pluginmanager.storage.InMemoryPluginIndexStore
import com.istarvin.cloudstream.pluginmanager.storage.JsonInstalledPluginStore
import com.istarvin.cloudstream.pluginmanager.storage.JsonRepositoryStore
import java.nio.file.Path

internal class PluginManagerComposition(
    private val baseDir: Path
) {
    fun createOrchestrator(): PluginOrchestrator {
        val repositoryStore = JsonRepositoryStore(baseDir.resolve("repositories.json"))
        val installedPluginStore = JsonInstalledPluginStore(baseDir.resolve("installed.json"))
        val pluginIndexStore = InMemoryPluginIndexStore()
        val pluginBinaryStore = FileSystemPluginBinaryStore(baseDir.resolve("plugins"))
        val pluginRuntimeStore = InMemoryPluginRuntimeStore()
        val classLoaderStore = InMemoryClassLoaderStore()

        return PluginOrchestrator(
            repositoryUrlResolver = DefaultRepositoryUrlResolver(),
            repositoryGateway = DefaultRepositoryGateway(),
            repositoryStore = repositoryStore,
            pluginIndexStore = pluginIndexStore,
            installedPluginStore = installedPluginStore,
            pluginBinaryStore = pluginBinaryStore,
            pluginSecurityPolicy = AllowAllPluginSecurityPolicy,
            pluginManifestReader = ZipManifestReader(),
            pluginClassFactory = Dex2JarPluginFactory(),
            pluginRuntimeStore = pluginRuntimeStore,
            classLoaderStore = classLoaderStore
        )
    }
}

private object AllowAllPluginSecurityPolicy : PluginSecurityPolicy {
    override suspend fun verify(entry: PluginIndexEntry, binary: ByteArray): Boolean = true
}