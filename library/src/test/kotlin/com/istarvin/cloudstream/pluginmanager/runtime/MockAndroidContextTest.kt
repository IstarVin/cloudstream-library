package com.istarvin.cloudstream.pluginmanager.runtime

import org.junit.Before
import org.junit.Test
import kotlin.test.*

class MockAndroidContextTest {

    private lateinit var context: MockAndroidContext

    @Before
    fun setUp() {
        context = MockAndroidContext("TestApp")
    }

    // ── Context basics ──

    @Test
    fun `getPackageName returns application name`() {
        assertEquals("TestApp", context.getPackageName())
    }

    @Test
    fun `getApplicationContext returns self`() {
        assertSame(context, context.getApplicationContext())
    }

    @Test
    fun `getFilesDir returns a directory`() {
        assertTrue(context.getFilesDir().isDirectory)
    }

    @Test
    fun `getCacheDir returns a directory`() {
        assertTrue(context.getCacheDir().isDirectory)
    }

    // ── SharedPreferences ──

    @Test
    fun `getSharedPreferences returns same instance for same name`() {
        val a = context.getSharedPreferences("prefs", 0)
        val b = context.getSharedPreferences("prefs", 0)
        assertSame(a, b)
    }

    @Test
    fun `different names yield different instances`() {
        val a = context.getSharedPreferences("a", 0)
        val b = context.getSharedPreferences("b", 0)
        assertNotSame(a, b)
    }

    // ── String ──

    @Test
    fun `putString and getString round-trip`() {
        val prefs = context.getSharedPreferences("test", 0)
        prefs.edit().putString("key", "value").commit()
        assertEquals("value", prefs.getString("key", null))
    }

    @Test
    fun `getString returns default when missing`() {
        val prefs = context.getSharedPreferences("test", 0)
        assertEquals("default", prefs.getString("missing", "default"))
    }

    @Test
    fun `putString with null removes key`() {
        val prefs = context.getSharedPreferences("test", 0)
        prefs.edit().putString("key", "v").commit()
        prefs.edit().putString("key", null).commit()
        assertFalse(prefs.contains("key"))
    }

    // ── Int ──

    @Test
    fun `putInt and getInt round-trip`() {
        val prefs = context.getSharedPreferences("test", 0)
        prefs.edit().putInt("n", 42).commit()
        assertEquals(42, prefs.getInt("n", 0))
    }

    // ── Long ──

    @Test
    fun `putLong and getLong round-trip`() {
        val prefs = context.getSharedPreferences("test", 0)
        prefs.edit().putLong("n", 123456789L).commit()
        assertEquals(123456789L, prefs.getLong("n", 0L))
    }

    // ── Float ──

    @Test
    fun `putFloat and getFloat round-trip`() {
        val prefs = context.getSharedPreferences("test", 0)
        prefs.edit().putFloat("f", 3.14f).commit()
        assertEquals(3.14f, prefs.getFloat("f", 0f))
    }

    // ── Boolean ──

    @Test
    fun `putBoolean and getBoolean round-trip`() {
        val prefs = context.getSharedPreferences("test", 0)
        prefs.edit().putBoolean("b", true).commit()
        assertTrue(prefs.getBoolean("b", false))
    }

    // ── StringSet ──

    @Test
    fun `putStringSet and getStringSet round-trip`() {
        val prefs = context.getSharedPreferences("test", 0)
        val set = setOf("a", "b", "c")
        prefs.edit().putStringSet("set", set).commit()
        assertEquals(set, prefs.getStringSet("set", null))
    }

    // ── Editor operations ──

    @Test
    fun `remove deletes a key`() {
        val prefs = context.getSharedPreferences("test", 0)
        prefs.edit().putString("key", "value").commit()
        prefs.edit().remove("key").commit()
        assertFalse(prefs.contains("key"))
    }

    @Test
    fun `clear removes all keys`() {
        val prefs = context.getSharedPreferences("test", 0)
        prefs.edit().putString("a", "1").putString("b", "2").commit()
        prefs.edit().clear().commit()
        assertTrue(prefs.getAll().isEmpty())
    }

    @Test
    fun `apply works like commit`() {
        val prefs = context.getSharedPreferences("test", 0)
        prefs.edit().putString("key", "value").apply()
        assertEquals("value", prefs.getString("key", null))
    }

    @Test
    fun `commit returns true`() {
        val prefs = context.getSharedPreferences("test", 0)
        assertTrue(prefs.edit().putString("key", "value").commit())
    }

    // ── Listeners ──

    @Test
    fun `listener notified on change`() {
        val prefs = context.getSharedPreferences("test", 0)
        val changes = mutableListOf<String>()
        val listener = object : android.content.SharedPreferences.OnSharedPreferenceChangeListener {
            override fun onSharedPreferenceChanged(sharedPreferences: android.content.SharedPreferences, key: String?) {
                key?.let { changes.add(it) }
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        prefs.edit().putString("key", "value").commit()
        assertTrue(changes.contains("key"))
    }

    @Test
    fun `unregistered listener not notified`() {
        val prefs = context.getSharedPreferences("test", 0)
        val changes = mutableListOf<String>()
        val listener = object : android.content.SharedPreferences.OnSharedPreferenceChangeListener {
            override fun onSharedPreferenceChanged(sharedPreferences: android.content.SharedPreferences, key: String?) {
                key?.let { changes.add(it) }
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
        prefs.edit().putString("key", "value").commit()
        assertTrue(changes.isEmpty())
    }

    // ── getAll ──

    @Test
    fun `getAll returns all stored values`() {
        val prefs = context.getSharedPreferences("test", 0)
        prefs.edit()
            .putString("s", "str")
            .putInt("i", 1)
            .putBoolean("b", true)
            .commit()
        val all = prefs.getAll()
        assertEquals(3, all.size)
        assertEquals("str", all["s"])
        assertEquals(1, all["i"])
        assertEquals(true, all["b"])
    }
}
