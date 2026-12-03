package com.pantryflow.adapters.grpc

import com.pantryflow.application.port.out.HouseholdDirectory
import com.pantryflow.application.port.out.ProductDirectory
import com.pantryflow.contracts.HouseholdDirectoryGrpc
import com.pantryflow.contracts.HouseholdRef
import com.pantryflow.contracts.InventoryDirectoryGrpc
import com.pantryflow.contracts.ProductRef
import io.grpc.Channel
import java.util.UUID
import java.util.concurrent.TimeUnit.MILLISECONDS

class GrpcHouseholdDirectory(
    channel: Channel,
    private val deadlineMs: Long,
) : HouseholdDirectory {
    private val stub = HouseholdDirectoryGrpc.newBlockingStub(channel)

    override fun requireHousehold(householdId: UUID) =
        verifyDirectory("Household") {
            stub
                .withDeadlineAfter(deadlineMs, MILLISECONDS)
                .requireHousehold(HouseholdRef.newBuilder().setHouseholdId(householdId.toString()).build())
        }
}

class GrpcProductDirectory(
    channel: Channel,
    private val deadlineMs: Long,
) : ProductDirectory {
    private val stub = InventoryDirectoryGrpc.newBlockingStub(channel)

    override fun requireProduct(
        householdId: UUID,
        productId: UUID,
    ) = verifyDirectory("Inventory") {
        val request =
            ProductRef
                .newBuilder()
                .setHouseholdId(householdId.toString())
                .setProductId(productId.toString())
                .build()
        stub.withDeadlineAfter(deadlineMs, MILLISECONDS).requireProduct(request)
    }
}
