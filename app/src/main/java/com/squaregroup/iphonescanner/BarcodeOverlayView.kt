package com.squaregroup.iphonescanner

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/**
 * Overlay view that displays bounding boxes around detected barcodes
 * Provides visual feedback to users showing what areas are being detected
 */
class BarcodeOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0   
) : View(context, attrs, defStyleAttr) {

    private val boxPaint = Paint().apply {
        color = Color.GREEN
        style = Paint.Style.STROKE
        strokeWidth = 8f
    }

    private val fillPaint = Paint().apply {
        color = Color.argb(40, 0, 255, 0) // Semi-transparent green
        style = Paint.Style.FILL
    }

    private val textPaint = Paint().apply {
        color = Color.WHITE
        textSize = 40f
        style = Paint.Style.FILL
        setShadowLayer(4f, 2f, 2f, Color.BLACK)
    }

    private val cornerPaint = Paint().apply {
        color = Color.GREEN
        style = Paint.Style.FILL
        strokeWidth = 12f
    }

    private var boundingBoxes = listOf<DetectionBox>()
    private var scaleX = 1f
    private var scaleY = 1f

    data class DetectionBox(
        val rect: RectF,
        val label: String,
        val confidence: Float
    )

    /**
     * Update the bounding boxes to display
     * @param boxes List of detection boxes with labels and confidence scores
     * @param imageWidth Width of the source image
     * @param imageHeight Height of the source image
     */
    fun updateBoundingBoxes(
        boxes: List<DetectionBox>,
        imageWidth: Int,
        imageHeight: Int
    ) {
        // Calculate scale factors to map image coordinates to view coordinates
        scaleX = width.toFloat() / imageHeight.toFloat()
        scaleY = height.toFloat() / imageWidth.toFloat()

        boundingBoxes = boxes
        invalidate() // Trigger redraw
    }

    /**
     * Clear all bounding boxes
     */
    fun clear() {
        boundingBoxes = emptyList()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        boundingBoxes.forEach { box ->
            // Transform coordinates
            val transformedRect = RectF(
                box.rect.top * scaleX,
                box.rect.left * scaleY,
                box.rect.bottom * scaleX,
                box.rect.right * scaleY
            )

            // Draw semi-transparent fill
            canvas.drawRect(transformedRect, fillPaint)

            // Draw border
            canvas.drawRect(transformedRect, boxPaint)

            // Draw corner indicators for better visibility
            val cornerLength = 40f
            // Top-left corner
            canvas.drawLine(
                transformedRect.left,
                transformedRect.top,
                transformedRect.left + cornerLength,
                transformedRect.top,
                cornerPaint
            )
            canvas.drawLine(
                transformedRect.left,
                transformedRect.top,
                transformedRect.left,
                transformedRect.top + cornerLength,
                cornerPaint
            )

            // Top-right corner
            canvas.drawLine(
                transformedRect.right,
                transformedRect.top,
                transformedRect.right - cornerLength,
                transformedRect.top,
                cornerPaint
            )
            canvas.drawLine(
                transformedRect.right,
                transformedRect.top,
                transformedRect.right,
                transformedRect.top + cornerLength,
                cornerPaint
            )

            // Bottom-left corner
            canvas.drawLine(
                transformedRect.left,
                transformedRect.bottom,
                transformedRect.left + cornerLength,
                transformedRect.bottom,
                cornerPaint
            )
            canvas.drawLine(
                transformedRect.left,
                transformedRect.bottom,
                transformedRect.left,
                transformedRect.bottom - cornerLength,
                cornerPaint
            )

            // Bottom-right corner
            canvas.drawLine(
                transformedRect.right,
                transformedRect.bottom,
                transformedRect.right - cornerLength,
                transformedRect.bottom,
                cornerPaint
            )
            canvas.drawLine(
                transformedRect.right,
                transformedRect.bottom,
                transformedRect.right,
                transformedRect.bottom - cornerLength,
                cornerPaint
            )

            // Draw label with confidence
            val label = "${box.label} (${(box.confidence * 100).toInt()}%)"
            canvas.drawText(
                label,
                transformedRect.left + 10,
                transformedRect.top - 10,
                textPaint
            )
        }
    }
}
