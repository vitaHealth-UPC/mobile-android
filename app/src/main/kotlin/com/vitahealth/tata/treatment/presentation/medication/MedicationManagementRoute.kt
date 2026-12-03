package com.vitahealth.tata.treatment.presentation.medication

import com.vitahealth.tata.treatment.domain.model.entities.Medication
import com.vitahealth.tata.treatment.presentation.medication.screens.MedicationManagementScreen
import com.vitahealth.tata.treatment.presentation.medication.viewmodel.MedicationManagementViewModel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel

/** Connects medication maintenance state and navigation callbacks to the caregiver screen. */
@Composable
fun MedicationManagementRoute(
    factory: MedicationManagementViewModel.Factory,
    onBack: () -> Unit,
    onAddMedication: () -> Unit,
    modifier: Modifier = Modifier,
    initialDeactivationMedicationId: String? = null,
    onOpenInventory: ((Medication) -> Unit)? = null,
    onCreateTreatment: (() -> Unit)? = null,
    loadStock: (suspend (String) -> Int?)? = null,
    registrationRefreshToken: Int = 0,
) {
    val viewModel: MedicationManagementViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsState()
    var consumedRefreshToken by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(registrationRefreshToken) {
        if (registrationRefreshToken > consumedRefreshToken) {
            consumedRefreshToken = registrationRefreshToken
            viewModel.load()
        }
    }

    var initialRequestConsumed by rememberSaveable(initialDeactivationMedicationId) {
        mutableStateOf(false)
    }

    // A route request NEVER posts a mutation. It merely opens the standard
    // confirmation dialog, after a fresh list proves the medication belongs
    // to the authorized adult and remains active.
    LaunchedEffect(
        initialDeactivationMedicationId,
        state.isLoading,
        state.loadFailed,
        state.accessDenied,
        state.isSaving,
        state.medications,
    ) {
        if (
            !initialRequestConsumed &&
                !initialDeactivationMedicationId.isNullOrBlank() &&
                !state.isLoading &&
                !state.loadFailed &&
                !state.accessDenied &&
                !state.isSaving
        ) {
            initialRequestConsumed = true
            state.medications.firstOrNull {
                it.id == initialDeactivationMedicationId && it.active
            }?.let(viewModel::onDeactivateRequest)
        }
    }

    val activeIds = state.medications.filter { it.active }.map { it.id }
    val canReadStock = !state.accessDenied && !state.loadFailed && !state.isLoading
    val stockByMedication by produceState(emptyMap<String, Int>(), activeIds, canReadStock) {
        value = emptyMap()
        if (canReadStock && loadStock != null) {
            for (medicationId in activeIds) {
                val stock = loadStock(medicationId) ?: continue
                value = value + (medicationId to stock)
            }
        }
    }

    MedicationManagementScreen(
        onOpenInventory = onOpenInventory,
        onCreateTreatment = onCreateTreatment,
        stockByMedication = stockByMedication,
        canShowStock = loadStock != null,
        state = state,
        onBack = onBack,
        onRetry = viewModel::load,
        onAddMedication = onAddMedication,
        onEdit = viewModel::onEdit,
        onDraftNameChange = viewModel::onDraftNameChange,
        onDraftPresentationChange = viewModel::onDraftPresentationChange,
        onCancelEdit = viewModel::onCancelEdit,
        onSaveEdit = viewModel::onSaveEdit,
        onDeactivateRequest = viewModel::onDeactivateRequest,
        onDeactivateCancel = viewModel::onDeactivateCancel,
        onDeactivateConfirm = viewModel::onDeactivateConfirm,
        modifier = modifier,
        onReactivate = if (viewModel.canReactivate) viewModel::onReactivate else null,
        onDeleteRequest = if (viewModel.canDelete) viewModel::onDeleteRequest else null,
        onDeleteCancel = viewModel::onDeleteCancel,
        onDeleteConfirm = viewModel::onDeleteConfirm,
    )
}
