package com.istarvin

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.module.kotlin.kotlinModule
import com.istarvin.cloudstream.pluginmanager.PluginManager
import com.istarvin.cloudstream.pluginmanager.PluginManagerConfig
import com.istarvin.cloudstream.pluginmanager.contracts.*
import com.istarvin.models.ErrorResponse
import com.istarvin.routes.pluginRoutes
import com.istarvin.routes.providerRoutes
import com.istarvin.routes.repositoryRoutes
import io.ktor.http.*
import io.ktor.serialization.jackson.*
import io.ktor.server.application.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.plugins.swagger.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.sse.*
import kotlinx.coroutines.launch
import org.slf4j.event.Level
import kotlin.io.path.Path

lateinit var pluginManager: PluginManager
    private set

fun Application.module() {
    val baseDir = environment.config.propertyOrNull("pluginManager.baseDir")?.getString() ?: "data"
    pluginManager = PluginManager(PluginManagerConfig(Path(baseDir)))

    launch {
        pluginManager.refreshCatalogs()
    }

    install(CallLogging) {
        level = Level.INFO
        filter { call -> call.request.path().startsWith("/") }
    }

    install(ContentNegotiation) {
        jackson {
            registerModule(kotlinModule())
            configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false)
        }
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
            call.respond(
                status,
                ErrorResponse(
                    error = error,
                    detail = cause.message,
                    path = call.request.path()
                )
            )
        }
        exception<io.ktor.server.plugins.ContentTransformationException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ErrorResponse(
                    error = "Invalid request body",
                    detail = cause.message,
                    path = call.request.path()
                )
            )
        }
        exception<IllegalArgumentException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ErrorResponse(
                    error = "Invalid argument",
                    detail = cause.message,
                    path = call.request.path()
                )
            )
        }
        exception<Exception> { call, cause ->
            call.application.log.error("Unhandled exception on ${call.request.path()}", cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                ErrorResponse(
                    error = "Internal server error",
                    detail = "An unexpected error occurred while processing your request. Please try again later.",
                    path = call.request.path()
                )
            )
        }
    }

    install(SSE)

    routing {
        swaggerUI(path = "openapi", swaggerFile = "openapi/documentation.yaml")

        repositoryRoutes()
        pluginRoutes()
        providerRoutes(
            objectMapper = JacksonConverter::class.java.let {
                com.fasterxml.jackson.databind.json.JsonMapper.builder().addModule(kotlinModule())
                    .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                    .configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false).build()
            })
    }
}
