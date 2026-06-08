package com.example.smartcctv.app.util

import android.graphics.*
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream

fun ImageProxy.toBitmap(): Bitmap {
    val yBuffer = planes[0].buffer // Y
    val uBuffer = planes[1].buffer // U
    val vBuffer = planes[2].buffer // V

    val ySize = yBuffer.remaining()
    val uSize = uBuffer.remaining()
    val vSize = vBuffer.remaining()

    val nv21 = ByteArray(ySize + uSize + vSize)

    //U and V are swapped
    yBuffer.get(nv21, 0, ySize)
    vBuffer.get(nv21, ySize, vSize)
    uBuffer.get(nv21, ySize + vSize, uSize)

    val yuvImage = YuvImage(nv21, ImageFormat.NV21, this.width, this.height, null)
    val out = ByteArrayOutputStream()
    yuvImage.compressToJpeg(Rect(0, 0, yuvImage.width, yuvImage.height), 100, out)
    val imageBytes = out.toByteArray()
    val rawBitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
    
    return applyCinematicFilter(rawBitmap)
}

/**
 * Enhances the bitmap to match Aveksha's high-contrast, cinematic UI.
 */
private fun applyCinematicFilter(source: Bitmap): Bitmap {
    val config = source.config ?: Bitmap.Config.ARGB_8888
    val result = Bitmap.createBitmap(source.width, source.height, config)
    val canvas = Canvas(result)
    val paint = Paint()

    // Increase contrast and slight desaturation
    val colorMatrix = ColorMatrix().apply {
        val contrast = 1.15f
        val translate = (-0.5f * contrast + 0.5f) * 255f
        set(floatArrayOf(
            contrast, 0f, 0f, 0f, translate,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        ))
        val satMatrix = ColorMatrix()
        satMatrix.setSaturation(0.92f)
        postConcat(satMatrix)
    }
    
    paint.colorFilter = ColorMatrixColorFilter(colorMatrix)
    canvas.drawBitmap(source, 0f, 0f, paint)
    
    return result
}
