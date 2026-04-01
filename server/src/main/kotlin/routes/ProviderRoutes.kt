package com.istarvin.routes

import com.fasterxml.jackson.databind.ObjectMapper
import com.istarvin.cloudstream.pluginmanager.getMainPage
import com.istarvin.models.ErrorResponse
import com.istarvin.models.LoadContentRequest
import com.istarvin.models.MessageResponse
import com.istarvin.models.ProviderInfo
import com.istarvin.pluginManager
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.utils.ExtractorLink
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.sse.*
import io.ktor.sse.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

sealed class SseEvent {
    data class Link(val json: String) : SseEvent()
    data class Subtitle(val json: String) : SseEvent()
    data class Complete(val success: Boolean) : SseEvent()
    data class Error(val json: String) : SseEvent()
}

fun Route.providerRoutes(objectMapper: ObjectMapper) {
    route("/api/providers") {
        get {
            val providers = pluginManager.listProviders().map { it.toInfo() }
            call.respond(providers)
        }

        get("/{name}") {
            val provider = findProvider() ?: return@get
            call.respond(provider.toInfo())
        }

        get("/{name}/search") {
            val provider = findProvider() ?: return@get
            val query = call.queryParameters["query"]
            if (query.isNullOrBlank()) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(
                        error = "Missing required query parameter",
                        detail = "The 'query' parameter is required to perform a search.",
                        path = "/api/providers/${provider.name}/search"
                    )
                )
                return@get
            }
            val page = call.queryParameters["page"]?.toIntOrNull() ?: 1
            val result = provider.search(query, page)
            if (result != null) {
                call.respond(result)
            } else {
                call.respond(
                    HttpStatusCode.OK,
                    MessageResponse(
                        message = "Search completed with no results",
                        detail = "No results found for query '$query' on provider '${provider.name}' (page $page). " +
                                "Try a different search term or check if the provider supports this type of content."
                    )
                )
            }
        }

        get("/{name}/main-pages") {
            val provider = findProvider() ?: return@get
            call.respond(provider.mainPage)
        }

        get("/{name}/get-main-page") {
            val provider = findProvider() ?: return@get
            val page = call.queryParameters["page"]?.toIntOrNull() ?: 1
            val name = call.queryParameters["name"]
            if (name.isNullOrBlank()) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(
                        error = "Missing required query parameter",
                        detail = "The 'name' query parameter is required to identify which main page section to fetch. " +
                                "Use GET /api/providers/${provider.name}/main-pages to see available sections.",
                        path = "/api/providers/${provider.name}/get-main-page"
                    )
                )
                return@get
            }

            val mainPageData = provider.mainPage.firstOrNull { it.name == name }
            if (mainPageData == null) {
                val available = provider.mainPage.map { it.name }
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(
                        error = "Main page section not found",
                        detail = "No main page section named '$name' exists on provider '${provider.name}'. " +
                                "Available sections: ${available.ifEmpty { listOf("(none — this provider has no main page sections)") }.joinToString(", ")}.",
                        path = "/api/providers/${provider.name}/get-main-page"
                    )
                )
                return@get
            }

            val result = provider.getMainPage(page, mainPageData)
            if (result != null) {
                call.respond(result)
            } else {
                call.respond(
                    HttpStatusCode.BadGateway,
                    ErrorResponse(
                        error = "Failed to fetch main page data",
                        detail = "Provider '${provider.name}' returned no data for section '$name' (page $page). " +
                                "The upstream source may be temporarily unavailable.",
                        path = "/api/providers/${provider.name}/get-main-page"
                    )
                )
            }
        }

        post("/{name}/load") {
            val provider = findProvider() ?: return@post
            val req = call.receive<LoadContentRequest>()
            if (req.url.isBlank()) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(
                        error = "Missing required field",
                        detail = "The 'url' field must be a non-empty content URL to load.",
                        path = "/api/providers/${provider.name}/load"
                    )
                )
                return@post
            }
            val result = provider.load(req.url)
            if (result != null) {
                call.respond(result)
            } else {
                call.respond(
                    HttpStatusCode.BadGateway,
                    ErrorResponse(
                        error = "Failed to load content",
                        detail = "Provider '${provider.name}' could not load content from '${req.url}'. " +
                                "The URL may be invalid, the content may have been removed, or the upstream source is unreachable.",
                        path = "/api/providers/${provider.name}/load"
                    )
                )
            }
        }

        sse("/{name}/load-links") {
            val name = call.parameters["name"]
            val provider = name?.let { pluginManager.getProvider(it) }
            if (provider == null) {
                val errorPayload = objectMapper.writeValueAsString(
                    ErrorResponse(
                        error = "Provider not found",
                        detail = if (name.isNullOrBlank()) "Provider name is required in the URL path."
                        else "No loaded provider named '$name' was found. Verify the provider name and ensure its plugin is loaded.",
                        path = "/api/providers/$name/load-links"
                    )
                )
                send(ServerSentEvent(data = errorPayload, event = "error"))
                close()
                return@sse
            }

            val data = call.request.queryParameters["data"]
            if (data.isNullOrBlank()) {
                val errorPayload = objectMapper.writeValueAsString(
                    ErrorResponse(
                        error = "Missing required query parameter",
                        detail = "The 'data' query parameter is required. It should contain the content data string obtained from a load response.",
                        path = "/api/providers/$name/load-links"
                    )
                )
                send(ServerSentEvent(data = errorPayload, event = "error"))
                close()
                return@sse
            }

            val isCasting = call.request.queryParameters["isCasting"]?.toBooleanStrictOrNull() ?: false

            val channel = Channel<SseEvent>(Channel.BUFFERED)

            launch {
                try {
                    val success = provider.loadLinks(
                        data = data,
                        isCasting = isCasting,
                        subtitleCallback = { subtitle: SubtitleFile ->
                            val json = objectMapper.writeValueAsString(subtitle)
                            channel.trySend(SseEvent.Subtitle(json))
                        },
                        callback = { link: ExtractorLink ->
                            val json = objectMapper.writeValueAsString(link)
                            channel.trySend(SseEvent.Link(json))
                        }
                    )
                    channel.trySend(SseEvent.Complete(success))
                } catch (e: Exception) {
                    val errorPayload = objectMapper.writeValueAsString(
                        ErrorResponse(
                            error = "Link extraction failed",
                            detail = e.message ?: "An unknown error occurred while extracting links from provider '${name}'.",
                            path = "/api/providers/$name/load-links"
                        )
                    )
                    channel.trySend(SseEvent.Error(errorPayload))
                } finally {
                    channel.close()
                }
            }

            for (event in channel) {
                when (event) {
                    is SseEvent.Link -> send(ServerSentEvent(data = event.json, event = "link"))
                    is SseEvent.Subtitle -> send(ServerSentEvent(data = event.json, event = "subtitle"))
                    is SseEvent.Complete -> send(
                        ServerSentEvent(
                            data = """{"success":${event.success}}""",
                            event = "complete"
                        )
                    )

                    is SseEvent.Error -> send(ServerSentEvent(data = event.json, event = "error"))
                }
            }
        }
    }
}

private suspend fun RoutingContext.findProvider(): MainAPI? {
    val name = call.pathParameters["name"]
    if (name.isNullOrBlank()) {
        call.respond(
            HttpStatusCode.BadRequest,
            ErrorResponse(
                error = "Missing provider name",
                detail = "A provider name is required in the URL path (e.g., /api/providers/{name}).",
                path = call.request.path()
            )
        )
        return null
    }
    val provider = pluginManager.getProvider(name)
    if (provider == null) {
        call.respond(
            HttpStatusCode.NotFound,
            ErrorResponse(
                error = "Provider not found",
                detail = "No loaded provider named '$name' was found. " +
                        "Make sure the plugin providing it is installed and loaded. " +
                        "Use GET /api/providers to see all available providers.",
                path = call.request.path()
            )
        )
        return null
    }
    return provider
}

private fun MainAPI.toInfo() = ProviderInfo(
    name = name,
    mainUrl = mainUrl,
    lang = lang,
    hasMainPage = hasMainPage,
    hasQuickSearch = hasQuickSearch,
    supportedTypes = supportedTypes,
    mainPage = mainPage
)
