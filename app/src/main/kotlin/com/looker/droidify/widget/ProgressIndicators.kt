package com.looker.droidify.widget

import androidx.core.view.isVisible
import com.google.android.material.progressindicator.LinearProgressIndicator

/**
 * Shows [percent] (0-100), or an indeterminate indicator when it is null. The indicator is hidden
 * while its mode changes, as Material Components require.
 */
fun LinearProgressIndicator.showProgress(percent: Int?) {
    val indeterminate = percent == null
    if (isIndeterminate != indeterminate) {
        isVisible = false
        isIndeterminate = indeterminate
    }
    if (percent != null) setProgressCompat(percent, true)
    isVisible = true
}
