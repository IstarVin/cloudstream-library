package com.istarvin.cloudstream.pluginmanager.runtime

import com.istarvin.cloudstream.pluginmanager.contracts.PluginRuntimeStore
import com.lagradost.cloudstream3.plugins.BasePlugin

class InMemoryPluginRuntimeStore : InMemoryPathBoundStore<BasePlugin>(), PluginRuntimeStore
