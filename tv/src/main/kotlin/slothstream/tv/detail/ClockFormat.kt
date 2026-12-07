package slothstream.tv.detail

/** 754.0 -> "12:34", 3_725.0 -> "1:02:05". */
internal fun formatClock(seconds: Double): String {
    val total = seconds.toLong()
    val hours = total / 3_600
    val minutes = total % 3_600 / 60
    val remainder = total % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, remainder) else "%d:%02d".format(minutes, remainder)
}
