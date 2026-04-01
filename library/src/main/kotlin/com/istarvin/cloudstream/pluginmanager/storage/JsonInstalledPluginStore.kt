package com.istarvin.cloudstream.pluginmanager.storage

import com.istarvin.cloudstream.pluginmanager.contracts.InstalledPlugin
import com.istarvin.cloudstream.pluginmanager.contracts.InstalledPluginStore
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.nio.file.Path

class JsonInstalledPluginStore(
    file: Path,
    json: Json = DefaultStorageJson
): InstalledPluginStore {
    private val store = JsonKeyedStore(
        file = file,
        serializer = ListSerializer(InstalledPlugin.serializer()),
        storageLabel = "installed plugins",
        keyOf = { plugin: InstalledPlugin -> plugin.filePath },
        sortValues = { values -> values.sortedBy(InstalledPlugin::internalName) },
        json = json
    )

    override suspend fun list(): List<InstalledPlugin> = store.listValues()

    override suspend fun upsert(plugin: InstalledPlugin) = store.upsertValue(plugin)

    override suspend fun findByPath(filePath: String): InstalledPlugin? = store.findValue(filePath)

    override suspend fun removeByPath(filePath: String) = store.removeValue(filePath)
}
