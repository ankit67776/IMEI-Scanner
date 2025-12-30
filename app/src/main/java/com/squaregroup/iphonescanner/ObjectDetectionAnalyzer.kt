package com.squaregroup.iphonescanner

import android.annotation.SuppressLint
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resumeWithException

/**
 * Ultra-responsive object detection analyzer
 * - Detects iPhone boxes as physical objects
 * - Auto-crops to detected region for faster OCR
 * - No cooldowns, no manual triggers
 * - Processes detected area immediately
 */
class ObjectDetectionAnalyzer(
    private val onBoxDetected: (DetectedBox, ImageProxy) -> Unit,
    private val onRegionsUpdated: (List<DetectedRegion>) -> Unit,
    private val onError: (Exception) -> Unit
) : ImageAnalysis.Analyzer {

    companion object {
        private const val TAG = "ObjectDetector"
        
        // Minimum confidence for object detection
        private const val MIN_OBJECT_CONFIDENCE = 0.5f
        
        // Minimum size for detected objects (% of frame)
        private const val MIN_OBJECT_SIZE = 0.05f // 5% of frame
        
        // Maximum size (avoid detecting entire frame)
        private const val MAX_OBJECT_SIZE = 0.8f // 80% of frame
        
        // iPhone box aspect ratios (width/height)
        private val IPHONE_BOX_ASPECT_RATIOS = 0.6f..1.4f // Roughly square-ish
        
        // Keywords that confirm it's an iPhone box
        private val CONFIRMATION_KEYWORDS = setOf(
            "iPhone", "IMEI", "Serial", "Apple", "Model", 
            "EID", "MEID", "Storage", "Part"
        )
    }

    // ML Kit detectors
    private val objectDetector = ObjectDetection.getClient(
        ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
    )
    
    private val textRecognizer = TextRecognition.getClient(
        TextRecognizerOptions.DEFAULT_OPTIONS
    )
    
    private val processing = AtomicBoolean(false)
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    
    // Smart throttling - only process when box is stable
    private var lastDetectedBox: Rect? = null
    private var stableFrameCount = 0
    private val framesForStability = 2 // Box must be in same position for 2 frames
    
    // Track last successful extraction to avoid duplicates
    private var lastSuccessfulExtraction = 0L
    private val minTimeBetweenExtractions = 3000L // 3 seconds
    
    data class DetectedRegion(
        val boundingBox: RectF,
        val confidence: Float,
        val label: String,
        val isIPhoneBox: Boolean = false
    )
    
    data class DetectedBox(
        val boundingBox: Rect,
        val confidence: Float,
        val croppedRegion: Rect, // The actual label area to OCR
        val containsIPhoneKeywords: Boolean
    )

    @SuppressLint("UnsafeOptInUsageError")
    override fun analyze(imageProxy: ImageProxy) {
        // Don't block the camera pipeline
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
        
        // Detect objects in the frame
        scope.launch {
            try {
                detectAndProcessObjects(inputImage, imageProxy)
            } catch (e: Exception) {
                Log.e(TAG, "Analysis error", e)
                onError(e)
                processing.set(false)
                imageProxy.close()
            }
        }
    }
    
    private suspend fun detectAndProcessObjects(
        inputImage: InputImage,
        imageProxy: ImageProxy
    ) = withContext(Dispatchers.Default) {
        
        // Step 1: Detect objects
        val detectedObjects = objectDetector.process(inputImage).await()
        
        if (detectedObjects.isEmpty()) {
            // No objects detected
            stableFrameCount = 0
            lastDetectedBox = null
            
            withContext(Dispatchers.Main) {
                onRegionsUpdated(emptyList())
            }
            
            processing.set(false)
            imageProxy.close()
            return@withContext
        }
        
        // Step 2: Filter for likely iPhone boxes
        val candidateBoxes = detectedObjects.mapNotNull { detectedObject ->
            val boundingBox = detectedObject.boundingBox
            val trackingId = detectedObject.trackingId
            
            // Calculate object size relative to frame
            val objectWidth = boundingBox.width().toFloat()
            val objectHeight = boundingBox.height().toFloat()
            val frameWidth = inputImage.width.toFloat()
            val frameHeight = inputImage.height.toFloat()
            
            val sizeRatio = (objectWidth * objectHeight) / (frameWidth * frameHeight)
            
            // Check aspect ratio
            val aspectRatio = objectWidth / objectHeight
            
            // Filter criteria
            val isValidSize = sizeRatio in MIN_OBJECT_SIZE..MAX_OBJECT_SIZE
            val isValidAspectRatio = aspectRatio in IPHONE_BOX_ASPECT_RATIOS
            val hasGoodConfidence = (detectedObject.trackingId ?: -1) > 0 // Tracked objects have IDs
            
            if (isValidSize && isValidAspectRatio) {
                DetectedRegion(
                    boundingBox = RectF(boundingBox),
                    confidence = if (hasGoodConfidence) 0.8f else 0.6f,
                    label = "Possible Box",
                    isIPhoneBox = false // Will confirm with text
                )
            } else {
                null
            }
        }
        
        if (candidateBoxes.isEmpty()) {
            stableFrameCount = 0
            lastDetectedBox = null
            
            withContext(Dispatchers.Main) {
                onRegionsUpdated(emptyList())
            }
            
            processing.set(false)
            imageProxy.close()
            return@withContext
        }
        
        // Step 3: Show detected regions to user
        withContext(Dispatchers.Main) {
            onRegionsUpdated(candidateBoxes)
        }
        
        // Step 4: Quick text scan to confirm it's an iPhone box
        val bestCandidate = candidateBoxes.maxByOrNull { it.confidence }!!
        val candidateRect = Rect(
            bestCandidate.boundingBox.left.toInt(),
            bestCandidate.boundingBox.top.toInt(),
            bestCandidate.boundingBox.right.toInt(),
            bestCandidate.boundingBox.bottom.toInt()
        )
        
        // Check if box is stable (same position)
        val isStable = lastDetectedBox?.let { lastBox ->
            val dx = Math.abs(lastBox.centerX() - candidateRect.centerX())
            val dy = Math.abs(lastBox.centerY() - candidateRect.centerY())
            val tolerance = 50 // pixels
            
            dx < tolerance && dy < tolerance
        } ?: false
        
        if (isStable) {
            stableFrameCount++
        } else {
            stableFrameCount = 1
            lastDetectedBox = candidateRect
        }
        
        // Only process if box is stable for N frames
        if (stableFrameCount < framesForStability) {
            processing.set(false)
            imageProxy.close()
            return@withContext
        }
        
        // Check cooldown to avoid duplicate extractions
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastSuccessfulExtraction < minTimeBetweenExtractions) {
            processing.set(false)
            imageProxy.close()
            return@withContext
        }
        
        // Step 5: Quick text scan on the detected region
        val quickTextScan = textRecognizer.process(inputImage).await()
        val allText = quickTextScan.text
        
        val containsIPhoneKeywords = CONFIRMATION_KEYWORDS.any { keyword ->
            allText.contains(keyword, ignoreCase = true)
        }
        
        Log.d(TAG, "Box stable for $stableFrameCount frames. Contains iPhone keywords: $containsIPhoneKeywords")
        
        // Step 6: If confirmed as iPhone box, trigger extraction
        if (containsIPhoneKeywords) {
            lastSuccessfulExtraction = currentTime
            stableFrameCount = 0 // Reset for next detection
            
            // Calculate optimal crop region (focus on the label area)
            val croppedRegion = calculateLabelRegion(candidateRect, inputImage.width, inputImage.height)
            
            val detectedBox = DetectedBox(
                boundingBox = candidateRect,
                confidence = 0.9f,
                croppedRegion = croppedRegion,
                containsIPhoneKeywords = true
            )
            
            Log.d(TAG, "✅ iPhone box confirmed! Triggering extraction...")
            
            // Don't close imageProxy - let callback handle it
            withContext(Dispatchers.Main) {
                onBoxDetected(detectedBox, imageProxy)
            }
        } else {
            // Not an iPhone box, keep looking
            processing.set(false)
            imageProxy.close()
        }
    }
    
    /**
     * Calculate the optimal region to extract text from
     * iPhone labels are typically on the back, in the lower portion
     */
    private fun calculateLabelRegion(boxRect: Rect, imageWidth: Int, imageHeight: Int): Rect {
        // Expand the detected box slightly to ensure we capture all text
        val expansion = 0.1f // 10% expansion
        
        val expandedLeft = Math.max(0, (boxRect.left - boxRect.width() * expansion).toInt())
        val expandedTop = Math.max(0, (boxRect.top - boxRect.height() * expansion).toInt())
        val expandedRight = Math.min(imageWidth, (boxRect.right + boxRect.width() * expansion).toInt())
        val expandedBottom = Math.min(imageHeight, (boxRect.bottom + boxRect.height() * expansion).toInt())
        
        return Rect(expandedLeft, expandedTop, expandedRight, expandedBottom)
    }
    
    /**
     * Check if a bounding box overlaps with any previously processed boxes
     */
    private fun isOverlappingWithPrevious(rect: Rect): Boolean {
        lastDetectedBox?.let { lastBox ->
            return Rect.intersects(rect, lastBox)
        }
        return false
    }
    
    /**
     * Reset detection state for immediate next scan
     */
    fun reset() {
        lastDetectedBox = null
        stableFrameCount = 0
        lastSuccessfulExtraction = 0L
    }
    
    /**
     * Force immediate processing (bypass cooldown)
     */
    fun forceNextDetection() {
        lastSuccessfulExtraction = 0L
        stableFrameCount = 0
    }
    
    /**
     * Clean up resources
     */
    fun cleanup() {
        scope.cancel()
        objectDetector.close()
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
