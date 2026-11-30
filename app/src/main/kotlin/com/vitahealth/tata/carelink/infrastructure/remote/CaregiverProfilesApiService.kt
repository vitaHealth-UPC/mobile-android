package com.vitahealth.tata.carelink.infrastructure.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Retrofit endpoints for adult registration and caregiver profile selection. */
interface CaregiverProfilesApiService {
    @GET("api/v1/care-links")
    suspend fun list(
        @Query("caregiverId") caregiverId: String
    ): Response<List<ConfirmedLinkResponse>>

    @POST("api/v1/older-adults")
    suspend fun register(@Body request: RegisterAdultRequest): Response<OlderAdultProfileResponse>

    @POST("api/v1/care-links/linking-codes")
    suspend fun code(@Body request: GenerateCodeRequest): Response<CareLinkResponse>

    /** Ends only this caregiver's relationship; answers 204. */
    @DELETE("api/v1/care-links/{careLinkId}")
    suspend fun end(
        @Path("careLinkId") careLinkId: String,
        @Query("caregiverId") caregiverId: String,
    ): Response<Unit>

    @POST("api/v1/care-links/{careLinkId}/access-codes")
    suspend fun adultAccessCode(
        @Path("careLinkId") careLinkId: String,
        @Body request: CaregiverReferenceRequest,
    ): Response<CareLinkCodeResponse>

    @POST("api/v1/care-links/{careLinkId}/caregiver-invitations")
    suspend fun caregiverInvitation(
        @Path("careLinkId") careLinkId: String,
        @Body request: CaregiverReferenceRequest,
    ): Response<CareLinkCodeResponse>

    /** Joins an existing profile; the adult still has to accept before data is shared. */
    @POST("api/v1/care-links/caregiver-joins")
    suspend fun join(@Body request: JoinAsCaregiverRequest): Response<CareLinkResponse>
}

data class CaregiverReferenceRequest(val caregiverId: String)

data class JoinAsCaregiverRequest(val caregiverId: String, val code: String)

data class CareLinkCodeResponse(val careLinkId: String?, val code: String?, val expiresAt: String?)
