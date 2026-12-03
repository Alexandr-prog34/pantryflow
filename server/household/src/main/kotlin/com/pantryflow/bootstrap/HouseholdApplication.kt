package com.pantryflow.bootstrap

import com.pantryflow.adapters.grpc.startGrpc
import com.pantryflow.adapters.inbound.grpc.HouseholdGrpcService
import com.pantryflow.adapters.inbound.web.controller.configureDocumentation
import com.pantryflow.adapters.inbound.web.controller.householdRoutes
import com.pantryflow.adapters.inbound.web.controller.userRoutes
import com.pantryflow.adapters.out.jpa.repository.JpaHouseholdRepository
import com.pantryflow.adapters.out.jpa.repository.JpaUserRepository
import com.pantryflow.application.service.HouseholdService
import com.pantryflow.application.service.UserService
import io.ktor.server.application.Application
import io.ktor.server.routing.route
import io.ktor.server.routing.routing

fun Application.householdModule() =
    runService("household") { db ->
        val userRepository = JpaUserRepository(db)
        val households = HouseholdService(JpaHouseholdRepository(db), userRepository, db)
        val users = UserService(userRepository, db)
        manage(startGrpc(env("GRPC_PORT", "9090").toInt(), HouseholdGrpcService(households)))
        configureDocumentation()
        routing {
            route("/api/v1") {
                userRoutes(users)
                householdRoutes(households)
            }
        }
    }
