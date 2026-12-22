package com.zirakusa.clima.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.zirakusa.clima.data.SharedValues
import com.zirakusa.clima.data.WidgetKind
import com.zirakusa.clima.ui.theme.ClimaTheme
import com.zirakusa.familia.Languages

/**
 * «Lugar del widget»: which place a widget shows (or the one shown in Clima); «Dos lugares» picks two. Android opens it
 * when a widget is added, and the widget's swap icon opens it again. Only this app's own widget ids are accepted.
 */
class WidgetConfigActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(Languages.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        // Another app could start this screen with any number: only a widget of this app is configured.
        val kind = Widgets.kindOf(this, id) ?: return finish()
        enableEdgeToEdge()
        val values = SharedValues(this)
        val choice = WidgetChoice(values, id, kind)
        setContent {
            ClimaTheme(choice.themeMode, choice.accent) {
                WidgetConfigScreen(choice) {
                    Widgets.paint(this, AppWidgetManager.getInstance(this), id, kind)
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                    finish()
                }
            }
        }
    }
}

/** The places and the current choice of one widget. */
class WidgetChoice(values: com.zirakusa.clima.data.KeyValues, val id: Int, val kind: WidgetKind) {
    private val settings = com.zirakusa.clima.data.Settings(values)
    private val places = com.zirakusa.clima.data.Places(values)
    val shown = com.zirakusa.clima.data.Places.shown(places.list(), places.here.takeIf { settings.here })
    val slots = if (kind == WidgetKind.TWO) 2 else 1
    fun chosen(slot: Int) = settings.widgetPlace(id, slot)
    fun choose(slot: Int, place: Long?) = settings.setWidgetPlace(id, place, slot)
    val themeMode = settings.theme?.let { runCatching { com.zirakusa.clima.ui.theme.ThemeMode.valueOf(it) }.getOrNull() } ?: com.zirakusa.clima.ui.theme.ThemeMode.BLACK
    val accent = settings.accent?.let { runCatching { com.zirakusa.clima.ui.theme.Accent.valueOf(it) }.getOrNull() } ?: com.zirakusa.clima.ui.theme.Accent.NARANJA
}
