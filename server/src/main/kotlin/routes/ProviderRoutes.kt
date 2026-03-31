package com.istarvin.routes

import com.fasterxml.jackson.databind.ObjectMapper
import com.istarvin.cloudstream.pluginmanager.getMainPage
import com.istarvin.models.ErrorResponse
import com.istarvin.models.LoadContentRequest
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
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("query parameter is required"))
                return@get
            }
            val page = call.queryParameters["page"]?.toIntOrNull() ?: 1
            val result = provider.search(query, page)
            if (result != null) {
                call.respond(result)
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("No search results"))
            }
        }

        get("/{name}/main-pages") {
            val provider = findProvider() ?: return@get
            call.respond(provider.mainPage)
        }

        get("/{name}/get-main-page") {
            val provider = findProvider() ?: return@get
            val page = call.queryParameters["page"]?.toIntOrNull() ?: 1
            val name = call.queryParameters["name"] ?: return@get

            val mainPageData = provider.mainPage.firstOrNull { it.name == name }
            if (mainPageData == null) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Main page not found"))
                return@get
            }

            val result = provider.getMainPage(page, mainPageData)
            if (result != null) {
                call.respond(result)
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("No main page results"))
            }
        }

        post("/{name}/load") {
            val provider = findProvider() ?: return@post
            val req = call.receive<LoadContentRequest>()
            if (req.url.isBlank()) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("url is required"))
                return@post
            }
            val result = provider.load(req.url)
            if (result != null) {
                call.respond(result)
            } else {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Failed to load content"))
            }
        }

        sse("/{name}/load-links") {
            val name = call.parameters["name"]
            val provider = name?.let { pluginManager.getProvider(it) }
            if (provider == null) {
                send(ServerSentEvent(data = """{"error":"Provider not found"}""", event = "error"))
                close()
                return@sse
            }

            val data = call.request.queryParameters["data"]
            if (data.isNullOrBlank()) {
                send(ServerSentEvent(data = """{"error":"data query parameter is required"}""", event = "error"))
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
                    val errorMsg = objectMapper.writeValueAsString(mapOf("message" to (e.message ?: "Unknown error")))
                    channel.trySend(SseEvent.Error(errorMsg))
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
        call.respond(HttpStatusCode.BadRequest, ErrorResponse("Provider name is required"))
        return null
    }
    val provider = pluginManager.getProvider(name)
    if (provider == null) {
        call.respond(HttpStatusCode.NotFound, ErrorResponse("Provider '$name' not found"))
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
