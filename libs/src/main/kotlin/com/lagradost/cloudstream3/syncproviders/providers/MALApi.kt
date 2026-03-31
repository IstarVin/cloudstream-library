package com.lagradost.cloudstream3.syncproviders.providers

import com.lagradost.cloudstream3.syncproviders.SyncAPI
import com.lagradost.cloudstream3.syncproviders.SyncIdName

class MALApi : SyncAPI() {
    override var name = "MyAnimeList"
    override val idPrefix = "mal"
    override val syncIdName = SyncIdName.MyAnimeList
    override val hasOAuth2 = true
}
