package com.vitahealth.tata.treatment.presentation.treatment.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.vitahealth.tata.R
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButton
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataMutedColor
import com.vitahealth.tata.treatment.domain.model.entities.Medication

/** Changes take effect only when the caregiver confirms the selection. */
@Composable
internal fun TreatmentMedicationPicker(
    medications: List<Medication>,
    selectedIds: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf(ArrayList(selectedIds)) }
    val title = stringResource(R.string.treatment_plan_choose_medications)
    val done = stringResource(R.string.treatment_plan_selection_done)
    TreatmentPickerPanel(onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title)
            medications.forEach { medication ->
                val selected = medication.id in chosen
                Row(
                    Modifier.fillMaxWidth().toggleable(selected, role = Role.Checkbox) {
                        chosen = ArrayList(if (it) chosen + medication.id else chosen - medication.id)
                    }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Checkbox(checked = selected, onCheckedChange = null)
                    Column {
                        Text(medication.name)
                        Text(medication.presentation, color = tataMutedColor())
                    }
                }
            }
            TataButton(
                text = done,
                onClick = { onConfirm(chosen.toSet()) },
                modifier = Modifier.testTag("treatment-medication-selection-confirm"),
            )
        }
    }
}
