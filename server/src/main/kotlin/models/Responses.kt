package com.istarvin.models

import com.istarvin.cloudstream.pluginmanager.contracts.AvailablePlugin
import com.istarvin.cloudstream.pluginmanager.contracts.InstalledPlugin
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
    val error: String,
    val detail: String? = null,
    val path: String? = null
)

data class MessageResponse(
    val message: String,
    val detail: String? = null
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

data class PluginLoadAllResponse(
    val message: String,
    val providerCount: Int,
    val providers: List<String>
)

data class RefreshResponse(
    val message: String,
    val repositoryUrl: String? = null,
    val pluginCount: Int
)

fun InstalledPlugin.toDto() = InstalledPluginDto(
    internalName = internalName,
    pluginUrl = pluginUrl,
    repositoryUrl = repositoryUrl,
    filePath = filePath,
    version = version,
    enabled = enabled
)

data class AvailablePluginDto(
    val url: String,
    val status: Int,
    val version: Int,
    val apiVersion: Int,
    val name: String,
    val internalName: String,
    val authors: List<String>,
    val description: String? = null,
    val repositoryUrl: String? = null,
    val tvTypes: List<String>? = null,
    val language: String? = null,
    val iconUrl: String? = null,
    val fileSize: Long? = null,
    val installed: Boolean,
    val loaded: Boolean
)

fun AvailablePlugin.toDto() = AvailablePluginDto(
    url = plugin.url,
    status = plugin.status,
    version = plugin.version,
    apiVersion = plugin.apiVersion,
    name = plugin.name,
    internalName = plugin.internalName,
    authors = plugin.authors,
    description = plugin.description,
    repositoryUrl = plugin.repositoryUrl,
    tvTypes = plugin.tvTypes,
    language = plugin.language,
    iconUrl = plugin.iconUrl,
    fileSize = plugin.fileSize,
    installed = installed,
    loaded = loaded
)
