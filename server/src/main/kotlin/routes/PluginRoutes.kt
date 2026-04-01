package com.istarvin.routes

import com.istarvin.cloudstream.pluginmanager.contracts.InstallResult
import com.istarvin.models.*
import com.istarvin.pluginManager
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.pluginRoutes() {
    route("/api/plugins") {
        get("/available") {
            val repositoryUrl = call.queryParameters["repository"]
            val plugins = if (repositoryUrl != null) {
                pluginManager.listAvailablePlugins(repositoryUrl)
            } else {
                pluginManager.listAvailablePlugins()
            }
            call.respond(plugins)
        }

        get("/installed") {
            call.respond(pluginManager.listInstalledPlugins())
        }

        post("/install") {
            val req = call.receive<InstallPluginRequest>()
            if (req.repositoryUrl.isBlank() || req.internalName.isBlank()) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(
                        error = "Missing required fields",
                        detail = "Both 'repositoryUrl' and 'internalName' must be non-empty strings.",
                        path = "/api/plugins/install"
                    )
                )
                return@post
            }
            when (val result = pluginManager.installPlugin(req.repositoryUrl, req.internalName, req.loadAfterInstall)) {
                is InstallResult.Success -> {
                    val dto = InstalledPluginDto(
                        internalName = result.plugin.internalName,
                        pluginUrl = result.plugin.pluginUrl,
                        repositoryUrl = result.plugin.repositoryUrl,
                        filePath = result.plugin.filePath,
                        version = result.plugin.version,
                        enabled = result.plugin.enabled
                    )
                    val loadedMsg = if (result.loaded) " and loaded into the runtime" else ""
                    call.respond(
                        HttpStatusCode.Created,
                        InstallResultResponse(
                            "success", dto, result.loaded,
                            reason = "Plugin '${result.plugin.internalName}' installed successfully$loadedMsg."
                        )
                    )
                }

                is InstallResult.NotFound -> {
                    call.respond(
                        HttpStatusCode.NotFound, InstallResultResponse(
                            "not_found",
                            reason = "Plugin '${result.internalName}' was not found in repository '${result.repositoryUrl}'. " +
                                    "Verify the plugin name is correct and try refreshing the repository catalog."
                        )
                    )
                }

                is InstallResult.Rejected -> {
                    call.respond(
                        HttpStatusCode.Forbidden, InstallResultResponse(
                            "rejected",
                            reason = "Plugin installation was rejected: ${result.reason}"
                        )
                    )
                }
            }
        }

        delete("/installed") {
            val filePath = call.queryParameters["filePath"]
            if (filePath.isNullOrBlank()) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(
                        error = "Missing required query parameter",
                        detail = "The 'filePath' query parameter is required to identify which plugin to uninstall.",
                        path = "/api/plugins/installed"
                    )
                )
                return@delete
            }
            val removed = pluginManager.uninstallPlugin(filePath)
            if (removed) {
                call.respond(
                    HttpStatusCode.OK,
                    MessageResponse(
                        message = "Plugin uninstalled successfully",
                        detail = "The plugin at '$filePath' has been unloaded and removed from disk."
                    )
                )
            } else {
                call.respond(
                    HttpStatusCode.NotFound,
                    ErrorResponse(
                        error = "Plugin not found",
                        detail = "No installed plugin was found at path '$filePath'. It may have already been uninstalled.",
                        path = "/api/plugins/installed"
                    )
                )
            }
        }

        post("/load-all") {
            pluginManager.loadAllPlugins()
            val providers = pluginManager.listProviders().map { it.name }
            call.respond(
                PluginLoadAllResponse(
                    message = "All installed plugins loaded successfully. ${providers.size} provider(s) are now available.",
                    providerCount = providers.size,
                    providers = providers
                )
            )
        }

        post("/load") {
            val filePath = call.queryParameters["filePath"]
            if (filePath.isNullOrBlank()) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(
                        error = "Missing required query parameter",
                        detail = "The 'filePath' query parameter is required to identify which plugin to load.",
                        path = "/api/plugins/load"
                    )
                )
                return@post
            }
            val loaded = pluginManager.loadPlugin(filePath)
            if (loaded) {
                call.respond(
                    HttpStatusCode.OK,
                    MessageResponse(
                        message = "Plugin loaded successfully",
                        detail = "The plugin at '$filePath' has been loaded and its providers are now available."
                    )
                )
            } else {
                call.respond(
                    HttpStatusCode.UnprocessableEntity,
                    ErrorResponse(
                        error = "Plugin load failed",
                        detail = "The plugin at '$filePath' could not be loaded. The file may be missing, corrupted, or incompatible with the current runtime.",
                        path = "/api/plugins/load"
                    )
                )
            }
        }

        delete("/loaded") {
            val filePath = call.queryParameters["filePath"]
            if (filePath.isNullOrBlank()) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(
                        error = "Missing required query parameter",
                        detail = "The 'filePath' query parameter is required to identify which plugin to unload.",
                        path = "/api/plugins/loaded"
                    )
                )
                return@delete
            }
            pluginManager.unloadPlugin(filePath)
            call.respond(
                HttpStatusCode.OK,
                MessageResponse(
                    message = "Plugin unloaded successfully",
                    detail = "The plugin at '$filePath' has been unloaded. Its providers and extractors are no longer available."
                )
            )
        }
    }
}
