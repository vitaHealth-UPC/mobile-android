package com.vitahealth.tata.identity.infrastructure.remote

import com.vitahealth.tata.shared.application.session.SessionOwner
import com.vitahealth.tata.shared.application.session.SessionStore
import com.vitahealth.tata.shared.application.session.StoredSession
import com.vitahealth.tata.shared.common.result.AppResult
import java.time.Instant
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class AdultAccessCodeRedemptionTest {
    private class MemorySessions : SessionStore {
        var stored: StoredSession? = null

        override fun save(accessToken: String, expiresAt: String) {
            stored = StoredSession(accessToken, Instant.parse(expiresAt), null)
        }

        override fun save(accessToken: String, expiresAt: String, owner: SessionOwner) {
            stored = StoredSession(accessToken, Instant.parse(expiresAt), owner)
        }

        override fun session() = stored

        override fun accessToken() = stored?.accessToken

        override fun clear() {
            stored = null
        }
    }

    private val later = Instant.now().plusSeconds(3600).toString()

    @Test
    fun anAdultWithoutPinKeepsTheSetupSessionToCreateIt() = runBlocking {
        val sessions = MemorySessions()
        var sent: String? = null
        val redemption =
            RemoteAdultAccessCodeRedemption(
                AdultAccessCodeApi { request ->
                    sent = request.code
                    Response.success(
                        AdultAccessRedemptionResponse("link", "adult-1", "Rosa", false, "token", later)
                    )
                },
                sessions,
            )

        val grant = (redemption.redeem("k7pm q2xd") as AppResult.Success).value

        assertEquals("K7PM-Q2XD", sent)
        assertEquals("adult-1", grant.olderAdultId)
        assertEquals(false, grant.pinRegistered)
        assertEquals(SessionOwner("adult-1", "OLDER_ADULT"), sessions.stored?.owner)
    }

    @Test
    fun anAdultWithPinMustSignInWithItSoNoSessionIsStored() = runBlocking {
        val sessions = MemorySessions()
        val redemption =
            RemoteAdultAccessCodeRedemption(
                AdultAccessCodeApi {
                    Response.success(AdultAccessRedemptionResponse("link", "adult-1", "Rosa", true))
                },
                sessions,
            )

        val grant = (redemption.redeem("K7PM-Q2XD") as AppResult.Success).value

        assertTrue(grant.pinRegistered)
        assertNull(sessions.stored)
    }

    @Test
    fun anExpiredOrUnknownCodeIsReportedWithoutStoringAnything() = runBlocking {
        val sessions = MemorySessions()
        val redemption =
            RemoteAdultAccessCodeRedemption(
                AdultAccessCodeApi { Response.error(404, "{}".toResponseBody()) },
                sessions,
            )

        assertEquals(
            "INVALID_ACCESS_CODE",
            (redemption.redeem("K7PM-Q2XD") as AppResult.Failure).code,
        )
        assertEquals("INVALID_ACCESS_CODE", (redemption.redeem("123") as AppResult.Failure).code)
        assertNull(sessions.stored)
    }
}
