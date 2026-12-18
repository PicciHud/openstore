package com.looker.droidify.widget

import android.view.LayoutInflater
import android.view.MenuItem
import androidx.appcompat.widget.Toolbar
import androidx.core.content.res.use
import com.looker.droidify.R
import com.looker.droidify.databinding.ToolbarThemeButtonBinding
import com.looker.droidify.datastore.model.Theme

/** Read the applied theme, since an explicit choice in Settings can override system night mode. */
internal fun Toolbar.addThemeToggle(onSelect: (Theme) -> Unit): MenuItem {
    val light = context.obtainStyledAttributes(intArrayOf(androidx.appcompat.R.attr.isLightTheme))
        .use { it.getBoolean(0, true) }
    val button = ToolbarThemeButtonBinding.inflate(LayoutInflater.from(context), this, false).root
    if (!light) {
        button.setImageResource(R.drawable.ic_theme_sun)
        button.contentDescription = context.getString(R.string.switch_to_light_theme)
    }
    button.setOnClickListener { onSelect(if (light) Theme.DARK else Theme.LIGHT) }
    return menu.add(0, R.id.toolbar_theme, 2, button.contentDescription)
        .setActionView(button)
        .setShowAsActionFlags(MenuItem.SHOW_AS_ACTION_ALWAYS)
}
