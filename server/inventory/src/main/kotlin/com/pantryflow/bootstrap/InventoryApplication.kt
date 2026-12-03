package com.pantryflow.bootstrap

import com.pantryflow.adapters.grpc.GrpcHouseholdDirectory
import com.pantryflow.adapters.grpc.startGrpc
import com.pantryflow.adapters.inbound.grpc.InventoryGrpcService
import com.pantryflow.adapters.inbound.web.controller.inventoryRoutes
import com.pantryflow.adapters.out.jpa.repository.JpaInventoryRepository
import com.pantryflow.adapters.out.jpa.repository.JpaProcessedPurchases
import com.pantryflow.adapters.out.kafka.JpaOutbox
import com.pantryflow.adapters.out.kafka.KafkaWorkers
import com.pantryflow.adapters.out.kafka.PURCHASE_REQUESTS
import com.pantryflow.adapters.out.kafka.PurchaseOutbox
import com.pantryflow.adapters.out.kafka.readPurchaseRequest
import com.pantryflow.application.service.InventoryPurchaseService
import com.pantryflow.application.service.InventoryService
import io.ktor.server.application.Application
import io.ktor.server.routing.route
import io.ktor.server.routing.routing

fun Application.inventoryModule() =
    runService("inventory") { db ->
        val households =
            GrpcHouseholdDirectory(
                grpcChannel(env("HOUSEHOLD_GRPC_TARGET", "household:9090")),
                env("GRPC_DEADLINE_MS", "1500").toLong(),
            )
        val inventory = InventoryService(JpaInventoryRepository(db), households, db)
        val outbox = JpaOutbox(db)
        val purchases = InventoryPurchaseService(inventory, JpaProcessedPurchases(db), PurchaseOutbox(outbox), db)
        manage(startGrpc(env("GRPC_PORT", "9090").toInt(), InventoryGrpcService(inventory)))
        routing { route("/api/v1") { inventoryRoutes(inventory) } }
        manage(KafkaWorkers(env("KAFKA_BOOTSTRAP_SERVERS"), "pantryflow-inventory", outbox))
            .start(PURCHASE_REQUESTS) { purchases.applyPurchase(readPurchaseRequest(it)) }
    }
