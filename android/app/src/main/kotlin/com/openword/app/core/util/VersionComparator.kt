package com.openword.app.core.util

object VersionComparator {
    private val semverRegex = Regex("""^v?(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:[+\-].*)?$""", RegexOption.IGNORE_CASE)

    data class SemVer(val major: Int, val minor: Int, val patch: Int) : Comparable<SemVer> {
        override fun compareTo(other: SemVer): Int {
            if (major != other.major) return major.compareTo(other.major)
            if (minor != other.minor) return minor.compareTo(other.minor)
            return patch.compareTo(other.patch)
        }

        fun formatClean(): String = "$major.$minor.$patch"
    }

    fun parse(raw: String?): SemVer? {
        val clean = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val match = semverRegex.matchEntire(clean) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: return null
        val minor = match.groupValues[2].takeIf { it.isNotBlank() }?.toIntOrNull() ?: 0
        val patch = match.groupValues[3].takeIf { it.isNotBlank() }?.toIntOrNull() ?: 0
        return SemVer(major, minor, patch)
    }

    fun normalize(raw: String?): String {
        val parsed = parse(raw)
        if (parsed != null) return parsed.formatClean()
        return raw.orEmpty().trim().removePrefix("v").removePrefix("V")
    }

    fun isRemoteNewer(remoteVersion: String?, localVersion: String?): Boolean {
        val remote = parse(remoteVersion) ?: return false
        val local = parse(localVersion) ?: return false
        return remote > local
    }

    fun formatReleaseHeading(releaseTitle: String?, latestVersion: String?): String {
        val cleanVer = normalize(latestVersion)
        val rawTitle = releaseTitle.orEmpty().trim()
        if (rawTitle.isBlank()) {
            return if (cleanVer.isNotBlank()) "OpenWord v$cleanVer" else "OpenWord Update"
        }
        val titleNoDuplicate = rawTitle
            .replace(Regex("""\(\s*v?${Regex.escape(cleanVer)}\s*\)""", RegexOption.IGNORE_CASE), "")
            .trim()
        return if (cleanVer.isBlank() || titleNoDuplicate.contains(cleanVer, ignoreCase = true)) {
            titleNoDuplicate
        } else {
            "$titleNoDuplicate v$cleanVer"
        }
    }
}
