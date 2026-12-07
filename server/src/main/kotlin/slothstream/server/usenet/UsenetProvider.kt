package slothstream.server.usenet

/** The Usenet account the server streams from, from the USENET_* settings. */
data class UsenetProvider(
    val host: String,
    val port: Int,
    val user: String?,
    val password: String?,
    val connections: Int,
)
