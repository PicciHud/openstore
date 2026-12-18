package com.looker.droidify.widget

import android.view.LayoutInflater
import android.view.MenuItem
import androidx.appcompat.widget.Toolbar
import com.looker.droidify.R
import com.looker.droidify.databinding.ToolbarThemeButtonBinding
import com.looker.droidify.datastore.model.Theme
import com.looker.droidify.utility.common.extension.isLightTheme
import com.looker.droidify.utility.common.extension.performTickFeedback

/** Read the applied theme, since an explicit choice in Settings can override system night mode. */
internal fun Toolbar.addThemeToggle(onSelect: (Theme) -> Unit): MenuItem {
    val light = context.isLightTheme
    val button = ToolbarThemeButtonBinding.inflate(LayoutInflater.from(context), this, false).root
    if (!light) {
        button.setImageResource(R.drawable.ic_theme_sun)
        button.contentDescription = context.getString(R.string.switch_to_light_theme)
    }
    button.setOnClickListener {
        it.performTickFeedback()
        onSelect(if (light) Theme.DARK else Theme.LIGHT)
    }
    return menu.add(0, R.id.toolbar_theme, 2, button.contentDescription)
        .setActionView(button)
        .setShowAsActionFlags(MenuItem.SHOW_AS_ACTION_ALWAYS)
}
