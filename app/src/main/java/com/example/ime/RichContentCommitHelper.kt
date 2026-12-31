package com.example.ime

import android.content.ClipDescription
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.InputType
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import com.example.keyboard.model.ReactionGifSticker
import java.io.File
import java.io.FileOutputStream

data class FieldPrivacyFlags(
    val isPasswordField: Boolean = false,
    val isNoPersonalizedLearning: Boolean = false
)

object RichContentCommitHelper {

    fun inspectEditorPrivacy(editorInfo: EditorInfo?): FieldPrivacyFlags {
        if (editorInfo == null) return FieldPrivacyFlags()
        val inputType = editorInfo.inputType
        val inputClass = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val isPassword = when (inputClass) {
            InputType.TYPE_CLASS_TEXT ->
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            InputType.TYPE_CLASS_NUMBER ->
                variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
        val noPersonalized = isPassword ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                (editorInfo.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0)
        return FieldPrivacyFlags(
            isPasswordField = isPassword,
            isNoPersonalizedLearning = noPersonalized
        )
    }

    fun supportsPngContent(editorInfo: EditorInfo?): Boolean {
        if (editorInfo == null) return false
        val mimeTypes = EditorInfoCompat.getContentMimeTypes(editorInfo)
        return mimeTypes.any { mime ->
            mime.equals("image/png", ignoreCase = true) ||
                mime.equals("image/*", ignoreCase = true) ||
                mime.equals("*/*", ignoreCase = true)
        }
    }

    fun commitStickerImageIfSupported(
        context: Context,
        ic: InputConnection,
        editorInfo: EditorInfo?,
        sticker: ReactionGifSticker
    ): Boolean {
        if (!supportsPngContent(editorInfo)) return false
        return runCatching {
            val file = ensureStickerPngFile(context, sticker)
            commitPngFile(context, ic, editorInfo, file, "${sticker.emojiHero} ${sticker.captionText}")
        }.getOrDefault(false)
    }

    fun commitAiCreationImageIfSupported(
        context: Context,
        ic: InputConnection,
        editorInfo: EditorInfo?,
        filePath: String,
        label: String
    ): Boolean {
        if (!supportsPngContent(editorInfo)) return false
        val file = File(filePath)
        if (!file.exists()) return false
        return runCatching {
            commitPngFile(context, ic, editorInfo, file, label)
        }.getOrDefault(false)
    }

    fun commitKitchenStickerIfSupported(
        context: Context,
        ic: InputConnection,
        editorInfo: EditorInfo?,
        stickerFile: File,
        label: String
    ): Boolean {
        if (!supportsPngContent(editorInfo)) return false
        if (!stickerFile.exists() || stickerFile.length() == 0L) return false
        return runCatching {
            commitPngFile(context, ic, editorInfo, stickerFile, label)
        }.getOrDefault(false)
    }

    private fun commitPngFile(
        context: Context,
        ic: InputConnection,
        editorInfo: EditorInfo?,
        file: File,
        label: String
    ): Boolean {
        val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val infoCompat = InputContentInfoCompat(
            contentUri,
            ClipDescription(label.ifBlank { "Encodal Sticker" }, arrayOf("image/png")),
            null
        )
        var flags = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            flags = flags or InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
        }
        return InputConnectionCompat.commitContent(ic, editorInfo ?: return false, infoCompat, flags, null)
    }

    private fun ensureStickerPngFile(context: Context, sticker: ReactionGifSticker): File {
        val dir = File(context.cacheDir, "rich_stickers").apply { mkdirs() }
        val file = File(dir, "sticker_${sticker.id}.png")
        if (file.exists() && file.length() > 0L) return file

        // Prune old sticker files if cache exceeds 32 items
        dir.listFiles()?.let { existing ->
            if (existing.size > 32) {
                existing.sortedBy { it.lastModified() }
                    .take(existing.size - 24)
                    .forEach { it.delete() }
            }
        }

        val width = 440
        val height = 260
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                sticker.startColor.toArgb(),
                sticker.endColor.toArgb(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 36f, 36f, bgPaint)

        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 92f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(sticker.emojiHero, width / 2f, 118f, heroPaint)

        val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(4f, 0f, 2f, 0x66000000)
        }
        val captionText = "${sticker.captionText} ${sticker.secondaryEmojis}".trim()
        val layout = StaticLayout.Builder.obtain(captionText, 0, captionText.length, captionPaint, width - 48)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(24f, 148f)
        layout.draw(canvas)
        canvas.restore()

        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bmp.recycle()
        return file
    }
}
