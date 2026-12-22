package com.zirakusa.clima.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zirakusa.clima.background.Jobs

/** «Actualizar» on a widget. Not exported: only this app's own widget buttons reach it. */
class WidgetActions : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == REFRESH) Jobs.now(context)
    }

    companion object { const val REFRESH = "com.zirakusa.clima.widget.REFRESH" }
}
