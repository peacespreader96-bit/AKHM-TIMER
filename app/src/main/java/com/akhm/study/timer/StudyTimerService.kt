package com.akhm.study.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.akhm.study.AkhmApp
import com.akhm.study.MainActivity
import com.akhm.study.R
import com.akhm.study.domain.ActiveSession
import com.akhm.study.domain.StudyTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Persistent foreground service (`specialUse`) displaying a native SystemUI chronometer
 * notification with Pause / Resume / Finish actions. Zero background polling loop.
 */
class StudyTimerService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val repo = (application as AkhmApp).repository
        when (intent?.action) {
            ACTION_TOGGLE -> {
                serviceScope.launch {
                    val subject = repo.state.value.archive.active?.subject.orEmpty()
                    repo.toggleSession(subject)
                    refreshNotificationOrStop(repo.state.value.archive.active)
                }
            }
            ACTION_FINISH -> {
                serviceScope.launch {
                    val subject = repo.state.value.archive.active?.subject.orEmpty()
                    repo.finishSession(subject)
                    stopForegroundAndSelf()
                }
            }
            ACTION_STOP_SERVICE -> {
                stopForegroundAndSelf()
            }
            else -> {
                refreshNotificationOrStop(repo.state.value.archive.active)
            }
        }
        return START_NOT_STICKY
    }

    private fun refreshNotificationOrStop(active: ActiveSession?) {
        if (active == null || active.intervals.isEmpty()) {
            stopForegroundAndSelf()
            return
        }
        val notification = buildNotification(active)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(active: ActiveSession): Notification {
        val now = System.currentTimeMillis()
        val elapsedMs = active.elapsedAt(now)
        val running = active.isRunning

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = Intent(this, StudyTimerService::class.java).apply {
            action = ACTION_TOGGLE
            setPackage(packageName)
        }
        val togglePending = PendingIntent.getService(
            this,
            1,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val finishIntent = Intent(this, StudyTimerService::class.java).apply {
            action = ACTION_FINISH
            setPackage(packageName)
        }
        val finishPending = PendingIntent.getService(
            this,
            2,
            finishIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (active.subject.isNotBlank()) {
            "AKHM · ${active.subject}"
        } else {
            "AKHM Study Timer"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(0, if (running) "Pause" else "Resume", togglePending)
            .addAction(0, "Finish & Save", finishPending)

        if (running) {
            builder
                .setUsesChronometer(true)
                .setWhen(now - elapsedMs)
                .setContentText("Focus session active")
        } else {
            builder
                .setUsesChronometer(false)
                .setShowWhen(false)
                .setContentText("Paused · ${StudyTime.formatClock(elapsedMs)}")
        }
        return builder.build()
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "akhm_study_timer_channel"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_SYNC = "com.akhm.study.action.SYNC"
        private const val ACTION_TOGGLE = "com.akhm.study.action.TOGGLE"
        private const val ACTION_FINISH = "com.akhm.study.action.FINISH"
        private const val ACTION_STOP_SERVICE = "com.akhm.study.action.STOP"

        fun sync(context: Context, hasActiveSession: Boolean) {
            val intent = Intent(context, StudyTimerService::class.java).apply {
                action = if (hasActiveSession) ACTION_SYNC else ACTION_STOP_SERVICE
                setPackage(context.packageName)
            }
            if (hasActiveSession) {
                runCatching { ContextCompat.startForegroundService(context, intent) }
            } else {
                runCatching { context.stopService(intent) }
            }
        }
    }
}
