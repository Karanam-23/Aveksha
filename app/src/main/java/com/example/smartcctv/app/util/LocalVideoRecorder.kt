package com.example.smartcctv.app.util

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.util.Log
import java.io.File

class LocalVideoRecorder(private val context: Context) {
    private var mediaRecorder: MediaRecorder? = null
    private var currentFilePath: String? = null
    var isRecording: Boolean = false
        private set

    fun startRecording(roomCode: String): String? {
        if (isRecording) return null
        
        return try {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "Aveksha")
            if (!dir.exists()) dir.mkdirs()
            
            val file = File(dir, "REC_${roomCode}_${System.currentTimeMillis()}.mp4")
            currentFilePath = file.absolutePath

            mediaRecorder = if (Build.VERSION.SDK_INT >= 31)
                MediaRecorder(context) else MediaRecorder()
            
            mediaRecorder?.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setVideoSize(1280, 720)
                setVideoFrameRate(30)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            isRecording = true
            file.absolutePath
        } catch (e: Exception) {
            Log.e("LocalVideoRecorder", "Failed to start recording: ${e.message}")
            isRecording = false
            null
        }
    }

    fun stopRecording(): String? {
        if (!isRecording) return null
        return try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
            mediaRecorder = null
            isRecording = false
            currentFilePath
        } catch (e: Exception) {
            Log.e("LocalVideoRecorder", "Failed to stop recording: ${e.message}")
            isRecording = false
            null
        }
    }

    fun release() {
        stopRecording()
    }

    fun getRecordingSurface(): android.view.Surface? = mediaRecorder?.surface
}
