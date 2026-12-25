package com.pantryflow.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class RequestFailure(
    val status: Int?,
    val code: String?,
    val uncertain: Boolean = false,
) : Exception()

class PantryApi(private val backend: String, private val client: HttpClient = createPantryHttpClient()) : AutoCloseable {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun profile(id: String): Profile = get("/users/${id.segment()}")
    suspend fun createProfile(email: String, name: String): Profile = post("/users", NewProfile(email, name))
    suspend fun homes(profile: Profile): List<Home> = get("/users/${profile.id.segment()}/households")
    suspend fun createHome(profile: Profile, name: String): Home = post("/households", NewHome(profile.id, name))
    suspend fun joinHome(profile: Profile, code: String): Home = post("/households/join", JoinHome(profile.id, code))
    suspend fun products(home: Home): List<Product> = get("${home.path()}/products")
    suspend fun lowStock(home: Home): List<Product> = get("${home.path()}/products/low-stock")
    suspend fun createProduct(home: Home, input: NewProduct): Product = post("${home.path()}/products", input)
    suspend fun batches(home: Home, product: Product): List<Batch> = get(home.batchesPath(product))

    suspend fun addBatch(home: Home, product: Product, quantity: String, details: BatchDetails): Batch =
        post(home.batchesPath(product), NewBatch(quantity, details.storage, details.purchasedOn, details.expiresOn))

    suspend fun adjustBatch(home: Home, batch: Batch, delta: String): Batch =
        response(
            HttpMethod.Patch,
            request(
                HttpMethod.Patch,
                "${home.path()}/batches/${batch.id.segment()}/quantity",
                json.encodeToString(AdjustBatch(delta)),
            ),
        )

    suspend fun items(home: Home): List<ShoppingItem> = get("${home.path()}/shopping-items")

    suspend fun addItem(home: Home, product: Product, quantity: String): ShoppingItem =
        post("${home.path()}/shopping-items", NewShoppingItem(product.id, quantity))

    suspend fun purchase(home: Home, item: ShoppingItem, details: BatchDetails): ShoppingItem =
        post("${home.itemPath(item)}/purchase", details)

    suspend fun item(home: Home, item: ShoppingItem): ShoppingItem = get(home.itemPath(item))

    suspend fun deleteItem(home: Home, item: ShoppingItem) {
        request(HttpMethod.Delete, home.itemPath(item))
    }

    override fun close() = client.close()

    private suspend inline fun <reified T> get(path: String): T =
        response(HttpMethod.Get, request(HttpMethod.Get, path))

    private suspend inline fun <reified T, reified P> post(path: String, payload: P): T =
        response(HttpMethod.Post, request(HttpMethod.Post, path, json.encodeToString(payload)))

    private inline fun <reified T> response(method: HttpMethod, text: String): T = try {
        json.decodeFromString(text)
    } catch (_: SerializationException) {
        throw RequestFailure(null, "UNEXPECTED_RESPONSE", uncertain = method != HttpMethod.Get)
    }

    private suspend fun request(method: HttpMethod, path: String, payload: String? = null): String {
        val (status, body) = try {
            val result = client.request("$backend/api/v1$path") {
                this.method = method
                if (payload != null) {
                    contentType(ContentType.Application.Json)
                    setBody(payload)
                }
            }
            result.status to result.bodyAsText()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            throw RequestFailure(null, "CONNECTION_FAILED", uncertain = method != HttpMethod.Get)
        }
        if (!status.isSuccess()) {
            val errorCode = runCatching { json.decodeFromString<ApiError>(body).code }.getOrNull()
            throw RequestFailure(status.value, errorCode, uncertain = method != HttpMethod.Get && status.value >= 500)
        }
        return body
    }

    private fun Home.path() = "/households/${id.segment()}"
    private fun Home.batchesPath(product: Product) = "${path()}/products/${product.id.segment()}/batches"
    private fun Home.itemPath(item: ShoppingItem) = "${path()}/shopping-items/${item.id.segment()}"
    private fun String.segment() = encodeURLPathPart()
}

private fun createPantryHttpClient(): HttpClient = HttpClient(CIO) {
    followRedirects = false
    install(HttpTimeout) {
        connectTimeoutMillis = 4_000
        requestTimeoutMillis = 10_000
        socketTimeoutMillis = 8_000
    }
}
