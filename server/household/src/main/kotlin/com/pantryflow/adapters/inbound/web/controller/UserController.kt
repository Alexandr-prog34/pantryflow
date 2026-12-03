package com.pantryflow.adapters.inbound.web.controller

import com.pantryflow.adapters.inbound.web.dto.CreateUserRequest
import com.pantryflow.adapters.inbound.web.ioCall
import com.pantryflow.adapters.inbound.web.mapper.toCommand
import com.pantryflow.adapters.inbound.web.mapper.toResponse
import com.pantryflow.adapters.inbound.web.uuid
import com.pantryflow.application.port.inbound.UserUseCase
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.userRoutes(users: UserUseCase) {
    route("/users") {
        post {
            val command = call.receive<CreateUserRequest>().toCommand()
            call.respond(HttpStatusCode.Created, ioCall { users.create(command) }.toResponse())
        }
        get("/{userId}") {
            call.respond(ioCall { users.get(call.uuid("userId")) }.toResponse())
        }
    }
}
