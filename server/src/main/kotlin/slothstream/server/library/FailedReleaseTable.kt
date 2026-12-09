package slothstream.server.library

import org.jetbrains.exposed.v1.core.Table

/** Releases that cannot play (missing articles, or packed so they cannot stream), by indexer guid, so they rank last and are skipped even after a restart. */
object FailedReleaseTable : Table("failed_release") {
    val guid = varchar("guid", 512)
    val failedAt = long("failed_at")

    override val primaryKey = PrimaryKey(guid)
}
