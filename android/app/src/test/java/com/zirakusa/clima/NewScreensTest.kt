package com.zirakusa.clima

import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.zirakusa.clima.data.City
import com.zirakusa.clima.data.MapValues
import com.zirakusa.clima.data.Places
import com.zirakusa.clima.data.Settings
import com.zirakusa.clima.data.SharedValues
import com.zirakusa.clima.data.WidgetKind
import com.zirakusa.clima.ui.AppActions
import com.zirakusa.clima.ui.ClimaApp
import com.zirakusa.clima.ui.ClimaState
import com.zirakusa.clima.ui.Page
import com.zirakusa.clima.ui.theme.ClimaTheme
import com.zirakusa.clima.widget.WidgetChoice
import com.zirakusa.clima.widget.WidgetConfigScreen
import com.zirakusa.clima.widget.Widgets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The 1.0 screens, painted and used: the weather cards, «Lugares» (swipe, choose, order, undo), «Añadir lugar», Ajustes, widgets. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "es-w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NewScreensTest {
    @get:Rule val compose = createComposeRule()
    private val values = MapValues()
    private val net = Fixtures.Internet()
    private val quito = City(3652462, "Quito", -0.2299, -78.5249, "Pichincha", "Ecuador")
    private val loja = City(7, "Loja", -4.0, -79.2, "Loja", "Ecuador")
    private val manta = City(8, "Manta", -0.95, -80.7, "Manabí", "Ecuador")

    private fun shot(name: String) { compose.waitForIdle(); onView(isRoot()).captureRoboImage("build/screenshots/clima-$name.png") }
    private fun state() = ClimaState(values, net, launch = { runBlocking { it() } }, now = { 1_000L }, country = "EC")
    private fun show(state: ClimaState, actions: AppActions = AppActions()) = compose.setContent { ClimaTheme(state.themeMode, state.accent) { ClimaApp(state, actions) } }
    private fun withPlaces(): ClimaState {
        listOf(quito, loja, manta).forEach { Places(values).add(it) }
        return state().also { s -> s.shown.indices.forEach { s.select(it) }; s.select(0) }
    }

    @Test fun weatherCards() {
        val state = withPlaces()
        show(state)
        listOf("Próximas 24 horas", "Lluvia hacia las 14:00", "Pronóstico de 16 días", "Precipitación", "Lluvia moderada", "Fuerza 2 · Brisa suave",
            "Para tu día", "Sol", "12 h 12 min de luz").forEach { compose.onNodeWithText(it).assertExists() }
        shot("weather-cards")
        compose.onNodeWithText("Ropa").performScrollTo().performClick()
        compose.onNodeWithText("Según la sensación térmica: ropa ligera desde 22°, una capa desde 15°, abrigo desde 6° y abrigo grueso por debajo.").assertExists()
    }

    @Test fun placesSwipeChooseOrderAndUndo() {
        val state = withPlaces()
        state.page = Page.PLACES
        show(state)
        compose.onNodeWithText("Loja").assertExists()
        shot("places-cards")
        compose.onNodeWithText("Loja").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(listOf(quito.id, manta.id), Places(values).list().map { it.id })
        compose.onNodeWithText("Deshacer").performClick()
        compose.waitForIdle()
        assertEquals(listOf(quito.id, loja.id, manta.id), Places(values).list().map { it.id })

        compose.onNodeWithText("Manta").performTouchInput { longClick() }
        compose.onNodeWithText("1 elegido").assertExists()
        shot("places-choosing")
        compose.onNodeWithContentDescription("Seleccionar todo").performClick()
        compose.onNodeWithText("3 elegidos").assertExists()
        // The handle offers «Bajar» to screen readers: Quito goes below Loja.
        val down = SemanticsMatcher("has Bajar") { n -> n.config.getOrElseNullable(SemanticsActions.CustomActions) { null }?.any { it.label == "Bajar" } == true }
        compose.onAllNodesWithContentDescription("Arrastrar para ordenar")[0].assert(down)
        compose.onAllNodesWithContentDescription("Arrastrar para ordenar")[0].let { node ->
            val action = node.fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == "Bajar" }
            compose.runOnIdle { action.action() }
        }
        compose.waitForIdle()
        assertEquals(listOf(loja.id, quito.id, manta.id), Places(values).list().map { it.id })
        compose.onNodeWithText("Quitar").performClick()
        compose.waitForIdle()
        assertTrue(Places(values).list().isEmpty())
        compose.onNodeWithText("3 lugares quitados").assertExists()
        compose.onNodeWithText("Deshacer").performClick()
        compose.waitForIdle()
        assertEquals(3, Places(values).list().size)
    }

    @Test fun addPlaceWithPopularCities() {
        val state = state()
        state.page = Page.ADD
        show(state)
        compose.onNodeWithText("Ciudades populares").assertExists()
        compose.onNodeWithText("Ubicación actual").assertExists()
        shot("add-place")
        compose.onNodeWithText("Guayaquil").performClick()
        assertEquals("Guayaquil", state.query)
        state.search()
        compose.onNodeWithText("Azuay, Ecuador").assertExists()
        compose.onNodeWithText("Azuay, Ecuador").performClick()
        assertEquals(Page.MAIN, state.page); assertEquals("Cuenca", state.current!!.name)
    }

    @Test fun settingsAskBeforeAlerts() {
        val state = state()
        state.page = Page.SETTINGS
        var granted = false
        var asked = 0
        show(state, AppActions(notifications = { done -> asked++; done(granted) }))
        compose.onNodeWithText("Notificaciones").assertExists()
        compose.onNodeWithText("Aviso de lluvia").performScrollTo().performClick()
        assertEquals(1, asked); assertFalse(state.rainAlert)                          // permission refused: stays off
        granted = true
        compose.onNodeWithText("Aviso de lluvia").performScrollTo().performClick()
        assertTrue(state.rainAlert); assertTrue(Settings(values).rainAlert)
        compose.onNodeWithText("Resumen de la mañana").performScrollTo().performClick()
        assertTrue(state.morning)
        compose.onNodeWithText("Actualizar con datos móviles").performScrollTo().performClick()
        assertFalse(Settings(values).cellular)
        compose.onNodeWithText("Sonido de fondo").performScrollTo().performClick()
        assertTrue(Settings(values).sound)
        shot("settings-alerts")
    }

    @Test fun widgetPlaceScreen() {
        listOf(quito, loja).forEach { Places(values).add(it) }
        val choice = WidgetChoice(values, 42, WidgetKind.TWO)
        var done = false
        compose.setContent { ClimaTheme(choice.themeMode, choice.accent) { WidgetConfigScreen(choice) { done = true } } }
        compose.onNodeWithText("Segundo lugar").assertExists()
        shot("widget-place")
        compose.onAllNodesWithText("Loja")[0].performClick()
        compose.onAllNodesWithText("Quito")[1].performClick()
        compose.onNodeWithText("Listo").performClick()
        assertTrue(done); assertEquals(loja.id, Settings(values).widgetPlace(42, 0)); assertEquals(quito.id, Settings(values).widgetPlace(42, 1))
    }

    /** The widgets paint the saved forecast (no internet), say when there is no place, and a removed place falls back. */
    @Test fun widgetsPaintSavedForecasts() {
        val app = RuntimeEnvironment.getApplication()
        val kv = SharedValues(app)
        fun text(kind: WidgetKind, @Suppress("UNUSED_PARAMETER") slot: Int, view: Int): String =
            Widgets.views(app, 5, kind).apply(app, FrameLayout(app)).findViewById<TextView>(view).text.toString()
        assertEquals("Toca para elegir un lugar", text(WidgetKind.NOW, 0, R.id.message))
        Places(kv).add(quito)
        assertEquals("Abre Clima para traer el pronóstico de Quito", text(WidgetKind.NOW, 0, R.id.message))
        Places(kv).store(quito.id, Fixtures.forecast16, System.currentTimeMillis())
        assertEquals("14°", text(WidgetKind.NOW, 0, R.id.temp))
        assertEquals("Máx 19° · Mín 9°", text(WidgetKind.NOW, 0, R.id.maxmin))
        assertEquals("Parcialmente nublado", text(WidgetKind.MINI, 0, R.id.desc))
        assertEquals("17°", text(WidgetKind.TOMORROW, 0, R.id.temp))
        assertEquals("10:00", text(WidgetKind.HOURLY, 0, R.id.h0_t))
        assertEquals("Quito", text(WidgetKind.CLOCK, 0, R.id.city))
        assertEquals("Añadir segundo lugar", text(WidgetKind.TWO, 0, R.id.c1_desc))
        assertEquals("Viaje", text(WidgetKind.LIFE, 0, R.id.x0_t))                       // «Índices de vida»
        assertEquals("Ropa", text(WidgetKind.LIFE, 0, R.id.x2_t))
        assertEquals("Abrigo", text(WidgetKind.LIFE, 0, R.id.x2_v))                      // sensación 13°
        assertEquals("14°", text(WidgetKind.LIFE, 0, R.id.temp))
        Settings(kv).setWidgetPlace(5, 999)                                              // a place removed since
        assertEquals("Quito", text(WidgetKind.NOW, 0, R.id.city))
    }

    /** The legal pages tell the truth: Open‑Meteo's licence, OkHttp named, no public-link lines, Apache 2.0 file in the repo. */
    @Test fun legalTextsAreTrue() {
        val app = RuntimeEnvironment.getApplication()
        for (lang in listOf("es", "en")) {
            val licenses = app.assets.open("familia/licenses_$lang.md").bufferedReader().readText()
            assertTrue(licenses.contains("CC BY 4.0") && licenses.contains("OkHttp") && !licenses.contains("[mcp]"))
            val terms = app.assets.open("familia/terms_$lang.md").bufferedReader().readText()
            assertTrue(terms.contains("Apache") && !terms.contains("[mcp]") && !terms.contains("relay"))
        }
        val privacy = app.getString(R.string.privacy_text)
        assertTrue(privacy.contains("CC BY 4.0")); assertFalse(privacy.contains("relay"))
        assertTrue(privacy.contains("timezone=auto") && privacy.contains("idioma") && privacy.contains("resumen") && privacy.contains("Wi‑Fi"))
        assertTrue(java.io.File("../../LICENSE").readText().contains("Apache License"))
    }
}
