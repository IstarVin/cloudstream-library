package com.lagradost.cloudstream3.subtitles

object AbstractSubtitleEntities {
    data class SubtitleSearch(
        val query: String? = null,
        val imdbId: String? = null,
        val epNumber: Int? = null,
        val seasonNumber: Int? = null,
        val year: Int? = null,
        val lang: Any? = null
    )

    data class SubtitleEntity(
        val idPrefix: String,
        val name: String,
        val lang: Any?,
        val data: String,
        val source: String,
        val type: Any?,
        val epNumber: Int? = null,
        val seasonNumber: Int? = null,
        val year: Int? = null,
        val headers: Map<String, String>? = null,
        val isHearingImpaired: Boolean = false
    )
}
