package slothstream.server.playback

data class JobStatus(
    val state: JobState,
    val name: String,
    val failMessage: String?,
)
