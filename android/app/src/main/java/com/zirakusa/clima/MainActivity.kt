package com.zirakusa.clima

import androidx.compose.runtime.snapshotFlow
import com.zirakusa.clima.ui.AskEnd
import com.zirakusa.familia.hub.HubAsk
import com.zirakusa.familia.hub.HubIpc
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.SideEffect
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.zirakusa.clima.background.Jobs
import com.zirakusa.clima.background.Notices
import com.zirakusa.clima.data.Scene
import com.zirakusa.clima.data.SharedValues
import com.zirakusa.clima.data.Sound
import com.zirakusa.clima.widget.Widgets
import com.zirakusa.clima.mcp.McpMode
import com.zirakusa.clima.ui.AppActions
import com.zirakusa.clima.ui.ClimaApp
import com.zirakusa.clima.ui.ClimaState
import com.zirakusa.clima.ui.Page
import com.zirakusa.clima.ui.theme.ClimaColors
import com.zirakusa.clima.ui.theme.ClimaTheme
import kotlinx.coroutines.launch
import android.content.Context
import com.zirakusa.familia.Languages

/** Creates the state, asks for the location when the user wants «Mi ubicación», refreshes on return and does what the screens ask. */
class MainActivity : ComponentActivity() {
    /** Ajustes › Idioma (family module, as in Stone). */
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(Languages.wrap(newBase))

    private lateinit var state: ClimaState
    private lateinit var ambience: Ambience
    private var resumed = false
    private val location = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) locate(turnOn = true) else Toast.makeText(this, R.string.location_denied, Toast.LENGTH_LONG).show()
    }
    private var notificationsDone: (Boolean) -> Unit = {}
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Toast.makeText(this, R.string.notifications_denied, Toast.LENGTH_LONG).show()
        notificationsDone(granted)
    }

    private val askAsks = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppIcon.load(this)
        enableEdgeToEdge()
        val connectivity = getSystemService(ConnectivityManager::class.java)
        state = ClimaState(SharedValues(this), Net, launch = { block -> lifecycleScope.launch { block() } },
            language = resources.configuration.locales[0].language, country = resources.configuration.locales[0].country,
            metered = { connectivity?.isActiveNetworkMetered == true })
        // Widgets and background jobs follow the places and the switches.
        state.onChange = { Widgets.paintAll(this); Jobs.schedule(this) }
        McpMode.onChanged = { state.reload(); state.onChange() }
        McpMode.load(this)
        ambience = Ambience(this)
        HubIpc.load(this)
        state.asks.onDecided = { AskNotes.cancel(this, it) }
        state.asks.onEnd = { if (it != AskEnd.DONE) Toast.makeText(this, if (it == AskEnd.CHANGED) R.string.ask_changed else R.string.ask_gone, Toast.LENGTH_LONG).show() }
        lifecycleScope.launch { snapshotFlow { HubIpc.enabled }.collect { if (it) askForArka() } }
        if (savedInstanceState == null) handle(intent)
        val actions = AppActions(location = ::askLocation, toast = { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() },
            notifications = ::askNotifications)
        setContent {
            ClimaTheme(state.themeMode, state.accent) {
                // The weather is always on a sky (white text); the other pages follow the theme.
                val light = ClimaColors.isLight && state.page != Page.MAIN
                SideEffect { WindowCompat.getInsetsController(window, window.decorView).run { isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light } }
                BackHandler(state.page != Page.MAIN) { state.page = Page.MAIN }
                ClimaApp(state, actions)
                // «Sonido de fondo»: the sound of the sky shown, only while Clima is in front.
                val sound = if (state.sound && state.page == Page.MAIN) Scene.of(state.forecast?.now?.sky, state.forecast?.now?.day ?: true).sound else Sound.NONE
                SideEffect { if (resumed) ambience.play(sound) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /**
     * Any app can open this screen with whatever it likes in its [intent]. Three things are read, and each just shows
     * something: a request of Arka's by its number, the page of the connection, and one of the saved places (a widget or a
     * notification). An order opened again from the recent apps is an old one.
     */
    private fun handle(intent: Intent?) {
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        intent.getStringExtra(ASK)?.let { intent.removeExtra(ASK); state.reload(); state.asks.review(it); return }
        if (HubAsk.opens(intent)) { intent.removeExtra(HubAsk.OPEN); state.openHub = true; state.page = Page.SETTINGS; return }
        val id = intent.getLongExtra(Notices.EXTRA_PLACE, Long.MIN_VALUE)
        if (id != Long.MIN_VALUE) { state.reload(); state.show(id) }
    }

    override fun onPause() {
        super.onPause()
        resumed = false
        ambience.stop()
    }

    override fun onResume() {
        super.onResume()
        HubIpc.refresh()
        resumed = true
        if (state.sound) ambience.play(Scene.of(state.forecast?.now?.sky, state.forecast?.now?.day ?: true).sound)
        Jobs.schedule(this)
        state.h24 = DateFormat.is24HourFormat(this)
        state.reload()
        if (state.hereOn && allowed()) locate(turnOn = false)
        state.refresh()
    }

    private fun allowed() = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun askLocation() = if (allowed()) locate(turnOn = true) else location.launch(Manifest.permission.ACCESS_COARSE_LOCATION)

    /** A notification switch: Android 13+ asks first; older phones need no question. */
    private fun askNotifications(done: (Boolean) -> Unit) {
        if (Notices.allowed(this)) return done(true)
        notificationsDone = done
        if (Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS) else done(true)
    }

    private fun locate(turnOn: Boolean) {
        if (turnOn) state.changeHere(true)
        Here.find(this) { where ->
            if (where != null) state.located(where.latitude, where.longitude, getString(R.string.here))
            else if (turnOn) Toast.makeText(this, R.string.location_unknown, Toast.LENGTH_LONG).show()
            if (turnOn) state.page = Page.MAIN
        }
    }

    /** Arka's question needs notifications (Android 13+): asked once, when the person turns the connection on. */
    private fun askForArka() {
        val values = SharedValues(this)
        if (Build.VERSION.SDK_INT < 33 || Notices.allowed(this) || values.get(ASKED) != null) return
        values.put(ASKED, "1")
        askAsks.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    companion object {
        /** The number of a request of Arka's, from its notification. */
        const val ASK = "ask"
        private const val ASKED = "asked_notifications"
    }
}
