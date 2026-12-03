package com.vitahealth.tata.app.navigation.graphs

import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.vitahealth.tata.app.di.AppContainer
import com.vitahealth.tata.app.navigation.destinations.RootDestination
import com.vitahealth.tata.app.navigation.openAdultDestination
import com.vitahealth.tata.inventory.application.commands.RegisterInitialInventoryCommand
import com.vitahealth.tata.inventory.application.queries.GetInventoryStockQuery
import com.vitahealth.tata.inventory.presentation.navigation.InventoryDestination
import com.vitahealth.tata.shared.common.result.AppResult
import com.vitahealth.tata.treatment.presentation.medication.MedicationManagementRoute
import com.vitahealth.tata.treatment.presentation.medication.MedicationRegistrationRoute
import com.vitahealth.tata.treatment.presentation.medication.MyMedicationsRoute
import com.vitahealth.tata.treatment.presentation.treatment.screens.TreatmentPlanScreen
import kotlinx.coroutines.launch

/** Registers the treatment context's medication destinations in the host graph. */
internal fun NavGraphBuilder.medicationDestinations(
    navController: NavHostController,
    container: AppContainer,
) {
    composable(
        route = RootDestination.MedicationManagement.route,
        arguments =
            listOf(
                navArgument(RootDestination.MedicationManagement.caregiverIdArgument) {
                    type = NavType.StringType
                },
                navArgument(RootDestination.MedicationManagement.olderAdultIdArgument) {
                    type = NavType.StringType
                },
                navArgument(RootDestination.MedicationManagement.olderAdultNameArgument) {
                    type = NavType.StringType
                },
                navArgument(RootDestination.MedicationManagement.deactivateMedicationIdArgument) {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
    ) { backStackEntry ->
        val caregiverId =
            requireNotNull(
                backStackEntry.arguments?.getString(
                    RootDestination.MedicationManagement.caregiverIdArgument
                )
            )
        val olderAdultId =
            requireNotNull(
                backStackEntry.arguments?.getString(
                    RootDestination.MedicationManagement.olderAdultIdArgument
                )
            )
        val olderAdultName =
            requireNotNull(
                backStackEntry.arguments?.getString(
                    RootDestination.MedicationManagement.olderAdultNameArgument
                )
            )
        val requestedDeactivation =
            backStackEntry.arguments?.getString(
                RootDestination.MedicationManagement.deactivateMedicationIdArgument
            )?.takeIf(String::isNotBlank)
        val stockQuery = remember(backStackEntry) { container.inventoryStockQueryHandler() }
        val refreshToken by backStackEntry.savedStateHandle
            .getStateFlow("catalogRegistration", 0)
            .collectAsState()
        MedicationManagementRoute(
            registrationRefreshToken = refreshToken,
            onCreateTreatment = {
                navController.navigate(RootDestination.TreatmentPlan.createRoute(caregiverId, olderAdultId, olderAdultName))
            },
            onOpenInventory = { medication ->
                navController.navigate(
                    InventoryDestination.createRoute(medication.id, medication.name, unit = "")
                )
            },
            loadStock = { medicationId ->
                val result = stockQuery(GetInventoryStockQuery(medicationId))
                (result as? AppResult.Success)?.value?.remainingStock
            },
            initialDeactivationMedicationId = requestedDeactivation,
            factory =
                container.treatment.medicationManagementViewModelFactory(
                    caregiverId,
                    olderAdultId,
                    olderAdultName,
                ),
            onBack = { navController.popBackStack() },
            onAddMedication = {
                navController.navigate(
                    RootDestination.MedicationRegistration.createRoute(
                        caregiverId,
                        olderAdultId,
                        olderAdultName,
                    )
                )
            },
        )
    }

    composable(
        RootDestination.TreatmentPlan.route,
        arguments = listOf(
            navArgument("caregiverId") { type = NavType.StringType },
            navArgument("olderAdultId") { type = NavType.StringType },
            navArgument("olderAdultName") { type = NavType.StringType },
        ),
    ) { entry ->
        val caregiver = requireNotNull(entry.arguments?.getString("caregiverId"))
        val adult = requireNotNull(entry.arguments?.getString("olderAdultId"))
        val name = requireNotNull(entry.arguments?.getString("olderAdultName"))
        TreatmentPlanScreen(
            factory = container.treatment.treatmentPlanViewModelFactory(caregiver, adult),
            adultName = name,
            onBack = { navController.popBackStack() },
            onComplete = {
                navController.navigate(RootDestination.TreatmentList.createRoute(caregiver, adult, name)) {
                    popUpTo(RootDestination.TreatmentPlan.route) { inclusive = true }
                    launchSingleTop = true
                }
            },
        )
    }

    composable(
        route = RootDestination.MedicationRegistration.route,
        arguments =
            listOf(
                navArgument(RootDestination.MedicationRegistration.caregiverIdArgument) {
                    type = NavType.StringType
                },
                navArgument(RootDestination.MedicationRegistration.olderAdultIdArgument) {
                    type = NavType.StringType
                },
                navArgument(RootDestination.MedicationRegistration.olderAdultNameArgument) {
                    type = NavType.StringType
                },
            ),
    ) { backStackEntry ->
        val caregiverId =
            requireNotNull(
                backStackEntry.arguments?.getString(
                    RootDestination.MedicationRegistration.caregiverIdArgument
                )
            )
        val olderAdultId =
            requireNotNull(
                backStackEntry.arguments?.getString(
                    RootDestination.MedicationRegistration.olderAdultIdArgument
                )
            )
        val olderAdultName =
            requireNotNull(
                backStackEntry.arguments?.getString(
                    RootDestination.MedicationRegistration.olderAdultNameArgument
                )
            )

        val context = LocalContext.current
        val registerInitialStock = remember(backStackEntry) { container.initialStockCommandHandler() }
        MedicationRegistrationRoute(
            onBack = { navController.popBackStack() },
            factory =
                container.treatment.medicationRegistrationViewModelFactory(
                    caregiverId = caregiverId,
                    olderAdultId = olderAdultId,
                    olderAdultName = olderAdultName,
                    registerInitialStock = { id, quantity, threshold ->
                        registerInitialStock(RegisterInitialInventoryCommand(id, quantity, threshold)) is AppResult.Success
                    },
                ),
            onRegistered = registered@{ medication, draft ->
                if (draft.initialStockSaved == false) {
                    Toast.makeText(
                        context,
                        "Medicamento registrado. Puedes añadir el stock en Inventario.",
                        Toast.LENGTH_LONG,
                    ).show()
                }
                val previous = navController.previousBackStackEntry
                if (previous?.destination?.route == RootDestination.MedicationManagement.route) {
                    val saved = previous.savedStateHandle
                    saved["catalogRegistration"] = (saved.get<Int>("catalogRegistration") ?: 0) + 1
                    navController.popBackStack()
                    return@registered
                }
                navController.navigate(
                    RootDestination.TreatmentCreation.createRoute(
                        caregiverId = caregiverId,
                        olderAdultId = olderAdultId,
                        olderAdultName = olderAdultName,
                        medicationId = medication.id,
                        medicationLabel = medication.name + " " + medication.presentation,
                    )
                ) {
                    popUpTo(RootDestination.MedicationRegistration.route) { inclusive = true }
                }
                navController.currentBackStackEntry?.savedStateHandle?.apply {
                    set("draftFrequency", draft.frequency)
                    set(
                        "draftInstructions",
                        listOf(draft.timing, draft.notes)
                            .filter { it.isNotBlank() }
                            .joinToString("\n"),
                    )
                }
            },
        )
    }

    composable(
        route = RootDestination.MyMedications.route,
        arguments = listOf(navArgument("olderAdultId") { type = NavType.StringType }),
    ) { entry ->
        val olderAdultId = requireNotNull(entry.arguments?.getString("olderAdultId"))
        val scope = rememberCoroutineScope()
        MyMedicationsRoute(
            factory = container.myMedicationsViewModelFactory(olderAdultId),
            onSignIn = {
                scope.launch {
                    container.signOut()
                    navController.navigate(RootDestination.SessionAccess.route) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                }
            },
            onHome = { navController.popBackStack(RootDestination.NextDoseHome.route, false) },
            onAgenda = {
                navController.openAdultDestination(
                    RootDestination.IntakeAgenda.createRoute(olderAdultId)
                )
            },
            onNotes = {
                navController.openAdultDestination(
                    RootDestination.PersonalNotes.createRoute(olderAdultId)
                )
            },
            onOpenDose = { navController.navigate(RootDestination.DoseDetail.createRoute(it)) },
        )
    }
}
