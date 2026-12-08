package slothstream.server.settings

import slothstream.server.sources.Language

/**
 * One value in server.env, as the settings form shows it. Secrets are never sent back to the browser. A field with
 * [choices] (value to label) is a drop-down. [hint] is a line of help under the field.
 */
internal class Field(
    val name: String,
    val label: String,
    val secret: Boolean,
    val hint: String? = null,
    val choices: List<Pair<String, String>> = emptyList(),
)

internal val FIELDS = listOf(
    Field(
        name = "TMDB_READ_TOKEN",
        label = "TMDB read access token",
        secret = true,
        hint = "From themoviedb.org: Settings, API, \"API Read Access Token\".",
    ),
    Field(
        name = "OMDB_API_KEY",
        label = "OMDb API key (optional, for ratings)",
        secret = true,
    ),
    Field(
        name = "NEWZNAB_URL",
        label = "Indexer API URL",
        secret = false,
        hint = "Any Newznab indexer, such as NZBgeek, NZBFinder, DrunkenSlug or NZBPlanet. Use its API address, " +
            "usually ending in /api, for example https://api.nzbgeek.info/api.",
    ),
    Field(
        name = "NEWZNAB_API_KEY",
        label = "Indexer API key",
        secret = true,
        hint = "On the indexer's site, in your profile or account page.",
    ),
    Field(
        name = "NZBDAV_URL",
        label = "NzbDAV URL",
        secret = false,
    ),
    Field(
        name = "NZBDAV_API_KEY",
        label = "NzbDAV API key",
        secret = true,
    ),
    Field(
        name = "NZBDAV_WEBDAV_USER",
        label = "NzbDAV WebDAV user",
        secret = false,
    ),
    Field(
        name = "NZBDAV_WEBDAV_PASS",
        label = "NzbDAV WebDAV password",
        secret = true,
    ),
    Field(
        name = "USENET_HOST",
        label = "Usenet provider host (optional; streams without NzbDAV)",
        secret = false,
    ),
    Field(
        name = "USENET_PORT",
        label = "Usenet port (563 for TLS, 119 plain)",
        secret = false,
    ),
    Field(
        name = "USENET_USER",
        label = "Usenet user",
        secret = false,
    ),
    Field(
        name = "USENET_PASS",
        label = "Usenet password",
        secret = true,
    ),
    Field(
        name = "USENET_CONNECTIONS",
        label = "Usenet connections (your plan's limit, 20 if blank)",
        secret = false,
    ),
    Field(
        name = "SLOTHSTREAM_LANGUAGE",
        label = "Audio language",
        secret = false,
        hint = "Also picks releases dubbed in it. Anime always plays in Japanese.",
        choices = Language.entries.map { it.code to it.label },
    ),
    Field(
        name = "SLOTHSTREAM_SUBTITLE_LANGUAGE",
        label = "Subtitle language",
        secret = false,
        hint = "Anime always shows subtitles in this language.",
        choices = listOf("" to "Same as audio") + Language.entries.map { it.code to it.label },
    ),
    Field(
        name = "SLOTHSTREAM_SUBTITLES",
        label = "Subtitles",
        secret = false,
        choices = listOf(
            "" to "Only for signs and other languages",
            "always" to "Always",
        ),
    ),
)
