package com.vitahealth.tata.carelink.infrastructure.remote

import com.google.gson.stream.MalformedJsonException
import com.vitahealth.tata.carelink.application.inputs.NewAdultProfile
import com.vitahealth.tata.carelink.application.ports.CaregiverProfilesRepository
import com.vitahealth.tata.carelink.application.readmodels.CareLinkCode
import com.vitahealth.tata.carelink.application.readmodels.LinkedAdult
import com.vitahealth.tata.carelink.application.readmodels.ProfileLinkingCode
import com.vitahealth.tata.shared.common.result.AppResult
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.CancellationException
import retrofit2.Response

/** Maps caregiver profile endpoints into validated application contracts. */
class RemoteCaregiverProfilesRepository(private val api: CaregiverProfilesApiService) :
    CaregiverProfilesRepository {
    override suspend fun list(caregiverId: String): AppResult<List<LinkedAdult>> = request {
        val response = api.list(caregiverId)
        if (!response.isSuccessful) return@request failure(response)
        val body = requireNotNull(response.body())
        val adults = body.map { link ->
            require(link.id.isNotBlank())
            linkedAdult(link.olderAdultId, link.olderAdultName).copy(
                confirmedAt = link.confirmedAt?.let(Instant::parse),
                careLinkId = link.id,
                adultSignedIn = link.adultSignedIn,
            )
        }
        require(adults.map { it.id }.distinct().size == adults.size)
        AppResult.Success(adults)
    }

    override suspend fun register(
        caregiverId: String,
        profile: NewAdultProfile,
    ): AppResult<LinkedAdult> = request {
        val response =
            api.register(
                RegisterAdultRequest(
                    caregiverId = caregiverId,
                    fullName = profile.name.trim(),
                    birthDate = profile.birthDate.toString(),
                    emergencyContactName = profile.contactName.trim().ifBlank { null },
                    emergencyContactRelationship = profile.relationship.trim().ifBlank { null },
                    emergencyContactPhone = profile.phone.trim().ifBlank { null },
                )
            )
        if (!response.isSuccessful) return@request failure(response)
        val body = requireNotNull(response.body())
        require(body.registeredByCaregiverId == caregiverId)
        AppResult.Success(linkedAdult(body.id, body.fullName))
    }

    override suspend fun linkingCode(
        caregiverId: String,
        adult: LinkedAdult,
    ): AppResult<ProfileLinkingCode> = request {
        val response = api.code(GenerateCodeRequest(caregiverId, adult.id))
        if (!response.isSuccessful) return@request failure(response)
        val body = requireNotNull(response.body())
        require(body.caregiverId == caregiverId && body.olderAdultId == adult.id)
        require(body.id.isNotBlank() && body.status == "PENDING")
        require(body.codeUsedAt == null && body.confirmedAt == null)
        require(body.consentGranted != true && body.consentRecordedAt == null)
        val code = requireNotNull(body.linkingCode)
        val expiration = requireNotNull(body.codeExpiresAt)
        require(code.isNotBlank())
        require(Instant.parse(expiration).isAfter(Instant.now()))
        AppResult.Success(ProfileLinkingCode(adult.id, adult.name, code, expiration))
    }

    override suspend fun endLink(caregiverId: String, adult: LinkedAdult): AppResult<Unit> =
        request {
            val careLinkId = adult.careLinkId ?: return@request missingLink()
            val response = api.end(careLinkId, caregiverId)
            if (response.isSuccessful) AppResult.Success(Unit) else failure(response)
        }

    override suspend fun adultAccessCode(
        caregiverId: String,
        adult: LinkedAdult,
    ): AppResult<CareLinkCode> = request {
        val careLinkId = adult.careLinkId ?: return@request missingLink()
        code(careLinkId, api.adultAccessCode(careLinkId, CaregiverReferenceRequest(caregiverId)))
    }

    override suspend fun caregiverInvitation(
        caregiverId: String,
        adult: LinkedAdult,
    ): AppResult<CareLinkCode> = request {
        val careLinkId = adult.careLinkId ?: return@request missingLink()
        code(
            careLinkId,
            api.caregiverInvitation(careLinkId, CaregiverReferenceRequest(caregiverId)),
        )
    }

    override suspend fun joinAsCaregiver(caregiverId: String, code: String): AppResult<Unit> =
        request {
            val normalized = code.trim().uppercase()
            if (normalized.isBlank()) {
                return@request AppResult.Failure("Code required", code = "VALIDATION_ERROR")
            }
            val response = api.join(JoinAsCaregiverRequest(caregiverId, normalized))
            if (!response.isSuccessful) return@request failure(response)
            val body = requireNotNull(response.body())
            require(body.caregiverId == caregiverId)
            AppResult.Success(Unit)
        }

    private fun code(
        careLinkId: String,
        response: Response<CareLinkCodeResponse>,
    ): AppResult<CareLinkCode> {
        if (!response.isSuccessful) return failure(response)
        val body = requireNotNull(response.body())
        require(body.careLinkId == careLinkId)
        val code = requireNotNull(body.code).also { require(it.isNotBlank()) }
        val expiresAt = Instant.parse(requireNotNull(body.expiresAt))
        require(expiresAt.isAfter(Instant.now()))
        return AppResult.Success(CareLinkCode(careLinkId, code, expiresAt))
    }

    private fun missingLink() =
        AppResult.Failure("Care link not identified", code = "CARE_RELATIONSHIP_REQUIRED")

    private fun linkedAdult(id: String, name: String): LinkedAdult {
        require(id.isNotBlank() && name.isNotBlank())
        return LinkedAdult(id, name)
    }

    private fun failure(response: Response<*>) =
        AppResult.Failure(
            message = "Profile request failed",
            code =
                when (response.code()) {
                    401 -> "AUTHENTICATION_REQUIRED"
                    403 -> "RESOURCE_ACCESS_DENIED"
                    400 -> "VALIDATION_ERROR"
                    404 -> "CODE_NOT_FOUND"
                    409 -> "CONFLICT"
                    else -> "REQUEST_FAILED"
                },
        )

    private suspend fun <T> request(call: suspend () -> AppResult<T>): AppResult<T> =
        try {
            call()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: MalformedJsonException) {
            AppResult.Failure("Invalid response", cause = exception, code = "INVALID_RESPONSE")
        } catch (exception: IOException) {
            AppResult.Failure(
                "Network unavailable",
                cause = exception,
                code = "NETWORK_UNAVAILABLE",
            )
        } catch (exception: RuntimeException) {
            AppResult.Failure("Invalid response", cause = exception, code = "INVALID_RESPONSE")
        }
}
