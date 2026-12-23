package com.zirakusa.clima

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.zirakusa.clima.background.Notices
import com.zirakusa.clima.data.Asked
import com.zirakusa.clima.data.City
import com.zirakusa.clima.data.MapValues
import com.zirakusa.clima.data.Places
import com.zirakusa.clima.data.Requests
import com.zirakusa.clima.data.SharedValues
import com.zirakusa.clima.mcp.Proposals
import com.zirakusa.clima.ui.AskEnd
import com.zirakusa.clima.ui.ClimaApp
import com.zirakusa.clima.ui.ClimaState
import com.zirakusa.clima.ui.Page
import com.zirakusa.clima.ui.theme.ClimaTheme
import com.zirakusa.clima.widget.WidgetConfigActivity
import com.zirakusa.familia.hub.HubAsk
import com.zirakusa.familia.hub.HubIpc
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** Attacks on every door of Clima 1.0.1: what the AI asks, other apps' orders and the update. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "es-w411dp-h891dp-xhdpi")
class DoorsTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication()
    private val values by lazy { SharedValues(app) }
    private val quito = City(3652462, "Quito", -0.2299, -78.5249, "Pichincha", "Ecuador")
    private val loja = City(7, "Loja", -4.0, -79.2, "", "Ecuador")
    private fun state(kv: MapValues) = ClimaState(kv, Fixtures.Internet(), launch = { runBlocking { it() } }, now = { 1_000L }).apply { reload() }

    @Before fun start() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    /** 1.0.0 removed with a button in the notification, which any app that reads notifications can press. */
    @Test fun theNotificationSaysNothingAndHasNoButtons() {
        assertEquals(Asked.WAITING, AskNotes.propose(app, Proposals.remove(quito)))
        val n = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single()
        assertNull(n.actions); assertFalse(n.extras.toString().contains("Quito"))
        val opens = shadowOf(n.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, opens.component!!.className); assertEquals(setOf(MainActivity.ASK), opens.extras!!.keySet())
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS); assertEquals(Asked.SILENT, AskNotes.propose(app, Proposals.remove(loja)))
    }

    @Test fun onlyTheTapInsideRemovesAndOnlyThatPlace() {
        val kv = MapValues(); val places = Places(kv); places.add(quito); places.add(loja); val state = state(kv)
        val ends = mutableListOf<AskEnd>(); state.asks.onEnd = { ends += it }; val requests = Requests(kv) { 1_000L }
        compose.setContent { ClimaTheme(state.themeMode, state.accent) { ClimaApp(state) } }
        val first = requests.add(Proposals.remove(quito))!!; compose.onNodeWithText("Confirmar").assertDoesNotExist()
        state.asks.review(first.id); compose.waitForIdle(); compose.onNodeWithText("Quito · Pichincha, Ecuador").assertIsDisplayed()
        compose.onNodeWithText("No").performClick(); compose.waitForIdle(); assertEquals(2, places.list().size)
        val second = requests.add(Proposals.remove(quito))!!; state.asks.review(second.id); compose.waitForIdle()
        compose.onNodeWithText("Confirmar").performClick(); compose.waitForIdle(); assertEquals(listOf(loja), places.list()); assertEquals(listOf(AskEnd.DONE), ends)
        // Gone, another place with that number, «Mi ubicación» and unknown requests: nothing.
        state.asks.review(second.id); assertEquals(AskEnd.GONE, ends.last())
        for (odd in listOf(Proposals.remove(quito), Proposals.remove(loja.copy(name = "Otra")), Proposals.remove(loja.copy(id = City.HERE)), Proposals.remove(loja).copy(kind = "weather_place_clear"), Proposals.remove(loja).copy(args = "{}")))
            assertFalse(Proposals.apply(odd, kv))
        assertEquals(listOf(loja), places.list())
        val r = Requests(MapValues()) { 1L }; for (i in 1..Requests.PENDING) assertNotNull(r.add(first.copy(args = "$i"))); assertNull(r.add(first.copy(args = "x")))
    }

    @Test fun ordersFromOutsideOnlyShow() {
        values.put("asked_notifications", "1"); Places(values).add(quito); assertEquals(Asked.WAITING, AskNotes.propose(app, Proposals.remove(quito))); val id = Requests(values).pending().single().id
        for (i in listOf(Intent(), Intent("com.zirakusa.clima.action.REMOVE_PLACE").putExtra("com.zirakusa.clima.PLACE_ID", quito.id), Intent().putExtra(MainActivity.ASK, "x"), Intent().putExtra(MainActivity.ASK, id).putExtra("confirm", true),
            Intent().putExtra(Notices.EXTRA_PLACE, 99L), Intent().putExtra(HubAsk.OPEN, true), Intent().putExtra(MainActivity.ASK, id).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY))) {
            val old = i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
            val c = Robolectric.buildActivity(MainActivity::class.java, i.setClass(app, MainActivity::class.java)).create(); ShadowLooper.idleMainLooper()
            val s = MainActivity::class.java.getDeclaredField("state").apply { isAccessible = true }.get(c.get()) as ClimaState
            assertTrue(s.page == Page.MAIN || s.page == Page.SETTINGS); assertFalse(s.hereOn); assertFalse(HubIpc.enabled); if (old) assertNull(s.asks.shown)
            assertEquals(listOf(quito), Places(values).list()); assertEquals(1, Requests(values).pending().size); c.destroy()
        }
        // A widget number that isn't Clima's: the screen closes and changes nothing.
        val w = Robolectric.buildActivity(WidgetConfigActivity::class.java, Intent().putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, 5)).create()
        assertTrue(w.get().isFinishing)
    }

    /** Coming from 1.0.0 with the switch on: off, said once, and only the person turns it on. */
    @Test fun theUpdateTurnsItOff() {
        app.getSharedPreferences("hub_ipc", 0).edit().clear().putBoolean("enabled", true).commit()
        HubIpc.javaClass.getDeclaredField("prefs").apply { isAccessible = true }.set(HubIpc, null)
        HubIpc.load(app); assertFalse(HubIpc.enabled); assertNotNull(HubIpc.notice)
        val state = state(MapValues()); compose.setContent { ClimaTheme(state.themeMode, state.accent) { ClimaApp(state) } }
        compose.onNodeWithText("Entendido").performClick(); compose.waitForIdle(); assertNull(HubIpc.notice)
        state.openHub = true; state.page = Page.SETTINGS; compose.waitForIdle()
        compose.onNodeWithText("Solo tú puedes encenderlo", substring = true).assertExists(); assertFalse(HubIpc.enabled)
    }
}
