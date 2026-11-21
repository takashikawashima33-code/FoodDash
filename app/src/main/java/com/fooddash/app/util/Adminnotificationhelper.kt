package com.fooddash.app.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.fooddash.app.model.Order

/**
 * Posts a local notification when a new order arrives, so an admin with
 * the app open (foreground or backgrounded, not force-stopped) gets
 * alerted without needing to keep the screen open. This is NOT a full
 * push notification system — if the app process is fully killed, no
 * Firestore listener is running, so nothing fires. A true "notify even
 * when fully closed" setup needs a Cloud Function (triggered server-side
 * on order creation) + Firebase Cloud Messaging to a stored admin device
 * token, which is a separate backend piece from what runs on-device here.
 */
object AdminNotificationHelper {

    private const val CHANNEL_ID = "new_orders"
    private const val CHANNEL_NAME = "New Orders"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a new customer order comes in"
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun notifyNewOrder(context: Context, order: Order) {
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("New order received")
            .setContentText("Order #${order.id.take(6).uppercase()} \u2014 \u20b1${order.total.toInt()}")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context)
                .notify(order.id.hashCode(), notification)
        } catch (e: SecurityException) {
            // POST_NOTIFICATIONS permission not granted (Android 13+) — skip silently.
        }
    }
}