package com.vitahealth.tata.carelink.presentation.profiles.viewmodel

import com.vitahealth.tata.carelink.application.commands.GenerateCareLinkCodeCommandHandler
import com.vitahealth.tata.carelink.application.commands.ManageCareRelationshipCommandHandler
import com.vitahealth.tata.carelink.application.commands.RegisterOlderAdultCommandHandler
import com.vitahealth.tata.carelink.application.inputs.NewAdultProfile
import com.vitahealth.tata.carelink.application.ports.CaregiverProfilesRepository
import com.vitahealth.tata.carelink.application.queries.ListCaregiverProfilesQueryHandler
import com.vitahealth.tata.carelink.application.readmodels.CareLinkCode
import com.vitahealth.tata.carelink.application.readmodels.LinkedAdult
import com.vitahealth.tata.carelink.application.readmodels.ProfileLinkingCode
import com.vitahealth.tata.shared.common.result.AppResult
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CareRelationshipActionsTest {
    private val rosa = LinkedAdult("adult-1", "Rosa", careLinkId = "link-1", adultSignedIn = false)
    private val carlos = LinkedAdult("adult-2", "Carlos", careLinkId = "link-2", adultSignedIn = true)
    private val ended = mutableListOf<String>()
    private val joined = mutableListOf<String>()
    private var endResult: AppResult<Unit> = AppResult.Success(Unit)

    private val repository =
        object : CaregiverProfilesRepository {
            override suspend fun list(caregiverId: String) = AppResult.Success(listOf(rosa, carlos))

            override suspend fun register(caregiverId: String, profile: NewAdultProfile) =
                AppResult.Failure("unused")

            override suspend fun linkingCode(caregiverId: String, adult: LinkedAdult) =
                AppResult.Failure("unused") as AppResult<ProfileLinkingCode>

            override suspend fun endLink(caregiverId: String, adult: LinkedAdult): AppResult<Unit> {
                ended += requireNotNull(adult.careLinkId)
                return endResult
            }

            override suspend fun adultAccessCode(caregiverId: String, adult: LinkedAdult) =
                AppResult.Success(
                    CareLinkCode(adult.careLinkId!!, "K7PM-Q2XD", Instant.now().plusSeconds(60))
                )

            override suspend fun joinAsCaregiver(caregiverId: String, code: String): AppResult<Unit> {
                joined += code
                return AppResult.Success(Unit)
            }
        }

    private fun model() =
        CaregiverProfilesViewModel(
            caregiverId = "care-1",
            listProfiles = ListCaregiverProfilesQueryHandler(repository),
            registerAdult = RegisterOlderAdultCommandHandler(repository),
            generateCode = GenerateCareLinkCodeCommandHandler(repository),
            relationships = ManageCareRelationshipCommandHandler(repository),
        )

    @Test
    fun endingAsksFirstAndRemovesOnlyThatPersonAfterTheBackendAccepts() {
        val model = model()
        model.requestEnd(rosa)
        assertEquals(rosa, model.state.value.ending)
        assertTrue(ended.isEmpty())

        model.confirmEnd()

        assertEquals(listOf("link-1"), ended)
        assertEquals(listOf(carlos), model.state.value.adults)
        assertEquals(ProfilesNotice.LinkEnded, model.state.value.notice)
    }

    @Test
    fun aRejectedEndKeepsThePerson() {
        endResult = AppResult.Failure("offline", code = "NETWORK_UNAVAILABLE")
        val model = model()
        model.requestEnd(rosa)

        model.confirmEnd()

        assertEquals(2, model.state.value.adults.size)
        assertEquals("NETWORK_UNAVAILABLE", model.state.value.error)
        assertNull(model.state.value.notice)
    }

    @Test
    fun theAdultCodeIsShownForThatRelationship() {
        val model = model()

        model.issueAdultAccessCode(rosa)

        val issued = model.state.value.issued!!
        assertEquals(IssuedCodeKind.AdultAccess, issued.kind)
        assertEquals("link-1", issued.code.careLinkId)
        assertFalse(model.state.value.busy)
    }

    @Test
    fun joiningAnExistingProfileSendsTheCodeAndWaitsForTheAdult() {
        val model = model()
        model.showJoin()
        model.submitJoin()
        assertEquals("JOIN_CODE_REQUIRED", model.state.value.error)

        model.joinCode("abcd-1234")
        model.submitJoin()

        assertEquals(listOf("ABCD-1234"), joined)
        assertFalse(model.state.value.showJoin)
        assertEquals(ProfilesNotice.JoinRequested, model.state.value.notice)
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()
}
