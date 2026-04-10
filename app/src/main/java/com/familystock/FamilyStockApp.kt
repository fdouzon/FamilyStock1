package com.familystock

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.work.*
import com.familystock.utils.ExpirationCheckWorker
import java.util.concurrent.TimeUnit

class FamilyStockApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        scheduleExpirationCheck()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)

            manager.createNotificationChannel(NotificationChannel(
                CHANNEL_EXPIRY, "Expirations proches",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Alertes pour les produits qui vont expirer" })

            manager.createNotificationChannel(NotificationChannel(
                CHANNEL_STOCK, "Stock insuffisant",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Alertes de stock bas ou critique" })
        }
    }

    private fun scheduleExpirationCheck() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .build()

        val work = PeriodicWorkRequestBuilder<ExpirationCheckWorker>(1, TimeUnit.DAYS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "expiration_check",
            ExistingPeriodicWorkPolicy.KEEP,
            work
        )
    }

    companion object {
        const val CHANNEL_EXPIRY = "expiry_alerts"
        const val CHANNEL_STOCK  = "stock_alerts"
    }
}
