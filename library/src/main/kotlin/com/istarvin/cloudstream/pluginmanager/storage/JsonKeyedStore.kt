package com.istarvin.cloudstream.pluginmanager.storage

import com.istarvin.cloudstream.pluginmanager.contracts.StorageError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

internal val DefaultStorageJson = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
}

internal class JsonKeyedStore<K, V>(
    private val file: Path,
    private val serializer: KSerializer<List<V>>,
    private val storageLabel: String,
    private val keyOf: (V) -> K,
    private val sortValues: (Collection<V>) -> List<V>,
    private val json: Json = DefaultStorageJson
) {
    private val mutex = Mutex()
    private val valuesByKey = linkedMapOf<K, V>()

    init {
        if (Files.exists(file)) {
            try {
                val text = Files.readString(file)
                val values = json.decodeFromString(serializer, text)
                values.forEach { value ->
                    valuesByKey[keyOf(value)] = value
                }
            } catch (e: Exception) {
                throw StorageError("load $storageLabel from ${file.fileName}", e)
            }
        }
    }

    suspend fun listValues(): List<V> = mutex.withLock {
        sortValues(valuesByKey.values)
    }

    suspend fun upsertValue(value: V) = mutex.withLock {
        valuesByKey[keyOf(value)] = value
        flush()
        Unit
    }

    suspend fun findValue(key: K): V? = mutex.withLock {
        valuesByKey[key]
    }

    suspend fun removeValue(key: K) = mutex.withLock {
        valuesByKey.remove(key)
        flush()
        Unit
    }

    private suspend fun flush() = withContext(Dispatchers.IO) {
        val parent = file.parent ?: throw StorageError("persist $storageLabel to ${file.fileName}")
        Files.createDirectories(parent)
        val tempFile = Files.createTempFile(parent, "${file.fileName}.", ".tmp")

        try {
            Files.writeString(tempFile, json.encodeToString(serializer, valuesByKey.values.toList()))

            try {
                Files.move(tempFile, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tempFile, file, StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: Exception) {
            Files.deleteIfExists(tempFile)
            throw StorageError("persist $storageLabel to ${file.fileName}", e)
        }
    }
}