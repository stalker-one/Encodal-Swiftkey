package com.example.ui.components

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.ocr.OcrRecognitionResult
import com.example.ocr.OcrScriptMode
import com.example.ocr.OcrTextRecognizerHelper
import kotlinx.coroutines.launch

/**
 * Multilingual OCR scanner dialog supporting:
 * - Zero-permission Photo Picker (`PickVisualMedia`) for screenshots/images
 * - Camera capture via `TakePicture` + `FileProvider` + runtime `CAMERA` permission
 * - Offline ML Kit OCR for Latin script
 * - Explicit user-triggered Firebase AI Logic Vision OCR for Urdu / Arabic / Mixed RTL text
 * - Editable RTL-aware text preview with Insert and Copy actions
 */
@Composable
fun OcrScannerDialog(
    onDismiss: () -> Unit,
    onInsertText: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedMode by remember { mutableStateOf(OcrScriptMode.LATIN_ON_DEVICE) }
    var isProcessing by remember { mutableStateOf(false) }
    var recognizedText by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf("Pick a screenshot or take a photo to extract text.") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var lastResultRtl by remember { mutableStateOf(false) }

    val isRtlPreview = lastResultRtl ||
        selectedMode == OcrScriptMode.URDU_ARABIC_AI ||
        OcrTextRecognizerHelper.isRtlText(recognizedText)

    fun runOcr(uri: Uri) {
        isProcessing = true
        errorMessage = null
        statusMessage = if (selectedMode.requiresCloudVision) {
            "Reading ${selectedMode.label} via Firebase AI Vision..."
        } else {
            "Reading Latin text on-device..."
        }
        scope.launch {
            when (val res = OcrTextRecognizerHelper.recognizeFromUri(context, uri, scriptMode = selectedMode)) {
                is OcrRecognitionResult.Success -> {
                    recognizedText = res.text
                    lastResultRtl = res.isRtlDetected
                    statusMessage = "${res.engineLabel}: found ${res.blockCount} block${if (res.blockCount == 1) "" else "s"}."
                }
                OcrRecognitionResult.Empty -> {
                    recognizedText = ""
                    lastResultRtl = false
                    errorMessage = "No readable text found in that image. Try a clearer photo or switch script mode."
                    statusMessage = "Ready to try another image."
                }
                is OcrRecognitionResult.Error -> {
                    errorMessage = res.message
                    statusMessage = "Scan failed. Try again."
                }
            }
            isProcessing = false
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runOcr(uri)
        } else {
            statusMessage = "Image selection canceled."
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            runOcr(uri)
        } else {
            statusMessage = "Camera capture canceled."
        }
        pendingCameraUri = null
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runCatching {
                val photoFile = OcrTextRecognizerHelper.createTempCameraPhotoFile(context)
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    photoFile
                )
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Unable to launch camera."
            }
        } else {
            errorMessage = "Camera permission is required to scan live photos. You can still pick a screenshot."
        }
    }

    fun launchCameraScan() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            runCatching {
                val photoFile = OcrTextRecognizerHelper.createTempCameraPhotoFile(context)
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    photoFile
                )
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Unable to launch camera."
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("ocr_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Default.DocumentScanner,
                contentDescription = "Scan text with OCR",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Scan Text (OCR)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OcrScriptMode.entries.forEach { mode ->
                        val tag = when (mode) {
                            OcrScriptMode.LATIN_ON_DEVICE -> "ocr_script_latin"
                            OcrScriptMode.URDU_ARABIC_AI -> "ocr_script_urdu_arabic"
                            OcrScriptMode.AUTO_MIXED -> "ocr_script_auto"
                        }
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            enabled = !isProcessing,
                            label = { Text(mode.label, maxLines = 1) },
                            modifier = Modifier.testTag(tag)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isProcessing,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ocr_pick_image_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Image", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = ::launchCameraScan,
                        enabled = !isProcessing,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ocr_camera_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Camera", maxLines = 1)
                    }
                }

                if (isProcessing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                errorMessage?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = recognizedText,
                    onValueChange = { recognizedText = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        textDirection = if (isRtlPreview) TextDirection.Rtl else TextDirection.Content
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .testTag("ocr_result_input"),
                    label = { Text("Recognized text (editable)") },
                    placeholder = {
                        Text(
                            if (selectedMode == OcrScriptMode.URDU_ARABIC_AI) {
                                "اردو یا عربی متن یہاں نظر آئے گا"
                            } else {
                                "Extracted text appears here"
                            }
                        )
                    }
                )

                Text(
                    text = if (selectedMode.requiresCloudVision) {
                        "ML Kit has no offline Urdu/Arabic model. In this mode, the selected image is sent to Firebase AI Logic when you scan."
                    } else {
                        "Processed locally via ML Kit Text Recognition (Latin script). Images are not uploaded."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("ocr_cancel_btn")
                ) {
                    Text("Close")
                }
                if (recognizedText.isNotBlank()) {
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("OCR Text", recognizedText))
                            Toast.makeText(context, "Copied scanned text", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.testTag("ocr_copy_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy text",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = recognizedText.trim()
                    if (trimmed.isNotEmpty()) {
                        onInsertText(trimmed)
                        onDismiss()
                    }
                },
                enabled = recognizedText.isNotBlank() && !isProcessing,
                modifier = Modifier.testTag("ocr_insert_btn")
            ) {
                Text("Insert")
            }
        }
    )
}
