package com.zirakusa.clima.ui

import androidx.compose.runtime.Composable
import com.zirakusa.clima.ui.screens.AddPlaceScreen
import com.zirakusa.clima.ui.screens.PlacesScreen
import com.zirakusa.clima.ui.screens.SettingsScreen
import com.zirakusa.clima.ui.screens.WeatherScreen

/** What the screens ask of the phone (the activity gives the real ones; tests leave the defaults). */
class AppActions(
    /** «Ubicación actual»: asks for the approximate location, then gives it to the state. */
    val location: () -> Unit = {},
    val toast: (String) -> Unit = {},
    /** A notification switch was turned on: asks for the permission (Android 13+) and says whether it was given. */
    val notifications: (done: (Boolean) -> Unit) -> Unit = { it(true) },
)

/** The whole app: the weather, or a page over it. */
@Composable fun ClimaApp(state: ClimaState, actions: AppActions = AppActions()) {
    com.zirakusa.clima.ui.HubTold()
    com.zirakusa.clima.ui.screens.AskDialog(state)
    when (state.page) {
        Page.MAIN -> WeatherScreen(state, actions.location)
        Page.PLACES -> PlacesScreen(state)
        Page.ADD -> AddPlaceScreen(state, actions.toast, actions.location)
        Page.SETTINGS -> SettingsScreen(state, actions)
    }
}
