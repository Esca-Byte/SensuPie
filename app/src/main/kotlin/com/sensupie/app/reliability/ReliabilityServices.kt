package com.sensupie.app.reliability

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import com.sensupie.app.MainActivity
import com.sensupie.app.R
import com.sensupie.app.data.PieStateRepository
import com.sensupie.app.overlay.PieAccessibilityService

class KeepAliveService : Service() {
    override fun onCreate() {
        super.onCreate()
        startSilentForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startSilentForeground()
        return START_STICKY
    }

    private fun startSilentForeground() {
        val channelId = "sensu_keep_alive"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(
                channelId,
                "Keep-alive",
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = "Keeps Sensu running on phones that close apps in the background."
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_pie_tile)
            .setContentTitle("Keeping Sensu running")
            .setContentText("Hide this notification if you like. Sensu keeps running.")
            .setContentIntent(pi)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1001, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1001, notification)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class WatchdogJob : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        PieStateRepository.init(applicationContext)
        val settings = PieStateRepository.settings.value
        if (settings.autoRestoreSecureAdb &&
            PieStateRepository.hasWriteSecureSettings(applicationContext) &&
            !PieStateRepository.isAccessibilityEnabled(applicationContext)
        ) {
            runCatching {
                val comp = ComponentName(applicationContext, PieAccessibilityService::class.java).flattenToString()
                val cur = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
                val updated = if (cur.isBlank()) comp else "$cur:$comp"
                Settings.Secure.putString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, updated)
                Settings.Secure.putInt(contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
                PieStateRepository.addLog("Accessibility restored", "Watchdog re-enabled service via WRITE_SECURE_SETTINGS")
            }
        }
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = false

    companion object {
        private const val JOB_ID = 4101

        fun schedule(context: Context) {
            val js = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            if (js.getPendingJob(JOB_ID) != null) return
            val info = JobInfo.Builder(JOB_ID, ComponentName(context, WatchdogJob::class.java))
                .setPeriodic(15 * 60 * 1000L)
                .setPersisted(true)
                .build()
            js.schedule(info)
        }
    }
}

class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        PieStateRepository.init(context)
        val action = intent?.action.orEmpty()
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            PieStateRepository.addLog("System event", "Received ${action.substringAfterLast('.')}")
            WatchdogJob.schedule(context)
            if (PieStateRepository.settings.value.keepAliveForegroundService) {
                runCatching {
                    context.startForegroundService(Intent(context, KeepAliveService::class.java))
                }
            }
        }
    }
}
