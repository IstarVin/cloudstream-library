package com.istarvin.support

import com.istarvin.models.ErrorResponse
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.routing.RoutingContext

fun ApplicationCall.errorResponse(error: String, detail: String? = null): ErrorResponse {
    return ErrorResponse(
        error = error,
        detail = detail,
        path = request.path()
    )
}

suspend fun ApplicationCall.respondError(
    status: HttpStatusCode,
    error: String,
    detail: String? = null
) {
    respond(status, errorResponse(error, detail))
}

suspend fun RoutingContext.requireNonBlankFields(vararg fields: Pair<String, String>): Boolean {
    val missingFields = fields.filter { (_, value) -> value.isBlank() }.map { (name, _) -> name }
    if (missingFields.isEmpty()) {
        return true
    }

    val errorTitle = if (missingFields.size == 1) {
        "Missing required field"
    } else {
        "Missing required fields"
    }
    val detail = if (missingFields.size == 1) {
        "The '${missingFields.first()}' field must be a non-empty string."
    } else {
        "The following fields must be non-empty strings: ${missingFields.joinToString(", ") { "'$it'" }}."
    }

    call.respondError(HttpStatusCode.BadRequest, errorTitle, detail)
    return false
}

suspend fun RoutingContext.requireQueryParameter(name: String, detail: String): String? {
    val value = call.queryParameters[name]
    if (!value.isNullOrBlank()) {
        return value
    }

    call.respondError(
        HttpStatusCode.BadRequest,
        error = "Missing required query parameter",
        detail = detail
    )
    return null
}

suspend fun RoutingContext.requirePathParameter(name: String, detail: String): String? {
    val value = call.pathParameters[name]
    if (!value.isNullOrBlank()) {
        return value
    }

    call.respondError(
        HttpStatusCode.BadRequest,
        error = "Missing required path parameter",
        detail = detail
    )
    return null
}