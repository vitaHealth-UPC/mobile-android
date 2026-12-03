package com.vitahealth.tata.shared.infrastructure.network

import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** Warms an idle Render service using only its public health endpoint. */
internal class RenderReadinessInterceptor(baseUrl: HttpUrl) : Interceptor {
    private val healthUrl = baseUrl.resolve("/actuator/health")!!
    private val readinessLock = Any()
    private val probeClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .connectTimeout(20, TimeUnit.SECONDS)
        .build()

    private val preparing = MutableStateFlow(false)
    val isPreparing = preparing.asStateFlow()

    @Volatile private var lastContact: Long? = null

    override fun intercept(chain: Interceptor.Chain): Response {
        synchronized(readinessLock) {
            checkNotCancelled(chain)
            val contact = lastContact
            if (contact == null || System.nanoTime() - contact >= TimeUnit.MINUTES.toNanos(10)) {
                preparing.value = true
                try {
                    awaitBackend(chain)
                    lastContact = System.nanoTime()
                } finally {
                    preparing.value = false
                }
            }
        }
        checkNotCancelled(chain)
        return try {
            chain.proceed(chain.request()).also { response ->
                lastContact = if (response.code < 500) System.nanoTime() else null
            }
        } catch (error: IOException) {
            lastContact = null
            throw error
        }
    }

    private fun awaitBackend(chain: Interceptor.Chain) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(120)
        val request = Request.Builder().url(healthUrl).header("Accept", "application/json").build()
        while (true) {
            checkNotCancelled(chain)
            val remaining = deadline - System.nanoTime()
            if (remaining <= 0) break
            val probe = probeClient.newCall(request)
            probe.timeout().timeout(minOf(remaining, TimeUnit.SECONDS.toNanos(45)), TimeUnit.NANOSECONDS)
            val ready = try {
                probe.execute().use { response ->
                    response.code == 200 && JsonParser.parseString(
                        response.peekBody(16_384).string(),
                    ).let { it.isJsonObject && it.asJsonObject.get("status")?.toString() == "\"UP\"" }
                }
            } catch (_: IOException) {
                false
            } catch (_: JsonParseException) {
                false
            }
            if (ready) return
            if (deadline - System.nanoTime() <= TimeUnit.SECONDS.toNanos(5)) break
            try {
                Thread.sleep(5_000)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                throw InterruptedIOException("Backend preparation was interrupted")
            }
        }
        throw IOException("Backend did not become available")
    }

    private fun checkNotCancelled(chain: Interceptor.Chain) {
        if (chain.call().isCanceled()) throw InterruptedIOException("Request cancelled")
    }
}
