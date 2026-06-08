package com.example.smartcctv.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.smartcctv.app.service.CameraForegroundService
import com.example.smartcctv.app.util.ConnectionPreference
import com.example.smartcctv.app.util.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        // Only auto-start if user was previously streaming as camera
        val scope = CoroutineScope(Dispatchers.IO)
        scope.launch {
            val wasCamera = ConnectionPreference.lastRole(context).first() == "camera"
            val roomCode = ConnectionPreference.lastRoomCode(context).first()

            if (wasCamera && roomCode.isNotEmpty()) {
                val serviceIntent = Intent(context, CameraForegroundService::class.java).apply {
                    action = CameraForegroundService.ACTION_START
                    putExtra(CameraForegroundService.EXTRA_ROOM_CODE, roomCode)
                    putExtra(CameraForegroundService.EXTRA_SERVER_URL, Constants.SERVER_URL)
                }
                ContextCompat.startForegroundService(context, serviceIntent)
            }
        }
    }
}
