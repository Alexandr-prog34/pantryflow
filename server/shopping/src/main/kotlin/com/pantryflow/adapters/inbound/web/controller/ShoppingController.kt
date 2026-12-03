package com.pantryflow.adapters.inbound.web.controller

import com.pantryflow.adapters.inbound.web.dto.CreateShoppingItemRequest
import com.pantryflow.adapters.inbound.web.dto.PurchaseRequest
import com.pantryflow.adapters.inbound.web.ioCall
import com.pantryflow.adapters.inbound.web.mapper.toCommand
import com.pantryflow.adapters.inbound.web.mapper.toResponse
import com.pantryflow.adapters.inbound.web.uuid
import com.pantryflow.application.port.inbound.ShoppingUseCase
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.shoppingRoutes(shopping: ShoppingUseCase) {
    route("/households/{householdId}/shopping-items") {
        get {
            val result = ioCall { shopping.list(call.uuid("householdId")) }
            call.respond(result.map { it.toResponse() })
        }
        post {
            val command = call.receive<CreateShoppingItemRequest>().toCommand(call.uuid("householdId"))
            call.respond(HttpStatusCode.Created, ioCall { shopping.add(command) }.toResponse())
        }
        post("/{itemId}/purchase") {
            val command =
                call
                    .receive<PurchaseRequest>()
                    .toCommand(call.uuid("householdId"), call.uuid("itemId"))
            val item = ioCall { shopping.purchase(command) }
            call.response.header(HttpHeaders.Location, "/api/v1/households/${item.householdId}/shopping-items/${item.id}")
            call.respond(HttpStatusCode.Accepted, item.toResponse())
        }
        get("/{itemId}") {
            call.respond(ioCall { shopping.get(call.uuid("householdId"), call.uuid("itemId")) }.toResponse())
        }
        delete("/{itemId}") {
            ioCall { shopping.delete(call.uuid("householdId"), call.uuid("itemId")) }
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
