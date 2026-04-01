package com.istarvin

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.module.kotlin.kotlinModule
import com.istarvin.cloudstream.pluginmanager.PluginManager
import com.istarvin.cloudstream.pluginmanager.PluginManagerConfig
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
