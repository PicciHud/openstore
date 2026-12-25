package com.looker.droidify.compose.settings.components

import android.content.Context
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.looker.droidify.R
import com.looker.droidify.content.ProductPreferences
import com.looker.droidify.utility.common.extension.getPackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class ExcludedApp(val packageName: String, val label: String)

/** The apps kept out of automatic updates (switch on the app page), by name. */
private fun Context.excludedApps(packageNames: List<String>): List<ExcludedApp> =
    packageNames.map { packageName ->
        val label = packageManager.getPackageInfoCompat(packageName, 0)
            ?.applicationInfo?.loadLabel(packageManager)?.toString()
        ExcludedApp(packageName, label ?: packageName)
    }.sortedBy { it.label.lowercase() }

/**
 * Settings entry under automatic updates: how many apps are kept out of them, and a list where
 * unticking an app puts it back.
 */
@Composable
fun AutoUpdateExclusionsItem(enabled: Boolean) {
    val context = LocalContext.current
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    // Read at once, so the row does not change after it appears. Only the sheet needs the labels.
    val excluded = remember(reload) { ProductPreferences.excludedFromAutoUpdate() }
    ActionSettingItem(
        title = stringResource(R.string.auto_update_exclusions),
        description = if (excluded.isEmpty()) {
            stringResource(R.string.auto_update_exclusions_none)
        } else {
            pluralStringResource(R.plurals.auto_update_exclusions_count, excluded.size, excluded.size)
        },
        onClick = { showSheet = true },
        enabled = enabled && excluded.isNotEmpty(),
    )
    SettingsBottomSheet(
        title = stringResource(R.string.auto_update_exclusions),
        showSheet = showSheet && excluded.isNotEmpty(),
        onDismiss = {
            showSheet = false
            reload++
        },
    ) { hideSheet ->
        if (excluded.isNotEmpty()) {
            val apps by produceState<List<ExcludedApp>?>(initialValue = null, excluded) {
                value = withContext(Dispatchers.IO) { context.excludedApps(excluded) }
            }
            apps?.let {
                ExclusionsSheetContent(
                    apps = it,
                    onConfirm = { hideSheet {} },
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.ExclusionsSheetContent(
    apps: List<ExcludedApp>,
    onConfirm: () -> Unit,
) {
    val checked = remember(apps) {
        mutableStateMapOf<String, Boolean>().apply { apps.forEach { put(it.packageName, true) } }
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 400.dp)
            .padding(horizontal = 24.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.auto_update_exclusions_hint),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        items(apps, key = { it.packageName }) { app ->
            val isChecked = checked[app.packageName] ?: true
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = isChecked, role = Role.Checkbox) { value ->
                        checked[app.packageName] = value
                        ProductPreferences[app.packageName] =
                            ProductPreferences[app.packageName]
                                .copy(excludeFromAutoUpdate = value)
                    },
            ) {
                Checkbox(checked = isChecked, onCheckedChange = null)
                Text(text = app.label, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
    TextButton(
        onClick = onConfirm,
        modifier = Modifier
            .align(Alignment.End)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(text = stringResource(R.string.ok))
    }
}
