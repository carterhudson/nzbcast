package slothstream.server.sources

/** Whether the configured indexer answers searches with this key, for the settings page. */
sealed interface IndexerStatus {
    /** [name] is the indexer's own, from its capabilities (for example "NZBgeek"). */
    data class Working(val name: String) : IndexerStatus

    data class Failed(val reason: String) : IndexerStatus
}
