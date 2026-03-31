package com.istarvin.cloudstream.pluginmanager.contracts

import org.junit.Test
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ModelsTest {

    // ── RemotePluginStatus.fromCode ──

    @Test
    fun `fromCode returns DOWN for 0`() {
        assertEquals(RemotePluginStatus.DOWN, RemotePluginStatus.fromCode(0))
    }

    @Test
    fun `fromCode returns OK for 1`() {
        assertEquals(RemotePluginStatus.OK, RemotePluginStatus.fromCode(1))
    }

    @Test
    fun `fromCode returns SLOW for 2`() {
        assertEquals(RemotePluginStatus.SLOW, RemotePluginStatus.fromCode(2))
    }

    @Test
    fun `fromCode returns BETA_ONLY for 3`() {
        assertEquals(RemotePluginStatus.BETA_ONLY, RemotePluginStatus.fromCode(3))
    }

    @Test
    fun `fromCode defaults to OK for unknown code`() {
        assertEquals(RemotePluginStatus.OK, RemotePluginStatus.fromCode(99))
        assertEquals(RemotePluginStatus.OK, RemotePluginStatus.fromCode(-1))
    }

    // ── PluginPathing ──

    @Test
    fun `deterministicPath is stable across calls`() {
        val base = Path.of("plugins")
        val a = PluginPathing.deterministicPath(base, "https://example.com/repo", "MyPlugin")
        val b = PluginPathing.deterministicPath(base, "https://example.com/repo", "MyPlugin")
        assertEquals(a, b)
    }

    @Test
    fun `deterministicPath differs for different repos`() {
        val base = Path.of("plugins")
        val a = PluginPathing.deterministicPath(base, "https://a.com/repo", "MyPlugin")
        val b = PluginPathing.deterministicPath(base, "https://b.com/repo", "MyPlugin")
        assertNotEquals(a, b)
    }

    @Test
    fun `deterministicPath differs for different plugin names`() {
        val base = Path.of("plugins")
        val a = PluginPathing.deterministicPath(base, "https://example.com/repo", "PluginA")
        val b = PluginPathing.deterministicPath(base, "https://example.com/repo", "PluginB")
        assertNotEquals(a, b)
    }

    @Test
    fun `deterministicPath sanitizes special characters`() {
        val base = Path.of("plugins")
        val path = PluginPathing.deterministicPath(base, "https://example.com/repo?foo=bar&x=1", "My Plugin!")
        val str = path.toString()
        // No characters outside A-Za-z0-9._- remain (except path separators and the hash)
        val leafSegments = str.removePrefix(base.toString() + "/").split("/")
        leafSegments.forEach { segment ->
            assert(segment.matches(Regex("[A-Za-z0-9._-]+"))) {
                "Segment '$segment' contains invalid characters"
            }
        }
    }

    @Test
    fun `deterministicPath uses custom extension`() {
        val base = Path.of("plugins")
        val path = PluginPathing.deterministicPath(base, "https://example.com", "Plugin", extension = "jar")
        assert(path.toString().endsWith(".jar"))
    }

    @Test
    fun `deterministicPath truncates long names`() {
        val base = Path.of("plugins")
        val longName = "A".repeat(200)
        val path = PluginPathing.deterministicPath(base, "https://example.com", longName)
        // Each segment should not exceed ~90 chars for sanitized part + dot + 12 hex chars + dot + extension
        val segments = path.toString().removePrefix(base.toString() + "/").split("/")
        segments.forEach { segment ->
            assert(segment.length <= 120) {
                "Segment '$segment' is too long (${segment.length})"
            }
        }
    }

    // ── InstalledPlugin.resolvedPath ──

    @Test
    fun `resolvedPath returns Path from filePath string`() {
        val plugin = InstalledPlugin(
            internalName = "test",
            source = InstallSource.ONLINE,
            filePath = "/tmp/plugins/test.cs3",
            version = 1
        )
        assertEquals(Path.of("/tmp/plugins/test.cs3"), plugin.resolvedPath())
    }
}
