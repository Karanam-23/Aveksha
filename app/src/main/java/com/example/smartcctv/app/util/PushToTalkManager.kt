package com.example.smartcctv.app.util

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.*

class PushToTalkManager(
  private val onSendChunk: (ByteArray) -> Unit
) {
  private val SAMPLE_RATE = 16000
  private val bufferSize = AudioRecord.getMinBufferSize(
    SAMPLE_RATE,
    AudioFormat.CHANNEL_IN_MONO,
    AudioFormat.ENCODING_PCM_16BIT
  ) * 2

  private var audioRecord: AudioRecord? = null
  private var recordingJob: Job? = null
  private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

  @SuppressLint("MissingPermission")
  fun startRecording() {
    if (audioRecord != null) return
    Log.d("PTT", "Starting recording... SampleRate: $SAMPLE_RATE, BufferSize: $bufferSize")
    try {
      audioRecord = AudioRecord(
        MediaRecorder.AudioSource.MIC,
        SAMPLE_RATE,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
        bufferSize
      )

      if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
        Log.e("PTT", "AudioRecord initialization failed!")
        audioRecord = null
        return
      }

      audioRecord?.startRecording()
      Log.d("PTT", "AudioRecord started")

      recordingJob = scope.launch {
        val buffer = ByteArray(bufferSize)
        while (isActive) {
          val read = audioRecord?.read(buffer, 0, bufferSize) ?: 0
          if (read > 0) {
            onSendChunk(buffer.copyOf(read))
          } else if (read < 0) {
            Log.e("PTT", "AudioRecord read error: $read")
            break
          }
        }
      }
    } catch (e: Exception) {
      Log.e("PTT", "Error starting recording: ${e.message}")
    }
  }

  fun stopRecording() {
    Log.d("PTT", "Stopping recording")
    recordingJob?.cancel()
    recordingJob = null
    try {
      audioRecord?.stop()
      audioRecord?.release()
    } catch (e: Exception) {
      Log.e("PTT", "Error stopping AudioRecord: ${e.message}")
    }
    audioRecord = null
  }

  fun release() {
    stopRecording()
    scope.cancel()
  }
}
