package com.pantryflow.adapters.grpc

import com.pantryflow.domain.exception.AppException
import com.pantryflow.domain.exception.Conflict
import com.pantryflow.domain.exception.DependencyFailure
import com.pantryflow.domain.exception.DependencyUnavailable
import com.pantryflow.domain.exception.InvalidInput
import com.pantryflow.domain.exception.NotFound
import io.grpc.BindableService
import io.grpc.ManagedChannel
import io.grpc.Status
import io.grpc.StatusRuntimeException
import io.grpc.netty.shaded.io.grpc.netty.NettyChannelBuilder
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder
import io.grpc.stub.StreamObserver
import org.slf4j.LoggerFactory
import java.util.UUID
import java.util.concurrent.TimeUnit.SECONDS

private val log = LoggerFactory.getLogger("PantryFlow.gRPC")

fun directoryChannel(target: String) =
    NettyChannelBuilder
        .forTarget(target)
        .usePlaintext()
        .defaultServiceConfig(
            mapOf(
                "methodConfig" to
                    listOf(
                        mapOf(
                            "name" to
                                listOf(
                                    mapOf("service" to "pantryflow.v1.HouseholdDirectory", "method" to "RequireHousehold"),
                                    mapOf("service" to "pantryflow.v1.InventoryDirectory", "method" to "RequireProduct"),
                                ),
                            "retryPolicy" to
                                mapOf(
                                    "maxAttempts" to 3.0,
                                    "initialBackoff" to "0.1s",
                                    "maxBackoff" to "0.4s",
                                    "backoffMultiplier" to 2.0,
                                    "retryableStatusCodes" to listOf("UNAVAILABLE"),
                                ),
                        ),
                    ),
            ),
        ).enableRetry()
        .build()

fun ManagedChannel.closeGracefully() {
    shutdown()
    if (!awaitTermination(2, SECONDS)) {
        shutdownNow()
        awaitTermination(1, SECONDS)
    }
}

fun startGrpc(
    port: Int,
    service: BindableService,
): AutoCloseable {
    val server =
        NettyServerBuilder
            .forPort(port)
            .addService(service)
            .build()
            .start()
    return AutoCloseable {
        server.shutdown()
        if (!server.awaitTermination(6, SECONDS)) {
            server.shutdownNow()
            server.awaitTermination(1, SECONDS)
        }
    }
}

fun <T> StreamObserver<T>.unary(block: () -> T) {
    val response =
        try {
            block()
        } catch (failure: Exception) {
            val status =
                when (failure) {
                    is InvalidInput -> Status.INVALID_ARGUMENT
                    is NotFound -> Status.NOT_FOUND
                    is Conflict -> Status.ALREADY_EXISTS
                    is DependencyUnavailable -> Status.UNAVAILABLE
                    else -> Status.INTERNAL
                }
            if (status == Status.INTERNAL) log.error("gRPC handler failed", failure)
            val message = if (status == Status.INTERNAL) "Internal service error" else failure.message
            onError(status.withDescription(message).asRuntimeException())
            return
        }
    onNext(response)
    onCompleted()
}

fun String.grpcUuid(): UUID =
    try {
        UUID.fromString(this)
    } catch (_: IllegalArgumentException) {
        throw InvalidInput("Invalid UUID")
    }

fun verifyDirectory(
    service: String,
    block: () -> Unit,
) {
    try {
        block()
    } catch (failure: StatusRuntimeException) {
        val message = failure.status.description
        val error: AppException =
            when (failure.status.code) {
                Status.Code.NOT_FOUND -> NotFound(message ?: "Resource not found")
                Status.Code.INVALID_ARGUMENT -> InvalidInput(message ?: "Invalid directory request")
                Status.Code.UNAVAILABLE, Status.Code.DEADLINE_EXCEEDED ->
                    DependencyUnavailable("$service is temporarily unavailable")
                else -> DependencyFailure("$service returned an unexpected response")
            }
        if (error is DependencyUnavailable || error is DependencyFailure) {
            log.warn("Directory {} failed with {}", service, failure.status.code)
        }
        throw error
    }
}
