package com.zirakusa.clima.background

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.zirakusa.clima.MainActivity
import com.zirakusa.clima.R
import com.zirakusa.clima.data.Notice
import com.zirakusa.clima.data.Settings
import com.zirakusa.clima.data.SharedValues
import com.zirakusa.clima.data.Units
import com.zirakusa.clima.ui.screens.clock
import com.zirakusa.clima.ui.screens.skyName

/**
 * The two kinds of notification: «Resumen diario» (one at a time, replaced) and «Aviso de lluvia». A tap opens Clima on
 * that place. Nothing is posted without Android's permission (asked when a switch is turned on).
 */
object Notices {
    const val DAILY = "daily"
    const val RAIN = "rain"
    const val EXTRA_PLACE = "com.zirakusa.clima.PLACE"

    fun allowed(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun channels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(DAILY, context.getString(R.string.channel_daily), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(RAIN, context.getString(R.string.channel_rain), NotificationManager.IMPORTANCE_HIGH))
    }

    /** The title and text of a notice, in the person's units. */
    fun texts(context: Context, notice: Notice): Pair<String, String> {
        val s = Settings(SharedValues(context))
        return when (notice) {
            is Notice.Daily -> {
                val b = notice.brief
                val day = context.getString(if (b.tomorrow) R.string.tomorrow else R.string.today)
                val advice = b.advice?.let { context.resources.getStringArray(R.array.brief_advice)[it.ordinal] }
                val text = context.getString(R.string.brief_text, Units.temp(b.min, s.temp), Units.temp(b.max, s.temp),
                    "${Units.wind(b.windKmh, s.wind)} ${s.wind.symbol}", b.humidity)
                context.getString(R.string.brief_title, notice.city.name, day, context.getString(skyName(b.sky))) to listOfNotNull(advice, text).joinToString(" · ")
            }
            is Notice.Rain -> {
                val at = clock(notice.soon.at, DateFormat.is24HourFormat(context))
                context.getString(if (notice.soon.storm) R.string.storm_title else R.string.rain_title, at, notice.city.name) to
                    context.getString(R.string.rain_text, notice.soon.chance, "%.1f".format(notice.soon.mm))
            }
        }
    }

    fun post(context: Context, notice: Notice) {
        if (!allowed(context)) return
        channels(context)
        val (title, text) = texts(context, notice)
        val open = PendingIntent.getActivity(context, notice.city.id.hashCode(),
            Intent(context, MainActivity::class.java).putExtra(EXTRA_PLACE, notice.city.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val channel = if (notice is Notice.Daily) DAILY else RAIN
        val n = NotificationCompat.Builder(context, channel).setSmallIcon(R.drawable.ic_stat_clima).setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true)
            .setCategory(if (notice is Notice.Daily) NotificationCompat.CATEGORY_RECOMMENDATION else NotificationCompat.CATEGORY_EVENT).build()
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        // One daily summary at a time (replaced); one rain alert at a time.
        if (allowed(context)) nm.notify(if (notice is Notice.Daily) 1 else 2, n)
    }
}
