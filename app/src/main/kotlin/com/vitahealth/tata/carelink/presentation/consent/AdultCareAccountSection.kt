package com.vitahealth.tata.carelink.presentation.consent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vitahealth.tata.carelink.application.ports.AdultCareAccount
import com.vitahealth.tata.carelink.application.ports.CaregiverRequest
import com.vitahealth.tata.shared.common.result.AppResult
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButton
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButtonStyle
import com.vitahealth.tata.shared.presentation.designsystem.components.TataCard
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataError
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataLavender
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataMutedColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataTextColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataTonalColor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdultCareAccountState(
    val requests: List<CaregiverRequest> = emptyList(),
    val busy: Boolean = false,
    val confirmingRemoval: Boolean = false,
    val errorCode: String? = null,
    val removed: Boolean = false,
)

/** Caregiver requests and account removal for the signed-in adult. */
class AdultCareAccountViewModel(
    private val olderAdultId: String,
    private val account: AdultCareAccount,
    private val afterRemoval: suspend () -> Unit,
) : ViewModel() {
    private val mutable = MutableStateFlow(AdultCareAccountState())
    val state = mutable.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            when (val result = account.caregiverRequests(olderAdultId)) {
                is AppResult.Success -> mutable.update { it.copy(requests = result.value) }
                // Requests are optional context; the home keeps working without them.
                is AppResult.Failure -> Unit
            }
        }
    }

    fun decide(request: CaregiverRequest, accepted: Boolean) {
        if (state.value.busy) return
        mutable.update { it.copy(busy = true, errorCode = null) }
        viewModelScope.launch {
            when (val result = account.decide(olderAdultId, request.careLinkId, accepted)) {
                is AppResult.Success ->
                    mutable.update { current ->
                        current.copy(busy = false, requests = current.requests - request)
                    }
                is AppResult.Failure -> mutable.update { it.copy(busy = false, errorCode = result.code) }
            }
        }
    }

    fun requestRemoval() = mutable.update { if (it.busy) it else it.copy(confirmingRemoval = true, errorCode = null) }

    fun cancelRemoval() = mutable.update { if (it.busy) it else it.copy(confirmingRemoval = false) }

    fun confirmRemoval() {
        if (state.value.busy) return
        mutable.update { it.copy(busy = true, errorCode = null) }
        viewModelScope.launch {
            when (val result = account.removeAccount(olderAdultId)) {
                is AppResult.Success -> {
                    afterRemoval()
                    mutable.update { it.copy(busy = false, confirmingRemoval = false, removed = true) }
                }
                is AppResult.Failure -> mutable.update { it.copy(busy = false, errorCode = result.code) }
            }
        }
    }

    class Factory(
        private val olderAdultId: String,
        private val account: AdultCareAccount,
        private val afterRemoval: suspend () -> Unit,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AdultCareAccountViewModel(olderAdultId, account, afterRemoval) as T
    }
}

/**
 * Pending caregiver requests, what each exit means, and the consent and account actions. Signing
 * out only leaves this phone; withdrawing consent ends care; removing the account ends every link.
 */
@Composable
fun AdultCareAccountSection(
    factory: AdultCareAccountViewModel.Factory,
    consent: @Composable () -> Unit,
    onRemoved: () -> Unit,
) {
    val vm: AdultCareAccountViewModel = viewModel(factory = factory)
    val state by vm.state.collectAsState()
    LaunchedEffect(state.removed) { if (state.removed) onRemoved() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.requests.forEach { request ->
            TataCard(containerColor = tataTonalColor(TataLavender)) {
                Text(
                    "${request.caregiverName} quiere cuidarte",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tataTextColor(),
                )
                Text(
                    "Si aceptas, verá tus tomas y alertas igual que tu cuidador actual.",
                    fontSize = 15.sp,
                    color = tataMutedColor(),
                )
                Spacer(Modifier.height(10.dp))
                TataButton("Aceptar", { vm.decide(request, true) }, enabled = !state.busy)
                Spacer(Modifier.height(8.dp))
                TataButton(
                    "Rechazar",
                    { vm.decide(request, false) },
                    style = TataButtonStyle.Secondary,
                    enabled = !state.busy,
                )
            }
        }
        Text(
            "Cerrar sesión solo sale de este celular: tu cuidador verá «Sin sesión activa». Retirar el consentimiento termina el cuidado.",
            style = MaterialTheme.typography.bodyMedium,
            color = tataMutedColor(),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            consent()
            TextButton(onClick = vm::requestRemoval, enabled = !state.busy) {
                Text("Eliminar mi cuenta", color = TataError)
            }
        }
        if (state.errorCode != null && !state.confirmingRemoval)
            Text("No pudimos completar la acción. Inténtalo nuevamente.", color = TataError)
    }
    if (state.confirmingRemoval)
        AlertDialog(
            onDismissRequest = vm::cancelRemoval,
            title = { Text("¿Eliminar tu cuenta?") },
            text = {
                Column {
                    Text(
                        "Terminarán todos tus vínculos de cuidado y se borrará tu PIN. Tus cuidadores dejarán de verte. Esto no se puede deshacer."
                    )
                    if (state.errorCode != null)
                        Text(
                            "No pudimos eliminar la cuenta. Inténtalo nuevamente.",
                            color = TataError,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                }
            },
            confirmButton = {
                TextButton(onClick = vm::confirmRemoval, enabled = !state.busy) {
                    Text(if (state.busy) "Eliminando…" else "Eliminar cuenta", color = TataError)
                }
            },
            dismissButton = {
                TextButton(onClick = vm::cancelRemoval, enabled = !state.busy) { Text("Cancelar") }
            },
        )
}
