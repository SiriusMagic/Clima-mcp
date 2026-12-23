package com.zirakusa.clima.ui.screens

import androidx.compose.foundation.background
import com.zirakusa.familia.hub.HubIpc
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zirakusa.clima.data.TempUnit
import com.zirakusa.clima.data.WindUnit
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.sp
import com.zirakusa.clima.R
import com.zirakusa.clima.ui.AppActions
import com.zirakusa.clima.ui.Page
import com.zirakusa.clima.ui.ClimaState
import com.zirakusa.clima.ui.theme.ClimaColors
import androidx.compose.runtime.saveable.rememberSaveable
import com.zirakusa.familia.ui.FamiliaPage
import com.zirakusa.familia.ui.FamiliaPageScreen
import com.zirakusa.familia.ui.FamiliaSettingsRows
import com.zirakusa.familia.ui.FamiliaMcp

/**
 * «Ajustes»: the app's own options, then the family's settings from Stone (module `familia`): Temas y personalización,
 * Pantalla inmersiva, Idioma, Conexión IPC con Gateway Hub, Opiniones y sugerencias and Sobre Clima.
 */
@Composable fun SettingsScreen(state: ClimaState, actions: AppActions = AppActions()) {
    var page by rememberSaveable { mutableStateOf<FamiliaPage?>(null) }
    // Arka asked for the connection: its page, where only the person turns it on.
    androidx.compose.runtime.LaunchedEffect(state.openHub) { if (state.openHub) { page = FamiliaPage.HUB; state.openHub = false } }
    page?.let { shown ->
        FamiliaPageScreen(shown, { page = it }) { AppLook(state.themeMode, state.accent, state::changeTheme, state::changeAccent) }
        return
    }
    Column(Modifier.fillMaxSize().background(ClimaColors.Background).safeDrawingPadding().readable().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PageTop(stringResource(R.string.settings)) { state.page = Page.MAIN }
        Caption(stringResource(R.string.units))
        Group {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.temperature), fontSize = 18.sp)
                Segmented(TempUnit.entries.map { it.symbol }, state.temp.ordinal, Modifier.fillMaxWidth()) { state.changeTemp(TempUnit.entries[it]) }
                Text(stringResource(R.string.wind), fontSize = 18.sp)
                Segmented(WindUnit.entries.map { it.symbol }, state.wind.ordinal, Modifier.fillMaxWidth()) { state.changeWind(WindUnit.entries[it]) }
            }
        }
        // «Ubicación actual»: turning it on is the tap that asks for the approximate location.
        Group { SwitchItem(stringResource(R.string.use_current), stringResource(R.string.here_hint), state.hereOn) { on -> if (on) actions.location() else state.changeHere(false) } }
        Caption(stringResource(R.string.notifications))
        Group {
            fun ask(change: (Boolean) -> Unit): (Boolean) -> Unit = { on -> if (on) actions.notifications { granted -> if (granted) change(true) } else change(false) }
            SwitchItem(stringResource(R.string.morning), stringResource(R.string.morning_hint), state.morning, onChange = ask(state::changeMorning))
            Divider()
            SwitchItem(stringResource(R.string.evening), stringResource(R.string.evening_hint), state.evening, onChange = ask(state::changeEvening))
            Divider()
            SwitchItem(stringResource(R.string.rain_alert), stringResource(R.string.rain_alert_hint), state.rainAlert, onChange = ask(state::changeRainAlert))
        }
        Text(stringResource(R.string.alerts_note), Modifier.padding(horizontal = 20.dp), color = ClimaColors.Muted, fontSize = 13.sp)
        Caption(stringResource(R.string.data_sound))
        Group {
            SwitchItem(stringResource(R.string.cellular), stringResource(R.string.cellular_hint), state.cellular, onChange = state::changeCellular)
            Divider()
            SwitchItem(stringResource(R.string.sound), stringResource(R.string.sound_hint), state.sound, onChange = state::changeSound)
        }
        Text(stringResource(R.string.widgets_note), Modifier.padding(horizontal = 20.dp), color = ClimaColors.Muted, fontSize = 13.sp)
        val status = stringResource(if (HubIpc.enabled) com.zirakusa.familia.R.string.familia_hub_status_on else R.string.mcp_status_off)
        FamiliaSettingsRows({ page = it }, FamiliaMcp(HubIpc.enabled, status, ipc = true) { page = FamiliaPage.HUB })
        Text("", Modifier.padding(bottom = 16.dp))
    }
}
