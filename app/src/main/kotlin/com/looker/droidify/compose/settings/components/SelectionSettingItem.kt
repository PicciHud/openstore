package com.looker.droidify.compose.settings.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.looker.droidify.widget.Segment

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
        showCloseButton = true,
        onDismiss = { showSheet = false },
    ) { hideSheet ->
        // Lazy: the language list is long and made the sheet open late.
        LazyColumn(
            modifier = Modifier.weight(1f, fill = false).selectableGroup(),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            itemsIndexed(values) { index, value ->
                val selected = value == selectedValue
                SelectionRow(
                    label = valueToString(value),
                    selected = selected,
                    segment = Segment.of(index, values.size),
                    modifier = Modifier.selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { hideSheet { onValueSelected(value) } },
                    ),
                )
            }
        }
    }
}
