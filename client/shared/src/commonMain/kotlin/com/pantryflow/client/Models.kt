package com.pantryflow.client

import kotlinx.serialization.Serializable

@Serializable
data class Profile(val id: String, val email: String, val displayName: String)

@Serializable
data class Home(val id: String, val name: String, val inviteCode: String)

@Serializable
enum class Measure(val label: String) {
    PIECE("шт."), GRAM("г"), MILLILITER("мл"),
}

@Serializable
enum class Storage(val label: String) {
    FRIDGE("Холодильник"), FREEZER("Морозилка"), CABINET("Шкаф"), PANTRY("Кладовая"),
}

@Serializable
data class Product(
    val id: String,
    val householdId: String,
    val name: String,
    val category: String? = null,
    val unit: Measure,
    val minimumQuantity: String,
    val currentQuantity: String,
)

@Serializable
data class Batch(
    val id: String,
    val householdId: String,
    val productId: String,
    val quantity: String,
    val storage: Storage,
    val purchasedOn: String? = null,
    val expiresOn: String? = null,
)

@Serializable
enum class ShoppingStatus(val label: String) {
    OPEN("К покупке"), PENDING("В обработке"), PURCHASED("Куплено"), FAILED("Не завершено"),
}

@Serializable
data class ShoppingItem(
    val id: String,
    val householdId: String,
    val productId: String,
    val quantity: String,
    val status: ShoppingStatus,
    val purchaseId: String? = null,
    val batchId: String? = null,
    val failure: String? = null,
)

@Serializable
internal data class ApiError(val code: String, val message: String)

@Serializable
internal data class NewProfile(val email: String, val displayName: String)

@Serializable
internal data class NewHome(val ownerId: String, val name: String)

@Serializable
internal data class JoinHome(val userId: String, val inviteCode: String)

@Serializable
data class NewProduct(val name: String, val unit: Measure, val category: String?, val minimumQuantity: String)

@Serializable
data class BatchDetails(val storage: Storage, val purchasedOn: String?, val expiresOn: String?)

@Serializable
internal data class NewBatch(val quantity: String, val storage: Storage, val purchasedOn: String?, val expiresOn: String?)

@Serializable
internal data class AdjustBatch(val delta: String)

@Serializable
internal data class NewShoppingItem(val productId: String, val quantity: String)
