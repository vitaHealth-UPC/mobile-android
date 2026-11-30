package com.vitahealth.tata.identity.presentation.access

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vitahealth.tata.R
import com.vitahealth.tata.identity.application.ports.AdultAccessCodeRedemption
import com.vitahealth.tata.identity.application.ports.AdultAccessGrant
import com.vitahealth.tata.shared.common.result.AppResult
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButton
import com.vitahealth.tata.shared.presentation.designsystem.components.TataFormField
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataError
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataAccentColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataBackgroundColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataMutedColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataTextColor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdultCodeAccessState(
    val code: String = "",
    val busy: Boolean = false,
    val error: String? = null,
    val grant: AdultAccessGrant? = null,
)

/** Lets the adult use their own phone with the single-use code a caregiver issued. */
class AdultCodeAccessViewModel(private val redemption: AdultAccessCodeRedemption) : ViewModel() {
    private val mutable = MutableStateFlow(AdultCodeAccessState())
    val state = mutable.asStateFlow()

    /** Keeps letters and digits and shows the code as XXXX-XXXX while typing. */
    fun code(value: String) =
        mutable.update {
            if (it.busy) it
            else {
                val raw = value.uppercase().filter { c -> c.isLetterOrDigit() }.take(8)
                it.copy(
                    code = if (raw.length > 4) raw.take(4) + "-" + raw.drop(4) else raw,
                    error = null,
                )
            }
        }

    fun submit() {
        val current = state.value
        if (current.busy || current.grant != null) return
        if (current.code.count { it.isLetterOrDigit() } != 8) {
            mutable.update { it.copy(error = "INVALID_ACCESS_CODE") }
            return
        }
        mutable.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            when (val result = redemption.redeem(current.code)) {
                is AppResult.Success -> mutable.update { it.copy(busy = false, grant = result.value) }
                is AppResult.Failure -> mutable.update { it.copy(busy = false, error = result.code) }
            }
        }
    }

    class Factory(private val redemption: AdultAccessCodeRedemption) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AdultCodeAccessViewModel(redemption) as T
    }
}

@Composable
fun AdultCodeAccessRoute(
    factory: AdultCodeAccessViewModel.Factory,
    onGranted: (AdultAccessGrant) -> Unit,
    onBack: () -> Unit,
) {
    val vm: AdultCodeAccessViewModel = viewModel(factory = factory)
    val state by vm.state.collectAsState()
    LaunchedEffect(state.grant) { state.grant?.let(onGranted) }
    AdultCodeAccessScreen(state, vm::code, vm::submit, onBack)
}

@Composable
fun AdultCodeAccessScreen(
    state: AdultCodeAccessState,
    onCode: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize()
            .background(tataBackgroundColor())
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 22.dp, vertical = 20.dp)
    ) {
        Box(
            Modifier.size(48.dp).clickable(role = Role.Button, onClick = onBack).semantics {
                contentDescription = "Volver"
            },
            contentAlignment = Alignment.Center,
        ) {
            Text("\u2039", fontSize = 30.sp, color = tataAccentColor())
        }
        Text(
            "Soy adulto mayor",
            fontFamily = FontFamily(Font(R.font.tata_serif)),
            fontSize = 30.sp,
            lineHeight = 38.sp,
            color = tataTextColor(),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Escribe el código que te dio tu cuidador. Lo encuentra en «Tus familiares», en «Código para su celular».",
            fontSize = 18.sp,
            lineHeight = 26.sp,
            color = tataMutedColor(),
        )
        Spacer(Modifier.height(24.dp))
        TataFormField(
            "Código de acceso",
            state.code,
            onCode,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done,
                ),
            enabled = !state.busy,
        )
        state.error?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                when (it) {
                    "INVALID_ACCESS_CODE" ->
                        "El código no es válido o ya venció. Pide uno nuevo a tu cuidador."
                    "NETWORK_UNAVAILABLE" -> "No hay conexión. Inténtalo nuevamente."
                    else -> "No pudimos ingresar. Inténtalo nuevamente."
                },
                fontSize = 16.sp,
                color = TataError,
            )
        }
        Spacer(Modifier.height(24.dp))
        TataButton(
            if (state.busy) "Ingresando…" else "Ingresar",
            onSubmit,
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
