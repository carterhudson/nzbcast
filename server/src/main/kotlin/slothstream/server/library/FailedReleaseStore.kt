package slothstream.server.library

import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

/** Releases that failed to play, kept so they rank last next time. */
class FailedReleaseStore(private val database: Database) {
    suspend fun all(): Set<String> = database.query {
        FailedReleaseTable
            .selectAll()
            .map { it[FailedReleaseTable.guid] }
            .toSet()
    }

    suspend fun markFailed(guid: String) = database.query {
        FailedReleaseTable.upsert {
            it[FailedReleaseTable.guid] = guid
            it[failedAt] = System.currentTimeMillis()
        }
        Unit
    }
}
