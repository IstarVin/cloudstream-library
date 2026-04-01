package com.istarvin.routes

import com.istarvin.models.AddRepositoryRequest
import com.istarvin.models.ErrorResponse
import com.istarvin.models.MessageResponse
import com.istarvin.models.RefreshResponse
import com.istarvin.pluginManager
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.repositoryRoutes() {
    route("/api/repositories") {
        get {
            call.respond(pluginManager.listRepositories())
        }

        post {
            val req = call.receive<AddRepositoryRequest>()
            if (req.url.isBlank()) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(
                        error = "Missing required field",
                        detail = "The 'url' field must be a non-empty repository URL.",
                        path = "/api/repositories"
                    )
                )
                return@post
            }
            val record = pluginManager.addRepository(req.url, req.name)
            if (record != null) {
                call.respond(HttpStatusCode.Created, record)
            } else {
                call.respond(
                    HttpStatusCode.BadGateway,
                    ErrorResponse(
                        error = "Failed to fetch repository manifest",
                        detail = "Could not retrieve the plugin manifest from '${req.url}'. " +
                                "Verify the URL is correct, the repository is reachable, and it contains a valid manifest file.",
                        path = "/api/repositories"
                    )
                )
            }
        }

        delete {
            val url = call.queryParameters["url"]
            if (url.isNullOrBlank()) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(
                        error = "Missing required query parameter",
                        detail = "The 'url' query parameter is required to identify which repository to remove.",
                        path = "/api/repositories"
                    )
                )
                return@delete
            }
            pluginManager.removeRepository(url)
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
                val entries = pluginManager.refreshCatalog(url)
                call.respond(
                    RefreshResponse(
                        message = "Repository catalog refreshed successfully. Found ${entries.size} plugin(s).",
                        repositoryUrl = url,
                        pluginCount = entries.size
                    )
                )
            } else {
                val total = pluginManager.refreshCatalogs()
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
