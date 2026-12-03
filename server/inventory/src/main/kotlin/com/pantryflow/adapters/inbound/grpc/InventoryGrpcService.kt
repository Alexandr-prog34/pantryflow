package com.pantryflow.adapters.inbound.grpc

import com.google.protobuf.Empty
import com.pantryflow.adapters.grpc.grpcUuid
import com.pantryflow.adapters.grpc.unary
import com.pantryflow.application.port.out.ProductDirectory
import com.pantryflow.contracts.InventoryDirectoryGrpc
import com.pantryflow.contracts.ProductRef
import io.grpc.stub.StreamObserver

class InventoryGrpcService(
    private val products: ProductDirectory,
) : InventoryDirectoryGrpc.InventoryDirectoryImplBase() {
    override fun requireProduct(
        request: ProductRef,
        observer: StreamObserver<Empty>,
    ) = observer.unary {
        products.requireProduct(request.householdId.grpcUuid(), request.productId.grpcUuid())
        Empty.getDefaultInstance()
    }
}
