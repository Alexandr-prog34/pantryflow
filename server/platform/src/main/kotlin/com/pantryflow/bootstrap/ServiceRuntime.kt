package com.pantryflow.bootstrap

import com.pantryflow.adapters.grpc.closeGracefully
import com.pantryflow.adapters.grpc.directoryChannel
import com.pantryflow.adapters.inbound.web.configureHttp
import com.pantryflow.adapters.out.jpa.JpaDatabase
import io.grpc.ManagedChannel
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.log
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import org.slf4j.Logger

fun Application.runService(
    name: String,
    setup: ServiceRuntime.(JpaDatabase) -> Unit,
) {
    val runtime = ServiceRuntime(log)
    try {
        val db =
            runtime.manage(
                JpaDatabase(env("DB_URL"), env("DB_USER"), env("DB_PASSWORD"), name),
            )
        db.migrate()
        configureHttp()
        routing { get("/health") { call.respondText("ok") } }
        runtime.setup(db)
        monitor.subscribe(ApplicationStopped) { runtime.close() }
    } catch (failure: Throwable) {
        runtime.close()
        throw failure
    }
}

fun env(
    name: String,
    default: String? = null,
): String = System.getenv(name) ?: default ?: error("$name is required")

class ServiceRuntime(
    private val log: Logger,
) : AutoCloseable {
    private val resources = ArrayDeque<AutoCloseable>()

    fun <T : AutoCloseable> manage(resource: T): T {
        resources.addFirst(resource)
        return resource
    }

    fun grpcChannel(target: String): ManagedChannel =
        directoryChannel(target).also { channel -> manage(AutoCloseable { channel.closeGracefully() }) }

    override fun close() {
        while (resources.isNotEmpty()) {
            try {
                resources.removeFirst().close()
            } catch (failure: Exception) {
                log.error("Failed to close service resource", failure)
            }
        }
    }
}
