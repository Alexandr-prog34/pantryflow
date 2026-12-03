package com.pantryflow

import com.google.protobuf.Empty
import com.pantryflow.adapters.grpc.GrpcHouseholdDirectory
import com.pantryflow.adapters.grpc.closeGracefully
import com.pantryflow.adapters.grpc.directoryChannel
import com.pantryflow.contracts.HouseholdDirectoryGrpc
import com.pantryflow.contracts.HouseholdRef
import com.pantryflow.domain.exception.DependencyUnavailable
import com.pantryflow.domain.exception.NotFound
import io.grpc.Status
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder
import io.grpc.stub.StreamObserver
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class GrpcDirectoryTest {
    @Test
    fun `transient failure retries but a missing household does not`() {
        val retryId = UUID.randomUUID()
        val missingId = UUID.randomUUID()
        val attempts = AtomicInteger()
        val notFoundAttempts = AtomicInteger()
        val server =
            NettyServerBuilder
                .forPort(0)
                .addService(
                    object : HouseholdDirectoryGrpc.HouseholdDirectoryImplBase() {
                        override fun requireHousehold(
                            request: HouseholdRef,
                            observer: StreamObserver<Empty>,
                        ) {
                            when (request.householdId) {
                                retryId.toString() -> {
                                    if (attempts.incrementAndGet() == 1) {
                                        observer.onError(Status.UNAVAILABLE.asRuntimeException())
                                    } else {
                                        observer.onNext(Empty.getDefaultInstance())
                                        observer.onCompleted()
                                    }
                                }
                                missingId.toString() -> {
                                    notFoundAttempts.incrementAndGet()
                                    observer.onError(Status.NOT_FOUND.withDescription("Household not found").asRuntimeException())
                                }
                            }
                        }
                    },
                ).build()
                .start()
        val channel = directoryChannel("localhost:${server.port}")
        try {
            val client = GrpcHouseholdDirectory(channel, 3_000)
            client.requireHousehold(retryId)
            assertEquals(2, attempts.get())
            assertThrows<NotFound> { client.requireHousehold(missingId) }
            assertEquals(1, notFoundAttempts.get())

            val shortDeadline = GrpcHouseholdDirectory(channel, 200)
            assertThrows<DependencyUnavailable> { shortDeadline.requireHousehold(UUID.randomUUID()) }
        } finally {
            channel.closeGracefully()
            server.shutdownNow().awaitTermination(2, TimeUnit.SECONDS)
        }
    }
}
