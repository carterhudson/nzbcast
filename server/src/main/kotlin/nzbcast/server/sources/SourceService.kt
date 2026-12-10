package nzbcast.server.sources

import kotlinx.coroutines.CancellationException
import nzbcast.server.Outcome
import nzbcast.server.catalog.TmdbClient
import nzbcast.server.catalog.TmdbDetail
import nzbcast.server.library.FailedReleaseStore
import nzbcast.shared.PlayTarget
import nzbcast.shared.Source
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.util.concurrent.ConcurrentHashMap

private val SEARCH_CACHE_TTL: Duration = Duration.ofMinutes(10)

class SourceService(
    private val tmdb: TmdbClient,
    private val indexer: NewznabClient,
    private val language: Language,
    private val failedReleases: FailedReleaseStore,
) {
    // Filled by each listing, which every play and the source picker start with, so it need not survive a restart.
    private val itemsById = ConcurrentHashMap<String, NewznabItem>()

    // ponytail: never pruned; one entry per title or episode looked at, small for a household.
    private val searchCache = ConcurrentHashMap<PlayTarget, Pair<Instant, List<NewznabItem>>>()

    suspend fun sources(target: PlayTarget): Outcome<List<Source>> = try {
        val items = cachedSearch(target)
            ?: return Outcome.Unavailable(service = "TMDB", reason = "No IMDb or TVDB id for this title")
        items.forEach { itemsById[it.guid] = it }
        Outcome.Ok(
            rankSources(
                items = items,
                failedIds = failedReleases.all(),
                now = ZonedDateTime.now(),
                language = language,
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

    /**
     * Long-running anime is released by absolute number ("One Piece - 1100", or "S22E1100"), which the indexer's
     * season and episode search misses or finds only a few of. Searches the title and that number, keeping only
     * releases that name it.
     * Specials (season 0) have no absolute number.
     */
    private suspend fun animeByAbsoluteNumber(
        show: TmdbDetail,
        target: PlayTarget.Episode,
    ): List<NewznabItem> {
        if (!show.isAnime || target.season < 1) return emptyList()
        val absolute = show.absoluteEpisode(
            season = target.season,
            episode = target.episode,
        )
        return indexer
            .text("${show.name.orEmpty()} $absolute")
            .filter {
                namesEpisode(
                    title = it.title,
                    season = target.season,
                    episode = target.episode,
                    absolute = absolute,
                )
            }
    }

    /**
     * The indexer's results for [target], reused for [SEARCH_CACHE_TTL]: the TV searches ahead when a title or
     * episode gets focus, so pressing Play skips the indexer. Ranking is redone each time, as failures change it.
     */
    private suspend fun cachedSearch(target: PlayTarget): List<NewznabItem>? {
        searchCache[target]
            ?.takeIf { [searchedAt, _] -> Duration.between(searchedAt, Instant.now()) < SEARCH_CACHE_TTL }
            ?.let { [_, items] -> return items }
        val items = search(target) ?: return null
        searchCache[target] = Instant.now() to items
        return items
    }

    private suspend fun search(target: PlayTarget): List<NewznabItem>? = when (target) {
        is PlayTarget.Movie -> {
            val imdbId = tmdb.movie(target.tmdbId).externalIds?.imdbId
                ?: return null
            indexer.movie(imdbId)
        }
        is PlayTarget.Episode -> {
            val show = tmdb.show(target.tmdbId)
            val tvdbId = show.externalIds?.tvdbId
                ?: return null
            val bySeason = indexer.episode(
                tvdbId = tvdbId,
                season = target.season,
                episode = target.episode,
            )
            (bySeason + animeByAbsoluteNumber(show, target)).distinctBy { it.guid }
        }
    }

    fun item(sourceId: String): NewznabItem? = itemsById[sourceId]

    suspend fun nzb(item: NewznabItem): ByteArray = indexer.nzb(item.link)

    suspend fun markFailed(sourceId: String) = failedReleases.markFailed(sourceId)

    /** Every release known to be dead. */
    suspend fun failedIds(): Set<String> = failedReleases.all()
}

private val RESOLUTION = Regex("""(?i)\b(2160|1080|720|576|480)[pi]\b""")

// Whole-disc releases are folders of VOB or BDMV files, and box sets hold several films; neither is one video.
private val NOT_ONE_VIDEO = Regex("""(?i)\b(DVD[59R]?|ISO|BDMV|COMPLETE[. ]BLU-?RAY|BD(25|50|66)|BoxSet|Box[. ]Set|Trilogy|Collection)\b""")

// Foreign audio in no listed language, or foreign subtitles burned in. Release names often carry a translated title
// too, which no list catches.
private val UNLISTED_FOREIGN = Regex("""(?i)\b(NORDiC|VOSTFR|SUBFRENCH)\b""")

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
 * Drops releases dubbed into a language other than [language] and orders the rest best first: not previously failed,
 * in [language] only, then multi-language, then untagged; preferred resolution; then newest, since older posts are
 * likelier to have lost articles to takedowns.
 */
internal fun rankSources(
    items: List<NewznabItem>,
    failedIds: Set<String>,
    now: ZonedDateTime,
    language: Language,
): List<Source> = items
    .filterNot { NOT_ONE_VIDEO.containsMatchIn(it.title) }
    .filterNot {
        isDubbed(
            title = it.title,
            language = language,
        )
    }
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
            .thenBy {
                languageRank(
                    title = it.releaseName,
                    language = language,
                )
            }
            .thenBy { resolutionRank(it.resolution) }
            .thenBy { it.ageDays ?: Int.MAX_VALUE },
    )

private fun isDubbed(
    title: String,
    language: Language,
): Boolean {
    val foreign = UNLISTED_FOREIGN.containsMatchIn(title) ||
        Language.entries.any { it != language && it.releaseTag.containsMatchIn(title) }

    return foreign && !language.releaseTag.containsMatchIn(title) && !MULTI_LANGUAGE.containsMatchIn(title)
}

/** 0 for a release in [language] only, 1 for multi-language, 2 for an untagged one, likely the original language. */
private fun languageRank(
    title: String,
    language: Language,
) = when {
    MULTI_LANGUAGE.containsMatchIn(title) -> 1
    language.releaseTag.containsMatchIn(title) -> 0
    language == Language.ENGLISH -> 0 // untagged releases are usually English
    else -> 2
}
