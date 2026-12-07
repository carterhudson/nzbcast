package slothstream.server

import java.nio.file.Path
import kotlin.io.path.Path

/**
 * Everything the server needs from outside, read once at startup from the environment
 * (the systemd unit loads ~/.config/slothstream/server.env).
 */
data class Settings(
    val tmdbReadToken: String,
    val omdbApiKey: String?,
    val newznabUrl: String,
    val newznabApiKey: String,
    val nzbDavUrl: String,
    val nzbDavApiKey: String,
    val nzbDavWebDavUser: String,
    val nzbDavWebDavPassword: String,
    val libraryFile: Path,
) {
    companion object {
        fun fromEnvironment(environment: Map<String, String> = System.getenv()): Settings {
            fun required(name: String) = environment[name]?.takeIf { it.isNotBlank() } ?: error("$name is not set")
            return Settings(
                tmdbReadToken = required("TMDB_READ_TOKEN"),
                omdbApiKey = environment["OMDB_API_KEY"]?.takeIf { it.isNotBlank() },
                newznabUrl = required("NEWZNAB_URL"),
                newznabApiKey = required("NEWZNAB_API_KEY"),
                nzbDavUrl = required("NZBDAV_URL").trimEnd('/'),
                nzbDavApiKey = required("NZBDAV_API_KEY"),
                nzbDavWebDavUser = required("NZBDAV_WEBDAV_USER"),
                nzbDavWebDavPassword = required("NZBDAV_WEBDAV_PASS"),
                libraryFile = Path(
                    environment["SLOTHSTREAM_DATA_DIR"]
                        ?: "${environment["XDG_DATA_HOME"] ?: "${required("HOME")}/.local/share"}/slothstream",
                    "library.db",
                ),
            )
        }
    }
}
