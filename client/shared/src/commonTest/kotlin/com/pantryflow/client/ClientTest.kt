package com.pantryflow.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClientTest {
    private val home = Home("home", "Кухня", "ABCDEFGHJKLM")
    private val open = ShoppingItem("item", "home", "product", "1.5", ShoppingStatus.OPEN)

    @Test
    fun purchaseUsesRestAndReturnsPending() = runTest {
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/api/v1/households/home/shopping-items/item/purchase", request.url.encodedPath)
            assertTrue(request.body.toByteArray().decodeToString().contains("FRIDGE"))
            respond(
                """{"id":"item","householdId":"home","productId":"product","quantity":"1.5","status":"PENDING","purchaseId":"abc"}""",
                HttpStatusCode.Accepted,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        PantryApi("http://server", HttpClient(engine)).use { api ->
            val received = api.purchase(home, open, BatchDetails(Storage.FRIDGE, null, null))
            assertEquals(ShoppingStatus.PENDING, received.status)
            assertEquals("abc", received.purchaseId)
        }
    }

    @Test
    fun ambiguousWriteFailureIsNotRetried() = runTest {
        var requests = 0
        val engine = MockEngine {
            requests++
            respond("""{"code":"DEPENDENCY_UNAVAILABLE","message":"Unavailable"}""", HttpStatusCode.ServiceUnavailable)
        }
        PantryApi("http://server", HttpClient(engine)).use { api ->
            val error = assertFailsWith<RequestFailure> { api.purchase(home, open, BatchDetails(Storage.FRIDGE, null, null)) }
            assertEquals(503, error.status)
            assertTrue(error.uncertain)
            assertEquals(1, requests)
        }
    }

    @Test
    fun pollingFinishesWithServerOutcomeAndHasAnAttemptLimit() = runTest {
        val pending = open.copy(status = ShoppingStatus.PENDING)
        var reads = 0
        val waiting = waitForPurchase(pending, attempts = 3, intervalMs = 1) {
            reads++
            pending
        }
        assertEquals(PurchaseCheck.StillPending, waiting)
        assertEquals(3, reads)
        val finished = waitForPurchase(pending, intervalMs = 1) {
            pending.copy(status = ShoppingStatus.PURCHASED, batchId = "batch")
        }
        assertEquals("batch", assertIs<PurchaseCheck.Finished>(finished).item.batchId)
    }

    @Test
    fun validatesLocalInputTheSameWayOnBothTargets() {
        assertEquals("http://127.0.0.1:8080", Validation.server(" http://127.0.0.1:8080/ "))
        assertNull(Validation.server("http://127.0.0.1:8080/wrong"))
        assertNull(Validation.server("http://user:pass@example.com"))
        assertEquals("1.250", Validation.quantity("1,250"))
        assertEquals("-2", Validation.quantity("-2", signed = true))
        assertNull(Validation.quantity("-+2", signed = true))
        assertNull(Validation.quantity("0", signed = true))
        assertNull(Validation.date("2026-02-29"))
    }
}
