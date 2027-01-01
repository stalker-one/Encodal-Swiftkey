package com.example.ocr

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Result wrapper for on-device ML Kit text recognition.
 */
sealed interface OcrRecognitionResult {
    data class Success(val text: String, val blockCount: Int) : OcrRecognitionResult
    data object Empty : OcrRecognitionResult
    data class Error(val message: String) : OcrRecognitionResult
}

/**
 * Shared helper for bundled on-device ML Kit Text Recognition.
 * Always closes the [com.google.mlkit.vision.text.TextRecognizer] instance on completion
 * or cancellation to avoid leaking native vision buffers.
 */
object OcrTextRecognizerHelper {

    suspend fun recognizeFromUri(context: Context, imageUri: Uri): OcrRecognitionResult {
        return withContext(Dispatchers.IO) {
            val image = runCatching { InputImage.fromFilePath(context, imageUri) }.getOrElse { err ->
                return@withContext mapThrowableToError(err)
            }
            processInputImage(image)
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
                        blockCount = visionText.textBlocks.size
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
     * Pure helper for unit tests: converts raw ML Kit output to [OcrRecognitionResult].
     */
    fun mapRecognizedText(rawText: String?, blockCount: Int): OcrRecognitionResult {
        val cleaned = rawText?.trim().orEmpty()
        return if (cleaned.isEmpty()) {
            OcrRecognitionResult.Empty
        } else {
            OcrRecognitionResult.Success(text = cleaned, blockCount = blockCount.coerceAtLeast(1))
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
