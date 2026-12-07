package slothstream.server.library

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.nio.file.Path
import kotlin.io.path.createDirectories

/** The user's own data (My List, progress, failed releases) lives in one SQLite file. */
object LibraryDatabase {
    /** Opens (creating if needed) the library at [file]. */
    fun open(file: Path): Database {
        file.parent.createDirectories()
        val database = Database.connect(
            url = "jdbc:sqlite:$file",
            driver = "org.sqlite.JDBC",
        )

        // Adds tables and columns introduced since the file was created; never drops anything.
        transaction(database) {
            SchemaUtils.createMissingTablesAndColumns(
                MyListTable,
                ProgressTable,
                ContinueHiddenTable,
                FailedReleaseTable,
            )
        }
        return database
    }
}

/** Runs [block] in a transaction, off the caller's thread. */
internal suspend fun <T> Database.query(block: () -> T): T = withContext(Dispatchers.IO) {
    transaction(this@query) { block() }
}
