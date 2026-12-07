package slothstream.server.library

import org.jetbrains.exposed.v1.core.Table

/** Releases NzbDAV reported broken, by indexer guid, so they rank last and are skipped even after a restart. */
object FailedReleaseTable : Table("failed_release") {
    val guid = varchar("guid", 512)
    val failedAt = long("failed_at")

    override val primaryKey = PrimaryKey(guid)
}
