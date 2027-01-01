package com.example.vpn

import io.nekohasekai.libbox.Libbox

/**
 * Runtime detector for the active sing-box / libbox core version.
 * Never returns hardcoded fake version strings.
 */
object CoreVersionInfo {

    data class SemVer(val major: Int, val minor: Int, val patch: Int) : Comparable<SemVer> {
        override fun compareTo(other: SemVer): Int {
            if (major != other.major) return major.compareTo(other.major)
            if (minor != other.minor) return minor.compareTo(other.minor)
            return patch.compareTo(other.patch)
        }
    }

    private val semVerRegex = Regex("""(\d+)\.(\d+)(?:\.(\d+))?""")

    @Volatile
    private var cachedRaw: String? = null

    /**
     * Queries `Libbox.version()` safely without crashing in JVM unit tests or older bindings.
     */
    fun rawVersion(): String {
        cachedRaw?.let { return it }
        val resolved = runCatching {
            val v = Libbox.version()?.trim().orEmpty()
            v
        }.getOrElse {
            runCatching {
                val method = Libbox::class.java.methods.firstOrNull {
                    it.name.equals("version", ignoreCase = true) && it.parameterCount == 0
                }
                method?.invoke(null)?.toString()?.trim().orEmpty()
            }.getOrDefault("")
        }
        if (resolved.isNotBlank()) {
            cachedRaw = resolved
        }
        return resolved
    }

    fun parsedVersion(): SemVer? {
        val raw = rawVersion()
        if (raw.isBlank()) return null
        val match = semVerRegex.find(raw) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: return null
        val minor = match.groupValues[2].toIntOrNull() ?: return null
        val patch = match.groupValues.getOrNull(3)?.toIntOrNull() ?: 0
        return SemVer(major, minor, patch)
    }

    /**
     * Returns true when the detected core version is >= [major].[minor].
     * When version is unknown (e.g. unit tests without native .so), returns false to emit compatible fields.
     */
    fun isAtLeast(major: Int, minor: Int, overrideVersion: SemVer? = null): Boolean {
        val current = overrideVersion ?: parsedVersion() ?: return false
        return current >= SemVer(major, minor, 0)
    }

    /**
     * Honest display label for UI/widgets. Falls back to "نامشخص" when libbox cannot report version.
     */
    fun displayVersion(): String {
        val raw = rawVersion()
        return if (raw.isNotBlank()) "sing-box $raw" else "sing-box نامشخص"
    }

    /**
     * Short core version value for badges/info rows.
     */
    fun shortVersion(): String {
        return rawVersion().ifBlank { "نامشخص" }
    }
}
