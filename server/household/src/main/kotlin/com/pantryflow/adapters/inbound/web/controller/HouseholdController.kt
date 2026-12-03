package com.pantryflow.adapters.inbound.web.controller

import com.pantryflow.adapters.inbound.web.dto.CreateHouseholdRequest
import com.pantryflow.adapters.inbound.web.dto.JoinHouseholdRequest
import com.pantryflow.adapters.inbound.web.ioCall
import com.pantryflow.adapters.inbound.web.mapper.toCommand
import com.pantryflow.adapters.inbound.web.mapper.toResponse
import com.pantryflow.adapters.inbound.web.uuid
import com.pantryflow.application.port.inbound.HouseholdUseCase
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.householdRoutes(households: HouseholdUseCase) {
    route("/households") {
        post {
            val command = call.receive<CreateHouseholdRequest>().toCommand()
            call.respond(HttpStatusCode.Created, ioCall { households.create(command) }.toResponse())
        }
        post("/join") {
            val command = call.receive<JoinHouseholdRequest>().toCommand()
            call.respond(ioCall { households.join(command) }.toResponse())
        }
    }
    get("/users/{userId}/households") {
        val result = ioCall { households.listForUser(call.uuid("userId")) }
        call.respond(result.map { it.toResponse() })
    }
}
