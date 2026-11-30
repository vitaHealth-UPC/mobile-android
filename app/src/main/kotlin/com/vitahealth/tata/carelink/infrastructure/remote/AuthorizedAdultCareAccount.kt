package com.vitahealth.tata.carelink.infrastructure.remote

import com.vitahealth.tata.carelink.application.ports.AdultCareAccount
import com.vitahealth.tata.carelink.application.ports.CaregiverRequest
import com.vitahealth.tata.shared.application.session.SessionStore
import com.vitahealth.tata.shared.application.session.StoredSession
import com.vitahealth.tata.shared.common.result.AppResult
import com.vitahealth.tata.shared.infrastructure.network.ApiClientFactory
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

data class CaregiverRequestResponse(
    val careLinkId: String?,
    val caregiverId: String?,
    val caregiverName: String?,
    val requestedAt: String?,
)

data class CaregiverDecisionRequest(val accepted: Boolean)

interface AdultCareAccountApi {
    @GET("api/v1/care-links/caregiver-requests")
    suspend fun requests(): Response<List<CaregiverRequestResponse>>

    @POST("api/v1/care-links/caregiver-requests/{requestId}/decision")
    suspend fun decide(
        @Path("requestId") requestId: String,
        @Body request: CaregiverDecisionRequest,
    ): Response<CareLinkResponse>

    @DELETE("api/v1/care-links/adult-account") suspend fun remove(): Response<Unit>
}

/** Uses only the adult's own verified session; a changed session discards the result. */
class AuthorizedAdultCareAccount(
    private val sessions: SessionStore,
    private val baseUrl: String,
    private val now: () -> Instant = Instant::now,
) : AdultCareAccount {
    override suspend fun caregiverRequests(olderAdultId: String) =
        scoped(olderAdultId) { api ->
            val response = api.requests()
            if (!response.isSuccessful) return@scoped failure(response.code())
            AppResult.Success(
                requireNotNull(response.body()).map {
                    CaregiverRequest(
                        careLinkId = requireNotNull(it.careLinkId).also { id -> require(id.isNotBlank()) },
                        caregiverName = it.caregiverName?.takeIf(String::isNotBlank) ?: "Otro cuidador",
                        requestedAt = it.requestedAt?.let(Instant::parse),
                    )
                }
            )
        }

    override suspend fun decide(olderAdultId: String, careLinkId: String, accepted: Boolean) =
        scoped(olderAdultId) { api ->
            val response = api.decide(careLinkId, CaregiverDecisionRequest(accepted))
            if (response.isSuccessful) AppResult.Success(Unit) else failure(response.code())
        }

    override suspend fun removeAccount(olderAdultId: String) =
        scoped(olderAdultId) { api ->
            val response = api.remove()
            if (response.isSuccessful) AppResult.Success(Unit) else failure(response.code())
        }

    private suspend fun <T> scoped(
        olderAdultId: String,
        call: suspend (AdultCareAccountApi) -> AppResult<T>,
    ): AppResult<T> {
        val captured: StoredSession =
            sessions.session()
                ?: return AppResult.Failure("Sesión requerida.", code = "AUTHENTICATION_REQUIRED")
        if (captured.owner?.subjectId != olderAdultId || captured.owner.role != "OLDER_ADULT")
            return AppResult.Failure("Cuenta no autorizada.", code = "RESOURCE_ACCESS_DENIED")
        if (!captured.expiresAt.isAfter(now()))
            return AppResult.Failure("Sesión expirada.", code = "AUTHENTICATION_REQUIRED")
        return try {
            val api =
                ApiClientFactory.create(baseUrl) { captured.accessToken }
                    .create(AdultCareAccountApi::class.java)
            val result = call(api)
            currentCoroutineContext().ensureActive()
            if (!sessions.isCurrent(captured))
                AppResult.Failure("Sesión cambiada.", code = "SESSION_CHANGED")
            else result
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (io: IOException) {
            AppResult.Failure("Sin conexión.", cause = io, code = "NETWORK_UNAVAILABLE")
        } catch (invalid: RuntimeException) {
            AppResult.Failure("Respuesta no válida.", cause = invalid, code = "INVALID_RESPONSE")
        }
    }

    private fun failure(status: Int) =
        AppResult.Failure(
            "Operación no completada.",
            code =
                when (status) {
                    401 -> "AUTHENTICATION_REQUIRED"
                    403 -> "RESOURCE_ACCESS_DENIED"
                    404 -> "CARE_LINK_NOT_FOUND"
                    409 -> "INVALID_STATE"
                    else -> "REQUEST_FAILED"
                },
        )
}
