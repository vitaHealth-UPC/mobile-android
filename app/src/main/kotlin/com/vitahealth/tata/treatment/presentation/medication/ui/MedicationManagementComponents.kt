package com.vitahealth.tata.treatment.presentation.medication.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vitahealth.tata.R
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButton
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButtonStyle
import com.vitahealth.tata.shared.presentation.designsystem.components.TataCard
import com.vitahealth.tata.shared.presentation.designsystem.components.TataFormField
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataCream
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataError
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataErrorSurface
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataMint
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataMuted
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataWarning
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataAccentColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataMutedColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataTextColor
import com.vitahealth.tata.treatment.domain.model.entities.Medication
import com.vitahealth.tata.treatment.presentation.medication.viewmodel.MedicationDraft
import com.vitahealth.tata.treatment.presentation.medication.viewmodel.MedicationManagementMessage

internal val StatusActive = Color(0xFF296345)

@Composable
internal fun Header(olderAdultName: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val backLabel = stringResource(R.string.medications_back)
        Box(
            modifier =
                Modifier.size(48.dp).clickable(role = Role.Button, onClick = onBack).semantics {
                    contentDescription = backLabel
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "‹", fontSize = 28.sp, color = tataAccentColor())
        }
        Column {
            Text(
                text = stringResource(R.string.medications_title),
                fontFamily = FontFamily(Font(R.font.tata_serif)),
                fontSize = 26.sp,
                color = tataTextColor(),
            )
            Text(
                text =
                    stringResource(
                        R.string.medications_subtitle,
                        olderAdultName.substringBefore(" "),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = tataMutedColor(),
            )
        }
    }
}

@Composable
internal fun MedicationCard(
    medication: Medication,
    draft: MedicationDraft?,
    enabled: Boolean,
    onEdit: () -> Unit,
    onDraftNameChange: (String) -> Unit,
    onDraftPresentationChange: (String) -> Unit,
    onCancelEdit: () -> Unit,
    onSaveEdit: () -> Unit,
    onDeactivate: () -> Unit,
    onReactivate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    remainingStock: Int? = null,
    onOpenInventory: (() -> Unit)? = null,
) {
    TataCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f).padding(top = 4.dp)) {
                Text(
                    text = medication.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tataTextColor(),
                )
                Text(
                    text = medication.presentation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tataMutedColor(),
                )
                Text(
                    text =
                        stringResource(
                            if (medication.active) R.string.medications_status_active
                            else R.string.medications_status_inactive
                        ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (medication.active) StatusActive else TataWarning,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (draft == null) {
                MedicationActionsMenu(
                    medicationName = medication.name,
                    active = medication.active,
                    enabled = enabled,
                    onEdit = onEdit,
                    onDeactivate = onDeactivate,
                    onReactivate = onReactivate,
                    onDelete = onDelete,
                    onOpenInventory = onOpenInventory,
                )
            }
        }

        if (medication.active && remainingStock != null) {
            Text(
                text = stringResource(R.string.medications_stock_count, remainingStock),
                style = MaterialTheme.typography.bodySmall,
                color = tataMutedColor(),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (draft != null) {
            Spacer(Modifier.height(12.dp))
            TataFormField(
                label = stringResource(R.string.medications_field_name),
                value = draft.name,
                onValueChange = onDraftNameChange,
                enabled = enabled,
            )
            Spacer(Modifier.height(8.dp))
            TataFormField(
                label = stringResource(R.string.medications_field_presentation),
                value = draft.presentation,
                onValueChange = onDraftPresentationChange,
                enabled = enabled,
            )
            Spacer(Modifier.height(12.dp))
            TataButton(
                text = stringResource(R.string.medications_save),
                onClick = onSaveEdit,
                enabled = enabled,
            )
            Spacer(Modifier.height(8.dp))
            TataButton(
                text = stringResource(R.string.medications_cancel),
                onClick = onCancelEdit,
                enabled = enabled,
                style = TataButtonStyle.Secondary,
            )
        } else if (!medication.active) {
            Text(
                text = stringResource(R.string.medications_inactive_note),
                style = MaterialTheme.typography.bodySmall,
                color = tataMutedColor(),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** Every card offers the same actions; retiring and reactivating swap with the status. */
@Composable
private fun MedicationActionsMenu(
    medicationName: String,
    active: Boolean,
    enabled: Boolean,
    onEdit: () -> Unit,
    onDeactivate: () -> Unit,
    onReactivate: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onOpenInventory: (() -> Unit)?,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, enabled = enabled) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription =
                    stringResource(R.string.medications_actions, medicationName),
                tint = tataMutedColor(),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (active && onOpenInventory != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.medications_open_inventory)) },
                    onClick = {
                        expanded = false
                        onOpenInventory()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.medications_edit)) },
                onClick = {
                    expanded = false
                    onEdit()
                },
            )
            if (active) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.medications_deactivate)) },
                    onClick = {
                        expanded = false
                        onDeactivate()
                    },
                )
            } else if (onReactivate != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.medications_reactivate)) },
                    onClick = {
                        expanded = false
                        onReactivate()
                    },
                )
            }
            if (onDelete != null) {
                DropdownMenuItem(
                    text = {
                        Text(stringResource(R.string.medications_delete), color = TataError)
                    },
                    onClick = {
                        expanded = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
internal fun AccessDenied(onBack: () -> Unit) {
    TataCard(Modifier.fillMaxWidth(), TataErrorSurface) {
        Text(
            text = stringResource(R.string.medications_denied_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = tataTextColor(),
        )
        Text(
            text = stringResource(R.string.medications_denied_body),
            style = MaterialTheme.typography.bodyMedium,
            color = tataMutedColor(),
            modifier = Modifier.padding(top = 4.dp),
        )
    }
    Spacer(Modifier.height(16.dp))
    TataButton(text = stringResource(R.string.medications_denied_back), onClick = onBack)
}

@Composable
internal fun Banner(message: MedicationManagementMessage, isError: Boolean) {
    val (title, body) =
        when (message) {
            MedicationManagementMessage.Updated ->
                R.string.medications_updated_title to R.string.medications_updated_body
            MedicationManagementMessage.Deactivated ->
                R.string.medications_deactivated_title to R.string.medications_deactivated_body
            MedicationManagementMessage.Reactivated ->
                R.string.medications_reactivated_title to R.string.medications_reactivated_body
            MedicationManagementMessage.Deleted ->
                R.string.medications_deleted_title to R.string.medications_deleted_body
            MedicationManagementMessage.ErrorRequiredFields ->
                R.string.medications_error_title to R.string.medications_error_required
            MedicationManagementMessage.ErrorInactive ->
                R.string.medications_error_title to R.string.medications_error_inactive
            MedicationManagementMessage.ErrorNotFound ->
                R.string.medications_error_title to R.string.medications_error_not_found
            MedicationManagementMessage.ErrorDenied ->
                R.string.medications_error_title to R.string.medications_denied_body
            MedicationManagementMessage.ErrorOffline ->
                R.string.medications_error_title to R.string.medications_error_offline
            MedicationManagementMessage.ErrorGeneric ->
                R.string.medications_error_title to R.string.medications_error_generic
        }
    val container =
        when {
            isError -> TataErrorSurface
            message == MedicationManagementMessage.Deactivated ||
                message == MedicationManagementMessage.Deleted -> TataCream
            else -> TataMint
        }
    TataCard(modifier = Modifier.fillMaxWidth(), containerColor = container) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (isError) TataError else StatusActive,
        )
        Text(
            text = stringResource(body),
            style = MaterialTheme.typography.bodySmall,
            color = if (isError) TataError else TataMuted,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
