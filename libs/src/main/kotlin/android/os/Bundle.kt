package android.os

/**
 * Stub Bundle class
 */
class Bundle {
    private val map = mutableMapOf<String, Any?>()

    fun putString(key: String, value: String?) {
        map[key] = value
    }

    fun getString(key: String): String? {
        return map[key] as? String
    }

    fun putInt(key: String, value: Int) {
        map[key] = value
    }

    fun getInt(key: String, defaultValue: Int = 0): Int {
        return map[key] as? Int ?: defaultValue
    }

    fun putBoolean(key: String, value: Boolean) {
        map[key] = value
    }

    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean {
        return map[key] as? Boolean ?: defaultValue
    }

    fun containsKey(key: String): Boolean {
        return map.containsKey(key)
    }
}

/**
 * Stub Handler class
 */
class Handler {
    fun post(r: Runnable): Boolean {
        r.run()
        return true
    }

    fun postDelayed(r: Runnable, delayMillis: Long): Boolean {
        Thread {
            Thread.sleep(delayMillis)
            r.run()
        }.start()
        return true
    }
}