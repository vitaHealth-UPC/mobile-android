package com.vitahealth.tata.carelink.presentation.profiles.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vitahealth.tata.R
import com.vitahealth.tata.carelink.application.readmodels.LinkedAdult
import com.vitahealth.tata.carelink.application.readmodels.ProfileLinkingCode
import com.vitahealth.tata.carelink.presentation.profiles.viewmodel.CaregiverProfilesState
import com.vitahealth.tata.carelink.presentation.profiles.viewmodel.CaregiverProfilesViewModel
import com.vitahealth.tata.carelink.presentation.profiles.viewmodel.IssuedCareCode
import com.vitahealth.tata.carelink.presentation.profiles.viewmodel.IssuedCodeKind
import com.vitahealth.tata.carelink.presentation.profiles.viewmodel.ProfilesNotice
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButton
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButtonStyle
import com.vitahealth.tata.shared.presentation.designsystem.components.TataCard
import com.vitahealth.tata.shared.presentation.designsystem.components.TataFormField
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataError
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataLavender
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataMint
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataNavy
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataSurface
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataAccentColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataBackgroundColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataMutedColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataTextColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataTonalColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaregiverProfilesScreen(
    state: CaregiverProfilesState,
    onForm: () -> Unit,
    onName: (String) -> Unit,
    onDate: (LocalDate) -> Unit,
    onContact: (String) -> Unit,
    onRelationship: (String) -> Unit,
    onPhone: (String) -> Unit,
    onSave: () -> Unit,
    onRefresh: () -> Unit,
    onOpenAdult: (LinkedAdult) -> Unit,
    onAdultConsent: (ProfileLinkingCode) -> Unit,
    onSignOut: () -> Unit,
    onLinkSocial: (() -> Unit)? = null,
    relationships: ProfilesRelationshipActions? = null,
) {
    var dateDialog by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize()
            .background(tataBackgroundColor())
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "Tus familiares",
            fontFamily = FontFamily(Font(R.font.tata_serif)),
            fontSize = 29.sp,
            color = tataTextColor(),
        )
        Text(
            "Acompaña sus tratamientos y confirma el vínculo con su consentimiento.",
            fontSize = 12.sp,
            color = tataMutedColor(),
        )
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.requiresAccountRecovery) {
            Text(
                if (state.error == "RESOURCE_ACCESS_DENIED")
                    "Esta cuenta no puede consultar estos perfiles."
                else "La sesión ya no está disponible. Vuelve a iniciar sesión.",
                color = TataError,
            )
            TataButton("Volver al acceso", onSignOut)
            return@Column
        }
        state.error?.let {
            Text(
                when (it) {
                    "CONTACT_INCOMPLETE" -> "Completa los tres datos del contacto de emergencia."
                    "VALIDATION_ERROR" -> "Completa el nombre y una fecha de nacimiento válida."
                    "NETWORK_UNAVAILABLE" -> "No hay conexión. Inténtalo nuevamente."
                    "JOIN_CODE_REQUIRED" -> "Escribe el código que te compartió el otro cuidador."
                    "CODE_NOT_FOUND" -> "El código no existe o ya venció. Pide uno nuevo."
                    "CONFLICT" -> "Ya cuidas a esta persona o el código ya se usó."
                    else -> "No pudimos completar la operación. Inténtalo nuevamente."
                },
                color = TataError,
            )
        }
        state.notice?.let { notice ->
            TataCard(containerColor = tataTonalColor(TataMint)) {
                Text(
                    when (notice) {
                        ProfilesNotice.LinkEnded ->
                            "Dejaste de cuidar a esta persona. Su historial se conserva."
                        ProfilesNotice.JoinRequested ->
                            "Solicitud enviada. Tu familiar debe aceptarla desde su celular antes de que veas sus datos."
                    },
                    fontSize = 13.sp,
                    color = tataTextColor(),
                )
            }
        }
        relationships?.let { actions ->
            if (state.showJoin) {
                JoinExistingProfileCard(state, actions)
            } else {
                TataButton(
                    "Vincular un familiar ya registrado",
                    actions.onShowJoin,
                    style = TataButtonStyle.Secondary,
                    enabled = !state.busy,
                )
            }
        }
        state.adults.forEach { adult ->
            TataCard(containerColor = tataTonalColor(TataMint)) {
                Text(
                    adult.name,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tataTextColor(),
                )
                Text(
                    when (adult.adultSignedIn) {
                        true -> "Conectado en su celular"
                        false -> "Sin sesión activa"
                        null -> "Vínculo activo"
                    },
                    fontSize = 12.sp,
                    color = tataMutedColor(),
                )
                Spacer(Modifier.height(8.dp))
                TataButton("Ver resumen", { onOpenAdult(adult) }, enabled = !state.busy)
                relationships?.let { actions ->
                    Spacer(Modifier.height(8.dp))
                    TataButton(
                        "Código para su celular",
                        { actions.onAdultAccessCode(adult) },
                        style = TataButtonStyle.Secondary,
                        enabled = !state.busy,
                    )
                    state.issued
                        ?.takeIf { it.code.careLinkId == adult.careLinkId }
                        ?.let { IssuedCodeCard(it, actions.onDismissIssued) }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(
                            onClick = { actions.onInviteCaregiver(adult) },
                            enabled = !state.busy,
                        ) {
                            Text("Invitar a otro cuidador", color = tataAccentColor())
                        }
                        TextButton(
                            onClick = { actions.onEndRequest(adult) },
                            enabled = !state.busy,
                        ) {
                            Text("Dejar de cuidar", color = TataError)
                        }
                    }
                }
            }
        }
        if (state.adults.isEmpty() && !state.showForm && state.code == null)
            TataCard { Text("Aún no tienes personas vinculadas.", color = tataMutedColor()) }
        state.code?.let { link ->
            TataCard(containerColor = tataTonalColor(TataLavender)) {
                Text(
                    link.olderAdultName,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tataTextColor(),
                )
                Text("Código temporal", color = tataMutedColor())
                Text(link.code, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = tataAccentColor())
                Text(
                    "Comparte este código con el adulto mayor para que revise y acepte el consentimiento. Vence en 15 minutos.",
                    fontSize = 12.sp,
                    color = tataMutedColor(),
                )
                TataButton(
                    "Continuar con el adulto mayor",
                    { onAdultConsent(link) },
                    enabled = !state.busy,
                )
                TataButton(
                    "Renovar código",
                    onSave,
                    style = TataButtonStyle.Secondary,
                    enabled = !state.busy,
                )
            }
        }
        if (state.showForm) {
            TataFormField(
                "Nombre completo",
                state.name,
                onName,
                enabled = !state.busy && state.createdAdult == null,
            )
            TextButton(
                onClick = { dateDialog = true },
                enabled = !state.busy && state.createdAdult == null,
            ) {
                Text(state.birthDate?.toString() ?: "Seleccionar fecha de nacimiento")
            }
            TataFormField(
                "Contacto de emergencia (opcional)",
                state.contactName,
                onContact,
                enabled = !state.busy && state.createdAdult == null,
            )
            TataFormField(
                "Parentesco",
                state.relationship,
                onRelationship,
                enabled = !state.busy && state.createdAdult == null,
            )
            TataFormField(
                "Teléfono",
                state.phone,
                onPhone,
                enabled = !state.busy && state.createdAdult == null,
            )
            TataButton(
                if (state.createdAdult == null) "Guardar y generar vínculo" else "Generar código",
                onSave,
                enabled = !state.busy,
            )
        } else if (state.code == null)
            TataButton("Registrar adulto mayor", onForm, enabled = !state.busy)
        TextButton(onClick = onRefresh, enabled = !state.busy) { Text("Actualizar vínculos") }
        onLinkSocial?.let { action ->
            TextButton(onClick = action, enabled = !state.busy) {
                Text("Vincular Google o Facebook")
            }
        }
        TextButton(onClick = onSignOut, enabled = !state.busy) { Text("Cerrar sesión") }
    }
    state.ending?.let { adult ->
        relationships?.let { actions ->
            AlertDialog(
                onDismissRequest = actions.onEndCancel,
                title = { Text("¿Dejar de cuidar a ${adult.name}?") },
                text = {
                    Text(
                        "Dejarás de ver sus tomas y alertas. Otros cuidadores conservan su vínculo y el historial se mantiene. No es lo mismo que cerrar sesión ni que el adulto retire su consentimiento."
                    )
                },
                confirmButton = {
                    TextButton(onClick = actions.onEndConfirm) {
                        Text("Dejar de cuidar", color = TataError)
                    }
                },
                dismissButton = {
                    TextButton(onClick = actions.onEndCancel) { Text("Cancelar") }
                },
            )
        }
    }
    if (dateDialog) {
        val picker =
            rememberDatePickerState(
                initialSelectedDateMillis =
                    state.birthDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
            )
        DatePickerDialog(
            onDismissRequest = { dateDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        picker.selectedDateMillis?.let {
                            onDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        dateDialog = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = { TextButton(onClick = { dateDialog = false }) { Text("Cancelar") } },
        ) {
            DatePicker(state = picker)
        }
    }
}

/** Relationship operations; absent when the account cannot manage existing relationships. */
data class ProfilesRelationshipActions(
    val onEndRequest: (LinkedAdult) -> Unit,
    val onEndCancel: () -> Unit,
    val onEndConfirm: () -> Unit,
    val onAdultAccessCode: (LinkedAdult) -> Unit,
    val onInviteCaregiver: (LinkedAdult) -> Unit,
    val onDismissIssued: () -> Unit,
    val onShowJoin: () -> Unit,
    val onJoinCode: (String) -> Unit,
    val onSubmitJoin: () -> Unit,
    val onCancelJoin: () -> Unit,
)

@Composable
private fun JoinExistingProfileCard(
    state: CaregiverProfilesState,
    actions: ProfilesRelationshipActions,
) {
    TataCard(containerColor = tataTonalColor(TataLavender)) {
        Text(
            "Vincular un familiar ya registrado",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = tataTextColor(),
        )
        Text(
            "Pide a otro cuidador el código de invitación. Tu familiar aceptará o rechazará la solicitud desde su celular; no se crea un perfil nuevo.",
            fontSize = 12.sp,
            color = tataMutedColor(),
        )
        TataFormField(
            "Código de invitación",
            state.joinCode,
            actions.onJoinCode,
            enabled = !state.busy,
        )
        TataButton("Enviar solicitud", actions.onSubmitJoin, enabled = !state.busy)
        TextButton(onClick = actions.onCancelJoin, enabled = !state.busy) { Text("Cancelar") }
    }
}

@Composable
private fun IssuedCodeCard(issued: IssuedCareCode, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var copied by remember(issued) { mutableStateOf(false) }
    val expiry =
        DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.forLanguageTag("es-419"))
            .withZone(ZoneId.systemDefault())
            .format(issued.code.expiresAt)
    TataCard(containerColor = tataTonalColor(TataLavender)) {
        Text(
            when (issued.kind) {
                IssuedCodeKind.AdultAccess -> "Código de acceso de ${issued.adultName}"
                IssuedCodeKind.CaregiverInvitation -> "Invitación para otro cuidador"
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = tataTextColor(),
        )
        Text(
            issued.code.code,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = tataAccentColor(),
        )
        Text(
            when (issued.kind) {
                IssuedCodeKind.AdultAccess ->
                    "En su celular elige «Soy adulto mayor» y escribe este código. Sirve una sola vez y vence el $expiry."
                IssuedCodeKind.CaregiverInvitation ->
                    "El otro cuidador elige «Vincular un familiar ya registrado» y escribe este código. Vence el $expiry."
            },
            fontSize = 12.sp,
            color = tataMutedColor(),
        )
        TataButton(
            if (copied) "Código copiado" else "Copiar código",
            {
                val clipboard =
                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Tata", issued.code.code))
                copied = true
            },
        )
        TextButton(onClick = onDismiss) { Text("Cerrar") }
    }
}
