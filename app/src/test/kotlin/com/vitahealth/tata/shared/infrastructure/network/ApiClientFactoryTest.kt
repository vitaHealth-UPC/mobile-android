package com.vitahealth.tata.shared.infrastructure.network

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.MockResponse
import java.util.concurrent.ConcurrentLinkedQueue
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Call
import retrofit2.http.GET

/** Exercises authentication changes against real HTTP requests from an existing API client. */
class ApiClientFactoryTest {
    @Test
    fun capturedSessionClientsReuseTransportWithoutSharingAuthorizationHeaders() {
        MockWebServer().use { server ->
            val first =
                ApiClientFactory.create(server.url("/").toString()) { "account-a" }
                    .create(ProbeApi::class.java)
            val second =
                ApiClientFactory.create(server.url("/").toString()) { "account-b" }
                    .create(ProbeApi::class.java)
            server.enqueue(MockResponse().setBody("{\"status\":\"ok\"}"))
            server.enqueue(MockResponse().setBody("{\"status\":\"ok\"}"))
            first.probe().execute()
            second.probe().execute()
            val a = server.takeRequest()
            val b = server.takeRequest()
            assertEquals("Bearer account-a", a.getHeader("Authorization"))
            assertEquals("Bearer account-b", b.getHeader("Authorization"))
            assertEquals(0, a.sequenceNumber)
            assertEquals(1, b.sequenceNumber)
        }
    }

    @Test
    fun renderReadinessProbesWithoutCredentialsAndReusesWarmState() {
        MockWebServer().use { server ->
            val readiness = RenderReadinessInterceptor(server.url("/"))
            val client = OkHttpClient.Builder().addInterceptor(readiness).build()
            val preparationAtRequest = ConcurrentLinkedQueue<Boolean>()
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    preparationAtRequest.add(readiness.isPreparing.value)
                    return if (request.path == "/actuator/health") {
                        MockResponse().setBody("""{"status":"UP"}""")
                    } else MockResponse().setResponseCode(201)
                }
            }
            assertEquals(false, readiness.isPreparing.value)

            val save = Request.Builder()
                .url(server.url("/api/v1/example"))
                .header("Authorization", "Bearer session")
                .post("{}".toRequestBody())
                .build()

            repeat(2) {
                client.newCall(save).execute().use { assertEquals(201, it.code) }
            }
            val probe = server.takeRequest()
            assertEquals("/actuator/health", probe.path)
            assertEquals("GET", probe.method)
            assertNull(probe.getHeader("Authorization"))
            repeat(2) {
                val write = server.takeRequest()
                assertEquals("/api/v1/example", write.path)
                assertEquals("POST", write.method)
                assertEquals("Bearer session", write.getHeader("Authorization"))
            }
            assertEquals(3, server.requestCount)
            assertEquals(listOf(true, false, false), preparationAtRequest.toList())
            assertEquals(false, readiness.isPreparing.value)
        }
    }

    private interface ProbeApi {
        @GET("probe") fun probe(): Call<Map<String, String>>
    }

    @Test
    fun existingClientUsesCurrentCredentialsAndStopsSendingThemAfterLogout() {
        MockWebServer().use { server ->
            var token: String? = null
            val api =
                ApiClientFactory.create(server.url("/").toString()) { token }
                    .create(ProbeApi::class.java)

            for (currentToken in listOf(null, "first-session", "refreshed-session", null, " ")) {
                token = currentToken
                server.enqueue(MockResponse().setBody("{\"status\":\"ok\"}"))
                val response = api.probe().execute()
                assertEquals("ok", response.body()?.get("status"))
                val authorization = server.takeRequest().getHeader("Authorization")
                if (currentToken.isNullOrBlank()) {
                    assertNull(authorization)
                } else {
                    assertEquals("Bearer $currentToken", authorization)
                }
            }
        }
    }
}
