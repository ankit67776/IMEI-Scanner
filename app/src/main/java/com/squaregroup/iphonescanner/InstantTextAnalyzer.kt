package com.squaregroup.iphonescanner

import android.annotation.SuppressLint
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resumeWithException

/**
 * Instant text analyzer for continuous iPhone box scanning
 * - No object detection overhead
 * - Immediate OCR on every frame (throttled)
 * - Returns raw text for parsing
 * - Ultra-responsive for manual camera pointing
 */
class InstantTextAnalyzer(
    private val onTextExtracted: (String, List<TextBlock>) -> Unit,
    private val onError: (Exception) -> Unit
) : ImageAnalysis.Analyzer {

    companion object {
        private const val TAG = "InstantTextAnalyzer"

        // Process every N frames to avoid overwhelming CPU
        private const val FRAME_SKIP = 2 // Process every 2nd frame
    }

    private val textRecognizer = TextRecognition.getClient(
        TextRecognizerOptions.DEFAULT_OPTIONS
    )

    private val processing = AtomicBoolean(false)
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var frameCounter = 0

    /**
     * Simple text block for visual feedback
     */
    data class TextBlock(
        val text: String,
        val boundingBox: android.graphics.Rect,
        val confidence: Float
    )

    @SuppressLint("UnsafeOptInUsageError")
    override fun analyze(imageProxy: ImageProxy) {
        // Skip frames for performance
        frameCounter++
        if (frameCounter % FRAME_SKIP != 0) {
            imageProxy.close()
            return
        }

        // Don't block camera pipeline
        if (processing.get()) {
            imageProxy.close()
            return
        }

        processing.set(true)

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            processing.set(false)
            imageProxy.close()
            return
        }

        val inputImage = InputImage.fromMediaImage(
            mediaImage,
            imageProxy.imageInfo.rotationDegrees
        )

        // Run OCR immediately
        scope.launch {
            try {
                performOCR(inputImage, imageProxy)
            } catch (e: Exception) {
                Log.e(TAG, "OCR error", e)
                onError(e)
                processing.set(false)
                imageProxy.close()
            }
        }
    }

    private suspend fun performOCR(
        inputImage: InputImage,
        imageProxy: ImageProxy
    ) = withContext(Dispatchers.Default) {
        try {
            // Run text recognition
            val visionText = textRecognizer.process(inputImage).await()

            val extractedText = visionText.text

            // Extract text blocks for visual feedback
            val textBlocks = visionText.textBlocks.mapNotNull { block ->
                block.boundingBox?.let { bbox ->
                    TextBlock(
                        text = block.text,
                        boundingBox = bbox,
                        confidence = 0.8f // ML Kit doesn't provide confidence, use fixed value
                    )
                }
            }

            // Callback with extracted text
            if (extractedText.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    onTextExtracted(extractedText, textBlocks)
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "OCR processing failed", e)
            onError(e)
        } finally {
            processing.set(false)
            imageProxy.close()
        }
    }

    /**
     * Clean up resources
     */
    fun cleanup() {
        scope.cancel()
        textRecognizer.close()
    }
}

// Extension function to await Task completion
private suspend fun <T> com.google.android.gms.tasks.Task<T>.await(): T {
    return suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            cont.resume(result, null)
        }
        addOnFailureListener { exception ->
            cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }
}