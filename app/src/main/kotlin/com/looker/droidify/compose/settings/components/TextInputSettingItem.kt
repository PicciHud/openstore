package com.looker.droidify.compose.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.looker.droidify.R

@Composable
fun TextInputSettingItem(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf(value) }

    ActionSettingItem(
        title = title,
        description = value.ifEmpty { stringResource(R.string.unspecified) },
        onClick = {
            text = value
            showSheet = true
        },
    )

    SettingsBottomSheet(
        title = title,
        showSheet = showSheet,
        onDismiss = { showSheet = false },
    ) { hideSheet ->
        TextInputSheetContent(
            text = text,
            onTextChange = { text = it },
            onConfirm = { newValue ->
                hideSheet { onValueChange(newValue) }
            },
            onCancel = { hideSheet {} },
        )
    }
}

@Composable
private fun TextInputSheetContent(
    text: String,
    onTextChange: (String) -> Unit,
    onConfirm: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = 24.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onCancel) {
                Text(text = stringResource(R.string.cancel))
            }
            TextButton(onClick = { onConfirm(text) }) {
                Text(text = stringResource(R.string.ok))
            }
        }
    }
}
