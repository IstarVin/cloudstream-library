@file:Suppress("UNUSED")

package android.net

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Stub Uri class for Android
 */
class Uri private constructor(private val uriString: String) {
    companion object {
        @JvmStatic
        fun parse(uriString: String): Uri {
            return Uri(uriString)
        }

        @JvmStatic
        fun encode(s: String): String {
            return URLEncoder.encode(s, "UTF-8")
        }

        @JvmStatic
        fun decode(s: String): String {
            return URLDecoder.decode(s, "UTF-8")
        }
    }

    override fun toString(): String = uriString

    fun getScheme(): String? {
        val colonIndex = uriString.indexOf(':')
        return if (colonIndex > 0) uriString.substring(0, colonIndex) else null
    }

    fun getAuthority(): String? {
        val start = uriString.indexOf("://")
        if (start < 0) return null
        val end = uriString.indexOf('/', start + 3)
        return if (end > 0) uriString.substring(start + 3, end) else uriString.substring(start + 3)
    }

    fun getPath(): String? {
        val start = uriString.indexOf("://")
        if (start < 0) return null
        val pathStart = uriString.indexOf('/', start + 3)
        if (pathStart < 0) return null
        val queryStart = uriString.indexOf('?', pathStart)
        return if (queryStart > 0) uriString.substring(pathStart, queryStart) else uriString.substring(pathStart)
    }

    fun getQuery(): String? {
        val queryStart = uriString.indexOf('?')
        if (queryStart < 0) return null
        val fragmentStart = uriString.indexOf('#', queryStart)
        return if (fragmentStart > 0) uriString.substring(queryStart + 1, fragmentStart) else uriString.substring(
            queryStart + 1
        )
    }

    fun getQueryParameter(key: String): String? {
        val query = getQuery() ?: return null
        val params = query.split('&')
        for (param in params) {
            val parts = param.split('=', limit = 2)
            if (parts.size == 2 && parts[0] == key) {
                return URLDecoder.decode(parts[1], "UTF-8")
            }
        }
        return null
    }

    fun getQueryParameters(key: String): List<String> {
        val query = getQuery() ?: return emptyList()
        val values = mutableListOf<String>()
        val params = query.split('&')
        for (param in params) {
            val parts = param.split('=', limit = 2)
            if (parts.size == 2 && parts[0] == key) {
                values.add(URLDecoder.decode(parts[1], "UTF-8"))
            }
        }
        return values
    }

    fun getQueryParameterNames(): Set<String> {
        val query = getQuery() ?: return emptySet()
        val names = mutableSetOf<String>()
        val params = query.split('&')
        for (param in params) {
            val parts = param.split('=', limit = 2)
            if (parts.isNotEmpty()) {
                names.add(parts[0])
            }
        }
        return names
    }

    fun getFragment(): String? {
        val fragmentStart = uriString.indexOf('#')
        return if (fragmentStart >= 0) uriString.substring(fragmentStart + 1) else null
    }

    fun getHost(): String? {
        val authority = getAuthority() ?: return null
        val portIndex = authority.indexOf(':')
        return if (portIndex > 0) authority.substring(0, portIndex) else authority
    }

    fun getPort(): Int {
        val authority = getAuthority() ?: return -1
        val portIndex = authority.indexOf(':')
        return if (portIndex > 0) {
            try {
                authority.substring(portIndex + 1).toInt()
            } catch (e: NumberFormatException) {
                -1
            }
        } else -1
    }

    class Builder {
        private var scheme: String? = null
        private var authority: String? = null
        private var path: String? = null
        private var query: String? = null
        private var fragment: String? = null

        fun scheme(scheme: String?): Builder {
            this.scheme = scheme
            return this
        }

        fun authority(authority: String?): Builder {
            this.authority = authority
            return this
        }

        fun path(path: String?): Builder {
            this.path = path
            return this
        }

        fun appendPath(segment: String): Builder {
            this.path = (path ?: "") + "/" + segment
            return this
        }

        fun appendQueryParameter(key: String, value: String): Builder {
            val encoded = "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
            this.query = if (query.isNullOrEmpty()) encoded else "$query&$encoded"
            return this
        }

        fun fragment(fragment: String?): Builder {
            this.fragment = fragment
            return this
        }

        fun build(): Uri {
            val sb = StringBuilder()
            if (scheme != null) {
                sb.append(scheme).append("://")
            }
            if (authority != null) {
                sb.append(authority)
            }
            if (path != null) {
                if (!path!!.startsWith("/")) sb.append("/")
                sb.append(path)
            }
            if (query != null) {
                sb.append("?").append(query)
            }
            if (fragment != null) {
                sb.append("#").append(fragment)
            }
            return Uri(sb.toString())
        }
    }
}