package com.istarvin.cloudstream.pluginmanager.storage

import com.istarvin.cloudstream.pluginmanager.contracts.RepositoryRecord
import com.istarvin.cloudstream.pluginmanager.contracts.RepositoryStore
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.nio.file.Path

class JsonRepositoryStore(
    file: Path,
    json: Json = DefaultStorageJson
): RepositoryStore {
    private val store = JsonKeyedStore(
        file = file,
        serializer = ListSerializer(RepositoryRecord.serializer()),
        storageLabel = "repositories",
        keyOf = { record: RepositoryRecord -> record.url },
        sortValues = { values -> values.sortedBy(RepositoryRecord::name) },
        json = json
    )

    override suspend fun list(): List<RepositoryRecord> = store.listValues()

    override suspend fun upsert(record: RepositoryRecord) = store.upsertValue(record)

    override suspend fun removeByUrl(url: String) = store.removeValue(url)
}
