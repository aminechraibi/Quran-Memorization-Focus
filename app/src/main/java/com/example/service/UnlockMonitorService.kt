package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.QuranApplication
import com.example.UnlockAyahActivity
import com.example.data.repository.QuranRepository
import com.example.diagnostics.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class UnlockMonitorService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private lateinit var repository: QuranRepository
  private var isReceiverRegistered = false

  private val unlockReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      if (intent?.action == Intent.ACTION_USER_PRESENT) {
        handleDeviceUnlock()
      }
    }
  }

  override fun onCreate() {
    super.onCreate()
    repository = (application as QuranApplication).repository

    // Only listen for ACTION_USER_PRESENT to avoid unnecessary wakeups on SCREEN_ON
    val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
    ContextCompat.registerReceiver(
      this,
      unlockReceiver,
      filter,
      ContextCompat.RECEIVER_NOT_EXPORTED
    )
    isReceiverRegistered = true

    startForeground(NOTIFICATION_ID_MONITOR, buildMonitorNotification("Ready for next unlock"))
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_SNOOZE_30M -> {
        serviceScope.launch {
          repository.snoozeForMinutes(30)
          cancelAlertNotification()
          updateMonitorNotification("Snoozed for 30 min")
        }
        return START_STICKY
      }
      ACTION_SKIP_SESSION -> {
        serviceScope.launch {
          repository.setSkipNextUnlock(true)
          cancelAlertNotification()
          updateMonitorNotification("Next unlock skipped")
        }
        return START_STICKY
      }
    }

    serviceScope.launch {
      val settings = repository.settingsFlow.firstOrNull()
      if (settings?.unlockDisplayEnabled == false) {
        stopSelf()
      }
    }
    return START_STICKY
  }

  private fun handleDeviceUnlock() {
    serviceScope.launch {
      val decision = repository.evaluateAndConsumeUnlockTrigger()
      if (!decision.shouldTrigger) {
        return@launch
      }

      val settings = repository.settingsFlow.firstOrNull() ?: return@launch
      val currentAyah = repository.getAyahById(settings.currentAyahId).firstOrNull()
        ?: repository.getAyahOrFallback(settings.currentAyahId)

      val surahLabel = currentAyah?.let { "Surah ${it.surahNameEnglish} : Ayah ${it.ayahNumberInSurah}" }
        ?: "Current Ayah"

      val canDrawOverlays = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this@UnlockMonitorService)
      val unlockIntent = Intent(this@UnlockMonitorService, UnlockAyahActivity::class.java).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        )
      }

      var directStarted = false
      // Only attempt direct background launch when overlay permission is granted or on pre-Q
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || canDrawOverlays) {
        try {
          startActivity(unlockIntent)
          directStarted = true
        } catch (e: Exception) {
          AppLogger.warn("UnlockMonitorService", "Direct launch blocked; posting notification fallback", e)
        }
      }

      if (!directStarted) {
        postFullScreenNotification(surahLabel)
      }
    }
  }

  private fun postFullScreenNotification(ayahLabel: String) {
    val fullScreenIntent = Intent(this, UnlockAyahActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val fullScreenPendingIntent = PendingIntent.getActivity(
      this,
      200,
      fullScreenIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val snoozeIntent = Intent(this, UnlockMonitorService::class.java).apply { action = ACTION_SNOOZE_30M }
    val snoozePendingIntent = PendingIntent.getService(
      this,
      201,
      snoozeIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val skipIntent = Intent(this, UnlockMonitorService::class.java).apply { action = ACTION_SKIP_SESSION }
    val skipPendingIntent = PendingIntent.getService(
      this,
      202,
      skipIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val notification = NotificationCompat.Builder(this, QuranApplication.CHANNEL_FULLSCREEN)
      .setSmallIcon(android.R.drawable.ic_dialog_info)
      .setContentTitle("Quran Memorization")
      .setContentText("$ayahLabel — Tap to review")
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .setFullScreenIntent(fullScreenPendingIntent, true)
      .setContentIntent(fullScreenPendingIntent)
      .setAutoCancel(true)
      .addAction(android.R.drawable.ic_media_play, "Open", fullScreenPendingIntent)
      .addAction(android.R.drawable.ic_lock_idle_alarm, "Snooze 30m", snoozePendingIntent)
      .addAction(android.R.drawable.ic_media_next, "Skip", skipPendingIntent)
      .build()

    val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    notificationManager?.notify(NOTIFICATION_ID_ALERT, notification)
  }

  private fun cancelAlertNotification() {
    val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    notificationManager?.cancel(NOTIFICATION_ID_ALERT)
  }

  private fun updateMonitorNotification(statusText: String) {
    val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    notificationManager?.notify(NOTIFICATION_ID_MONITOR, buildMonitorNotification(statusText))
  }

  private fun buildMonitorNotification(statusText: String): Notification {
    val openMainIntent = Intent(this, MainActivity::class.java)
    val pendingIntent = PendingIntent.getActivity(
      this,
      0,
      openMainIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    return NotificationCompat.Builder(this, QuranApplication.CHANNEL_MONITOR)
      .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
      .setContentTitle("Quran Memorizer Active")
      .setContentText(statusText)
      .setOngoing(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setContentIntent(pendingIntent)
      .build()
  }

  override fun onDestroy() {
    if (isReceiverRegistered) {
      try {
        unregisterReceiver(unlockReceiver)
      } catch (_: Exception) {
      }
      isReceiverRegistered = false
    }
    serviceScope.cancel()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  companion object {
    const val NOTIFICATION_ID_MONITOR = 1001
    const val NOTIFICATION_ID_ALERT = 1002
    const val ACTION_SNOOZE_30M = "com.example.action.SNOOZE_30M"
    const val ACTION_SKIP_SESSION = "com.example.action.SKIP_SESSION"

    fun startService(context: Context) {
      val intent = Intent(context, UnlockMonitorService::class.java)
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          context.startForegroundService(intent)
        } else {
          context.startService(intent)
        }
      } catch (e: Exception) {
        AppLogger.warn("UnlockMonitorService", "Unable to start foreground service from current state", e)
      }
    }

    fun stopService(context: Context) {
      try {
        val intent = Intent(context, UnlockMonitorService::class.java)
        context.stopService(intent)
      } catch (e: Exception) {
        AppLogger.warn("UnlockMonitorService", "Unable to stop monitor service", e)
      }
    }
  }
}
