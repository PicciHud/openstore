package com.looker.droidify.utility.common.extension

import android.app.NotificationManager
import android.app.job.JobScheduler
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.inputmethod.InputMethodManager
import androidx.annotation.AttrRes
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.content.res.use
import androidx.core.net.toUri
import com.looker.droidify.R
import com.looker.droidify.utility.common.log
import java.io.IOException

/** An unknown boot must never authorize reuse of APKs from a previous boot. */
internal fun Context.deviceBootCount(): Int {
    val count = try {
        Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1)
    } catch (e: SecurityException) {
        throw IOException("Cannot read the device boot count", e)
    }
    if (count < 0) throw IOException("Device boot count unavailable")
    return count
}

/** An explicit theme in Settings can override system night mode. */
internal val Context.isLightTheme: Boolean
    get() = obtainStyledAttributes(intArrayOf(androidx.appcompat.R.attr.isLightTheme))
        .use { it.getBoolean(0, true) }

inline val Context.clipboardManager: ClipboardManager?
    get() = getSystemService()

inline val Context.inputManager: InputMethodManager?
    get() = getSystemService()

inline val Context.jobScheduler: JobScheduler?
    get() = getSystemService()

inline val Context.notificationManager: NotificationManager?
    get() = getSystemService()

inline val Context.powerManager: PowerManager?
    get() = getSystemService()

fun Context.copyToClipboard(clip: String) {
    clipboardManager?.setPrimaryClip(ClipData.newPlainText(null, clip))
}

fun Context.openLink(url: String) {
    val intent = intent(Intent.ACTION_VIEW) {
        data = url.toUri()
    }
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        log("Failed to find dedicated app for $url, trying browser", "OpenLink", Log.WARN)
        // If no app found try to force open in browser
        intent.selector = intent(Intent.ACTION_VIEW) {
            data = "https://".toUri()
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            e.printStackTrace()
        }
    }
}

val Context.corneredBackground: Drawable
    get() = getDrawableCompat(R.drawable.background_border)

val Context.divider: Drawable
    get() = getDrawableFromAttr(android.R.attr.listDivider)

val Context.homeAsUp: Drawable
    get() = getDrawableFromAttr(android.R.attr.homeAsUpIndicator)

val Context.scrollbarThumb: Drawable
    get() = getDrawableFromAttr(android.R.attr.fastScrollThumbDrawable)

val Context.scrollbarTrack: Drawable
    get() = getDrawableFromAttr(android.R.attr.fastScrollTrackDrawable)

val Context.open: Drawable
    get() = getDrawableCompat(R.drawable.ic_launch)

val Context.selectableBackground: Drawable
    get() = getDrawableFromAttr(android.R.attr.selectableItemBackground)

val Context.camera: Drawable
    get() = getDrawableCompat(R.drawable.ic_image)

val Context.videoPlaceHolder: Drawable
    get() = getDrawableCompat(R.drawable.ic_video)

val Context.aspectRatio: Float
    get() = with(resources.displayMetrics) {
        val longSide = maxOf(widthPixels, heightPixels).toFloat()
        val shortSide = minOf(widthPixels, heightPixels).toFloat()
        if (shortSide > 0f) longSide / shortSide else 16f / 9f
    }

fun Context.getMutatedIcon(@DrawableRes id: Int): Drawable = getDrawableCompat(id).mutate()

private fun Context.getDrawableFromAttr(attrResId: Int): Drawable {
    val typedArray = obtainStyledAttributes(intArrayOf(attrResId))
    val resId = try {
        typedArray.getResourceId(0, 0)
    } finally {
        typedArray.recycle()
    }
    return getDrawableCompat(resId)
}

fun Context.getDrawableCompat(@DrawableRes resId: Int = R.drawable.background_border): Drawable =
    requireNotNull(
        AppCompatResources.getDrawable(
            this,
            resId,
        ),
    ) { "Cannot find drawable, ID: $resId" }

fun Context.getColorFromAttr(@AttrRes attrResId: Int): ColorStateList {
    val typedArray = obtainStyledAttributes(intArrayOf(attrResId))
    return try {
        typedArray.getColorStateList(0) ?: run {
            val resourceId = typedArray.getResourceId(0, 0)
            ContextCompat.getColorStateList(this, resourceId)!!
        }
    } finally {
        typedArray.recycle()
    }
}
