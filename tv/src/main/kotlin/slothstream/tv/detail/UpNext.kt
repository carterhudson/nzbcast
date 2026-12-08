package slothstream.tv.detail

import slothstream.shared.PlayTarget

/** The episode after the one that just finished, offered with a countdown. [label] is "S01E09 · Name". */
data class UpNext(
    val target: PlayTarget.Episode,
    val label: String,
)
