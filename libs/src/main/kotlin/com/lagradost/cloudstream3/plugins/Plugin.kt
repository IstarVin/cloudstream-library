package com.lagradost.cloudstream3.plugins

import android.content.Context


abstract class Plugin : BasePlugin() {
    var openSettings: ((context: Context) -> Unit)? = null
}
