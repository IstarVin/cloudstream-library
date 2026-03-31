package com.istarvin.models

import com.lagradost.cloudstream3.MainPageData
import com.lagradost.cloudstream3.TvType

data class ProviderInfo(
    val name: String,
    val mainUrl: String,
    val lang: String,
    val hasMainPage: Boolean,
    val hasQuickSearch: Boolean,
    val supportedTypes: Set<TvType>,
    val mainPage: List<MainPageData>
)

data class ErrorResponse(
    val error: String
)

data class InstallResultResponse(
    val status: String,
    val plugin: InstalledPluginDto? = null,
    val loaded: Boolean? = null,
    val reason: String? = null
)

data class InstalledPluginDto(
    val internalName: String,
    val pluginUrl: String?,
    val repositoryUrl: String?,
    val filePath: String,
    val version: Int,
    val enabled: Boolean
)
