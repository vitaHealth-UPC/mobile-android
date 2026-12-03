package com.vitahealth.tata

import android.content.ContentValues
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vitahealth.tata.app.withSpanishAppLocale
import com.vitahealth.tata.carelink.application.ports.AdultCareAccount
import com.vitahealth.tata.carelink.application.ports.CaregiverRequest
import com.vitahealth.tata.carelink.application.readmodels.CareLinkCode
import com.vitahealth.tata.carelink.application.readmodels.LinkedAdult
import com.vitahealth.tata.carelink.presentation.consent.AdultCareAccountSection
import com.vitahealth.tata.carelink.presentation.consent.AdultCareAccountViewModel
import com.vitahealth.tata.carelink.presentation.profiles.screens.CaregiverProfilesScreen
import com.vitahealth.tata.carelink.presentation.profiles.screens.ProfilesRelationshipActions
import com.vitahealth.tata.carelink.presentation.profiles.viewmodel.CaregiverProfilesState
import com.vitahealth.tata.carelink.presentation.profiles.viewmodel.IssuedCareCode
import com.vitahealth.tata.carelink.presentation.profiles.viewmodel.IssuedCodeKind
import com.vitahealth.tata.identity.presentation.access.AdultCodeAccessScreen
import com.vitahealth.tata.identity.presentation.access.AdultCodeAccessState
import com.vitahealth.tata.identity.presentation.access.screens.SessionAccessScreen
import com.vitahealth.tata.identity.presentation.access.viewmodel.SessionAccessUiState
import com.vitahealth.tata.inventory.application.readmodels.InventoryStockReadModel
import com.vitahealth.tata.inventory.domain.model.entities.InventoryBatch
import com.vitahealth.tata.inventory.domain.model.valueobjects.StockStatus
import com.vitahealth.tata.inventory.presentation.inventory.screens.InventoryScreen
import com.vitahealth.tata.inventory.presentation.inventory.viewmodel.InventoryUiState
import com.vitahealth.tata.shared.common.result.AppResult
import com.vitahealth.tata.shared.presentation.designsystem.accessibility.TataAccessibility
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataTheme
import com.vitahealth.tata.treatment.domain.model.entities.Medication
import com.vitahealth.tata.treatment.infrastructure.di.TreatmentDependencies
import com.vitahealth.tata.treatment.presentation.treatment.screens.TreatmentPlanScreen
import com.vitahealth.tata.treatment.presentation.medication.screens.MedicationManagementScreen
import com.vitahealth.tata.treatment.presentation.medication.viewmodel.MedicationManagementMessage
import com.vitahealth.tata.treatment.presentation.medication.viewmodel.MedicationManagementUiState
import com.vitahealth.tata.treatment.presentation.treatment.screens.TreatmentDoseFrequencyScreen
import com.vitahealth.tata.treatment.presentation.treatment.screens.TreatmentScheduleInstructionsScreen
import com.vitahealth.tata.treatment.presentation.treatment.viewmodel.TreatmentDoseFrequencyUiState
import com.vitahealth.tata.treatment.presentation.treatment.viewmodel.TreatmentScheduleInstructionsUiState
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.time.Instant
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Renders the screens changed for the tester parity pass and stores their screenshots. */
@RunWith(AndroidJUnit4::class)
class TesterParityCaptureTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun catalogWithActionsMenu() {
        render {
            MedicationManagementScreen(
                state =
                    MedicationManagementUiState(
                        olderAdultName = "Rosa Vargas",
                        isLoading = false,
                        medications =
                            listOf(
                                Medication("1", "adult", "Losartán", "50 mg, comprimido", true),
                                Medication("2", "adult", "Metformina", "850 mg, comprimido", false),
                            ),
                        message = MedicationManagementMessage.Deleted,
                    ),
                onBack = {},
                onRetry = {},
                onAddMedication = {},
                onEdit = {},
                onDraftNameChange = {},
                onDraftPresentationChange = {},
                onCancelEdit = {},
                onSaveEdit = {},
                onDeactivateRequest = {},
                onDeactivateCancel = {},
                onDeactivateConfirm = {},
                onReactivate = {},
                onDeleteRequest = {},
            )
        }
        compose.onNodeWithText("Medicamentos retirados").assertIsDisplayed()
        capture("catalog")
        compose.onAllNodesWithContentDescription("Acciones de Metformina")[0].performClick()
        // The menu is its own window; the test locale wrapper does not reach it, the app's does.
        compose.onAllNodes(isRoot()).assertCountEquals(2)
        capture("catalog-retired-menu")
    }

    @Test
    fun inventoryShowsUnitsAndMovements() {
        val stock =
            InventoryStockReadModel(
                medicationId = "med",
                remainingStock = 5,
                replenishmentThreshold = 2,
                status = StockStatus.fromLowStockFlag(false),
                batches =
                    listOf(
                        InventoryBatch("b1", 10, Instant.parse("2026-11-20T10:00:00Z")),
                        InventoryBatch("b2", 30, Instant.parse("2026-11-25T10:00:00Z"), "L-7"),
                    ),
                createdAt = Instant.parse("2026-11-20T10:00:00Z"),
                updatedAt = Instant.parse("2026-11-27T10:00:00Z"),
                recentConsumptions =
                    listOf(
                        Instant.parse("2026-11-27T20:00:00Z"),
                        Instant.parse("2026-11-27T08:00:00Z"),
                    ),
            )
        render {
            InventoryScreen(
                state = InventoryUiState.Ready(stock, "Losartán 50 mg", "unidades"),
                onInitialQuantityChange = {},
                onThresholdChange = {},
                onDefineInitial = {},
                onReplenishmentChange = {},
                onSaveReplenishment = {},
                onRetry = {},
                olderAdultName = "Rosa Vargas",
            )
        }
        compose.onNodeWithText("unid.").assertIsDisplayed()
        capture("inventory-top")
        compose.onNodeWithText("Movimientos").performScrollTo()
        capture("inventory-movements")
    }

    @Test
    fun initialStockCorrectionSubmitsTheUpdatedThreshold() {
        val timestamp = Instant.parse("2026-11-20T10:00:00Z")
        val stock = InventoryStockReadModel(
            medicationId = "med",
            remainingStock = 30,
            replenishmentThreshold = 2,
            status = StockStatus.fromLowStockFlag(false),
            batches = listOf(InventoryBatch("initial", 30, timestamp)),
            createdAt = timestamp,
            updatedAt = timestamp,
            latestReceiptCorrectable = true,
        )
        var corrected: Triple<String, Int, Int?>? = null
        render {
            InventoryScreen(
                state = InventoryUiState.Ready(stock, "Losartán 50 mg", "unidades"),
                onInitialQuantityChange = {},
                onThresholdChange = {},
                onDefineInitial = {},
                onReplenishmentChange = {},
                onSaveReplenishment = {},
                onRetry = {},
                olderAdultName = "Rosa",
                onCorrectReceipt = { id, quantity, _, threshold ->
                    corrected = Triple(id, quantity, threshold)
                },
            )
        }
        compose.onNodeWithText("Corregir stock inicial").performScrollTo().performClick()
        capture("initial-stock-correction")
        compose.onNode(hasText("2") and hasSetTextAction()).performTextReplacement("5")
        compose.onNodeWithText("Guardar corrección").performClick()
        compose.runOnIdle { assertEquals(Triple("initial", 30, 5), corrected) }
    }

    @Test
    fun loginOffersPinAndOlderAdultEntries() {
        render {
            SessionAccessScreen(
                state = SessionAccessUiState(),
                onEmail = {},
                onPassword = {},
                onSignIn = {},
                onUseDemoAccount = {},
                onRegister = {},
                onPin = {},
                showPin = true,
                onAdultAccess = {},
            )
        }
        compose.onNodeWithText("Soy adulto mayor").performScrollTo().assertIsDisplayed()
        capture("login-secondary-access")
    }

    @Test
    fun adultCodeEntry() {
        render {
            AdultCodeAccessScreen(
                AdultCodeAccessState(code = "K7PM-Q2", error = "INVALID_ACCESS_CODE"),
                {},
                {},
                {},
            )
        }
        capture("adult-code")
    }

    @Test
    fun familyListWithRelationshipActions() {
        val rosa = LinkedAdult("a1", "Rosa Vargas", careLinkId = "l1", adultSignedIn = true)
        val carlos = LinkedAdult("a2", "Carlos Mendoza", careLinkId = "l2", adultSignedIn = false)
        render {
            CaregiverProfilesScreen(
                state =
                    CaregiverProfilesState(
                        adults = listOf(rosa, carlos),
                        issued =
                            IssuedCareCode(
                                "Carlos Mendoza",
                                IssuedCodeKind.AdultAccess,
                                CareLinkCode("l2", "K7PM-Q2XD", Instant.now().plusSeconds(86_000)),
                            ),
                    ),
                onForm = {},
                onName = {},
                onDate = {},
                onContact = {},
                onRelationship = {},
                onPhone = {},
                onSave = {},
                onRefresh = {},
                onOpenAdult = {},
                onAdultConsent = {},
                onSignOut = {},
                relationships =
                    ProfilesRelationshipActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}),
            )
        }
        compose.onNodeWithText("Conectado en su celular").assertIsDisplayed()
        capture("family-top")
        compose.onNodeWithText("K7PM-Q2XD").performScrollTo()
        capture("family-code")
    }

    @Test
    fun adultAccountSectionWithCaregiverRequest() {
        val account =
            object : AdultCareAccount {
                override suspend fun caregiverRequests(olderAdultId: String) =
                    AppResult.Success(listOf(CaregiverRequest("l9", "Lucía Vargas", null)))

                override suspend fun decide(olderAdultId: String, careLinkId: String, accepted: Boolean) =
                    AppResult.Success(Unit)

                override suspend fun removeAccount(olderAdultId: String) = AppResult.Success(Unit)
            }
        render {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp)) {
                AdultCareAccountSection(
                    AdultCareAccountViewModel.Factory("adult", account) {},
                    consent = {},
                    onRemoved = {},
                )
            }
        }
        compose.onNodeWithText("Lucía Vargas quiere cuidarte").assertIsDisplayed()
        capture("adult-account")
    }

    @Test
    fun scheduleIntervalAndPrescribedModes() {
        val base =
            TreatmentScheduleInstructionsUiState(
                caregiverId = "c",
                olderAdultId = "a",
                olderAdultName = "Rosa Vargas",
                medicationId = "m",
                medicationLabel = "Loratadina 10 mg",
                treatmentId = "t",
                treatmentName = "Alergia",
                dosage = "1 tableta",
                frequency = "Cada 6 horas",
                scheduleText = "02:00, 08:00, 14:00, 20:00",
                referenceTime = LocalTime.of(8, 0),
            )
        render { TreatmentScheduleInstructionsScreen(base, {}, {}, {}) }
        compose.onNodeWithText("Editar horarios según la receta").assertIsDisplayed()
        capture("schedule-interval")
    }

    @Test
    fun schedulePrescribedMode() {
        val manual =
            TreatmentScheduleInstructionsUiState(
                caregiverId = "c",
                olderAdultId = "a",
                olderAdultName = "Rosa Vargas",
                medicationId = "m",
                medicationLabel = "Loratadina 10 mg",
                treatmentId = "t",
                treatmentName = "Alergia",
                dosage = "1 tableta",
                frequency = "Cada 6 horas",
                scheduleText = "08:00, 14:00, 20:00",
                effectiveFrequency = "Según indicación médica",
            )
        render { TreatmentScheduleInstructionsScreen(manual, {}, {}, {}) }
        compose.onNodeWithText("Agregar horario").assertIsDisplayed()
        capture("schedule-prescribed")
    }

    @Test
    fun frequencyPicker() {
        val state =
            TreatmentDoseFrequencyUiState(
                caregiverId = "c",
                olderAdultId = "a",
                olderAdultName = "Rosa Vargas",
                medicationId = "m",
                medicationLabel = "Loratadina 10 mg",
                treatmentId = "t",
                treatmentName = "Alergia",
                dosage = "1 tableta",
                frequency = "Cada 6 horas",
            )
        render { TreatmentDoseFrequencyScreen(state, {}, {}, {}) }
        compose.onNodeWithText("Cada 6 horas").performClick()
        compose.onNodeWithText("Según indicación médica").assertIsDisplayed()
        capture("frequency-picker")
    }

    @Test
    fun treatmentPlanSelectionAndReview() {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            check(request.method == "GET" && request.url.encodedPath.endsWith("/medications"))
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(
                    """[{"id":"losartan","olderAdultId":"adult","name":"Losartán","presentation":"50 mg","active":true}]"""
                        .toResponseBody("application/json".toMediaType())
                )
                .build()
        }.build()
        val retrofit = Retrofit.Builder().baseUrl("https://tata.test/")
            .client(client).addConverterFactory(GsonConverterFactory.create()).build()
        val factory = TreatmentDependencies(retrofit).treatmentPlanViewModelFactory("caregiver", "adult")
        render { TreatmentPlanScreen(factory, "Rosa", {}, {}) }

        compose.onNode(hasSetTextAction()).performTextInput("Control de presión")
        compose.onNodeWithText("Agregar medicamento al tratamiento").performScrollTo().performClick()
        compose.onNodeWithText("Losartán").performClick()
        capture("plan-medication-picker")
        compose.onNodeWithTag("treatment-medication-selection-confirm").performScrollTo().performClick()
        compose.onNodeWithText("Siguiente").performScrollTo().performClick()
        compose.onNodeWithText("Seleccionar dosis").performScrollTo().performClick()
        compose.onNodeWithText("1 tableta").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("Con agua")
        compose.onNodeWithText("Siguiente").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextInput("10")
        compose.onNode(hasText("Revisar") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Losartán 50 mg").assertExists()
        compose.onNodeWithText("Avisar después de 10 min").assertExists()
        compose.onNodeWithText("Vista previa de agenda").assertExists()
        capture("plan-review")
    }

    private fun render(content: @Composable () -> Unit) {
        compose.setContent {
            val original = LocalContext.current
            val spanish = remember(original) { original.withSpanishAppLocale() }
            CompositionLocalProvider(
                LocalContext provides spanish,
                LocalConfiguration provides spanish.resources.configuration,
            ) {
                TataTheme(TataAccessibility()) { content() }
            }
        }
    }

    /** Whole-screen capture so menus and dialogs in their own windows are included. */
    private fun capture(name: String) {
        compose.waitForIdle()
        Thread.sleep(400)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = instrumentation.uiAutomation?.takeScreenshot() ?: run {
            val roots = compose.onAllNodes(isRoot())
            val foreground = roots.fetchSemanticsNodes().lastIndex
            check(foreground >= 0) { "Missing Compose content for $name" }
            roots[foreground].captureToImage().asAndroidBitmap()
        }
        val resolver = instrumentation.targetContext.contentResolver
        val uri =
            requireNotNull(
                resolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "parity-" + name + ".png")
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/TataParity")
                    },
                )
            )
        resolver.openOutputStream(uri)!!.use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
