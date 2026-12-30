package com.qurantutor.feature.learning.revision

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.quran.data.di.AppScope
import com.quran.mobile.di.QuranApplicationComponentProvider
import com.quran.mobile.di.qualifier.ApplicationContext
import com.qurantutor.feature.learning.R
import com.qurantutor.learning.revision.DailyRevision
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

fun interface RevisionReminders {
  /** Reminds the learner every day at [minuteOfDay], or never if it's null. */
  fun schedule(minuteOfDay: Int?)
}

@ContributesBinding(AppScope::class)
class NotificationReminders @Inject constructor(
  @param:ApplicationContext private val context: Context
) : RevisionReminders {

  override fun schedule(minuteOfDay: Int?) {
    val workManager = WorkManager.getInstance(context)
    if (minuteOfDay == null) {
      workManager.cancelUniqueWork(WORK_NAME)
      return
    }
    val delay = timeUntil(minuteOfDay, Clock.System.now(), TimeZone.getDefault())
    val request = PeriodicWorkRequestBuilder<RevisionReminderWorker>(1, TimeUnit.DAYS)
      .setInitialDelay(delay.inWholeMilliseconds, TimeUnit.MILLISECONDS)
      .build()
    workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
  }

  private companion object {
    const val WORK_NAME = "learning_revision_reminder"
  }
}

/** How long until the clock next shows [minuteOfDay], which is a whole day if it does now. */
internal fun timeUntil(minuteOfDay: Int, now: Instant, zone: TimeZone): Duration {
  val next = Calendar.getInstance(zone).apply {
    timeInMillis = now.toEpochMilliseconds()
    set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
    set(Calendar.MINUTE, minuteOfDay % 60)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    if (timeInMillis <= now.toEpochMilliseconds()) add(Calendar.DAY_OF_MONTH, 1)
  }
  return (next.timeInMillis - now.toEpochMilliseconds()).milliseconds
}

/** Says nothing on a day when there's nothing left to revise. */
class RevisionReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
  @Inject lateinit var revision: DailyRevision

  // checked by canNotify
  @SuppressLint("MissingPermission")
  override suspend fun doWork(): Result {
    val context = applicationContext
    if (!context.canNotify()) return Result.success()
    val provider = context as QuranApplicationComponentProvider
    (provider.provideQuranApplicationComponent() as RevisionComponent).inject(this)
    val ayahs = revision.plan().ayahCount
    if (ayahs == 0) return Result.success()

    val notifications = NotificationManagerCompat.from(context)
    notifications.createNotificationChannel(
      NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
        .setName(context.getString(R.string.learning_revision_reminder))
        .build()
    )
    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_revision)
      .setContentTitle(context.getString(R.string.learning_revision_reminder_title))
      .setContentText(context.ayahCount(ayahs))
      .setContentIntent(
        PendingIntent.getActivity(
          context,
          0,
          Intent(context, RevisionActivity::class.java),
          PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
      )
      .setAutoCancel(true)
      .build()
    notifications.notify(NOTIFICATION_ID, notification)
    return Result.success()
  }

  private companion object {
    const val CHANNEL_ID = "learning_revision_reminder"
    const val NOTIFICATION_ID = 7310
  }
}

internal fun Context.needsNotificationPermission(): Boolean =
  Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
    PackageManager.PERMISSION_GRANTED

private fun Context.canNotify(): Boolean =
  !needsNotificationPermission() && NotificationManagerCompat.from(this).areNotificationsEnabled()
