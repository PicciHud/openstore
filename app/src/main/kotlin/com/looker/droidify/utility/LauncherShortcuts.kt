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
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.looker.droidify.BuildConfig
import com.looker.droidify.MainActivity
import com.looker.droidify.R

/**
 * Launcher shortcuts: a long press on the app icon offers Search and Updates.
 * Dynamic shortcuts, not the static XML ones: the intent action derives from the applicationId,
 * so the debug build (with its .debug suffix) gets the same working shortcuts as the release.
 * Shortcuts need API 25; on API 24 there is nothing to publish.
 *
 * The caller runs this once per process, off the main thread. Nothing is written, and no icon
 * bitmap is drawn, when the live shortcuts already match the current configuration.
 */
fun reportLauncherShortcuts(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return
    val manager = context.getSystemService(ShortcutManager::class.java) ?: return
    ShortcutPublisher(manager).ensurePublished(context)
}

/**
 * Identifies the published icon generation: bump it whenever the shortcut artwork changes, so
 * the mismatch republishes the shortcuts exactly once.
 */
internal const val ICON_MARKER = "openstore.icon.v1"

private const val ICON_MARKER_PREFIX = "openstore.icon."
private const val ID_SEARCH = "search"
private const val ID_UPDATES = "updates"

/** Everything the skip check compares, without drawing the icons. */
internal data class ShortcutConfig(
    val id: String,
    val shortLabel: String,
    val longLabel: String,
    val action: String,
    val className: String?,
    val checkUpdates: Boolean,
    val iconMarker: String?,
)

/** The shortcuts the app wants live: labels and intents only, cheap to build before any icon. */
internal fun desiredConfigs(context: Context): List<ShortcutConfig> = listOf(
    ShortcutConfig(
        id = ID_SEARCH,
        shortLabel = context.getString(R.string.search),
        longLabel = context.getString(R.string.search),
        action = MainActivity.ACTION_SEARCH,
        className = MainActivity::class.java.name,
        checkUpdates = false,
        iconMarker = ICON_MARKER,
    ),
    ShortcutConfig(
        id = ID_UPDATES,
        shortLabel = context.getString(R.string.updates),
        longLabel = context.getString(R.string.updates),
        action = MainActivity.ACTION_UPDATES,
        className = MainActivity::class.java.name,
        checkUpdates = true,
        iconMarker = ICON_MARKER,
    ),
)

/**
 * True when the shortcuts with the app's own ids are not exactly [desired]: then, and only
 * then, publish. Shortcuts published by something else in this package are ignored: debug
 * builds include LeakCanary, which adds its own "Leaks" shortcut and keeps it up to date.
 */
internal fun needsPublication(existing: List<ShortcutConfig>, desired: List<ShortcutConfig>): Boolean {
    val ids = desired.map { it.id }.toSet()
    val ours = existing.filter { it.id in ids }
    if (ours.size != desired.size) return true
    for (config in desired) {
        val live = ours.firstOrNull { it.id == config.id } ?: return true
        if (live != config) return true
    }
    return false
}

/** The live shortcuts as the skip check sees them. */
@RequiresApi(Build.VERSION_CODES.N_MR1)
internal fun ShortcutInfo.toConfig() = ShortcutConfig(
    id = id,
    shortLabel = shortLabel?.toString().orEmpty(),
    longLabel = longLabel?.toString().orEmpty(),
    action = intent?.action.orEmpty(),
    className = intent?.component?.className,
    checkUpdates = intent?.getBooleanExtra(MainActivity.EXTRA_CHECK_UPDATES, false) == true,
    iconMarker = categories?.firstOrNull { it.startsWith(ICON_MARKER_PREFIX) },
)

/**
 * Publishes the dynamic shortcuts only when they no longer match the current configuration.
 * The icon marker rides in the shortcut categories, which the system keeps with the shortcut:
 * a new icon generation is then detected without extra stored state.
 */
@RequiresApi(Build.VERSION_CODES.N_MR1)
internal class ShortcutPublisher(private val manager: ShortcutManager) {

    /** How many times this instance wrote the shortcuts. */
    var publications = 0
        private set

    fun ensurePublished(context: Context) {
        val desired = desiredConfigs(context)
        val existing = manager.dynamicShortcuts.map { it.toConfig() }
        if (!needsPublication(existing, desired)) {
            debugLog("unchanged")
            return
        }
        // A debug build prints both sides of the comparison, so one logcat line pair shows
        // which field the live system keeps differently from the publication.
        debugLog("publishing, existing=$existing")
        debugLog("publishing, desired=$desired")
        try {
            // Replace only the app's own shortcuts, by id: a whole-list write would also
            // remove the ones published by LeakCanary in this package in a debug build.
            manager.removeDynamicShortcuts(desired.map { it.id })
            manager.addDynamicShortcuts(desired.map { it.toShortcutInfo(context) })
            publications++
            debugLog("published")
        } catch (e: IllegalStateException) {
            // The system rate limits ShortcutManager writes: the previous publication stays.
            Log.w(TAG, "not published: $e")
        }
    }

    private fun debugLog(state: String) {
        if (BuildConfig.DEBUG) Log.i(TAG, state)
    }

    private companion object {
        const val TAG = "LauncherShortcuts"
    }
}

@RequiresApi(Build.VERSION_CODES.N_MR1)
private fun ShortcutConfig.toShortcutInfo(context: Context): ShortcutInfo {
    val intent = Intent(context, MainActivity::class.java).setAction(action)
    if (checkUpdates) intent.putExtra(MainActivity.EXTRA_CHECK_UPDATES, true)
    return ShortcutInfo.Builder(context, id)
        .setShortLabel(shortLabel)
        .setLongLabel(longLabel)
        .setCategories(setOf(requireNotNull(iconMarker)))
        .setIcon(shortcutIcon(context, iconRes()))
        .setIntent(intent)
        .build()
}

private fun ShortcutConfig.iconRes(): Int = when (id) {
    ID_SEARCH -> R.drawable.ic_search
    ID_UPDATES -> R.drawable.ic_new_releases
    else -> throw IllegalArgumentException("Unknown shortcut id: $id")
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
