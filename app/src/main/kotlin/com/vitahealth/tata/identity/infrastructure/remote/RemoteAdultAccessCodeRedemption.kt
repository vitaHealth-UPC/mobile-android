package com.vitahealth.tata.identity.infrastructure.remote

import com.vitahealth.tata.identity.application.ports.AdultAccessCodeRedemption
import com.vitahealth.tata.identity.application.ports.AdultAccessGrant
import com.vitahealth.tata.shared.application.session.SessionOwner
import com.vitahealth.tata.shared.application.session.SessionStore
import com.vitahealth.tata.shared.application.session.StoredSession
import com.vitahealth.tata.shared.common.result.AppResult
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

/** Public endpoint: the code itself is the credential. */
fun interface AdultAccessCodeApi {
    @POST("api/v1/care-links/access-code-redemptions")
    suspend fun redeem(@Body request: RedeemAccessCodeRequest): Response<AdultAccessRedemptionResponse>
}

data class RedeemAccessCodeRequest(val code: String)

data class AdultAccessRedemptionResponse(
    val careLinkId: String?,
    val olderAdultId: String?,
    val olderAdultName: String?,
    val pinRegistered: Boolean?,
    val accessToken: String? = null,
    val expiresAt: String? = null,
)

/**
 * Stores the adult's setup session only when the backend returns one (no PIN yet). An adult who
 * already has a PIN signs in with it, so no credential is kept from the code alone.
 */
class RemoteAdultAccessCodeRedemption(
    private val api: AdultAccessCodeApi,
    private val sessions: SessionStore,
) : AdultAccessCodeRedemption {
    override suspend fun redeem(code: String): AppResult<AdultAccessGrant> {
        val normalized = code.trim().uppercase().filter { it.isLetterOrDigit() }
        if (normalized.length != CODE_LENGTH) {
            return AppResult.Failure("Invalid code", code = "INVALID_ACCESS_CODE")
        }
        val formatted = normalized.take(4) + "-" + normalized.drop(4)
        return try {
            val expected = sessions.session()
            val response = api.redeem(RedeemAccessCodeRequest(formatted))
            currentCoroutineContext().ensureActive()
            if (!response.isSuccessful) {
                return AppResult.Failure(
                    "Redemption failed",
                    code =
                        when (response.code()) {
                            400, 404, 409, 410 -> "INVALID_ACCESS_CODE"
                            else -> "REQUEST_FAILED"
                        },
                )
            }
            val body = requireNotNull(response.body())
            val adultId = requireNotNull(body.olderAdultId).also { require(it.isNotBlank()) }
            val name = body.olderAdultName?.takeIf { it.isNotBlank() } ?: "Adulto mayor"
            val pinRegistered = requireNotNull(body.pinRegistered)
            if (!pinRegistered) {
                val token = requireNotNull(body.accessToken).also { require(it.isNotBlank()) }
                val expiry = Instant.parse(requireNotNull(body.expiresAt))
                require(expiry.isAfter(Instant.now()))
                val stored = StoredSession(token, expiry, SessionOwner(adultId, "OLDER_ADULT"))
                if (!sessions.replaceIfCurrent(expected, stored)) {
                    return AppResult.Failure("Session changed", code = "SESSION_CHANGED")
                }
            }
            AppResult.Success(AdultAccessGrant(adultId, name, pinRegistered))
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: IOException) {
            AppResult.Failure("Network unavailable", cause = exception, code = "NETWORK_UNAVAILABLE")
        } catch (exception: RuntimeException) {
            AppResult.Failure("Invalid response", cause = exception, code = "INVALID_RESPONSE")
        }
    }

    private companion object {
        const val CODE_LENGTH = 8
    }
}
