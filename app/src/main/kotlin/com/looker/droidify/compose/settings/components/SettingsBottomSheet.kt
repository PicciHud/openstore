package com.looker.droidify.compose.settings.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.looker.droidify.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    title: String,
    showSheet: Boolean,
    onDismiss: () -> Unit,
    showCloseButton: Boolean = false,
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
            val close: (() -> Unit) -> Unit = { onConfirm ->
                dismissal.close(scope, onDismiss, onConfirm) { sheetState.hide() }
            }
            if (showCloseButton) {
                SelectionHeader(title) { close {} }
            } else {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }
            content(close)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SelectionHeader(title: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).padding(end = 8.dp).semantics { heading() },
        )
        IconButton(
            onClick = onClose,
            shape = CircleShape,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_cancel),
                contentDescription = stringResource(R.string.close_sheet),
            )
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
