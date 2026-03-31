package com.lagradost.cloudstream3.syncproviders.providers

import com.lagradost.cloudstream3.syncproviders.SyncAPI
import com.lagradost.cloudstream3.syncproviders.SyncIdName

class AniListApi : SyncAPI() {
    override var name = "AniList"
    override val idPrefix = "anilist"
    override val syncIdName = SyncIdName.Anilist
    override val hasOAuth2 = true
}
