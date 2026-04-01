package com.istarvin.cloudstream.pluginmanager.storage

import com.istarvin.cloudstream.pluginmanager.contracts.PluginBinaryStore
import com.istarvin.cloudstream.pluginmanager.contracts.PluginPathing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path

class FileSystemPluginBinaryStore(
    private val baseDir: Path
) : PluginBinaryStore {
    override fun pathFor(repositoryUrl: String, internalName: String): Path {
        return PluginPathing.deterministicPath(baseDir, repositoryUrl, internalName)
    }

    override suspend fun write(path: Path, bytes: ByteArray) {
        withContext(Dispatchers.IO) {
            Files.createDirectories(path.parent)
            Files.write(path, bytes)
        }
    }

    override suspend fun exists(path: Path): Boolean = withContext(Dispatchers.IO) {
        Files.exists(path)
    }

    override suspend fun delete(path: Path) {
        withContext(Dispatchers.IO) {
            Files.deleteIfExists(path)
        }
    }
}
