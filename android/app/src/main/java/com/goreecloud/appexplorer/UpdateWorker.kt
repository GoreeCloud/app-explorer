package com.goreecloud.appexplorer

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** Looks at the sources when the person wants that, and says once when something is ready. It never installs. */
internal class UpdateWorker(context: Context, work: WorkerParameters) : CoroutineWorker(context, work) {
    override suspend fun doWork(): Result {
        val explorer = Explorer.of(applicationContext)
        explorer.refreshNow()
        if (explorer.choices.tell) tell(applicationContext, explorer.mine.value.orEmpty().filter { it.update != null && "${it.id} ${it.update.code}" !in explorer.choices.skipped })
        return Result.success()
    }

    companion object {
        private const val CHANNEL = "updates"

        fun schedule(context: Context) {
            val choices = Explorer.of(context).choices
            val work = WorkManager.getInstance(context)
            if (choices.often == Often.Never) { work.cancelUniqueWork("look"); return }
            work.enqueueUniquePeriodicWork(
                "look", ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<UpdateWorker>(if (choices.often == Often.Day) 1 else 7, TimeUnit.DAYS).setInitialDelay(12, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(if (choices.onlyWifi) NetworkType.UNMETERED else NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build()).build(),
            )
        }

        private fun tell(context: Context, ready: List<Mine>) {
            val notices = context.getSystemService(NotificationManager::class.java)
            if (ready.isEmpty()) return notices.cancel(1)
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            notices.createNotificationChannel(NotificationChannel(CHANNEL, "Updates", NotificationManager.IMPORTANCE_LOW))
            val open = Intent(context, MainActivity::class.java).putExtra(MainActivity.OPEN, Place.Updates.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            notices.notify(1, NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.explorer_notice).setColor(0xFF00707F.toInt())
                .setContentTitle(if (ready.size == 1) "1 update is ready" else "${ready.size} updates are ready").setContentText(ready.take(4).joinToString(", ") { it.name } + if (ready.size > 4) " and more" else "")
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setOnlyAlertOnce(true).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(context, 1, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build())
        }
    }
}
