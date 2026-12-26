@file:Suppress("DEPRECATION")

package com.looker.droidify.utility

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Parcelable

inline fun <reified T : Parcelable> Intent.getParcelableExtraCompat(key: String?): T? =
    // The typed overloads crash on Android 13 (API 33) because of an Android bug, so they are
    // used only from API 34; on API 33 the deprecated overloads are safe.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        getParcelableExtra(key, T::class.java)
    } else {
        getParcelableExtra(key)
    }

inline fun <reified T : Parcelable> Bundle.getParcelableCompat(key: String?): T? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        getParcelable(key, T::class.java)
    } else {
        getParcelable(key)
    }

inline fun <reified T : Parcelable> Bundle.getParcelableArrayListCompat(key: String?): ArrayList<T>? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        getParcelableArrayList(key, T::class.java)
    } else {
        getParcelableArrayList(key)
    }
