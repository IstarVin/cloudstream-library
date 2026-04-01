package com.istarvin.cloudstream.pluginmanager.storage

import com.istarvin.cloudstream.pluginmanager.contracts.RepositoryRecord
import com.istarvin.cloudstream.pluginmanager.contracts.RepositoryStore
import com.istarvin.cloudstream.pluginmanager.contracts.StorageError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

class JsonRepositoryStore(
    private val file: Path,
    private val json: Json = Json { prettyPrint = true; ignoreUnknownKeys = true }
) : RepositoryStore {
    private val mutex = Mutex()
    private val byUrl = linkedMapOf<String, RepositoryRecord>()

    init {
        if (Files.exists(file)) {
            try {
                val text = Files.readString(file)
                val records: List<RepositoryRecord> = json.decodeFromString(text)
                records.forEach { byUrl[it.url] = it }
            } catch (e: Exception) {
                throw StorageError("load repositories from ${file.fileName}", e)
            }
        }
    }

    override suspend fun list(): List<RepositoryRecord> = mutex.withLock {
        byUrl.values.sortedBy { it.name }
    }

    override suspend fun upsert(record: RepositoryRecord) = mutex.withLock {
        byUrl[record.url] = record
        flush()
        Unit
    }

    override suspend fun removeByUrl(url: String) = mutex.withLock {
        byUrl.remove(url)
        flush()
        Unit
    }

    private suspend fun flush() = withContext(Dispatchers.IO) {
        Files.createDirectories(file.parent)
        Files.writeString(file, json.encodeToString(byUrl.values.toList()))
    }
}
