package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class CompressedImageResult(
    val base64: String,
    val aspectRatio: Double,
    val previewBytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CompressedImageResult) return false
        return base64 == other.base64 && aspectRatio == other.aspectRatio
    }

    override fun hashCode(): Int = 31 * base64.hashCode() + aspectRatio.hashCode()
}

object ImageCompressor {
    // Firestore 1 MiB सीमा से सुरक्षित नीचे (UTF-8 Base64 बाइट कैप)
    const val MAX_BASE64_BYTES = 650_000
    const val MAX_AVATAR_BASE64_BYTES = 180_000

    private val bitmapCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L) / 8L).toInt().coerceAtLeast(4096)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    suspend fun compressUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 960,
        maxBase64Bytes: Int = MAX_BASE64_BYTES,
        initialQuality: Int = 82
    ): Result<CompressedImageResult> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.applicationContext.contentResolver

            val rotated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(resolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val w = info.size.width
                    val h = info.size.height
                    val largest = max(w, h)
                    if (largest > maxDimension) {
                        val ratio = maxDimension.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (w * ratio).roundToInt().coerceAtLeast(1),
                            (h * ratio).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }
                require(boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                    "फ़ोटो नहीं पढ़ी जा सकी।"
                }
                var inSampleSize = 1
                val largestSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
                while ((largestSide / inSampleSize) > maxDimension * 2) {
                    inSampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    this.inSampleSize = inSampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: error("अमान्य इमेज फ़ॉर्मेट।")
            }

            val currentMax = max(rotated.width, rotated.height)
            val scaled = if (currentMax > maxDimension) {
                val ratio = maxDimension.toFloat() / currentMax.toFloat()
                val newW = (rotated.width * ratio).roundToInt().coerceAtLeast(1)
                val newH = (rotated.height * ratio).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(rotated, newW, newH, true)
                    .also { if (it !== rotated) rotated.recycle() }
            } else {
                rotated
            }

            val aspectRatio = (scaled.width.toDouble() / scaled.height.toDouble())
                .coerceIn(0.45, 2.2)

            var quality = initialQuality
            var encoded = ""
            var finalBytes = ByteArray(0)

            while (quality >= 35) {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val bytes = out.toByteArray()
                val candidate = Base64.encodeToString(bytes, Base64.NO_WRAP)
                if (candidate.toByteArray(Charsets.UTF_8).size <= maxBase64Bytes) {
                    encoded = candidate
                    finalBytes = bytes
                    break
                }
                quality -= 12
            }
            scaled.recycle()

            require(encoded.isNotEmpty()) {
                "फ़ोटो बहुत बड़ी है (${maxBase64Bytes / 1000} KB सीमा)। कृपया छोटी फ़ोटो चुनें या HTTPS इमेज लिंक दें।"
            }

            CompressedImageResult(
                base64 = encoded,
                aspectRatio = aspectRatio,
                previewBytes = finalBytes
            )
        }
    }

    suspend fun decodeBase64(base64: String): Bitmap? = withContext(Dispatchers.Default) {
        if (base64.isBlank()) return@withContext null
        val cacheKey = if (base64.length > 64) {
            "${base64.length}_${base64.substring(0, 32)}_${base64.takeLast(32)}"
        } else {
            base64
        }
        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }
        return@withContext try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bitmap != null) {
                bitmapCache.put(cacheKey, bitmap)
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }
}
