package com.example.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.example.ai.SwiftKeyAiRepository
import com.example.ai.ensureAppCheckConfigured
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Script selection mode for OCR scanning.
 *
 * Google ML Kit Text Recognition v2 natively supports Latin, Chinese, Devanagari,
 * Japanese, and Korean on-device, and does NOT include an on-device Arabic/Urdu model.
 * Therefore Latin uses bundled ML Kit offline, while Urdu/Arabic/Mixed routes strictly
 * on explicit user selection through Firebase AI Logic multimodal vision.
 */
enum class OcrScriptMode(val label: String, val requiresCloudVision: Boolean) {
    LATIN_ON_DEVICE("Latin (Offline)", false),
    URDU_ARABIC_AI("Urdu / Arabic (AI)", true),
    AUTO_MIXED("Auto / Mixed (AI)", true)
}

/**
 * Result wrapper for on-device ML Kit and cloud AI Vision text recognition.
 */
sealed interface OcrRecognitionResult {
    data class Success(
        val text: String,
        val blockCount: Int,
        val engineLabel: String = "ML Kit (On-Device)",
        val isRtlDetected: Boolean = false
    ) : OcrRecognitionResult
    data object Empty : OcrRecognitionResult
    data class Error(val message: String) : OcrRecognitionResult
}

/**
 * Shared helper for bundled on-device ML Kit Text Recognition (Latin) and
 * user-selected Firebase AI Logic multimodal OCR (Urdu / Arabic / Mixed).
 */
object OcrTextRecognizerHelper {

    private const val MAX_AI_IMAGE_DIMENSION_PX = 1600

    /**
     * Pure helper for unit tests and RTL UI alignment: detects Arabic/Urdu/Persian Unicode ranges.
     */
    fun isRtlText(text: String): Boolean {
        if (text.isEmpty()) return false
        return text.any { ch ->
            ch in '\u0600'..'\u06FF' ||
                ch in '\u0750'..'\u077F' ||
                ch in '\u08A0'..'\u08FF' ||
                ch in '\uFB50'..'\uFDFF' ||
                ch in '\uFE70'..'\uFEFF'
        }
    }

    /**
     * Computes a power-of-two BitmapFactory sample size so large camera images stay compact.
     */
    fun calculateInSampleSize(width: Int, height: Int, maxDimensionPx: Int = MAX_AI_IMAGE_DIMENSION_PX): Int {
        var inSampleSize = 1
        val largest = maxOf(width, height)
        if (largest <= maxDimensionPx || maxDimensionPx <= 0) return 1
        while (largest / inSampleSize > maxDimensionPx) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    suspend fun recognizeFromUri(
        context: Context,
        imageUri: Uri,
        scriptMode: OcrScriptMode = OcrScriptMode.LATIN_ON_DEVICE,
        aiRepository: SwiftKeyAiRepository? = null
    ): OcrRecognitionResult {
        return withContext(Dispatchers.IO) {
            when (scriptMode) {
                OcrScriptMode.LATIN_ON_DEVICE -> {
                    val image = runCatching { InputImage.fromFilePath(context, imageUri) }.getOrElse { err ->
                        return@withContext mapThrowableToError(err)
                    }
                    processInputImage(image)
                }
                OcrScriptMode.URDU_ARABIC_AI,
                OcrScriptMode.AUTO_MIXED -> {
                    try {
                        ensureAppCheckConfigured(context)
                        val bitmap = decodeScaledBitmap(context, imageUri, MAX_AI_IMAGE_DIMENSION_PX)
                            ?: return@withContext OcrRecognitionResult.Error("Could not decode the selected image.")
                        val repo = aiRepository ?: SwiftKeyAiRepository()
                        val scriptHint = when (scriptMode) {
                            OcrScriptMode.URDU_ARABIC_AI -> "Urdu and Arabic (right-to-left script; preserve exact Nastaliq/Naskh characters and punctuation)"
                            OcrScriptMode.AUTO_MIXED -> "Auto-detect all scripts including Urdu, Arabic, English, and mixed RTL/LTR text"
                            OcrScriptMode.LATIN_ON_DEVICE -> "Latin"
                        }
                        val extracted = try {
                            repo.extractMultilingualTextFromImage(bitmap, scriptHint)
                        } finally {
                            if (!bitmap.isRecycled) bitmap.recycle()
                        }
                        val lineBlocks = extracted.lines().count { it.isNotBlank() }.coerceAtLeast(1)
                        mapRecognizedText(
                            rawText = extracted,
                            blockCount = lineBlocks,
                            engineLabel = "Firebase AI Vision"
                        )
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (err: Throwable) {
                        mapThrowableToError(err)
                    }
                }
            }
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDimensionPx: Int): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val largest = maxOf(w, h)
                    if (largest > maxDimensionPx && largest > 0) {
                        val scale = maxDimensionPx.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
        } else {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }.getOrNull()
        }
    }

    private suspend fun processInputImage(image: InputImage): OcrRecognitionResult {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation {
                runCatching { recognizer.close() }
            }
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val result = mapRecognizedText(
                        rawText = visionText.text,
                        blockCount = visionText.textBlocks.size,
                        engineLabel = "ML Kit (On-Device)"
                    )
                    runCatching { recognizer.close() }
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener { err ->
                    runCatching { recognizer.close() }
                    if (cont.isActive) cont.resume(mapThrowableToError(err))
                }
        }
    }

    /**
     * Pure helper for unit tests: converts raw OCR output to [OcrRecognitionResult].
     */
    fun mapRecognizedText(
        rawText: String?,
        blockCount: Int,
        engineLabel: String = "ML Kit (On-Device)"
    ): OcrRecognitionResult {
        val cleaned = rawText?.trim().orEmpty()
        return if (cleaned.isEmpty()) {
            OcrRecognitionResult.Empty
        } else {
            OcrRecognitionResult.Success(
                text = cleaned,
                blockCount = blockCount.coerceAtLeast(1),
                engineLabel = engineLabel,
                isRtlDetected = isRtlText(cleaned)
            )
        }
    }

    /**
     * Pure helper for unit tests: turns exceptions into clear user-facing messages.
     */
    fun mapThrowableToError(error: Throwable): OcrRecognitionResult.Error {
        val msg = error.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "Could not read text from the selected image."
        return OcrRecognitionResult.Error(msg)
    }

    /**
     * Creates a temp JPEG file inside `cacheDir/camera_photos` (covered by `@xml/file_paths`).
     */
    fun createTempCameraPhotoFile(context: Context): File {
        val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
        return File(dir, "ocr_scan_${System.currentTimeMillis()}.jpg")
    }
}
