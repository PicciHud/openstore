package com.looker.droidify.compose.settings.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.looker.droidify.R

@Composable
fun <T> SelectionSettingItem(
    title: String,
    selectedValue: T,
    values: List<T>,
    onValueSelected: (T) -> Unit,
    valueToString: @Composable (T) -> String,
    dialogTitle: String = title,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }

    ActionSettingItem(
        title = title,
        description = valueToString(selectedValue),
        onClick = { showDialog = true },
    )

    if (showDialog) {
        SelectionDialog(
            title = dialogTitle,
            selectedValue = selectedValue,
            values = values,
            valueToString = valueToString,
            onValueSelected = {
                onValueSelected(it)
                showDialog = false
            },
            onDismiss = { showDialog = false },
        )
    }
}

@Composable
private fun <T> SelectionDialog(
    title: String,
    selectedValue: T,
    values: List<T>,
    valueToString: @Composable (T) -> String,
    onValueSelected: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                values.forEach { value ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = value == selectedValue,
                                role = Role.RadioButton,
                                onClick = { onValueSelected(value) },
                            )
                            .padding(vertical = 12.dp),
                    ) {
                        RadioButton(
                            selected = value == selectedValue,
                            onClick = null,
                        )
                        Text(
                            text = valueToString(value),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel))
            }
        },
    )
}
