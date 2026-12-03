package com.vitahealth.tata.treatment.application.commands

import com.google.gson.JsonParser
import com.vitahealth.tata.treatment.application.workflows.ActivateTreatmentPlan
import com.vitahealth.tata.treatment.application.workflows.TreatmentPlanProgress
import com.vitahealth.tata.treatment.application.workflows.TreatmentPlanRegimen
import com.vitahealth.tata.treatment.application.queries.GetTreatmentDetailQueryHandler
import com.vitahealth.tata.treatment.infrastructure.remote.RemoteTreatmentDetailRepository
import com.vitahealth.tata.treatment.infrastructure.remote.RemoteTreatmentLifecycleRepository
import com.vitahealth.tata.treatment.infrastructure.remote.RemoteTreatmentRepository
import com.vitahealth.tata.treatment.infrastructure.remote.TreatmentApiService
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class ActivateTreatmentPlanTest {
    @Test
    fun resumesAnAcknowledgedDraftWithoutCreatingDuplicateTreatments() = runBlocking {
        MockWebServer().use { server ->
            val api = Retrofit.Builder().baseUrl(server.url("/"))
                .addConverterFactory(GsonConverterFactory.create()).build()
                .create(TreatmentApiService::class.java)
            val lifecycle = RemoteTreatmentLifecycleRepository(api)
            val activate = ActivateTreatmentPlan(
                CreateTreatmentCommandHandler(RemoteTreatmentRepository(api)),
                GetTreatmentDetailQueryHandler(RemoteTreatmentDetailRepository(api)),
                ConfigureTreatmentCommandHandler(lifecycle),
                ChangeTreatmentStatusCommandHandler(lifecycle),
            )
            server.enqueue(resource("plan", "DRAFT"))
            server.enqueue(resource("plan", "DRAFT", "first"))
            server.enqueue(resource("plan", "ACTIVE", "first"))
            server.enqueue(resource("member", "DRAFT"))
            server.enqueue(resource("member", "DRAFT", "second"))
            server.enqueue(MockResponse().setResponseCode(503))
            // The second activation was applied despite the failure response.
            server.enqueue(resource("member", "ACTIVE", "second"))

            val regimens = listOf("first", "second").map { medicationId ->
                TreatmentPlanRegimen(medicationId, "1 tableta", "Diaria", listOf("08:00"), "")
            }
            var progress = TreatmentPlanProgress()
            val first = activate("caregiver", "adult", "Control", regimens, progress) { progress = it }
            assertEquals("second", first?.medicationId)
            assertEquals(mapOf("first" to "plan", "second" to "member"), progress.treatmentIds)
            assertEquals(setOf("first"), progress.activatedMedicationIds)
            val retry = activate("caregiver", "adult", "Control", regimens, progress) { progress = it }
            assertNull(retry)
            assertEquals(setOf("first", "second"), progress.activatedMedicationIds)
            assertEquals(7, server.requestCount)
            val requests = List(7) { server.takeRequest() }
            val creates = requests.filter { it.path == "/api/v1/older-adults/adult/treatments" }
            assertEquals(2, creates.size)
            assertEquals("plan", JsonParser.parseString(creates.last().body.readUtf8()).asJsonObject["planId"].asString)
            assertEquals("GET", requests.last().method)
            assertEquals("/api/v1/treatments/member?caregiverId=caregiver", requests.last().path)
        }
    }

    private fun resource(id: String, status: String, medication: String? = null): MockResponse {
        val medicationField = medication?.let { ""","medicationId":"$it","dose":"1 tableta","frequency":"Diaria","instructions":"","reminderLeadMinutes":0,"scheduledTimes":["08:00"]""" }.orEmpty()
        return MockResponse().setHeader("Content-Type", "application/json").setBody(
            """{"id":"$id","planId":"plan","olderAdultId":"adult","name":"Control","status":"$status"$medicationField}"""
        )
    }
}
