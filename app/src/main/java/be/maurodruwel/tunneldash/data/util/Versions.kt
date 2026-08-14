package be.maurodruwel.tunneldash.data.util

/** Pure, dependency-free semantic version comparison. */
object Versions {

    /** Returns true when [current] is older than [latest]. */
    fun isOutdated(current: String?, latest: String?): Boolean {
        if (current.isNullOrBlank() || latest.isNullOrBlank()) return false
        return compare(current, latest) < 0
    }

    /** Compares two dotted version strings. Returns <0, 0, >0. */
    fun compare(v1: String, v2: String): Int {
        val v1Parts = v1.removePrefix("v").split(".").mapNotNull { it.toIntOrNull() }
        val v2Parts = v2.removePrefix("v").split(".").mapNotNull { it.toIntOrNull() }

        val maxLength = maxOf(v1Parts.size, v2Parts.size)
        for (i in 0 until maxLength) {
            val part1 = v1Parts.getOrNull(i) ?: 0
            val part2 = v2Parts.getOrNull(i) ?: 0
            if (part1 < part2) return -1
            if (part1 > part2) return 1
        }
        return 0
    }
}
