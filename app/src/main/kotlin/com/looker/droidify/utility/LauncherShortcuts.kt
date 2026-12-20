package com.looker.droidify.utility

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Icon
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.looker.droidify.MainActivity
import com.looker.droidify.R

/**
 * Launcher shortcuts: a long press on the app icon offers Search and Updates.
 * Dynamic shortcuts, not the static XML ones: the intent action derives from the applicationId,
 * so the debug build (with its .debug suffix) gets the same working shortcuts as the release.
 * Shortcuts need API 25; on API 24 there is nothing to publish.
 */
fun reportLauncherShortcuts(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return
    reportLauncherShortcutsApi25(context)
}

@RequiresApi(Build.VERSION_CODES.N_MR1)
private fun reportLauncherShortcutsApi25(context: Context) {
    val manager = context.getSystemService(ShortcutManager::class.java) ?: return
    manager.dynamicShortcuts = listOf(
        shortcut(context, "search", R.string.search, R.drawable.ic_search, MainActivity.ACTION_SEARCH),
        shortcut(
            context,
            "updates",
            R.string.updates,
            R.drawable.ic_new_releases,
            MainActivity.ACTION_UPDATES,
            checkUpdates = true,
        ),
    )
}

@RequiresApi(Build.VERSION_CODES.N_MR1)
private fun shortcut(
    context: Context,
    id: String,
    label: Int,
    icon: Int,
    action: String,
    checkUpdates: Boolean = false,
): ShortcutInfo {
    val intent = Intent(context, MainActivity::class.java).setAction(action)
    if (checkUpdates) intent.putExtra(MainActivity.EXTRA_CHECK_UPDATES, true)
    return ShortcutInfo.Builder(context, id)
        .setShortLabel(context.getString(label))
        .setLongLabel(context.getString(label))
        .setIcon(shortcutIcon(context, icon))
        .setIntent(intent)
        .build()
}

/**
 * Shortcut icons are rendered to a bitmap here: the launcher loads them in its own context,
 * where the theme attributes of these vector drawables (android:tint="?attr/...") do not
 * resolve. The white glyph would also be invisible on a light launcher background, so it is
 * drawn on a filled circle in the green of the launcher artwork, visible on light and dark.
 */
@RequiresApi(Build.VERSION_CODES.N_MR1)
private fun shortcutIcon(context: Context, drawableRes: Int): Icon {
    val size = (48 * context.resources.displayMetrics.density).toInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).run {
        drawCircle(
            size / 2f,
            size / 2f,
            size / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SHORTCUT_ICON_BACKGROUND },
        )
        val drawable = requireNotNull(ContextCompat.getDrawable(context, drawableRes)).mutate()
        DrawableCompat.setTint(drawable, Color.WHITE)
        val inset = (size * 0.2f).toInt()
        drawable.setBounds(inset, inset, size - inset, size - inset)
        drawable.draw(this)
    }
    return Icon.createWithBitmap(bitmap)
}

/** The green of the launcher foreground artwork. */
private const val SHORTCUT_ICON_BACKGROUND = 0xFF53C48E.toInt()
