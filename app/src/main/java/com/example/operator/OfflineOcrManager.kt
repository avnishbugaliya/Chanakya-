package com.example.operator

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class OcrScanResult(
    val extractedText: String,
    val latinChars: Int,
    val devanagariChars: Int,
    val errorMessage: String? = null
)

/**
 * Runs bundled offline ML Kit OCR for both Latin (English/Hinglish) and Devanagari (Hindi) scripts
 * using zero-permission Android Photo Picker URIs. Lazy-initializes clients and closes them immediately
 * after inference to preserve Redmi Pad SE 4 GB RAM budget.
 */
object OfflineOcrManager {

    suspend fun recognizeFromUri(context: Context, imageUri: Uri): OcrScanResult {
        val inputImage = runCatching { InputImage.fromFilePath(context, imageUri) }
            .getOrElse { err ->
                return OcrScanResult("", 0, 0, "Image load failed: ${err.localizedMessage}")
            }

        val latinText = runSingleRecognizer(inputImage, useDevanagari = false)
        val devanagariText = runSingleRecognizer(inputImage, useDevanagari = true)

        val merged = listOf(latinText, devanagariText)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n\n")
            .trim()

        val devCount = merged.count { it in '\u0900'..'\u097F' }
        val latCount = merged.count { it in 'a'..'z' || it in 'A'..'Z' }

        return if (merged.isBlank()) {
            OcrScanResult("", 0, 0, "No readable text detected in selected image.")
        } else {
            OcrScanResult(
                extractedText = merged,
                latinChars = latCount,
                devanagariChars = devCount
            )
        }
    }

    private suspend fun runSingleRecognizer(image: InputImage, useDevanagari: Boolean): String =
        suspendCancellableCoroutine { cont ->
            val client = if (useDevanagari) {
                TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
            } else {
                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            }
            client.process(image)
                .addOnSuccessListener { result ->
                    client.close()
                    if (cont.isActive) cont.resume(result.text.orEmpty().trim())
                }
                .addOnFailureListener {
                    client.close()
                    if (cont.isActive) cont.resume("")
                }
        }
}
