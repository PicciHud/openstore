package com.looker.droidify.compose.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.looker.droidify.R
import com.looker.droidify.widget.Segment

/** The caller supplies selectable or toggleable semantics for the whole row. */
@Composable
internal fun SelectionRow(
    label: String,
    selected: Boolean,
    segment: Segment,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    SettingSegment(
        segment = segment,
        color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
    ) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(painter = painterResource(R.drawable.ic_check), contentDescription = null)
            }
        }
    }
}
