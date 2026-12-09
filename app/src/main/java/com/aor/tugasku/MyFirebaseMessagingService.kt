package com.aor.tugasku

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.net.HttpURLConnection
import java.net.URL

class MyFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "Refreshed FCM Token: $token")
        // Aplikasi nyata: kirim token baru ke server
    }

    // Dipanggil saat aplikasi di foreground, atau untuk pesan berisi data payload
    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d(TAG, "Message received from: ${remoteMessage.from}")

        val notif = remoteMessage.notification
        val title = notif?.title ?: remoteMessage.data["title"] ?: "Pengingat TugasKu"
        val body = notif?.body ?: remoteMessage.data["body"] ?: "Ada pesan baru"
        val imageUrl = notif?.imageUrl?.toString() ?: remoteMessage.data["image"]

        // Metode ini berjalan di thread latar belakang, jadi aman mengunduh gambar di sini
        val bitmap = imageUrl?.let { downloadBitmap(it) }

        sendNotification(title, body, bitmap)
    }

    private fun downloadBitmap(url: String): Bitmap? {
        return try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.doInput = true
            conn.connect()
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal mengunduh gambar notifikasi", e)
            null
        }
    }

    private fun sendNotification(title: String, body: String, image: Bitmap?) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pengingat Tugas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Notifikasi pengingat tugas kuliah" }
            manager.createNotificationChannel(channel)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setColor(ContextCompat.getColor(this, R.color.tk_primary))
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)

        if (image != null) {
            // Gambar besar saat notifikasi dibuka/diperluas
            builder
                .setLargeIcon(image)
                .setStyle(
                    NotificationCompat.BigPictureStyle()
                        .bigPicture(image)
                        .bigLargeIcon(null as Bitmap?)
                )
        } else {
            // Tanpa gambar: teks panjang tetap terbaca penuh
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(body))
        }

        manager.notify(System.currentTimeMillis().toInt(), builder.build())
    }

    companion object {
        private const val TAG = "MyFCMService"
        private const val CHANNEL_ID = "tugasku_channel"
    }
}