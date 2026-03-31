package com.istarvin.routes

import com.istarvin.cloudstream.pluginmanager.contracts.InstallResult
import com.istarvin.models.ErrorResponse
import com.istarvin.models.InstallPluginRequest
import com.istarvin.models.InstallResultResponse
import com.istarvin.models.InstalledPluginDto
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
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("repositoryUrl and internalName are required"))
                return@post
            }
            val result = pluginManager.installPlugin(req.repositoryUrl, req.internalName, req.loadAfterInstall)
            when (result) {
                is InstallResult.Success -> {
                    val dto = InstalledPluginDto(
                        internalName = result.plugin.internalName,
                        pluginUrl = result.plugin.pluginUrl,
                        repositoryUrl = result.plugin.repositoryUrl,
                        filePath = result.plugin.filePath,
                        version = result.plugin.version,
                        enabled = result.plugin.enabled
                    )
                    call.respond(HttpStatusCode.Created, InstallResultResponse("success", dto, result.loaded))
                }

                is InstallResult.NotFound -> {
                    call.respond(
                        HttpStatusCode.NotFound, InstallResultResponse(
                            "not_found",
                            reason = "Plugin '${result.internalName}' not found in repository '${result.repositoryUrl}'"
                        )
                    )
                }

                is InstallResult.Rejected -> {
                    call.respond(
                        HttpStatusCode.Forbidden, InstallResultResponse("rejected", reason = result.reason)
                    )
                }
            }
        }

        delete("/installed") {
            val filePath = call.queryParameters["filePath"]
            if (filePath.isNullOrBlank()) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("filePath query parameter is required"))
                return@delete
            }
            pluginManager.uninstallPlugin(filePath)
            call.respond(HttpStatusCode.NoContent)
        }

        post("/load-all") {
            pluginManager.loadAllPlugins()
            call.respond(mapOf("status" to "ok", "providers" to pluginManager.listProviders().map { it.name }))
        }

        post("/load") {
            val filePath = call.queryParameters["filePath"]
            if (filePath.isNullOrBlank()) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("filePath query parameter is required"))
                return@post
            }
            pluginManager.loadPlugin(filePath)
            call.respond(HttpStatusCode.OK)
        }

        delete("/loaded") {
            val filePath = call.queryParameters["filePath"]
            if (filePath.isNullOrBlank()) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("filePath query parameter is required"))
                return@delete
            }
            pluginManager.unloadPlugin(filePath)
            call.respond(HttpStatusCode.OK)
        }
    }
}
