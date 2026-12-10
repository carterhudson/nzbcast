package nzbcast.server

import nzbcast.server.sources.LanguagePreferences
import nzbcast.server.sources.Language
import io.github.carterhudson.usenet.NntpServer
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
    val languages: LanguagePreferences,
    val usenet: NntpServer,
    /**
     * Servers for articles [usenet] has lost, asked in order: block accounts on other backbones, or one provider's
     * servers in other regions, where different takedown laws may have left the article in place.
     */
    val usenetBlocks: List<NntpServer>,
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
                languages = Language.fromCode(environment["NZBCAST_LANGUAGE"]).let { audio ->
                    LanguagePreferences(
                        audio = audio,
                        // Blank follows the audio language.
                        subtitles = environment["NZBCAST_SUBTITLE_LANGUAGE"]
                            ?.takeIf { it.isNotBlank() }
                            ?.let(Language::fromCode)
                            ?: audio,
                        subtitlesAlways = environment["NZBCAST_SUBTITLES"]?.trim() == "always",
                    )
                },
                usenet = NntpServer(
                    host = required("USENET_HOST").trim(),
                    port = environment["USENET_PORT"]?.trim()?.toIntOrNull() ?: 563,
                    username = environment["USENET_USER"]?.takeIf { it.isNotBlank() },
                    password = environment["USENET_PASS"]?.takeIf { it.isNotBlank() },
                    connections = environment["USENET_CONNECTIONS"]?.trim()?.toIntOrNull() ?: 20,
                ),
                usenetBlocks = blockNumbers(environment).map { number ->
                    val prefix = "USENET_BLOCK_$number"
                    NntpServer(
                        host = environment.getValue("${prefix}_HOST").trim(),
                        port = environment["${prefix}_PORT"]?.trim()?.toIntOrNull() ?: 563,
                        username = environment["${prefix}_USER"]?.takeIf { it.isNotBlank() },
                        password = environment["${prefix}_PASS"]?.takeIf { it.isNotBlank() },
                        connections = environment["${prefix}_CONNECTIONS"]?.trim()?.toIntOrNull() ?: 10,
                    )
                },
                libraryFile = Path(
                    environment["NZBCAST_DATA_DIR"]
                        ?: "${environment["XDG_DATA_HOME"] ?: "$home/.local/share"}/nzbcast",
                    "library.db",
                ),
                environmentFile = Path(
                    "${environment["XDG_CONFIG_HOME"] ?: "$home/.config"}/nzbcast",
                    "server.env",
                ),
                missing = missing,
            )
        }
    }
}

private val BLOCK_HOST = Regex("USENET_BLOCK_(\\d+)_HOST")

/** The numbers of the block accounts in [environment] (USENET_BLOCK_1_HOST and so on) that have a host, in order. */
fun blockNumbers(environment: Map<String, String>): List<Int> = environment
    .filter { [name, value] -> value.isNotBlank() && BLOCK_HOST.matches(name) }
    .keys
    .mapNotNull { name -> BLOCK_HOST.matchEntire(name)?.groupValues?.get(1)?.toIntOrNull() }
    .sorted()
