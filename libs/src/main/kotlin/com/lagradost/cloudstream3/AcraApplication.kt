@file:Suppress("SameReturnValue", "unused", "SameParameterValue")

package com.lagradost.cloudstream3

class AcraApplication {
    companion object {
        inline fun <reified T : Any?> getKey(key: String, defValue: String, defaultValue: T): T? {
            return defaultValue
        }

        inline fun <reified T : Any?> getKey(key: String, defValue: String): T? {
            return null
        }

        fun <T : Any?> setKey(key: String, defValue: String, value: T) {
            // Stub implementation
        }
    }
}
