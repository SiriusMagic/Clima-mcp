package com.zirakusa.clima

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
        intent?.let(::openFrom)
        val actions = AppActions(location = ::askLocation, toast = { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() },
            openArka = ::openArka, notifications = ::askNotifications)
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
        openFrom(intent)
    }

    /** A notification or a widget opens Clima on its place. */
    private fun openFrom(intent: Intent) {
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


    /** «Modo MCP» in Ajustes: it is turned on, allowed on the phone and given tokens in Arka, so this opens Arka. */
    private fun openArka() {
        val open = packageManager.getLaunchIntentForPackage("com.zirakusa.gatewayhub")
        if (open != null) startActivity(open) else Toast.makeText(this, R.string.mcp_no_arka, Toast.LENGTH_LONG).show()
    }
}
