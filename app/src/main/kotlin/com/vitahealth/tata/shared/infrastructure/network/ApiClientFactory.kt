package com.vitahealth.tata.shared.infrastructure.network

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** Builds foreground and background API clients with the same transport policy. */
object ApiClientFactory {
    private val transport: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .callTimeout(110, TimeUnit.SECONDS)
            .build()
    }

    private val renderReadiness = ConcurrentHashMap<HttpUrl, RenderReadinessInterceptor>()

    private val notPreparing = MutableStateFlow(false)

    /** Exposes whether the public readiness probe is currently waiting for this server. */
    fun serverPreparing(baseUrl: String): StateFlow<Boolean> {
        val url = baseUrl.toHttpUrl()
        return if (url.isHttps && url.host.endsWith(".onrender.com")) {
            renderReadiness.computeIfAbsent(url, ::RenderReadinessInterceptor).isPreparing
        } else notPreparing
    }

    /** Reads credentials for each request so login, refresh and logout affect existing clients. */
    fun create(baseUrl: String, accessToken: () -> String?): Retrofit {
        val url = baseUrl.toHttpUrl()
        val client =
            transport
                .newBuilder()
                .apply {
                    if (url.isHttps && url.host.endsWith(".onrender.com")) {
                        callTimeout(160, TimeUnit.SECONDS)
                        retryOnConnectionFailure(false)
                        followRedirects(false)
                        addNetworkInterceptor { chain ->
                            val response = chain.proceed(chain.request())
                            if (response.code == 503 && response.header("Retry-After") == "0") {
                                // OkHttp can replay a 503 with Retry-After: 0 even with retries off.
                                response.newBuilder().removeHeader("Retry-After").build()
                            } else response
                        }
                        addInterceptor(renderReadiness.computeIfAbsent(url, ::RenderReadinessInterceptor))
                    }
                }
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                    accessToken()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { token -> request.header("Authorization", "Bearer $token") }
                    chain.proceed(request.build())
                }
                .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(JsonResponseBoundaryConverterFactory())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
}
