package com.lagradost.cloudstream3.syncproviders.providers

import com.lagradost.cloudstream3.syncproviders.SyncAPI
import com.lagradost.cloudstream3.syncproviders.SyncIdName

class SimklApi : SyncAPI() {
    override var name = "Simkl"
    override val idPrefix = "simkl"
    override val syncIdName = SyncIdName.Simkl
    override val hasOAuth2 = true
    override val hasPin = true
}
