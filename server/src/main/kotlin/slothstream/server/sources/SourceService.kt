package slothstream.server.sources

import kotlinx.coroutines.CancellationException
import slothstream.server.Outcome
import slothstream.server.catalog.TmdbClient
import slothstream.shared.PlayTarget
import slothstream.shared.Source
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.ConcurrentHashMap

class SourceService(
    private val tmdb: TmdbClient,
    private val indexer: NewznabClient,
) {
    // ponytail: in-memory; failed releases and the id -> NZB map reset on restart. Move to SQLite with the watchlist.
    private val itemsById = ConcurrentHashMap<String, NewznabItem>()
    private val failedIds = ConcurrentHashMap.newKeySet<String>()

    suspend fun sources(target: PlayTarget): Outcome<List<Source>> = try {
        val items = when (target) {
            is PlayTarget.Movie -> {
                val imdbId = tmdb.movie(target.tmdbId).externalIds?.imdbId
                    ?: return Outcome.Unavailable(service = "TMDB", reason = "No IMDb id for this movie")
                indexer.movie(imdbId)
            }
            is PlayTarget.Episode -> {
                val tvdbId = tmdb.show(target.tmdbId).externalIds?.tvdbId
                    ?: return Outcome.Unavailable(service = "TMDB", reason = "No TVDB id for this show")
                indexer.episode(
                    tvdbId = tvdbId,
                    season = target.season,
                    episode = target.episode,
                )
            }
        }
        items.forEach { itemsById[it.guid] = it }
        Outcome.Ok(
            rankSources(
                items = items,
                failedIds = failedIds,
                now = ZonedDateTime.now(),
            ),
        )
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        Outcome.Unavailable(
            service = "Indexer",
            reason = exception.message ?: exception::class.simpleName.orEmpty(),
        )
    }

    fun item(sourceId: String): NewznabItem? = itemsById[sourceId]

    fun markFailed(sourceId: String) {
        failedIds += sourceId
    }
}

private val RESOLUTION = Regex("""(?i)\b(2160|1080|720|576|480)[pi]\b""")

// Whole-disc releases are folders of VOB or BDMV files, and box sets hold several films; neither is one video.
private val NOT_ONE_VIDEO = Regex("""(?i)\b(DVD[59R]?|ISO|BDMV|COMPLETE[. ]BLU-?RAY|BD(25|50|66)|BoxSet|Box[. ]Set|Trilogy|Collection)\b""")

// ponytail: English is fixed here; make the language a setting once Settings exists.
// Releases dubbed into one other language. Names often carry a translated title too, which no list catches.
private val OTHER_LANGUAGE = Regex(
    """(?i)\b(FRENCH|TRUEFRENCH|VFF|VFQ|VFI|VF2|VOSTFR|SUBFRENCH|GERMAN|iTALiAN|ITA|SPANiSH|ESP|LATINO|CASTELLANO|""" +
        """POLISH|RUSSIAN|RUS|NORDiC|DUTCH|CZECH|HUNGARIAN|TURKISH|HINDI|PORTUGUESE)\b""",
)
private val ENGLISH = Regex("""(?i)\b(ENG|ENGLISH)\b""")

// Several audio tracks, English usually among them; mpv's alang picks it, but the default track may be another.
private val MULTI_LANGUAGE = Regex("""(?i)\b(MULTi|DUAL)\b""")

/** 1080p first: it streams reliably. Then 4K, then 720p, then unknown. */
private fun resolutionRank(resolution: Int?) = when (resolution) {
    1080 -> 0
    2160 -> 1
    720 -> 2
    else -> 3
}

/**
 * Drops releases dubbed into another language and orders the rest best first: not previously failed, English
 * only before multi-language, preferred resolution, then newest, since older posts are likelier to have lost
 * articles to takedowns.
 */
internal fun rankSources(
    items: List<NewznabItem>,
    failedIds: Set<String>,
    now: ZonedDateTime,
): List<Source> = items
    .filterNot { NOT_ONE_VIDEO.containsMatchIn(it.title) }
    .filterNot { isDubbed(it.title) }
    .distinctBy { it.guid }
    .map { item ->
        Source(
            id = item.guid,
            releaseName = item.title,
            sizeBytes = item.sizeBytes,
            ageDays = item.published?.let { Duration.between(it, now).toDays().toInt() },
            resolution = RESOLUTION.find(item.title)?.groupValues?.get(1)?.toInt(),
            previouslyFailed = item.guid in failedIds,
        )
    }
    .sortedWith(
        compareBy<Source> { it.previouslyFailed }
            .thenBy { MULTI_LANGUAGE.containsMatchIn(it.releaseName) }
            .thenBy { resolutionRank(it.resolution) }
            .thenBy { it.ageDays ?: Int.MAX_VALUE },
    )

private fun isDubbed(title: String) =
    OTHER_LANGUAGE.containsMatchIn(title) && !ENGLISH.containsMatchIn(title) && !MULTI_LANGUAGE.containsMatchIn(title)
