package com.example.keyboard.emoji

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

enum class EmojiMixStyle(val label: String) {
    MASHUP_BADGE("Mashup"),
    ROYAL_CROWN("Crown"),
    AURA_BURST("Aura"),
    SPLIT_DUO("Split Duo"),
    ORBIT_RING("Orbit"),
    POLAROID("Card")
}

data class EmojiKitchenRecipe(
    val leftEmoji: String,
    val rightEmoji: String,
    val title: String,
    val style: EmojiMixStyle = EmojiMixStyle.MASHUP_BADGE
)

/**
 * Renders custom high-resolution die-cut Emoji Kitchen sticker PNGs locally on Canvas,
 * supporting any combination of two emojis across 6 visual mashup styles.
 */
object EmojiKitchenEngine {

    val featuredRecipes: List<EmojiKitchenRecipe> = listOf(
        EmojiKitchenRecipe("😂", "🔥", "Laughing Fire", EmojiMixStyle.AURA_BURST),
        EmojiKitchenRecipe("😍", "🐱", "Love Kitty", EmojiMixStyle.MASHUP_BADGE),
        EmojiKitchenRecipe("😭", "👑", "Drama Queen", EmojiMixStyle.ROYAL_CROWN),
        EmojiKitchenRecipe("😎", "🌙", "Night Boss", EmojiMixStyle.ORBIT_RING),
        EmojiKitchenRecipe("🤖", "❤️", "Robo Love", EmojiMixStyle.SPLIT_DUO),
        EmojiKitchenRecipe("🍕", "👽", "Space Pizza", EmojiMixStyle.AURA_BURST),
        EmojiKitchenRecipe("🥳", "🚀", "Launch Party", EmojiMixStyle.POLAROID),
        EmojiKitchenRecipe("🥺", "🌸", "Soft Bloom", EmojiMixStyle.ORBIT_RING),
        EmojiKitchenRecipe("🤯", "⚡", "Shock Wave", EmojiMixStyle.AURA_BURST),
        EmojiKitchenRecipe("☕", "💻", "Code Fuel", EmojiMixStyle.SPLIT_DUO),
        EmojiKitchenRecipe("🫶", "✨", "Pure Vibes", EmojiMixStyle.MASHUP_BADGE),
        EmojiKitchenRecipe("🐸", "👑", "Meme King", EmojiMixStyle.ROYAL_CROWN)
    )

    val quickBaseEmojis: List<String> = listOf(
        "😂", "😍", "🥰", "😎", "😭", "🤯", "🥳", "🥺", "😤", "🤣",
        "😱", "😴", "🥶", "🥵", "😇", "😈", "👻", "🤖", "👽", "💀",
        "🐱", "🐶", "🐼", "🐸", "🦁", "🦄", "🦋", "🐝", "🌹", "🌸"
    )

    val quickMixEmojis: List<String> = listOf(
        "🔥", "❤️", "💖", "✨", "👑", "⚡", "🌈", "🌙", "⭐", "🎉",
        "🚀", "💎", "🍕", "☕", "🎂", "🍀", "🎵", "💡", "🫶", "💯",
        "❄️", "☀️", "🌊", "🎈", "🦋", "💫", "🧿", "🇵🇰", "🎨", "🏆"
    )

    private val palettes = listOf(
        Pair(Color.parseColor("#6366F1"), Color.parseColor("#06B6D4")),
        Pair(Color.parseColor("#EC4899"), Color.parseColor("#F59E0B")),
        Pair(Color.parseColor("#10B981"), Color.parseColor("#3B82F6")),
        Pair(Color.parseColor("#EF4444"), Color.parseColor("#F97316")),
        Pair(Color.parseColor("#8B5CF6"), Color.parseColor("#EC4899")),
        Pair(Color.parseColor("#0EA5E9"), Color.parseColor("#2DD4BF"))
    )

    fun pickPalette(leftEmoji: String, rightEmoji: String): Pair<Int, Int> {
        val hash = abs((leftEmoji + rightEmoji).hashCode())
        return palettes[hash % palettes.size]
    }

    fun renderStickerBitmap(
        leftEmoji: String,
        rightEmoji: String,
        style: EmojiMixStyle = EmojiMixStyle.MASHUP_BADGE,
        sizePx: Int = 512
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = sizePx.toFloat()
        val h = sizePx.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val (c1, c2) = pickPalette(leftEmoji, rightEmoji)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            setStyle(Paint.Style.FILL)
            setShadowLayer(w * 0.032f, 0f, w * 0.015f, Color.argb(95, 0, 0, 0))
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
        }

        when (style) {
            EmojiMixStyle.MASHUP_BADGE -> {
                // Die-cut white circle + soft gradient badge + overlapping hero & secondary emoji
                canvas.drawCircle(cx, cy, w * 0.43f, borderPaint)
                bgPaint.shader = LinearGradient(0f, 0f, w, h, c1, c2, Shader.TileMode.CLAMP)
                canvas.drawCircle(cx, cy, w * 0.39f, bgPaint)

                drawAccentSparkles(canvas, w, h, Color.argb(145, 255, 255, 255))

                emojiPaint.textSize = w * 0.46f
                canvas.drawText(leftEmoji, cx - w * 0.08f, cy + w * 0.16f, emojiPaint)

                // Small die-cut badge for second emoji
                val bx = cx + w * 0.19f
                val by = cy + w * 0.17f
                canvas.drawCircle(bx, by, w * 0.18f, borderPaint)
                val innerBadge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c2 }
                canvas.drawCircle(bx, by, w * 0.155f, innerBadge)
                emojiPaint.textSize = w * 0.21f
                canvas.drawText(rightEmoji, bx, by + w * 0.075f, emojiPaint)
            }

            EmojiMixStyle.ROYAL_CROWN -> {
                // Thick rounded pill + big hero emoji with second emoji perched above
                val rect = RectF(w * 0.09f, h * 0.08f, w * 0.91f, h * 0.92f)
                canvas.drawRoundRect(rect, w * 0.24f, w * 0.24f, borderPaint)
                val inner = RectF(w * 0.13f, h * 0.12f, w * 0.87f, h * 0.88f)
                bgPaint.shader = LinearGradient(0f, 0f, w, h, c2, c1, Shader.TileMode.CLAMP)
                canvas.drawRoundRect(inner, w * 0.20f, w * 0.20f, bgPaint)

                emojiPaint.textSize = w * 0.48f
                canvas.drawText(leftEmoji, cx, cy + w * 0.28f, emojiPaint)

                canvas.save()
                canvas.rotate(-12f, cx, cy - w * 0.18f)
                emojiPaint.textSize = w * 0.28f
                canvas.drawText(rightEmoji, cx, cy - w * 0.08f, emojiPaint)
                canvas.restore()
            }

            EmojiMixStyle.AURA_BURST -> {
                canvas.drawCircle(cx, cy, w * 0.43f, borderPaint)
                bgPaint.shader = RadialGradient(
                    cx, cy, w * 0.42f,
                    intArrayOf(Color.WHITE, c1, c2),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, w * 0.39f, bgPaint)

                val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(65, 255, 255, 255)
                    strokeWidth = w * 0.025f
                    strokeCap = Paint.Cap.ROUND
                }
                for (i in 0 until 12) {
                    val angle = Math.toRadians(i * 30.0)
                    val sx = cx + (Math.cos(angle) * w * 0.18f).toFloat()
                    val sy = cy + (Math.sin(angle) * w * 0.18f).toFloat()
                    val ex = cx + (Math.cos(angle) * w * 0.36f).toFloat()
                    val ey = cy + (Math.sin(angle) * w * 0.36f).toFloat()
                    canvas.drawLine(sx, sy, ex, ey, rayPaint)
                }

                emojiPaint.textSize = w * 0.36f
                canvas.drawText(leftEmoji, cx - w * 0.14f, cy + w * 0.11f, emojiPaint)
                canvas.drawText(rightEmoji, cx + w * 0.14f, cy + w * 0.16f, emojiPaint)
            }

            EmojiMixStyle.SPLIT_DUO -> {
                val rect = RectF(w * 0.07f, h * 0.18f, w * 0.93f, h * 0.82f)
                canvas.drawRoundRect(rect, w * 0.18f, w * 0.18f, borderPaint)

                val inner = RectF(w * 0.105f, h * 0.215f, w * 0.895f, h * 0.785f)
                bgPaint.shader = LinearGradient(inner.left, inner.top, inner.right, inner.bottom, c1, c2, Shader.TileMode.CLAMP)
                canvas.drawRoundRect(inner, w * 0.15f, w * 0.15f, bgPaint)

                val plusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textAlign = Paint.Align.CENTER
                    textSize = w * 0.13f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                emojiPaint.textSize = w * 0.33f
                canvas.drawText(leftEmoji, w * 0.30f, cy + w * 0.115f, emojiPaint)
                canvas.drawText("+", cx, cy + w * 0.05f, plusPaint)
                canvas.drawText(rightEmoji, w * 0.70f, cy + w * 0.115f, emojiPaint)
            }

            EmojiMixStyle.ORBIT_RING -> {
                canvas.drawCircle(cx, cy, w * 0.43f, borderPaint)
                bgPaint.shader = LinearGradient(0f, 0f, w, h, Color.parseColor("#0F172A"), c1, Shader.TileMode.CLAMP)
                canvas.drawCircle(cx, cy, w * 0.39f, bgPaint)

                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(175, 255, 255, 255)
                    setStyle(Paint.Style.STROKE)
                    strokeWidth = w * 0.018f
                }
                canvas.save()
                canvas.rotate(-18f, cx, cy)
                canvas.drawOval(RectF(cx - w * 0.32f, cy - w * 0.13f, cx + w * 0.32f, cy + w * 0.13f), ringPaint)
                canvas.restore()

                emojiPaint.textSize = w * 0.42f
                canvas.drawText(leftEmoji, cx, cy + w * 0.15f, emojiPaint)
                emojiPaint.textSize = w * 0.22f
                canvas.drawText(rightEmoji, cx + w * 0.23f, cy - w * 0.15f, emojiPaint)
                emojiPaint.textSize = w * 0.16f
                canvas.drawText(rightEmoji, cx - w * 0.24f, cy + w * 0.21f, emojiPaint)
            }

            EmojiMixStyle.POLAROID -> {
                canvas.save()
                canvas.rotate(-3f, cx, cy)
                val frame = RectF(w * 0.11f, h * 0.08f, w * 0.89f, h * 0.92f)
                canvas.drawRoundRect(frame, w * 0.08f, w * 0.08f, borderPaint)

                val photo = RectF(w * 0.16f, h * 0.13f, w * 0.84f, h * 0.71f)
                bgPaint.shader = LinearGradient(photo.left, photo.top, photo.right, photo.bottom, c1, c2, Shader.TileMode.CLAMP)
                canvas.drawRoundRect(photo, w * 0.05f, w * 0.05f, bgPaint)

                emojiPaint.textSize = w * 0.34f
                canvas.drawText(leftEmoji, cx - w * 0.11f, h * 0.52f, emojiPaint)
                emojiPaint.textSize = w * 0.28f
                canvas.drawText(rightEmoji, cx + w * 0.15f, h * 0.55f, emojiPaint)

                val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1E293B")
                    textAlign = Paint.Align.CENTER
                    textSize = w * 0.075f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText("$leftEmoji + $rightEmoji", cx, h * 0.84f, captionPaint)
                canvas.restore()
            }
        }
        return bitmap
    }

    private fun drawAccentSparkles(canvas: Canvas, w: Float, h: Float, color: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textAlign = Paint.Align.CENTER
            textSize = w * 0.09f
        }
        canvas.drawText("✦", w * 0.22f, h * 0.26f, paint)
        canvas.drawText("✦", w * 0.79f, h * 0.29f, paint)
        paint.textSize = w * 0.065f
        canvas.drawText("•", w * 0.24f, h * 0.77f, paint)
    }

    fun saveStickerToFile(
        context: Context,
        leftEmoji: String,
        rightEmoji: String,
        style: EmojiMixStyle
    ): File {
        val dir = File(context.cacheDir, "rich_stickers").apply { mkdirs() }
        // Keep cache tidy
        dir.listFiles()?.let { files ->
            if (files.size > 40) {
                files.sortedBy { it.lastModified() }.take(files.size - 30).forEach { runCatching { it.delete() } }
            }
        }
        val key = abs("${leftEmoji}_${rightEmoji}_${style.name}".hashCode())
        val outFile = File(dir, "kitchen_$key.png")
        if (!outFile.exists() || outFile.length() == 0L) {
            val bmp = renderStickerBitmap(leftEmoji, rightEmoji, style)
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
        }
        return outFile
    }
}
