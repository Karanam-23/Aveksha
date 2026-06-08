package com.example.smartcctv.app.util

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

class PersonDetector(context: Context) {

  companion object {
    private const val TAG = "AVEKSHA_YOLO"
    private const val MODEL_FILE = "yolov8n.tflite"
    private const val CONFIDENCE_THRESHOLD = 0.45f
    private const val PERSON_CLASS_ID = 0
    private const val INPUT_SIZE = 640
  }

  private var interpreter: Interpreter? = null
  var isLoaded = false
    private set

  private val inputBuffer: ByteBuffer = ByteBuffer.allocateDirect(4 * INPUT_SIZE * INPUT_SIZE * 3).apply {
    order(ByteOrder.nativeOrder())
  }
  private val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
  private var outputBuffer: Array<Array<FloatArray>>? = null

  init {
    try {
      val modelBuffer = loadModelFile(context)
      val modelSize = modelBuffer.capacity()
      Log.d(TAG, "Model buffer size: $modelSize")

      if (modelSize < 1000) {
        Log.e(TAG, "CRITICAL ERROR: Model file is too small ($modelSize bytes). " +
                "It is likely a placeholder or corrupted. YOLO will NOT work.")
        isLoaded = false
      } else {
        val options = Interpreter.Options().apply {
          numThreads = 2
          useXNNPACK = true
        }

        interpreter = Interpreter(modelBuffer, options)
        
        val outputShape = interpreter!!.getOutputTensor(0).shape()
        outputBuffer = Array(1) {
          Array(outputShape[1]) {
            FloatArray(outputShape[2])
          }
        }
        
        isLoaded = true
        Log.d(TAG, "Model loaded successfully. Output shape: ${outputShape.toList()}")
      }

    } catch (e: Exception) {
      Log.e(TAG,
        "FAILED to load model: ${e.message}")
      isLoaded = false
    }
  }

  private fun loadModelFile(
    context: Context
  ): MappedByteBuffer {
    val assetManager = context.assets
    val fileDescriptor = assetManager
      .openFd(MODEL_FILE)
    val inputStream = FileInputStream(
      fileDescriptor.fileDescriptor)
    val fileChannel = inputStream.channel
    val startOffset = fileDescriptor.startOffset
    val declaredLength = fileDescriptor.declaredLength
    return fileChannel.map(
      FileChannel.MapMode.READ_ONLY,
      startOffset,
      declaredLength
    )
  }

  fun detectPerson(bitmap: Bitmap): PersonResult {
    if (!isLoaded || interpreter == null || outputBuffer == null) {
      Log.w(TAG, "Model not loaded — skipping detection")
      return PersonResult(false, 0f)
    }

    return synchronized(this) {
      try {
        val resized = Bitmap.createScaledBitmap(
          bitmap, INPUT_SIZE, INPUT_SIZE, true)

        inputBuffer.rewind()
        resized.getPixels(
          pixels, 0, INPUT_SIZE, 0, 0,
          INPUT_SIZE, INPUT_SIZE)

        for (pixel in pixels) {
          inputBuffer.putFloat(((pixel shr 16) and 0xFF) / 255.0f) // R
          inputBuffer.putFloat(((pixel shr 8) and 0xFF) / 255.0f)  // G
          inputBuffer.putFloat((pixel and 0xFF) / 255.0f)           // B
        }
        resized.recycle()

        interpreter!!.run(inputBuffer, outputBuffer)

        parseDetections(outputBuffer!![0], outputBuffer!![0].size)

      } catch (e: Exception) {
        Log.e(TAG, "Inference error: ${e.message}")
        PersonResult(false, 0f)
      }
    }
  }

  private fun parseDetections(
    output: Array<FloatArray>,
    numClasses: Int
  ): PersonResult {
    var maxPersonConfidence = 0f
    val numDetections = output[0].size // 8400 (YOLOv8) or 6300 (YOLOv5)

    // Log a few raw scores for debugging
    if (numDetections > 0) {
        Log.v(TAG, "First detection raw: [${output[0][0]}, ${output[1][0]}, ${output[2][0]}, ${output[3][0]}, ${output[4][0]}]")
    }

    // YOLOv8 format is often [84, 8400] where 84 = [cx, cy, w, h, class0, class1, ...]
    // BUT the output we got is Array(1) { Array(numClasses) { FloatArray(numDetections) } }
    // So output[4] is indeed the person class if numClasses is 84 (4+80)
    
    val classIndex = PERSON_CLASS_ID + 4
    if (classIndex < output.size) {
        for (detIdx in 0 until numDetections) {
            val personScore = output[classIndex][detIdx]
            if (personScore > maxPersonConfidence) {
                maxPersonConfidence = personScore
            }
        }
    } else {
        Log.e(TAG, "Output array too small: ${output.size} expected at least ${classIndex + 1}")
    }

    val detected = maxPersonConfidence > CONFIDENCE_THRESHOLD
    Log.d(TAG,
      "Person confidence: $maxPersonConfidence " +
      "detected: $detected")

    return PersonResult(detected, maxPersonConfidence)
  }

  fun close() {
    interpreter?.close()
    interpreter = null
    isLoaded = false
    Log.d(TAG, "PersonDetector closed")
  }

  data class PersonResult(
    val personDetected: Boolean,
    val confidence: Float
  )
}
