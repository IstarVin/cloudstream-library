@file:Suppress("unused")

package android.util

/**
 * Stub Base64 class
 */
object Base64 {
    const val DEFAULT = 0
    const val NO_PADDING = 1
    const val NO_WRAP = 2
    const val CRLF = 4
    const val URL_SAFE = 8
    const val NO_CLOSE = 16

    @JvmStatic
    fun encodeToString(input: ByteArray, flags: Int): String {
        return java.util.Base64.getEncoder().encodeToString(input)
    }

    @JvmStatic
    fun encode(input: ByteArray, flags: Int): ByteArray {
        return java.util.Base64.getEncoder().encode(input)
    }

    @JvmStatic
    fun decode(str: String, flags: Int): ByteArray {
        return java.util.Base64.getDecoder().decode(str)
    }

    @JvmStatic
    fun decode(input: ByteArray, flags: Int): ByteArray {
        return java.util.Base64.getDecoder().decode(input)
    }
}