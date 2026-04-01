package com.istarvin.routes

import com.istarvin.cloudstream.pluginmanager.contracts.InstallResult
import com.istarvin.models.*
import com.istarvin.services.PluginService
import com.istarvin.support.requireNonBlankFields
import com.istarvin.support.requirePathParameter
import com.istarvin.support.requireQueryParameter
import com.istarvin.support.respondError
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.pluginRoutes(pluginService: PluginService) {
    route("/api/plugins") {
        get("/{internalName}") {
            val internalName = requirePathParameter("internalName", "Internal name is needed")
            val plugin = pluginService.listAvailablePlugins().firstOrNull { it.plugin.internalName == internalName }
            if (plugin == null) {
                call.respondError(
                    HttpStatusCode.NotFound,
                    error = "Plugin not found",
                    detail = "No plugin with internal name '$internalName' was found. Make sure the plugin is installed and loaded."
                )
                return@get
            }
            call.respond(plugin.toDto())
        }

        get("/available") {
            val repositoryUrl = call.queryParameters["repository"]
            val plugins = pluginService.listAvailablePlugins(repositoryUrl)
            call.respond(plugins.map { it.toDto() })
        }

        get("/installed") {
            call.respond(pluginService.listInstalledPlugins())
        }

        get("/loaded") {
            call.respond(pluginService.listLoadedPlugins())
        }

        post("/install") {
            val req = call.receive<InstallPluginRequest>()
            if (!requireNonBlankFields(
                    "repositoryUrl" to req.repositoryUrl,
                    "internalName" to req.internalName
                )
            ) {
                return@post
            }
            when (val result = pluginService.installPlugin(req.repositoryUrl, req.internalName, req.loadAfterInstall)) {
                is InstallResult.Success -> {
                    val dto = result.plugin.toDto()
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

                is InstallResult.Error -> {
                    call.respond(
                        HttpStatusCode.BadGateway,
                        InstallResultResponse("error", reason = result.error.message)
                    )
                }
            }
        }

        delete("/installed") {
            val filePath = requireQueryParameter(
                name = "filePath",
                detail = "The 'filePath' query parameter is required to identify which plugin to uninstall."
            )
            if (filePath == null) {
                return@delete
            }
            val removed = pluginService.uninstallPlugin(filePath)
            if (removed) {
                call.respond(
                    HttpStatusCode.OK,
                    MessageResponse(
                        message = "Plugin uninstalled successfully",
                        detail = "The plugin at '$filePath' has been unloaded and removed from disk."
                    )
                )
            } else {
                call.respondError(
                    HttpStatusCode.NotFound,
                    error = "Plugin not found",
                    detail = "No installed plugin was found at path '$filePath'. It may have already been uninstalled."
                )
            }
        }

        post("/load-all") {
            pluginService.loadAllPlugins()
            val providers = pluginService.listProviders().map { it.name }
            call.respond(
                PluginLoadAllResponse(
                    message = "All installed plugins loaded successfully. ${providers.size} provider(s) are now available.",
                    providerCount = providers.size,
                    providers = providers
                )
            )
        }

        post("/load") {
            val filePath = requireQueryParameter(
                name = "filePath",
                detail = "The 'filePath' query parameter is required to identify which plugin to load."
            )
            if (filePath == null) {
                return@post
            }
            pluginService.loadPlugin(filePath)
            call.respond(
                HttpStatusCode.OK,
                MessageResponse(
                    message = "Plugin loaded successfully",
                    detail = "The plugin at '$filePath' has been loaded and its providers are now available."
                )
            )
        }

        get("/loaded") {
            call.respond(HttpStatusCode.OK, "")
        }

        delete("/loaded") {
            val filePath = requireQueryParameter(
                name = "filePath",
                detail = "The 'filePath' query parameter is required to identify which plugin to unload."
            )
            if (filePath == null) {
                return@delete
            }
            pluginService.unloadPlugin(filePath)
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
