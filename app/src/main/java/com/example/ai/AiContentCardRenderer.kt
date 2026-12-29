package com.example.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.abs

/**
 * Renders crisp gradient avatars and visual poster artwork for AI-generated
 * posts and vertical reels directly on-device so every upload renders cleanly
 * with zero broken URLs.
 */
object AiContentCardRenderer {

    private val avatarCache = mutableMapOf<String, String>()

    fun renderAvatarBase64(creator: AiCreatorProfile): String {
        avatarCache[creator.userId]?.let { return it }
        val size = 200
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                creator.accentStartHex.toInt(),
                creator.accentEndHex.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        // Subtle inner ring
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(65, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawCircle(size / 2f, size / 2f, size * 0.40f, ringPaint)

        // Soft glow bubble
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(40, 255, 255, 255)
        }
        canvas.drawCircle(size * 0.25f, size * 0.22f, size * 0.26f, orbPaint)

        // Center emoji / symbol
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 78f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val yOffset = (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(creator.badgeEmoji, size / 2f, size / 2f - yOffset, textPaint)

        val encoded = encodeJpegBase64(bmp, quality = 76)
        bmp.recycle()
        avatarCache[creator.userId] = encoded
        return encoded
    }

    fun renderPostArtworkBase64(
        creator: AiCreatorProfile,
        headline: String,
        bodySnippet: String,
        isReel: Boolean,
        seed: Int = headline.hashCode()
    ): Pair<String, Double> {
        val width = 720
        val height = if (isReel) 960 else 720
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Rich multi-stop gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(
                    creator.accentStartHex.toInt(),
                    blendColors(creator.accentStartHex.toInt(), creator.accentEndHex.toInt(), 0.55f),
                    darken(creator.accentEndHex.toInt(), 0.72f)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Decorative translucent orbs seeded per post for visual variety
        val s = abs(seed)
        val orbPaint1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, 255, 255, 255)
        }
        canvas.drawCircle(
            width * (0.18f + (s % 60) / 100f),
            height * (0.14f + ((s / 7) % 30) / 100f),
            190f + (s % 90),
            orbPaint1
        )
        val orbPaint2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(28, 255, 255, 255)
        }
        canvas.drawCircle(
            width * (0.82f - ((s / 13) % 50) / 100f),
            height * (0.82f - ((s / 19) % 25) / 100f),
            220f + ((s / 3) % 80),
            orbPaint2
        )

        // Dark readability vignette at bottom
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, height * 0.2f, 0f, height.toFloat(),
                intArrayOf(Color.argb(20, 0, 0, 0), Color.argb(140, 10, 10, 20)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)

        // Top provider pill
        val pillText = if (isReel) {
            "▶ REEL · ${creator.provider}"
        } else {
            "${creator.badgeEmoji} ${creator.provider}"
        }
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pillWidth = pillTextPaint.measureText(pillText) + 52f
        val pillRect = RectF(52f, 54f, 52f + pillWidth, 108f)
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 255, 255, 255)
        }
        canvas.drawRoundRect(pillRect, 30f, 30f, pillBg)
        canvas.drawText(pillText, 78f, 90f, pillTextPaint)

        // Subtle glass panel framing the Hindi quote/headline
        val cardTop = if (isReel) height * 0.25f else height * 0.23f
        val cardBottom = if (isReel) height * 0.77f else height * 0.78f
        val cardRect = RectF(48f, cardTop, width - 48f, cardBottom)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, 12, 12, 24)
        }
        canvas.drawRoundRect(cardRect, 36f, 36f, cardPaint)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(60, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(cardRect, 36f, 36f, borderPaint)

        // Headline text
        val contentWidth = (width - 172)
        val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (isReel) 52f else 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(8f, 0f, 3f, Color.argb(120, 0, 0, 0))
        }
        val cleanHeadline = headline.trim().ifBlank { creator.displayName }
        val headlineLayout = StaticLayout.Builder
            .obtain(cleanHeadline, 0, cleanHeadline.length, headlinePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(10f, 1.08f)
            .setMaxLines(4)
            .build()

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val cleanBody = bodySnippet.trim().take(120)
        val bodyLayout = StaticLayout.Builder
            .obtain(cleanBody, 0, cleanBody.length, bodyPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(8f, 1.1f)
            .setMaxLines(3)
            .build()

        val totalTextHeight = headlineLayout.height + 28 + bodyLayout.height
        val startY = cardTop + (cardRect.height() - totalTextHeight) / 2f

        canvas.save()
        canvas.translate(86f, startY)
        headlineLayout.draw(canvas)
        canvas.translate(0f, headlineLayout.height + 28f)
        bodyLayout.draw(canvas)
        canvas.restore()

        // Footer branding
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 255, 255, 255)
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subFooterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 255, 255, 255)
            textSize = 22f
        }
        canvas.drawText("@${creator.username}", 54f, height - 76f, footerPaint)
        val modeNote = if (creator.isNativeGemini) {
            "मॉडल: ${creator.modelId} · छविग्राम AI"
        } else {
            "${creator.modelName} शैली · छविग्राम AI"
        }
        canvas.drawText(modeNote, 54f, height - 42f, subFooterPaint)

        val encoded = encodeJpegBase64(bmp, quality = 78)
        bmp.recycle()
        return encoded to (width.toDouble() / height.toDouble())
    }

    private fun encodeJpegBase64(bitmap: Bitmap, quality: Int): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun blendColors(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt()
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt()
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt()
        return Color.rgb(r, g, b)
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
