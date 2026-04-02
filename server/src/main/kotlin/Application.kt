package com.istarvin

import com.fasterxml.jackson.databind.ObjectMapper
import com.istarvin.cloudstream.pluginmanager.PluginManager
import com.istarvin.cloudstream.pluginmanager.PluginManagerConfig
import com.istarvin.cloudstream.pluginmanager.contracts.*
import com.istarvin.routes.pluginRoutes
import com.istarvin.routes.providerRoutes
import com.istarvin.routes.repositoryRoutes
import com.istarvin.services.DefaultPluginService
import com.istarvin.services.PluginService
import com.istarvin.support.JsonSupport
import com.istarvin.support.respondError
import io.ktor.http.*
import io.ktor.serialization.jackson.*
import io.ktor.server.application.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.plugins.swagger.*
import io.ktor.server.request.*
import io.ktor.server.routing.*
import com.istarvin.services.LinksCacheStore
import io.ktor.server.sse.*
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.minutes
import org.slf4j.event.Level
import kotlin.io.path.Path


fun Application.module(
    pluginService: PluginService = createPluginService(),
    objectMapper: ObjectMapper = JsonSupport.objectMapper,
    linksCacheStore: LinksCacheStore = LinksCacheStore(10.minutes)
) {
    launch {
        pluginService.refreshCatalogs()
        pluginService.loadAllPlugins()
    }

    install(CallLogging) {
        level = Level.INFO
        filter { call -> call.request.path().startsWith("/") }
    }

    install(CORS) {
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Delete)
        allowMethod(HttpMethod.Patch)
        allowMethod(HttpMethod.Options)
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
        allowCredentials = true
        anyHost() // Allow any host (you can restrict this to specific domains in production)
    }

    install(ContentNegotiation) {
        register(ContentType.Application.Json, JacksonConverter(objectMapper))
    }

    install(StatusPages) {
        exception<PluginManagerException> { call, cause ->
            val (status, error) = when (cause) {
                is UrlResolutionError -> HttpStatusCode.BadRequest to "Invalid URL"
                is NetworkError -> HttpStatusCode.BadGateway to "Network error"
                is ManifestFetchError -> HttpStatusCode.BadGateway to "Failed to fetch repository manifest"
                is PluginIndexFetchError -> HttpStatusCode.BadGateway to "Failed to fetch plugin index"
                is PluginDownloadError -> HttpStatusCode.BadGateway to "Failed to download plugin"
                is SecurityRejectedError -> HttpStatusCode.Forbidden to "Security policy rejected"
                is PluginNotFoundError -> HttpStatusCode.NotFound to "Plugin not found"
                is ManifestReadError -> HttpStatusCode.UnprocessableEntity to "Invalid plugin manifest"
                is PluginLoadError -> HttpStatusCode.UnprocessableEntity to "Plugin load failed"
                is StorageError -> HttpStatusCode.InternalServerError to "Storage error"
                is PluginNotInstalledError -> HttpStatusCode.NotFound to "Plugin not installed"
            }
            call.respondError(status, error, cause.message)
        }
        exception<io.ktor.server.plugins.ContentTransformationException> { call, cause ->
            call.respondError(HttpStatusCode.BadRequest, "Invalid request body", cause.message)
        }
        exception<IllegalArgumentException> { call, cause ->
            call.respondError(HttpStatusCode.BadRequest, "Invalid argument", cause.message)
        }
        exception<Exception> { call, cause ->
            call.application.log.error("Unhandled exception on ${call.request.path()}", cause)
            call.respondError(
                HttpStatusCode.InternalServerError,
                "Internal server error",
                "An unexpected error occurred while processing your request. Please try again later."
            )
        }
    }

    install(SSE)

    routing {
        swaggerUI(path = "openapi", swaggerFile = "openapi/documentation.yaml")

        repositoryRoutes(pluginService)
        pluginRoutes(pluginService)
        providerRoutes(pluginService, objectMapper, linksCacheStore)
    }
}

private fun Application.createPluginService(): PluginService {
    val baseDir = environment.config.propertyOrNull("pluginManager.baseDir")?.getString() ?: "data"
    val pluginManager = PluginManager(PluginManagerConfig(Path(baseDir)))
    return DefaultPluginService(pluginManager)
}
