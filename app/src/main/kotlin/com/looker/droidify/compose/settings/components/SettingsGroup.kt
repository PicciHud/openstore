package com.looker.droidify.compose.settings.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.looker.droidify.R
import com.looker.droidify.widget.Segment

class SettingsGroupScope internal constructor() {
    internal val settings = mutableListOf<@Composable () -> Unit>()

    /** Adds a row. Rows that are not shown must not be added: the ends of the group are round. */
    fun setting(content: @Composable () -> Unit) {
        settings += content
    }
}

/** A heading and its settings as a segmented group, like the rows of the app lists. */
fun LazyListScope.settingsGroup(
    @StringRes title: Int,
    content: SettingsGroupScope.() -> Unit,
) {
    val settings = SettingsGroupScope().apply(content).settings
    item { SettingHeader(title = stringResource(title)) }
    settings.forEachIndexed { index, setting ->
        item { SettingSegment(Segment.of(index, settings.size), setting) }
    }
}

/** The Compose version of `View.applySegment` (widget/Segments.kt), with the same sizes. */
@Composable
private fun SettingSegment(segment: Segment, content: @Composable () -> Unit) {
    val outer = dimensionResource(R.dimen.segment_corner_outer)
    val inner = dimensionResource(R.dimen.segment_corner_inner)
    val top = if (segment.roundTop) outer else inner
    val bottom = if (segment.roundBottom) outer else inner
    Surface(
        shape = RoundedCornerShape(top, top, bottom, bottom),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(
                top = if (segment.roundTop) 0.dp else dimensionResource(R.dimen.segment_gap),
            ),
        content = content,
    )
}
