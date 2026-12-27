package com.looker.droidify.compose.settings.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    title: String,
    showSheet: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.(hideSheet: (onConfirm: () -> Unit) -> Unit) -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val dismissal = remember { SettingsSheetDismissal() }
    if (showSheet || dismissal.closing) {
        ModalBottomSheet(
            onDismissRequest = { if (!dismissal.closing) onDismiss() },
            sheetState = sheetState,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )
            content { onConfirm ->
                dismissal.close(scope, onDismiss, onConfirm) { sheetState.hide() }
            }
        }
    }
}

// Only the animation belongs to the composition. Rotation must restore a closed sheet
// even when the animation is interrupted by the setting change itself.
internal class SettingsSheetDismissal {
    var closing by mutableStateOf(false)
        private set

    fun close(
        scope: CoroutineScope,
        onDismiss: () -> Unit,
        onConfirm: () -> Unit,
        hide: suspend () -> Unit,
    ) {
        if (closing) return
        closing = true
        onDismiss()
        onConfirm()
        scope.launch {
            try {
                hide()
            } finally {
                closing = false
            }
        }
    }
}
