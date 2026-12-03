package com.pantryflow.application.port.inbound

import com.pantryflow.application.dto.AddShoppingItemCommand
import com.pantryflow.application.dto.PurchaseCommand
import com.pantryflow.application.dto.ShoppingItemData
import java.util.UUID

interface ShoppingUseCase {
    fun add(command: AddShoppingItemCommand): ShoppingItemData

    fun list(householdId: UUID): List<ShoppingItemData>

    fun get(
        householdId: UUID,
        itemId: UUID,
    ): ShoppingItemData

    fun purchase(command: PurchaseCommand): ShoppingItemData

    fun delete(
        householdId: UUID,
        itemId: UUID,
    )
}
