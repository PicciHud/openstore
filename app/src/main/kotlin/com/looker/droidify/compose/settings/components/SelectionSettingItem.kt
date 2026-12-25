package com.looker.droidify.compose.settings.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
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
    var showSheet by rememberSaveable { mutableStateOf(false) }

    ActionSettingItem(
        title = title,
        description = valueToString(selectedValue),
        onClick = { showSheet = true },
    )

    SettingsBottomSheet(
        title = dialogTitle,
        showSheet = showSheet,
        onDismiss = { showSheet = false },
    ) { hideSheet ->
        // Lazy: the language list is long and made the sheet open late.
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .padding(horizontal = 16.dp),
        ) {
            items(values) { value ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = value == selectedValue,
                            role = Role.RadioButton,
                            onClick = {
                                hideSheet { onValueSelected(value) }
                            },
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
        TextButton(
            onClick = { hideSheet {} },
            modifier = Modifier
                .align(Alignment.End)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(text = stringResource(R.string.cancel))
        }
    }
}
