package com.istarvin.routes

import com.istarvin.models.AddRepositoryRequest
import com.istarvin.models.MessageResponse
import com.istarvin.models.RefreshResponse
import com.istarvin.services.PluginService
import com.istarvin.support.requireNonBlankFields
import com.istarvin.support.requireQueryParameter
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.repositoryRoutes(pluginService: PluginService) {
    route("/api/repositories") {
        get {
            call.respond(pluginService.listRepositories())
        }

        post {
            val req = call.receive<AddRepositoryRequest>()
            if (!requireNonBlankFields("url" to req.url)) {
                return@post
            }
            val record = pluginService.addRepository(req.url, req.name)
            call.respond(HttpStatusCode.Created, record)
        }

        delete {
            val url = requireQueryParameter(
                name = "url",
                detail = "The 'url' query parameter is required to identify which repository to remove."
            )
            if (url == null) {
                return@delete
            }
            pluginService.removeRepository(url)
            call.respond(
                HttpStatusCode.OK,
                MessageResponse(
                    message = "Repository removed successfully",
                    detail = "Repository '$url' and all its associated plugins have been removed."
                )
            )
        }

        post("/refresh") {
            val url = call.queryParameters["url"]
            if (url != null) {
                val entries = pluginService.refreshCatalog(url)
                call.respond(
                    RefreshResponse(
                        message = "Repository catalog refreshed successfully. Found ${entries.size} plugin(s).",
                        repositoryUrl = url,
                        pluginCount = entries.size
                    )
                )
            } else {
                val total = pluginService.refreshCatalogs()
                call.respond(
                    RefreshResponse(
                        message = "All repository catalogs refreshed successfully. Total: $total plugin(s) across all repositories.",
                        pluginCount = total
                    )
                )
            }
        }
    }
}
