package com.pantryflow

import com.pantryflow.application.dto.AddBatchCommand
import com.pantryflow.application.dto.AddShoppingItemCommand
import com.pantryflow.application.dto.CreateHouseholdCommand
import com.pantryflow.application.dto.CreateProductCommand
import com.pantryflow.application.dto.CreateUserCommand
import com.pantryflow.application.dto.JoinHouseholdCommand
import com.pantryflow.application.dto.PurchaseCommand
import com.pantryflow.application.event.PurchaseRequestEvent
import com.pantryflow.application.event.PurchaseResultEvent
import com.pantryflow.application.port.out.HouseholdRepository
import com.pantryflow.application.port.out.InventoryRepository
import com.pantryflow.application.port.out.ShoppingRepository
import com.pantryflow.application.port.out.TransactionRunner
import com.pantryflow.application.port.out.UserRepository
import com.pantryflow.application.service.HouseholdService
import com.pantryflow.application.service.InventoryPurchaseService
import com.pantryflow.application.service.InventoryService
import com.pantryflow.application.service.ShoppingService
import com.pantryflow.application.service.UserService
import com.pantryflow.domain.enums.PurchaseFailure
import com.pantryflow.domain.enums.ShoppingStatus
import com.pantryflow.domain.enums.Storage
import com.pantryflow.domain.enums.UnitOfMeasure
import com.pantryflow.domain.exception.Conflict
import com.pantryflow.domain.exception.InvalidInput
import com.pantryflow.domain.exception.NotFound
import com.pantryflow.domain.model.Household
import com.pantryflow.domain.model.Membership
import com.pantryflow.domain.model.Product
import com.pantryflow.domain.model.ProductBatch
import com.pantryflow.domain.model.ShoppingItem
import com.pantryflow.domain.model.User
import com.pantryflow.domain.valueobject.Email
import com.pantryflow.domain.valueobject.InviteCode
import com.pantryflow.domain.valueobject.Quantity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

class BusinessFlowTest {
    private val tx =
        object : TransactionRunner {
            override fun <T> transaction(block: () -> T) = block()
        }
    private val users = TestUsers()
    private val userService = UserService(users, tx)
    private val householdRepository = TestHouseholds()
    private val households = HouseholdService(householdRepository, users, tx)
    private val inventoryRepository = TestInventory()
    private val inventory = InventoryService(inventoryRepository, households, tx)
    private val requests = mutableListOf<PurchaseRequestEvent>()
    private val results = mutableListOf<PurchaseResultEvent>()
    private val processedIds = mutableSetOf<UUID>()
    private val shopping = ShoppingService(TestShopping(), inventory, households, { requests.add(it) }, tx)
    private val inventoryPurchases = InventoryPurchaseService(inventory, { processedIds.add(it) }, { results.add(it) }, tx)

    @Test
    fun `two members share stock and purchase completes once`() {
        val owner = userService.create(CreateUserCommand("owner@example.com", "Owner"))
        val member = userService.create(CreateUserCommand("member@example.com", "Member"))
        val home = households.create(CreateHouseholdCommand(owner.id, "Home"))
        households.join(JoinHouseholdCommand(member.id, home.inviteCode))
        assertEquals(listOf(home), households.listForUser(member.id))

        val milk = inventory.createProduct(CreateProductCommand(home.id, "Milk", "Dairy", UnitOfMeasure.MILLILITER, bd("1000")))
        assertEquals(1, inventory.lowStock(home.id).size)
        val item = shopping.add(AddShoppingItemCommand(home.id, milk.id, bd("1500")))
        val purchase = shopping.purchase(PurchaseCommand(home.id, item.id, Storage.FRIDGE, null, null))

        assertEquals(ShoppingStatus.PENDING, purchase.status)
        assertEquals(purchase, shopping.purchase(PurchaseCommand(home.id, item.id, Storage.FRIDGE, null, null)))
        assertTrue(inventory.listBatches(home.id, milk.id).isEmpty())
        repeat(2) { inventoryPurchases.applyPurchase(requests.single()) }
        repeat(2) { shopping.completePurchase(results.single()) }

        val completed = shopping.get(home.id, item.id)
        assertEquals(ShoppingStatus.PURCHASED, completed.status)
        assertEquals(inventory.listBatches(home.id, milk.id).single().id, completed.batchId)
        assertEquals(bd("1500"), inventory.listProducts(home.id).single().currentQuantity)
        assertTrue(inventory.lowStock(home.id).isEmpty())
        assertThrows(Conflict::class.java) {
            shopping.purchase(PurchaseCommand(home.id, item.id, Storage.FRIDGE, null, null))
        }
        assertEquals(1, inventory.listBatches(home.id, milk.id).size)
    }

    @Test
    fun `invalid references do not create data`() {
        val owner = userService.create(CreateUserCommand("owner@example.com", "Owner"))
        val home = households.create(CreateHouseholdCommand(owner.id, "Home"))
        assertThrows(NotFound::class.java) {
            inventory.createProduct(CreateProductCommand(UUID.randomUUID(), "Milk", null, UnitOfMeasure.PIECE, bd("1")))
        }
        assertThrows(NotFound::class.java) {
            shopping.add(AddShoppingItemCommand(home.id, UUID.randomUUID(), bd("1")))
        }
        assertTrue(inventory.listProducts(home.id).isEmpty())
    }

    @Test
    fun `quantity cannot become negative and expiry cannot precede purchase`() {
        val owner = userService.create(CreateUserCommand("owner@example.com", "Owner"))
        val home = households.create(CreateHouseholdCommand(owner.id, "Home"))
        val eggs = inventory.createProduct(CreateProductCommand(home.id, "Eggs", null, UnitOfMeasure.PIECE, bd("6")))
        val batch = inventory.addBatch(AddBatchCommand(home.id, eggs.id, bd("4"), Storage.FRIDGE, null, null))
        assertThrows(Conflict::class.java) { inventory.adjustBatch(home.id, batch.id, bd("-5")) }
        assertEquals(bd("4"), inventory.listBatches(home.id, eggs.id).single().quantity)
        assertThrows(InvalidInput::class.java) {
            inventory.addBatch(
                AddBatchCommand(
                    home.id,
                    eggs.id,
                    bd("1"),
                    Storage.FRIDGE,
                    LocalDate.parse("2026-10-10"),
                    LocalDate.parse("2026-10-09"),
                ),
            )
        }
    }

    @Test
    fun `a rejected purchase can retry and ignores a late result`() {
        val owner = userService.create(CreateUserCommand("owner@example.com", "Owner"))
        val home = households.create(CreateHouseholdCommand(owner.id, "Home"))
        val milk = inventory.createProduct(CreateProductCommand(home.id, "Milk", null, UnitOfMeasure.PIECE, bd("1")))
        val item = shopping.add(AddShoppingItemCommand(home.id, milk.id, bd("1")))
        val command = PurchaseCommand(home.id, item.id, Storage.FRIDGE, null, null)
        val first = shopping.purchase(command)
        val request = requests.single()

        inventoryPurchases.applyPurchase(request.copy(batch = request.batch.copy(productId = UUID.randomUUID())))
        val rejection = results.single()
        shopping.completePurchase(rejection)
        val failed = shopping.get(home.id, item.id)
        assertEquals(ShoppingStatus.FAILED, failed.status)
        assertEquals(PurchaseFailure.PRODUCT_NOT_FOUND, failed.failure)
        assertTrue(inventory.listBatches(home.id, milk.id).isEmpty())

        val second = shopping.purchase(command)
        assertNotEquals(first.purchaseId, second.purchaseId)
        shopping.completePurchase(rejection)
        assertEquals(ShoppingStatus.PENDING, shopping.get(home.id, item.id).status)
        inventoryPurchases.applyPurchase(requests.last())
        shopping.completePurchase(results.last())
        assertEquals(ShoppingStatus.PURCHASED, shopping.get(home.id, item.id).status)
        assertEquals(1, inventory.listBatches(home.id, milk.id).size)
    }

    private fun bd(value: String) = BigDecimal(value)
}

internal class TestUsers : UserRepository {
    private val users = mutableMapOf<UUID, User>()

    override fun findByEmail(email: Email) = users.values.firstOrNull { it.email == email }

    override fun findById(id: UUID) = users[id]

    override fun save(user: User) {
        users[user.id] = user
    }
}

internal class TestHouseholds : HouseholdRepository {
    private val homes = mutableMapOf<UUID, Household>()
    private val members = mutableMapOf<Pair<UUID, UUID>, Membership>()

    override fun save(household: Household) {
        homes[household.id] = household
    }

    override fun findById(id: UUID) = homes[id]

    override fun findByInviteCode(code: InviteCode) = homes.values.firstOrNull { it.inviteCode == code }

    override fun listForUser(userId: UUID) = homes.values.filter { members.containsKey(it.id to userId) }

    override fun addMember(membership: Membership) = members.putIfAbsent(membership.householdId to membership.userId, membership) == null
}

internal class TestInventory : InventoryRepository {
    private val products = mutableMapOf<UUID, Product>()
    private val batches = mutableMapOf<UUID, ProductBatch>()

    override fun saveProduct(product: Product) {
        products[product.id] = product
    }

    override fun product(
        householdId: UUID,
        productId: UUID,
    ) = products[productId]
        ?.takeIf { it.householdId == householdId }
        ?.withQuantity()

    override fun listProducts(householdId: UUID) =
        products.values
            .filter { it.householdId == householdId }
            .map { it.withQuantity() }

    override fun saveBatch(batch: ProductBatch) {
        batches[batch.id] = batch
    }

    override fun batch(
        householdId: UUID,
        batchId: UUID,
    ) = batches[batchId]
        ?.takeIf { it.householdId == householdId }

    override fun listBatches(
        householdId: UUID,
        productId: UUID,
    ) = batches.values
        .filter { it.householdId == householdId && it.productId == productId }

    override fun adjustBatch(
        householdId: UUID,
        batchId: UUID,
        delta: BigDecimal,
    ): ProductBatch? {
        val old = batch(householdId, batchId) ?: return null
        val newQuantity = old.quantity.value + delta
        if (newQuantity < BigDecimal.ZERO || newQuantity > BigDecimal("999999999.999")) return null
        return old.copy(quantity = Quantity.of(newQuantity)).also { batches[batchId] = it }
    }

    private fun Product.withQuantity() =
        copy(
            currentQuantity =
                Quantity.total(
                    batches.values
                        .filter { it.productId == id }
                        .fold(BigDecimal.ZERO) { total, batch -> total + batch.quantity.value },
                ),
        )
}

internal class TestShopping : ShoppingRepository {
    private val items = mutableMapOf<UUID, ShoppingItem>()

    override fun save(item: ShoppingItem) {
        items[item.id] = item
    }

    override fun list(householdId: UUID) = items.values.filter { it.householdId == householdId }

    override fun item(
        householdId: UUID,
        itemId: UUID,
    ) = items[itemId]?.takeIf { it.householdId == householdId }

    override fun lockItem(
        householdId: UUID,
        itemId: UUID,
    ) = item(householdId, itemId)

    override fun update(item: ShoppingItem) {
        items[item.id] = item
    }

    override fun deleteUnpurchased(
        householdId: UUID,
        itemId: UUID,
    ): Boolean {
        val current = item(householdId, itemId) ?: return false
        if (current.status != ShoppingStatus.OPEN && current.status != ShoppingStatus.FAILED) return false
        return items.remove(itemId) != null
    }
}
