package com.m57.hermescontrol.ui.common

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.Base64

/** Decodes a `data:` URL (or bare base64) into a bitmap; null when it is empty or not an image. */
internal fun decodeDataUriBitmap(dataUri: String?): ImageBitmap? {
    if (dataUri.isNullOrBlank()) return null
    val commaIdx = dataUri.indexOf(',')
    val base64Part = if (commaIdx >= 0) dataUri.substring(commaIdx + 1) else dataUri
    return runCatching {
        val bytes = Base64.getDecoder().decode(base64Part.trim())
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}
