package com.zirakusa.clima.mcp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import androidx.core.app.NotificationCompat
import com.zirakusa.clima.R
import com.zirakusa.clima.background.Jobs
import com.zirakusa.clima.background.Notices
import com.zirakusa.clima.data.City
import com.zirakusa.clima.data.Places
import com.zirakusa.clima.data.SharedValues
import com.zirakusa.clima.widget.Widgets

/**
 * weather_place_remove never removes on its own: it posts «¿Quitar <lugar>?» on the phone with a «Quitar» button, and
 * only that tap (the person's) removes the place ([RemovePlaceReceiver], not exported, immutable PendingIntent). Without
 * notifications it cannot ask, and says so.
 */
object RemoveAsk {
    const val ACTION = "com.zirakusa.clima.action.REMOVE_PLACE"
    const val EXTRA_ID = "com.zirakusa.clima.PLACE_ID"
    const val CHANNEL = "arka_requests"
    private const val TAG = "remove"

    /** Posts the question; false when the phone does not let Clima show notifications. */
    fun post(context: Context, city: City): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!Notices.allowed(context) || !manager.areNotificationsEnabled()) return false
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.channel_arka), NotificationManager.IMPORTANCE_HIGH))
        val confirm = PendingIntent.getBroadcast(context, code(city.id),
            Intent(context, RemovePlaceReceiver::class.java).setAction(ACTION).putExtra(EXTRA_ID, city.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val text = context.getString(R.string.remove_ask_text, city.name)
        @Suppress("MissingPermission") // checked above (Notices.allowed)
        manager.notify(TAG, code(city.id), NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_clima)
            .setContentTitle(context.getString(R.string.remove_ask_title, city.name)).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .addAction(0, context.getString(R.string.remove), confirm).setAutoCancel(true).build())
        return true
    }

    internal fun code(id: Long) = (id xor (id ushr 32)).toInt()
    internal fun cancel(context: Context, id: Long) = context.getSystemService(NotificationManager::class.java)?.cancel(TAG, code(id))
}

/** The «Quitar» of [RemoveAsk]'s notification: the person agreed, so the place goes (and the screen and widgets follow). */
class RemovePlaceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != RemoveAsk.ACTION) return
        val id = intent.getLongExtra(RemoveAsk.EXTRA_ID, Long.MIN_VALUE)
        if (id == Long.MIN_VALUE || id == City.HERE) return
        Places(SharedValues(context)).remove(id)
        RemoveAsk.cancel(context, id)
        Handler(context.mainLooper).post { McpMode.onChanged() }
        Widgets.paintAll(context)
        Jobs.schedule(context)
    }
}
