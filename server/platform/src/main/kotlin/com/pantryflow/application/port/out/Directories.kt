package com.pantryflow.application.port.out

import java.util.UUID

fun interface HouseholdDirectory {
    fun requireHousehold(householdId: UUID)
}

fun interface ProductDirectory {
    fun requireProduct(
        householdId: UUID,
        productId: UUID,
    )
}
