package com.istarvin.routes

import com.fasterxml.jackson.databind.ObjectMapper
import com.istarvin.cloudstream.pluginmanager.getMainPage
import com.istarvin.models.ErrorResponse
import com.istarvin.models.LoadContentRequest
import com.istarvin.models.MessageResponse
import com.istarvin.models.ProviderInfo
import com.istarvin.services.LinksCacheKey
import com.istarvin.services.LinksCacheStore
import com.istarvin.services.CachedLinksResult
import com.istarvin.services.PluginService
import com.istarvin.support.errorResponse
import com.istarvin.support.requireNonBlankFields
import com.istarvin.support.requirePathParameter
import com.istarvin.support.requireQueryParameter
import com.istarvin.support.respondError
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.utils.ExtractorLink
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.sse.*
import io.ktor.sse.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

sealed class SseEvent {
    data class Link(val json: String) : SseEvent()
    data class Subtitle(val json: String) : SseEvent()
    data class Complete(val success: Boolean) : SseEvent()
    data class Error(val json: String) : SseEvent()
}

fun Route.providerRoutes(
    pluginService: PluginService,
    objectMapper: ObjectMapper,
    linksCacheStore: LinksCacheStore = LinksCacheStore(kotlin.time.Duration.parse("10m"))
) {
    route("/api/providers") {
        get {
            val providers = pluginService.listProviders().map { it.toInfo() }
            call.respond(providers)
        }

        get("/{name}") {
            val provider = findProvider(pluginService) ?: return@get
            call.respond(provider.toInfo())
        }

        get("/{name}/search") {
            val provider = findProvider(pluginService) ?: return@get
            val query = requireQueryParameter(
                name = "query",
                detail = "The 'query' parameter is required to perform a search."
            )
            if (query == null) {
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
            val provider = findProvider(pluginService) ?: return@get
            call.respond(provider.mainPage)
        }

        get("/{name}/get-main-page") {
            val provider = findProvider(pluginService) ?: return@get
            val page = call.queryParameters["page"]?.toIntOrNull() ?: 1
            val name = requireQueryParameter(
                name = "name",
                detail = "The 'name' query parameter is required to identify which main page section to fetch. Use GET /api/providers/${provider.name}/main-pages to see available sections."
            )
            if (name == null) {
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
            val provider = findProvider(pluginService) ?: return@post
            val req = call.receive<LoadContentRequest>()
            if (!requireNonBlankFields("url" to req.url)) {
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
            val provider = name?.let { pluginService.getProvider(it) }
            if (provider == null) {
                val errorPayload = objectMapper.writeValueAsString(
                    call.errorResponse(
                        error = "Provider not found",
                        detail = if (name.isNullOrBlank()) {
                            "Provider name is required in the URL path."
                        } else {
                            "No loaded provider named '$name' was found. Verify the provider name and ensure its plugin is loaded."
                        }
                    )
                )
                send(ServerSentEvent(data = errorPayload, event = "error"))
                close()
                return@sse
            }

            val data = call.request.queryParameters["data"]
            if (data.isNullOrBlank()) {
                val errorPayload = objectMapper.writeValueAsString(
                    call.errorResponse(
                        error = "Missing required query parameter",
                        detail = "The 'data' query parameter is required. It should contain the content data string obtained from a load response."
                    )
                )
                send(ServerSentEvent(data = errorPayload, event = "error"))
                close()
                return@sse
            }

            val isCasting = call.request.queryParameters["isCasting"]?.toBooleanStrictOrNull() ?: false
            val refresh = call.request.queryParameters["refresh"]?.toBooleanStrictOrNull() ?: false

            val cacheKey = LinksCacheKey(name, data, isCasting)

            // Serve from cache if available and not refreshing
            if (!refresh) {
                val cached = linksCacheStore.get(cacheKey)
                if (cached != null) {
                    for (linkJson in cached.links) {
                        send(ServerSentEvent(data = linkJson, event = "link"))
                    }
                    for (subtitleJson in cached.subtitles) {
                        send(ServerSentEvent(data = subtitleJson, event = "subtitle"))
                    }
                    send(ServerSentEvent(data = """{"success":${cached.success}}""", event = "complete"))
                    close()
                    return@sse
                }
            }

            val channel = Channel<SseEvent>(Channel.BUFFERED)

            val job = launch {
                try {
                    val collectedLinks = mutableListOf<String>()
                    val collectedSubtitles = mutableListOf<String>()

                    val success = provider.loadLinks(
                        data = data,
                        isCasting = isCasting,
                        subtitleCallback = { subtitle: SubtitleFile ->
                            val json = objectMapper.writeValueAsString(subtitle)
                            collectedSubtitles.add(json)
                            channel.trySend(SseEvent.Subtitle(json))
                        },
                        callback = { link: ExtractorLink ->
                            val json = objectMapper.writeValueAsString(link)
                            collectedLinks.add(json)
                            channel.trySend(SseEvent.Link(json))
                        }
                    )
                    linksCacheStore.put(cacheKey, CachedLinksResult(collectedLinks, collectedSubtitles, success))
                    channel.trySend(SseEvent.Complete(success))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val errorPayload = objectMapper.writeValueAsString(
                        call.errorResponse(
                            error = "Link extraction failed",
                            detail = e.message ?: "An unknown error occurred while extracting links from provider '${name}'."
                        )
                    )
                    channel.trySend(SseEvent.Error(errorPayload))
                } finally {
                    channel.close()
                }
            }

            try {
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
            } finally {
                job.cancel()
            }
        }
    }
}

private suspend fun RoutingContext.findProvider(pluginService: PluginService): MainAPI? {
    val name = requirePathParameter(
        name = "name",
        detail = "A provider name is required in the URL path (e.g., /api/providers/{name})."
    ) ?: return null

    val provider = pluginService.getProvider(name)
    if (provider == null) {
        call.respondError(
            HttpStatusCode.NotFound,
            error = "Provider not found",
            detail = "No loaded provider named '$name' was found. Make sure the plugin providing it is installed and loaded. Use GET /api/providers to see all available providers."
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
