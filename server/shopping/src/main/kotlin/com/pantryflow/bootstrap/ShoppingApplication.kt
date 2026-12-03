package com.pantryflow.bootstrap

import com.pantryflow.adapters.grpc.GrpcHouseholdDirectory
import com.pantryflow.adapters.grpc.GrpcProductDirectory
import com.pantryflow.adapters.inbound.web.controller.shoppingRoutes
import com.pantryflow.adapters.out.jpa.repository.JpaShoppingRepository
import com.pantryflow.adapters.out.kafka.JpaOutbox
import com.pantryflow.adapters.out.kafka.KafkaWorkers
import com.pantryflow.adapters.out.kafka.PURCHASE_RESULTS
import com.pantryflow.adapters.out.kafka.PurchaseOutbox
import com.pantryflow.adapters.out.kafka.readPurchaseResult
import com.pantryflow.application.service.ShoppingService
import io.ktor.server.application.Application
import io.ktor.server.routing.route
import io.ktor.server.routing.routing

fun Application.shoppingModule() =
    runService("shopping") { db ->
        val deadline = env("GRPC_DEADLINE_MS", "1500").toLong()
        val households = GrpcHouseholdDirectory(grpcChannel(env("HOUSEHOLD_GRPC_TARGET", "household:9090")), deadline)
        val products = GrpcProductDirectory(grpcChannel(env("INVENTORY_GRPC_TARGET", "inventory:9090")), deadline)
        val outbox = JpaOutbox(db)
        val shopping = ShoppingService(JpaShoppingRepository(db), products, households, PurchaseOutbox(outbox), db)
        routing { route("/api/v1") { shoppingRoutes(shopping) } }
        manage(KafkaWorkers(env("KAFKA_BOOTSTRAP_SERVERS"), "pantryflow-shopping", outbox))
            .start(PURCHASE_RESULTS) { shopping.completePurchase(readPurchaseResult(it)) }
    }
