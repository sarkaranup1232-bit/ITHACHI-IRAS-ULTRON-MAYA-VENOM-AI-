package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            // Do not silently restart microphone or screen capture without explicit user launch.
            Log.d("BootReceiver", "Device booted; MOUSOMI AI awaiting user activation.")
        }
    }
}
