package com.istarvin.routes

import com.istarvin.models.AddRepositoryRequest
import com.istarvin.models.ErrorResponse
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
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("url is required"))
                return@post
            }
            val record = pluginManager.addRepository(req.url, req.name)
            if (record != null) {
                call.respond(HttpStatusCode.Created, record)
            } else {
                call.respond(HttpStatusCode.BadGateway, ErrorResponse("Failed to fetch repository manifest"))
            }
        }

        delete {
            val url = call.queryParameters["url"]
            if (url.isNullOrBlank()) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("url query parameter is required"))
                return@delete
            }
            pluginManager.removeRepository(url)
            call.respond(HttpStatusCode.NoContent)
        }

        post("/refresh") {
            val url = call.queryParameters["url"]
            if (url != null) {
                val entries = pluginManager.refreshCatalog(url)
                call.respond(mapOf("repositoryUrl" to url, "count" to entries.size, "entries" to entries))
            } else {
                val total = pluginManager.refreshCatalogs()
                call.respond(mapOf("totalEntries" to total))
            }
        }
    }
}
