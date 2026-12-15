package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ImageCodec {
    private val bitmapCache = object : LruCache<String, Bitmap>(64) {}

    fun uriToCompressedBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = 220,
        maxChars: Int = 140_000
    ): String? {
        val bitmap = decodeScaledBitmapFromUri(context, uri, maxDimension) ?: return null
        var quality = 82
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 12
        } while (bytes.size * 4 / 3 > maxChars && quality >= 30)

        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return if (encoded.length <= maxChars) "data:image/jpeg;base64,$encoded" else null
    }

    fun decodeScaledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1600
    ): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return null

            var sampleSize = 1
            while (max(origW / sampleSize, origH / sampleSize) > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val maxSide = max(decoded.width, decoded.height)
            if (maxSide <= maxDimension) {
                decoded
            } else {
                val scale = maxDimension.toFloat() / maxSide.toFloat()
                val w = (decoded.width * scale).roundToInt().coerceAtLeast(1)
                val h = (decoded.height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, w, h, true)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun base64ToBitmap(dataUri: String?): Bitmap? {
        if (dataUri.isNullOrBlank()) return null
        val cacheKey = dataUri.hashCode().toString() + "_" + dataUri.length
        bitmapCache.get(cacheKey)?.let { return it }
        return try {
            val pureBase64 = dataUri.substringAfter("base64,", dataUri)
            val bytes = Base64.decode(pureBase64, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) {
                bitmapCache.put(cacheKey, bmp)
            }
            bmp
        } catch (_: Exception) {
            null
        }
    }

    fun base64ToImageBitmap(dataUri: String?): ImageBitmap? {
        return base64ToBitmap(dataUri)?.asImageBitmap()
    }
}
