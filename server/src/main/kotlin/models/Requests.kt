package com.istarvin.models

data class AddRepositoryRequest(
    val url: String,
    val name: String? = null
)

data class InstallPluginRequest(
    val repositoryUrl: String,
    val internalName: String,
    val loadAfterInstall: Boolean = true
)

data class LoadContentRequest(
    val url: String
)
