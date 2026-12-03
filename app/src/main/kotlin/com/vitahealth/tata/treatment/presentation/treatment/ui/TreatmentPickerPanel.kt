package com.vitahealth.tata.treatment.presentation.treatment.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import com.vitahealth.tata.shared.presentation.designsystem.accessibility.LocalTataAccessibility

/** Presents prescription options without a sliding transition when reduced motion is enabled. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TreatmentPickerPanel(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    if (LocalTataAccessibility.current.reducedMotion) {
        Dialog(onDismissRequest = onDismiss) {
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect { window?.setWindowAnimations(0) }
            Surface(shape = RoundedCornerShape(24.dp)) {
                Box(Modifier.fillMaxWidth()) { content() }
            }
        }
    } else {
        ModalBottomSheet(onDismissRequest = onDismiss) { content() }
    }
}
