package com.looker.droidify.compose.settings.components

import android.content.Context
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.looker.droidify.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Third-party license notices shipped in `res/raw/third_party_notices.txt` (R-54). */
internal fun Context.readThirdPartyNotices(): String =
    resources.openRawResource(R.raw.third_party_notices).bufferedReader().use { it.readText() }

@Composable
fun LicensesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val notices by produceState(initialValue = "") {
        value = withContext(Dispatchers.IO) { context.readThirdPartyNotices() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) }
        },
        title = { Text(stringResource(R.string.third_party_licenses)) },
        text = {
            Text(
                text = notices,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
    )
}
