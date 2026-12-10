package nzbcast.tv.detail

import nzbcast.tv.ui.twoDigits

/** 754.0 -> "12:34", 3_725.0 -> "1:02:05". */
internal fun formatClock(seconds: Double): String {
    val total = seconds.toLong()
    val hours = total / 3_600
    val minutes = total % 3_600 / 60
    val remainder = total % 60
    return if (hours > 0) "$hours:${minutes.twoDigits()}:${remainder.twoDigits()}" else "$minutes:${remainder.twoDigits()}"
}
