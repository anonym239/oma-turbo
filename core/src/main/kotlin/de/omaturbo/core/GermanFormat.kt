package de.omaturbo.core

import java.util.Locale

/** Texts for the user, in German. */
object GermanFormat {
    private val de = Locale.GERMANY

    /** Bytes in the SI units Android itself shows (1 GB = 1000 MB). */
    fun bytes(bytes: Long): String {
        val b = maxOf(bytes, 0L)
        return when {
            b < 1_000 -> "$b Byte"
            b < 1_000_000 -> unit(b / 1e3, "KB")
            b < 1_000_000_000 -> unit(b / 1e6, "MB")
            else -> unit(b / 1e9, "GB")
        }
    }

    private fun unit(value: Double, unit: String): String =
        if (value < 100) String.format(de, "%.1f %s", value, unit) else String.format(de, "%.0f %s", value, unit)

    fun daysAgo(days: Long): String = when {
        days <= 0 -> "heute"
        days == 1L -> "gestern"
        days < 60 -> "vor $days Tagen"
        days < 365 -> "vor ${days / 30} Monaten"
        days < 730 -> "vor über einem Jahr"
        else -> "vor über ${days / 365} Jahren"
    }

    fun count(n: Int, one: String, many: String): String = if (n == 1) "1 $one" else "$n $many"
}
