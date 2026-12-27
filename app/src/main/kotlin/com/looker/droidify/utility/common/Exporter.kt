package com.looker.droidify.utility.common

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException
import java.io.OutputStream

interface Exporter<T> {

    suspend fun export(item: T, target: Uri)

    suspend fun import(target: Uri): T
}

/** A provider can return null on failure. Report both write and close errors to the caller. */
internal inline fun ContentResolver.writeBackup(target: Uri, write: (OutputStream) -> Unit) {
    val stream = openOutputStream(target, "wt") ?: throw IOException("Cannot open backup file")
    stream.use(write)
}
