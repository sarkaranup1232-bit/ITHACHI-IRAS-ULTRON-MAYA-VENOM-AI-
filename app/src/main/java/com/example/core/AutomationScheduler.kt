package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.MousomiDatabase
import com.example.data.ScheduledTaskEntity
import com.example.data.ScheduledTaskType
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

/**
 * WorkManager worker for executing scheduled birthdays, music launches,
 * message drafts, and morning briefings reliably without foreground wake locks.
 */
class ScheduledAutomationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getLong(KEY_TASK_ID, -1L)
        val title = inputData.getString(KEY_TITLE) ?: "Scheduled Automation"
        val typeRaw = inputData.getString(KEY_TYPE) ?: ScheduledTaskType.MORNING_BRIEFING.name
        val target = inputData.getString(KEY_TARGET).orEmpty()
        val payload = inputData.getString(KEY_PAYLOAD).orEmpty()

        val type = runCatching { ScheduledTaskType.valueOf(typeRaw) }
            .getOrDefault(ScheduledTaskType.MORNING_BRIEFING)

        val db = MousomiDatabase.getInstance(applicationContext)
        val body = when (type) {
            ScheduledTaskType.BIRTHDAY ->
                "Birthday Reminder: ${target.ifBlank { title }} — ${payload.ifBlank { "Tap to send your greeting!" }}"
            ScheduledTaskType.MUSIC_LAUNCH -> {
                val launcher = AppLauncherEngine(applicationContext)
                val res = launcher.resolveApp(target.ifBlank { "music" })
                if (res is AppLaunchResolution.Found) {
                    "Scheduled Music Ready: ${res.app.appName} (Tap to open)"
                } else {
                    "Scheduled Music: Tap to open your music player"
                }
            }
            ScheduledTaskType.MESSAGE_QUEUE ->
                "Scheduled Message Draft for ${target.ifBlank { "contact" }}: $payload"
            ScheduledTaskType.MORNING_BRIEFING ->
                "Morning Briefing Ready • Tap to hear Weather, Tasks & Creator Schedule."
        }

        postNotification(title, body, type, target, payload)
        DiagnosticLogBuffer.recordInfo("WorkManager", "Executed scheduled task [$type]: $title")

        if (taskId > 0L) {
            runCatching {
                val dao = db.scheduledTaskDao()
                val match = dao.getAllEnabled().firstOrNull { it.id == taskId }
                if (match != null) {
                    dao.update(
                        match.copy(
                            lastRunAt = System.currentTimeMillis(),
                            enabled = match.repeatDaily
                        )
                    )
                }
            }
        }
        return Result.success()
    }

    private fun postNotification(
        title: String,
        body: String,
        type: ScheduledTaskType,
        target: String,
        payload: String
    ) {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channelId = "mousomi_scheduled_tasks"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    "MOUSOMI Scheduled Tasks",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("scheduled_type", type.name)
            putExtra("scheduled_target", target)
            putExtra("scheduled_payload", payload)
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            title.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        nm.notify(title.hashCode(), notif)
    }

    companion object {
        const val KEY_TASK_ID = "task_id"
        const val KEY_TITLE = "task_title"
        const val KEY_TYPE = "task_type"
        const val KEY_TARGET = "task_target"
        const val KEY_PAYLOAD = "task_payload"
    }
}

object AutomationScheduler {
    private const val MORNING_BRIEFING_WORK = "mousomi_morning_briefing_periodic"

    fun scheduleTask(context: Context, task: ScheduledTaskEntity) {
        val delayMs = (task.triggerAtMillis - System.currentTimeMillis()).coerceAtLeast(1_000L)
        val input = Data.Builder()
            .putLong(ScheduledAutomationWorker.KEY_TASK_ID, task.id)
            .putString(ScheduledAutomationWorker.KEY_TITLE, task.title)
            .putString(ScheduledAutomationWorker.KEY_TYPE, task.taskType)
            .putString(ScheduledAutomationWorker.KEY_TARGET, task.target)
            .putString(ScheduledAutomationWorker.KEY_PAYLOAD, task.payload)
            .build()

        val req = OneTimeWorkRequestBuilder<ScheduledAutomationWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .addTag("scheduled_task_${task.id}")
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "mousomi_task_${task.id}",
            ExistingWorkPolicy.REPLACE,
            req
        )
        DiagnosticLogBuffer.recordInfo("Scheduler", "Queued '${task.title}' in ${delayMs / 1000}s")
    }

    fun cancelTask(context: Context, taskId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("mousomi_task_$taskId")
    }

    fun scheduleDailyBriefing(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(MORNING_BRIEFING_WORK)
            return
        }
        val input = Data.Builder()
            .putString(ScheduledAutomationWorker.KEY_TITLE, "MOUSOMI Daily Briefing")
            .putString(ScheduledAutomationWorker.KEY_TYPE, ScheduledTaskType.MORNING_BRIEFING.name)
            .build()
        val periodic = PeriodicWorkRequestBuilder<ScheduledAutomationWorker>(24, TimeUnit.HOURS)
            .setInputData(input)
            .build()
        wm.enqueueUniquePeriodicWork(
            MORNING_BRIEFING_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            periodic
        )
    }
}

sealed interface DeviceTriggerEvent {
    data class ChargerChanged(val connected: Boolean) : DeviceTriggerEvent
    data class BluetoothChanged(val connected: Boolean, val deviceName: String) : DeviceTriggerEvent
    data object ShakeDetected : DeviceTriggerEvent
}

/**
 * Monitors charger, Bluetooth ACL, and accelerometer shake triggers while active.
 */
class DeviceTriggerMonitor(
    private val context: Context,
    private val onTrigger: (DeviceTriggerEvent) -> Unit
) {
    private var receiverRegistered = false
    private var sensorRegistered = false
    private var lastShakeAt = 0L

    private fun extractBluetoothDeviceName(intent: Intent?): String {
        if (intent == null) return "Bluetooth Device"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            return "Bluetooth Device"
        }
        return runCatching {
            val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            device?.name
        }.getOrNull() ?: "Bluetooth Device"
    }

    private val powerAndBtReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_POWER_CONNECTED -> onTrigger(DeviceTriggerEvent.ChargerChanged(true))
                Intent.ACTION_POWER_DISCONNECTED -> onTrigger(DeviceTriggerEvent.ChargerChanged(false))
                BluetoothDevice.ACTION_ACL_CONNECTED ->
                    onTrigger(DeviceTriggerEvent.BluetoothChanged(true, extractBluetoothDeviceName(intent)))
                BluetoothDevice.ACTION_ACL_DISCONNECTED ->
                    onTrigger(DeviceTriggerEvent.BluetoothChanged(false, extractBluetoothDeviceName(intent)))
            }
        }
    }

    private val sensorManager by lazy {
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }

    private val shakeListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val values = event?.values ?: return
            if (values.size < 3) return
            val gx = values[0] / SensorManager.GRAVITY_EARTH
            val gy = values[1] / SensorManager.GRAVITY_EARTH
            val gz = values[2] / SensorManager.GRAVITY_EARTH
            val gForce = sqrt(gx * gx + gy * gy + gz * gz)
            val now = System.currentTimeMillis()
            if (gForce > 2.65f && now - lastShakeAt > 2500L) {
                lastShakeAt = now
                onTrigger(DeviceTriggerEvent.ShakeDetected)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun updateRegistration(charger: Boolean, bluetooth: Boolean, shake: Boolean) {
        val wantReceiver = charger || bluetooth
        if (wantReceiver && !receiverRegistered) {
            val filter = IntentFilter().apply {
                if (charger) {
                    addAction(Intent.ACTION_POWER_CONNECTED)
                    addAction(Intent.ACTION_POWER_DISCONNECTED)
                }
                if (bluetooth) {
                    addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                    addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(powerAndBtReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(powerAndBtReceiver, filter)
            }
            receiverRegistered = true
        } else if (!wantReceiver && receiverRegistered) {
            runCatching { context.unregisterReceiver(powerAndBtReceiver) }
            receiverRegistered = false
        }

        if (shake && !sensorRegistered) {
            val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (accel != null) {
                sensorManager?.registerListener(shakeListener, accel, SensorManager.SENSOR_DELAY_UI)
                sensorRegistered = true
            }
        } else if (!shake && sensorRegistered) {
            sensorManager?.unregisterListener(shakeListener)
            sensorRegistered = false
        }
    }

    fun release() {
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(powerAndBtReceiver) }
            receiverRegistered = false
        }
        if (sensorRegistered) {
            sensorManager?.unregisterListener(shakeListener)
            sensorRegistered = false
        }
    }
}
