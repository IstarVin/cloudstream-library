package com.istarvin

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.module.kotlin.kotlinModule
import com.istarvin.cloudstream.pluginmanager.PluginManager
import com.istarvin.cloudstream.pluginmanager.PluginManagerConfig
import com.istarvin.routes.pluginRoutes
import com.istarvin.routes.providerRoutes
import com.istarvin.routes.repositoryRoutes
import io.ktor.openapi.*
import io.ktor.serialization.jackson.*
import io.ktor.server.application.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.swagger.*
import io.ktor.server.request.*
import io.ktor.server.routing.*
import io.ktor.server.sse.*
import org.slf4j.event.Level
import kotlin.io.path.Path

lateinit var pluginManager: PluginManager
    private set

fun Application.module() {
    val baseDir = environment.config.propertyOrNull("pluginManager.baseDir")?.getString() ?: "data"
    pluginManager = PluginManager(PluginManagerConfig(Path(baseDir)))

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

    install(SSE)

    routing {
        swaggerUI(path = "openapi") {
            info = OpenApiInfo(title = "CloudStream Plugin Manager API", version = "1.0.0")
        }

        repositoryRoutes()
        pluginRoutes()
        providerRoutes(
            objectMapper = io.ktor.serialization.jackson.JacksonConverter::class.java.let {
                com.fasterxml.jackson.databind.json.JsonMapper.builder()
                    .addModule(kotlinModule())
                    .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                    .configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false)
                    .build()
            }
        )
    }
}
