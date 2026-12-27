package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.core.AutomationScheduler
import com.example.core.DiagnosticLogBuffer
import com.example.data.MousomiDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = MousomiDatabase.getInstance(context.applicationContext)
                    val tasks = db.scheduledTaskDao().getAllEnabled()
                    val now = System.currentTimeMillis()
                    tasks.filter { it.triggerAtMillis > now }.forEach { task ->
                        AutomationScheduler.scheduleTask(context.applicationContext, task)
                    }
                    DiagnosticLogBuffer.recordInfo("BootReceiver", "Rescheduled ${tasks.size} enabled task(s) after boot.")
                    Log.d("BootReceiver", "Rescheduled ${tasks.size} tasks after boot.")
                } catch (e: Exception) {
                    DiagnosticLogBuffer.recordError("BootReceiver", "Failed to reschedule tasks after boot", e)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
