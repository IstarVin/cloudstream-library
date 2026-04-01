package com.istarvin.cloudstream.pluginmanager.storage

import com.istarvin.cloudstream.pluginmanager.contracts.InstalledPlugin
import com.istarvin.cloudstream.pluginmanager.contracts.InstalledPluginStore
import com.istarvin.cloudstream.pluginmanager.contracts.StorageError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

class JsonInstalledPluginStore(
    private val file: Path,
    private val json: Json = Json { prettyPrint = true; ignoreUnknownKeys = true }
) : InstalledPluginStore {
    private val mutex = Mutex()
    private val byPath = linkedMapOf<String, InstalledPlugin>()

    init {
        if (Files.exists(file)) {
            try {
                val text = Files.readString(file)
                val records: List<InstalledPlugin> = json.decodeFromString(text)
                records.forEach { byPath[it.filePath] = it }
            } catch (e: Exception) {
                throw StorageError("load installed plugins from ${file.fileName}", e)
            }
        }
    }

    override suspend fun list(): List<InstalledPlugin> = mutex.withLock {
        byPath.values.sortedBy { it.internalName }
    }

    override suspend fun upsert(plugin: InstalledPlugin) = mutex.withLock {
        byPath[plugin.filePath] = plugin
        flush()
        Unit
    }

    override suspend fun findByPath(filePath: String): InstalledPlugin? = mutex.withLock {
        byPath[filePath]
    }

    override suspend fun removeByPath(filePath: String) = mutex.withLock {
        byPath.remove(filePath)
        flush()
        Unit
    }

    private suspend fun flush() = withContext(Dispatchers.IO) {
        Files.createDirectories(file.parent)
        Files.writeString(file, json.encodeToString(byPath.values.toList()))
    }
}
