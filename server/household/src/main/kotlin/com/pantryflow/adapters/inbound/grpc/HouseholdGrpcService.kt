package com.pantryflow.adapters.inbound.grpc

import com.google.protobuf.Empty
import com.pantryflow.adapters.grpc.grpcUuid
import com.pantryflow.adapters.grpc.unary
import com.pantryflow.application.port.out.HouseholdDirectory
import com.pantryflow.contracts.HouseholdDirectoryGrpc
import com.pantryflow.contracts.HouseholdRef
import io.grpc.stub.StreamObserver

class HouseholdGrpcService(
    private val households: HouseholdDirectory,
) : HouseholdDirectoryGrpc.HouseholdDirectoryImplBase() {
    override fun requireHousehold(
        request: HouseholdRef,
        observer: StreamObserver<Empty>,
    ) = observer.unary {
        households.requireHousehold(request.householdId.grpcUuid())
        Empty.getDefaultInstance()
    }
}
