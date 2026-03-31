package com.lagradost.cloudstream3.syncproviders

import com.lagradost.cloudstream3.subtitles.AbstractSubtitleEntities.SubtitleEntity
import com.lagradost.cloudstream3.subtitles.AbstractSubtitleEntities.SubtitleSearch
import com.lagradost.cloudstream3.subtitles.SubtitleResource

/** Stateless safe abstraction of SubtitleAPI */
class SubtitleRepo(override val api: SubtitleAPI) : AuthRepo(api) {
    companion object {
        data class SavedSearchResponse(
            val unixTime: Long,
            val response: List<SubtitleEntity>,
            val query: SubtitleSearch
        )

        data class SavedResourceResponse(
            val unixTime: Long,
            val response: SubtitleResource,
            val query: SubtitleEntity
        )
    }

    suspend fun search(query: SubtitleSearch): Result<List<SubtitleEntity>?> = runCatching {
        api.search(freshAuth(), query)
    }

    suspend fun load(subtitle: SubtitleEntity): Result<String?> = runCatching {
        api.load(freshAuth(), subtitle)
    }

    suspend fun resource(subtitle: SubtitleEntity): Result<SubtitleResource> = runCatching {
        api.resource(freshAuth(), subtitle)
    }
}
