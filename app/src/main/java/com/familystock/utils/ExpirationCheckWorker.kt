package com.familystock.utils

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.familystock.FamilyStockApp
import com.familystock.R
import com.familystock.data.db.AppDatabase
import com.familystock.ui.MainActivity
import java.util.Calendar
import java.util.concurrent.TimeUnit

class ExpirationCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getInstance(applicationContext)
        val lotDao = db.lotDao()
        val articleDao = db.articleDao()

        // Lots expirant dans les 7 jours
        val threshold = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 7) }.time
        val expiringLots = lotDao.getExpiringSoon(threshold).value ?: return Result.success()

        if (expiringLots.isNotEmpty()) {
            sendNotification(
                id = 1001,
                channel = FamilyStockApp.CHANNEL_EXPIRY,
                title = "⏰ ${expiringLots.size} produit(s) à consommer bientôt",
                text = "Vérifiez votre stock pour éviter le gaspillage"
            )
        }

        // Articles sous le stock minimum
        val articles = articleDao.getAllSync()
        val criticalCount = articles.count { article ->
            val total = lotDao.getTotalQuantity(article.barcode) ?: 0
            total < article.minStock
        }

        if (criticalCount > 0) {
            sendNotification(
                id = 1002,
                channel = FamilyStockApp.CHANNEL_STOCK,
                title = "⛔ $criticalCount article(s) en stock critique",
                text = "Des produits nécessitent un réapprovisionnement urgent"
            )
        }

        return Result.success()
    }

    private fun sendNotification(id: Int, channel: String, title: String, text: String) {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE)
            as NotificationManager
        manager.notify(id, notification)
    }
}
