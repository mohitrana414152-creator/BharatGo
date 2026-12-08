package com.example.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object AppNotificationManager {
    private const val CHANNEL_BOOKINGS = "bharatgo_bookings"
    private const val CHANNEL_NEARBY_GROWTH = "bharatgo_nearby_growth"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val bookingsChannel = NotificationChannel(
                CHANNEL_BOOKINGS,
                "बुकिंग व OTP अपडेट / Bookings & OTP",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "ड्राइवर, सेवा और डिलीवरी बुकिंग कन्फर्मेशन व 4-अंक OTP सूचनाएं"
            }
            val nearbyChannel = NotificationChannel(
                CHANNEL_NEARBY_GROWTH,
                "नए ड्राइवर व बाज़ार अलर्ट / Nearby Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "आसपास जुड़ने वाले नए असली ड्राइवर, पार्टनर और विशेष अपडेट"
            }
            manager.createNotificationChannel(bookingsChannel)
            manager.createNotificationChannel(nearbyChannel)
        }
    }

    private fun buildLaunchIntent(context: Context, listingId: Long? = null): PendingIntent {
        val intent = if (listingId != null && listingId > 0L) {
            Intent(Intent.ACTION_VIEW, Uri.parse("bharatgo://listing/$listingId"), context, MainActivity::class.java)
        } else {
            Intent(context, MainActivity::class.java)
        }.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            (listingId ?: 0L).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun notifyAlertsEnabled(context: Context, isHindi: Boolean) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val title = if (isHindi) "BharatGo नोटिफिकेशन चालू!" else "BharatGo Notifications Enabled"
        val body = if (isHindi) {
            "अब आपको आसपास जुड़ने वाले नए ड्राइवर, बुकिंग अपडेट और OTP अलर्ट तुरंत मिलेंगे।"
        } else {
            "You will receive real-time booking updates, handover OTPs, and new nearby driver/service alerts."
        }
        dispatchNotification(
            context = context,
            channelId = CHANNEL_NEARBY_GROWTH,
            notificationId = 1001,
            title = title,
            body = body,
            pendingIntent = buildLaunchIntent(context)
        )
    }

    fun notifyBookingConfirmed(
        context: Context,
        bookingId: Long,
        listingTitle: String,
        otp: String,
        isHindi: Boolean
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val title = if (isHindi) "बुकिंग #$bookingId पक्की हुई!" else "Booking #$bookingId Confirmed!"
        val body = if (isHindi) {
            "$listingTitle • हैंडओवर OTP: $otp (ड्राइवर/पार्टनर को सेवा शुरू या डिलीवरी पर दें)"
        } else {
            "$listingTitle • Handover OTP: $otp"
        }
        dispatchNotification(
            context = context,
            channelId = CHANNEL_BOOKINGS,
            notificationId = 2000 + bookingId.toInt(),
            title = title,
            body = body,
            pendingIntent = buildLaunchIntent(context)
        )
    }

    fun notifyNewProviderLive(
        context: Context,
        listingId: Long,
        titleText: String,
        city: String,
        isDriver: Boolean,
        isHindi: Boolean
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val title = when {
            isDriver && isHindi -> "नए असली ड्राइवर लाइव हुए ($city)"
            isDriver -> "New Real Driver Available ($city)"
            isHindi -> "नई सेवा / लिस्टिंग लाइव हुई ($city)"
            else -> "New Listing Live ($city)"
        }
        val body = if (isHindi) {
            "$titleText — BharatGo पर अभी तारीख व समय के अनुसार बुक करें।"
        } else {
            "$titleText — Tap to view availability & book on BharatGo."
        }
        dispatchNotification(
            context = context,
            channelId = CHANNEL_NEARBY_GROWTH,
            notificationId = 3000 + listingId.toInt(),
            title = title,
            body = body,
            pendingIntent = buildLaunchIntent(context, listingId)
        )
    }

    private fun dispatchNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        pendingIntent: PendingIntent
    ) {
        try {
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.img_bharatgo_brand_icon_1796730056177)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(
                    if (channelId == CHANNEL_BOOKINGS) NotificationCompat.PRIORITY_HIGH
                    else NotificationCompat.PRIORITY_DEFAULT
                )
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked mid-session
        }
    }
}
