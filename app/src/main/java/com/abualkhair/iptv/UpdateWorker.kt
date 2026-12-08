package com.abualkhair.iptv

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.work.*
import java.util.concurrent.TimeUnit

class UpdateWorker(c: Context, p: WorkerParameters) : Worker(c, p) {
    override fun doWork(): Result {
        val fresh = Repo.refresh(applicationContext)
        if (fresh.isNotEmpty()) notify(applicationContext, fresh)
        return Result.success()
    }

    companion object {
        fun schedule(c: Context) {
            val req = PeriodicWorkRequestBuilder<UpdateWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(c).enqueueUniquePeriodicWork("upd", ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun notify(c: Context, names: List<String>) {
            try {
                val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= 26)
                    nm.createNotificationChannel(NotificationChannel("new", "جديد", NotificationManager.IMPORTANCE_DEFAULT))
                val n = android.app.Notification.Builder(c).apply {
                    if (Build.VERSION.SDK_INT >= 26) setChannelId("new")
                    setSmallIcon(android.R.drawable.stat_notify_more)
                    setContentTitle("وصل محتوى جديد (${names.size})")
                    setContentText(names.take(3).joinToString("، "))
                }.build()
                nm.notify(1, n)
            } catch (e: Exception) { }
        }
    }
}
