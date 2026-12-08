package slothstream.server

import slothstream.server.sources.LanguagePreferences
import slothstream.server.sources.Language
import slothstream.server.usenet.UsenetProvider
import java.nio.file.Path
import kotlin.io.path.Path

/**
 * Everything the server needs from outside, read once at startup from the environment (the systemd unit loads
 * [environmentFile]). A missing required value starts the server anyway, listed in [missing], so the settings page
 * can fill it in.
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
    val languages: LanguagePreferences,
    /** Null until a provider is set; playback then goes through NzbDAV only. */
    val usenet: UsenetProvider?,
    val libraryFile: Path,
    val environmentFile: Path,
    val missing: List<String>,
) {
    companion object {
        fun fromEnvironment(environment: Map<String, String> = System.getenv()): Settings {
            val missing = mutableListOf<String>()
            fun required(name: String) = environment[name]?.takeIf { it.isNotBlank() } ?: "".also { missing += name }
            val home = environment["HOME"] ?: System.getProperty("user.home")
            return Settings(
                tmdbReadToken = required("TMDB_READ_TOKEN"),
                omdbApiKey = environment["OMDB_API_KEY"]?.takeIf { it.isNotBlank() },
                newznabUrl = required("NEWZNAB_URL"),
                newznabApiKey = required("NEWZNAB_API_KEY"),
                nzbDavUrl = required("NZBDAV_URL").trimEnd('/'),
                nzbDavApiKey = required("NZBDAV_API_KEY"),
                nzbDavWebDavUser = required("NZBDAV_WEBDAV_USER"),
                nzbDavWebDavPassword = required("NZBDAV_WEBDAV_PASS"),
                languages = Language.fromCode(environment["SLOTHSTREAM_LANGUAGE"]).let { audio ->
                    LanguagePreferences(
                        audio = audio,
                        // Blank follows the audio language.
                        subtitles = environment["SLOTHSTREAM_SUBTITLE_LANGUAGE"]
                            ?.takeIf { it.isNotBlank() }
                            ?.let(Language::fromCode)
                            ?: audio,
                        subtitlesAlways = environment["SLOTHSTREAM_SUBTITLES"]?.trim() == "always",
                    )
                },
                usenet = environment["USENET_HOST"]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { host ->
                        UsenetProvider(
                            host = host.trim(),
                            port = environment["USENET_PORT"]?.trim()?.toIntOrNull() ?: 563,
                            user = environment["USENET_USER"]?.takeIf { it.isNotBlank() },
                            password = environment["USENET_PASS"]?.takeIf { it.isNotBlank() },
                            connections = environment["USENET_CONNECTIONS"]?.trim()?.toIntOrNull() ?: 20,
                        )
                    },
                libraryFile = Path(
                    environment["SLOTHSTREAM_DATA_DIR"]
                        ?: "${environment["XDG_DATA_HOME"] ?: "$home/.local/share"}/slothstream",
                    "library.db",
                ),
                environmentFile = Path(
                    "${environment["XDG_CONFIG_HOME"] ?: "$home/.config"}/slothstream",
                    "server.env",
                ),
                missing = missing,
            )
        }
    }
}
