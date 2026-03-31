package com.lagradost.cloudstream3.syncproviders

/** Stateless synchronization class, used for syncing status about a specific movie/show. */
abstract class SyncAPI : AuthAPI() {
    abstract val syncIdName: SyncIdName
    
    open var requireLibraryRefresh = true

    /** Supported watch types for this sync service */
    open val supportedWatchTypes = emptySet<Any>()

    /** Converts a URL to an ID */
    open fun urlToId(url: String): String? = null

    /** Search for shows */
    @Throws
    open suspend fun search(auth: AuthData?, query: String): List<SyncSearchResult>? = null

    /** Get show information */
    @Throws
    open suspend fun load(auth: AuthData?, id: String): SyncResult? = null

    /** Get the current status of a show for the user */
    @Throws
    open suspend fun status(auth: AuthData?, id: String): AbstractSyncStatus? = null

    /** Update the status of a show for the user */
    @Throws
    open suspend fun updateStatus(auth: AuthData?, id: String, newStatus: AbstractSyncStatus): Boolean = false

    /** Get the user's library/list */
    @Throws
    open suspend fun library(auth: AuthData?): LibraryMetadata? = null

    data class SyncSearchResult(
        val name: String,
        val apiName: String,
        val syncId: String,
        val url: String,
        val posterUrl: String?,
    )

    data class SyncResult(
        val id: String,
        val totalEpisodes: Int? = null,
        val title: String? = null,
        val publicScore: Any? = null,
        val duration: Int? = null,
        val synopsis: String? = null,
        val airStatus: Any? = null,
        val nextAiring: Any? = null,
        val studio: List<String>? = null,
        val genres: List<String>? = null,
        val synonyms: List<String>? = null,
        val trailers: List<String>? = null,
        val isAdult: Boolean? = null,
        val posterUrl: String? = null,
        val backgroundPosterUrl: String? = null,
        val startDate: Long? = null,
        val endDate: Long? = null,
        val recommendations: List<SyncSearchResult>? = null,
        val nextSeason: SyncSearchResult? = null,
        val prevSeason: SyncSearchResult? = null,
        val actors: List<Any>? = null,
    )

    abstract class AbstractSyncStatus {
        abstract var status: Any
        abstract var score: Any?
        abstract var watchedEpisodes: Int?
        abstract var isFavorite: Boolean?
        abstract var maxEpisodes: Int?
    }

    data class SyncStatus(
        override var status: Any,
        override var score: Any?,
        override var watchedEpisodes: Int?,
        override var isFavorite: Boolean? = null,
        override var maxEpisodes: Int? = null,
    ) : AbstractSyncStatus()

    data class LibraryItem(
        val name: String,
        val url: String,
        val syncId: String,
        val episodesCompleted: Int?,
        val episodesTotal: Int?,
        val score: Any?,
        val lastUpdatedUnixMillis: Long?,
        val apiName: String,
        val type: Any?,
        val posterUrl: String?,
        val posterHeaders: Map<String, String>? = null,
        val id: Int? = null,
        val year: Int? = null,
        val quality: Any? = null,
        val plot: String? = null,
        val releaseDate: Any? = null,
    )

    data class LibraryList(
        val name: String,
        val items: List<LibraryItem>
    )

    data class LibraryMetadata(
        val lists: List<LibraryList>,
        val supportedListSorting: Set<Any>
    )
}
