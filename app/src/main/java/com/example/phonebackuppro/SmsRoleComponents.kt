package com.example.phonebackuppro

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle

// Required by Android for the default-SMS role. This app is not a messaging client:
// it only becomes default temporarily so that imported messages can be written.
class ComposeSmsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        finish()
    }
}

/** While this app is the default SMS app, saving incoming messages is its job: without this they would be lost. */
class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (parts == null || parts.isEmpty()) return
        val from = parts[0].displayOriginatingAddress.orEmpty()
        val body = parts.joinToString("") { it.displayMessageBody.orEmpty() }   // long messages arrive in pieces
        val values = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, from)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, System.currentTimeMillis())
            put(Telephony.Sms.DATE_SENT, parts[0].timestampMillis)
            put(Telephony.Sms.READ, 0)
            put(Telephony.Sms.SEEN, 0)
            val sim = intent.getIntExtra("subscription", -1)
            if (sim >= 0) put(Telephony.Sms.SUBSCRIPTION_ID, sim)
        }
        runCatching { context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values) }
        runCatching {
            context.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel("sms_in", tr("پیامک دریافتی"), NotificationManager.IMPORTANCE_HIGH))
            val n = NotificationCompat.Builder(context, "sms_in")
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(from)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)   // codes are not shown on a locked screen
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify((System.currentTimeMillis() % 100000).toInt() + 1000, n)
        }
    }
}

class MmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {}
}

class RespondViaMessageService : Service() {
    override fun onBind(intent: Intent?) = null
}
