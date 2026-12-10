package nzbcast.tv.ui

import kotlin.math.abs
import kotlin.math.roundToLong

/** Number formatting for screens shared with the browser, where Java's String.format does not exist. */

/** 7 -> "07"; wider numbers stay as they are. */
fun Long.twoDigits(): String = toString().padStart(2, '0')

fun Int.twoDigits(): String = toLong().twoDigits()

/** "S01E08". */
fun episodeCode(
    season: Int,
    episode: Int,
): String = "S${season.twoDigits()}E${episode.twoDigits()}"

/** Rounded to [decimals] places, every place shown: 2.5 with 1 -> "2.5", 2.0 with 1 -> "2.0", 0.0005 with 3 -> "0.001". */
fun Double.toFixed(decimals: Int): String {
    var factor = 1L
    repeat(decimals) { factor *= 10 }
    val scaled = (this * factor).roundToLong()
    val sign = if (scaled < 0) "-" else ""
    val whole = abs(scaled) / factor
    if (decimals == 0) return "$sign$whole"
    return "$sign$whole." + (abs(scaled) % factor).toString().padStart(decimals, '0')
}
