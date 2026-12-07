package slothstream.server.library

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.upsert
import org.jetbrains.exposed.v1.jdbc.batchUpsert
import org.jetbrains.exposed.v1.core.inList
import slothstream.shared.MediaType
import slothstream.shared.PlayTarget
import slothstream.shared.ProgressReport
import slothstream.shared.ResumePoint
import slothstream.shared.SeasonSummary
import slothstream.shared.TitleSummary
import slothstream.shared.WatchedChange
import java.nio.file.Path
import kotlin.io.path.createDirectories

/** Anything past this share of its runtime counts as watched (end credits). */
private const val WATCHED_FRACTION = 0.9

/** The user's own data: My List and watch progress, in one SQLite file. */
class LibraryService(private val database: Database) {
    suspend fun myList(): List<TitleSummary> = query {
        MyListTable.selectAll()
            .orderBy(MyListTable.addedAt, SortOrder.DESC)
            .map { row ->
                TitleSummary(
                    tmdbId = row[MyListTable.tmdbId],
                    type = MediaType.valueOf(row[MyListTable.type]),
                    name = row[MyListTable.name],
                    year = row[MyListTable.year],
                    posterUrl = row[MyListTable.posterUrl],
                )
            }
    }

    suspend fun isInMyList(
        type: MediaType,
        tmdbId: Int,
    ): Boolean = query {
        MyListTable.selectAll()
            .where { (MyListTable.type eq type.name) and (MyListTable.tmdbId eq tmdbId) }
            .empty()
            .not()
    }

    suspend fun addToMyList(title: TitleSummary) = query {
        MyListTable.upsert {
            it[type] = title.type.name
            it[tmdbId] = title.tmdbId
            it[name] = title.name
            it[year] = title.year
            it[posterUrl] = title.posterUrl
            it[addedAt] = System.currentTimeMillis()
        }
        Unit
    }

    suspend fun removeFromMyList(
        type: MediaType,
        tmdbId: Int,
    ) = query {
        MyListTable.deleteWhere { (MyListTable.type eq type.name) and (MyListTable.tmdbId eq tmdbId) }
        Unit
    }

    suspend fun record(report: ProgressReport) = query {
        val (season, episode) = report.target.seasonAndEpisode()
        ProgressTable.upsert {
            it[type] = report.title.type.name
            it[tmdbId] = report.title.tmdbId
            it[ProgressTable.season] = season
            it[ProgressTable.episode] = episode
            it[positionSeconds] = report.positionSeconds
            it[durationSeconds] = report.durationSeconds
            it[watched] = report.durationSeconds > 0 && report.positionSeconds >= report.durationSeconds * WATCHED_FRACTION
            it[updatedAt] = System.currentTimeMillis()
            it[sourceId] = report.sourceId
            it[name] = report.title.name
            it[year] = report.title.year
            it[posterUrl] = report.title.posterUrl
        }
        Unit
    }

    /** Marking watched records a finished play now, so Continue moves past it; unmarking forgets the item. */
    suspend fun setWatched(change: WatchedChange) = query {
        val (season, episode) = change.target.seasonAndEpisode()
        if (!change.watched) {
            ProgressTable.deleteWhere {
                (ProgressTable.type eq change.title.type.name) and
                    (ProgressTable.tmdbId eq change.title.tmdbId) and
                    (ProgressTable.season eq season) and
                    (ProgressTable.episode eq episode)
            }
            return@query
        }
        ProgressTable.upsert {
            it[type] = change.title.type.name
            it[tmdbId] = change.title.tmdbId
            it[ProgressTable.season] = season
            it[ProgressTable.episode] = episode
            it[positionSeconds] = 0.0
            it[durationSeconds] = 0.0
            it[watched] = true
            it[updatedAt] = System.currentTimeMillis()
            it[sourceId] = null
            it[name] = change.title.name
            it[year] = change.title.year
            it[posterUrl] = change.title.posterUrl
        }
    }

    /**
     * Marks every episode of [seasons] watched, or clears them. Marked episodes get increasing timestamps in story
     * order, so the last one reads as the latest and Continue moves past it. Marking also hides the show from
     * Continue watching until it is played again.
     */
    suspend fun setSeasonsWatched(
        title: TitleSummary,
        seasons: List<SeasonSummary>,
        watched: Boolean,
    ) = query {
        val numbers = seasons.map { it.number }
        if (!watched) {
            ProgressTable.deleteWhere {
                (ProgressTable.type eq title.type.name) and
                    (ProgressTable.tmdbId eq title.tmdbId) and
                    (ProgressTable.season inList numbers)
            }
            return@query
        }
        val now = System.currentTimeMillis()
        val episodes = seasons.sortedBy { it.number }.flatMap { season -> (1..season.episodeCount).map { season.number to it } }
        ProgressTable.batchUpsert(episodes.withIndex()) { (index, episode) ->
            this[ProgressTable.type] = title.type.name
            this[ProgressTable.tmdbId] = title.tmdbId
            this[ProgressTable.season] = episode.first
            this[ProgressTable.episode] = episode.second
            this[ProgressTable.positionSeconds] = 0.0
            this[ProgressTable.durationSeconds] = 0.0
            this[ProgressTable.watched] = true
            this[ProgressTable.updatedAt] = now - episodes.size + index
            this[ProgressTable.sourceId] = null
            this[ProgressTable.name] = title.name
            this[ProgressTable.year] = title.year
            this[ProgressTable.posterUrl] = title.posterUrl
        }
        hide(title.type, title.tmdbId, now)
    }

    suspend fun hideFromContinueWatching(
        type: MediaType,
        tmdbId: Int,
    ) = query { hide(type, tmdbId, System.currentTimeMillis()) }

    /** Watched episodes per season number. */
    suspend fun watchedEpisodeCounts(showId: Int): Map<Int, Int> = query {
        titleProgress(MediaType.SHOW, showId)
            .filter { it[ProgressTable.watched] }
            .groupingBy { it[ProgressTable.season] }
            .eachCount()
    }

    private fun hide(
        type: MediaType,
        tmdbId: Int,
        at: Long,
    ) {
        ContinueHiddenTable.upsert {
            it[ContinueHiddenTable.type] = type.name
            it[ContinueHiddenTable.tmdbId] = tmdbId
            it[hiddenAt] = at
        }
    }

    suspend fun isMovieWatched(tmdbId: Int): Boolean = query {
        titleProgress(MediaType.MOVIE, tmdbId).any { it[ProgressTable.watched] }
    }

    /**
     * Titles to pick up again, most recent first: anything stopped part way, plus shows whose last episode was
     * finished (their next episode waits). Titles removed from the row stay out until played again.
     */
    // ponytail: a show finished on its final episode still appears unless marked watched or removed.
    suspend fun continueWatching(): List<TitleSummary> = query {
        val hiddenAt = ContinueHiddenTable.selectAll()
            .associate { (it[ContinueHiddenTable.type] to it[ContinueHiddenTable.tmdbId]) to it[ContinueHiddenTable.hiddenAt] }
        ProgressTable.selectAll()
            .orderBy(ProgressTable.updatedAt, SortOrder.DESC)
            .distinctBy { it[ProgressTable.type] to it[ProgressTable.tmdbId] }
            .filter { !it[ProgressTable.watched] || it[ProgressTable.type] == MediaType.SHOW.name }
            .filter { row ->
                val hidden = hiddenAt[row[ProgressTable.type] to row[ProgressTable.tmdbId]] ?: return@filter true
                row[ProgressTable.updatedAt] > hidden
            }
            .map { row ->
                TitleSummary(
                    tmdbId = row[ProgressTable.tmdbId],
                    type = MediaType.valueOf(row[ProgressTable.type]),
                    name = row[ProgressTable.name],
                    year = row[ProgressTable.year],
                    posterUrl = row[ProgressTable.posterUrl],
                )
            }
    }

    /** Null when the title was never played, a movie was finished, or a show has no episode after the last one. */
    suspend fun resumePoint(
        type: MediaType,
        tmdbId: Int,
        seasons: List<SeasonSummary>,
    ): ResumePoint? {
        val latest = query { titleProgress(type, tmdbId).maxByOrNull { it[ProgressTable.updatedAt] } } ?: return null
        val target = latest.target()
        if (!latest[ProgressTable.watched]) {
            return ResumePoint(
                target = target,
                positionSeconds = latest[ProgressTable.positionSeconds],
                durationSeconds = latest[ProgressTable.durationSeconds],
                sourceId = latest[ProgressTable.sourceId],
            )
        }
        val episode = target as? PlayTarget.Episode ?: return null
        return nextEpisode(episode, seasons)?.let { ResumePoint(it, positionSeconds = 0.0) }
    }

    /** Watched fraction per episode number in one season. */
    suspend fun episodeFractions(
        showId: Int,
        season: Int,
    ): Map<Int, Double> = query {
        titleProgress(MediaType.SHOW, showId)
            .filter { it[ProgressTable.season] == season }
            .associate { row ->
                val duration = row[ProgressTable.durationSeconds]
                row[ProgressTable.episode] to when {
                    row[ProgressTable.watched] -> 1.0
                    duration > 0 -> row[ProgressTable.positionSeconds] / duration
                    else -> 0.0
                }
            }
    }

    private fun titleProgress(
        type: MediaType,
        tmdbId: Int,
    ): List<ResultRow> = ProgressTable.selectAll()
        .where { (ProgressTable.type eq type.name) and (ProgressTable.tmdbId eq tmdbId) }
        .toList()

    suspend fun failedReleases(): Set<String> = query {
        FailedReleaseTable
            .selectAll()
            .map { it[FailedReleaseTable.guid] }
            .toSet()
    }

    suspend fun markReleaseFailed(guid: String) = query {
        FailedReleaseTable.upsert {
            it[FailedReleaseTable.guid] = guid
            it[failedAt] = System.currentTimeMillis()
        }
        Unit
    }

    private suspend fun <T> query(block: () -> T): T = withContext(Dispatchers.IO) { transaction(database) { block() } }

    companion object {
        /** Opens (creating if needed) the library at [file]. */
        fun open(file: Path): LibraryService {
            file.parent.createDirectories()
            val database = Database.connect(
                url = "jdbc:sqlite:$file",
                driver = "org.sqlite.JDBC",
            )
            // Adds tables and columns introduced since the file was created; never drops anything.
            transaction(database) { SchemaUtils.createMissingTablesAndColumns(
                    MyListTable,
                    ProgressTable,
                    ContinueHiddenTable,
                    FailedReleaseTable,
                ) }
            return LibraryService(database)
        }
    }
}

private fun PlayTarget.seasonAndEpisode(): Pair<Int, Int> = when (this) {
    is PlayTarget.Movie -> 0 to 0
    is PlayTarget.Episode -> season to episode
}

private fun ResultRow.target(): PlayTarget = if (this[ProgressTable.type] == MediaType.MOVIE.name) {
    PlayTarget.Movie(this[ProgressTable.tmdbId])
} else {
    PlayTarget.Episode(
        tmdbId = this[ProgressTable.tmdbId],
        season = this[ProgressTable.season],
        episode = this[ProgressTable.episode],
    )
}

/** The episode after [current]: the next in its season, else the first of the next regular season. */
internal fun nextEpisode(
    current: PlayTarget.Episode,
    seasons: List<SeasonSummary>,
): PlayTarget.Episode? {
    val episodeCount = seasons.firstOrNull { it.number == current.season }?.episodeCount ?: 0
    if (current.episode < episodeCount) return current.copy(episode = current.episode + 1)
    val nextSeason = seasons.filter { it.number > current.season && it.episodeCount > 0 }.minByOrNull { it.number }
    return nextSeason?.let { current.copy(season = it.number, episode = 1) }
}
