@file:Suppress("UNUSED")

package com.istarvin.cloudstream.pluginmanager.runtime

import android.content.Context
import android.content.SharedPreferences
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Implementation of Android Context for JVM environments.
 * Provides working SharedPreferences backed by in-memory storage.
 */
class MockAndroidContext(
    private val applicationName: String = "CloudstreamJVM"
) : Context() {

    private val filesDir = File("data/files").apply { mkdirs() }
    private val cacheDir = File("data/cache").apply { mkdirs() }
    private val preferencesStore = ConcurrentHashMap<String, MockSharedPreferences>()

    override fun setSharedPreference(key: String, value: SharedPreferences) {
        preferencesStore[key] = value as MockSharedPreferences
    }

    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
        return preferencesStore.getOrPut(name) {
            MockSharedPreferences(name)
        }
    }

    override fun getFilesDir(): File = filesDir

    override fun getCacheDir(): File = cacheDir

    override fun getPackageName(): String = applicationName

    override fun getApplicationContext(): Context = this

    /**
     * In-memory SharedPreferences implementation
     */
    class MockSharedPreferences(private val name: String) : SharedPreferences {
        private val data = ConcurrentHashMap<String, Any>()
        private val listeners = mutableListOf<SharedPreferences.OnSharedPreferenceChangeListener>()

        override fun getAll(): Map<String, *> = data.toMap()

        override fun getString(key: String, defValue: String?): String? {
            return data[key] as? String ?: defValue
        }

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? {
            return (data[key] as? Set<String>) ?: defValues
        }

        override fun getInt(key: String, defValue: Int): Int {
            return data[key] as? Int ?: defValue
        }

        override fun getLong(key: String, defValue: Long): Long {
            return data[key] as? Long ?: defValue
        }

        override fun getFloat(key: String, defValue: Float): Float {
            return data[key] as? Float ?: defValue
        }

        override fun getBoolean(key: String, defValue: Boolean): Boolean {
            return data[key] as? Boolean ?: defValue
        }

        override fun contains(key: String): Boolean = data.containsKey(key)

        override fun edit(): SharedPreferences.Editor = MockEditor()

        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener
        ) {
            listeners.add(listener)
        }

        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener
        ) {
            listeners.remove(listener)
        }

        private fun notifyListeners(key: String) {
            listeners.forEach { it.onSharedPreferenceChanged(this, key) }
        }

        inner class MockEditor : SharedPreferences.Editor {
            private val edits = mutableMapOf<String, Any?>()
            private val removes = mutableSetOf<String>()
            private var clearAll = false

            override fun putString(key: String, value: String?): SharedPreferences.Editor {
                if (value == null) {
                    removes.add(key)
                } else {
                    edits[key] = value
                }
                return this
            }

            override fun putStringSet(key: String, values: Set<String>?): SharedPreferences.Editor {
                if (values == null) {
                    removes.add(key)
                } else {
                    edits[key] = values
                }
                return this
            }

            override fun putInt(key: String, value: Int): SharedPreferences.Editor {
                edits[key] = value
                return this
            }

            override fun putLong(key: String, value: Long): SharedPreferences.Editor {
                edits[key] = value
                return this
            }

            override fun putFloat(key: String, value: Float): SharedPreferences.Editor {
                edits[key] = value
                return this
            }

            override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor {
                edits[key] = value
                return this
            }

            override fun remove(key: String): SharedPreferences.Editor {
                removes.add(key)
                return this
            }

            override fun clear(): SharedPreferences.Editor {
                clearAll = true
                return this
            }

            override fun commit(): Boolean {
                applyChanges()
                return true
            }

            override fun apply() {
                applyChanges()
            }

            private fun applyChanges() {
                if (clearAll) {
                    data.clear()
                    clearAll = false
                }

                removes.forEach { key ->
                    data.remove(key)
                    notifyListeners(key)
                }
                removes.clear()

                edits.forEach { (key, value) ->
                    if (value != null) {
                        data[key] = value
                    }
                    notifyListeners(key)
                }
                edits.clear()
            }
        }
    }
}

