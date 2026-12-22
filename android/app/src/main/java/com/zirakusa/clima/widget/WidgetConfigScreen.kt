package com.zirakusa.clima.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.clima.R
import com.zirakusa.clima.ui.screens.Caption
import com.zirakusa.clima.ui.screens.ChoiceRow
import com.zirakusa.clima.ui.screens.Divider
import com.zirakusa.clima.ui.screens.Group
import com.zirakusa.clima.ui.screens.MainButton
import com.zirakusa.clima.ui.screens.readable
import com.zirakusa.clima.ui.theme.ClimaColors

/** One list per place slot: «El que ves en Clima» (first slot only) or a saved place; «Listo» saves and paints the widget. */
@Composable fun WidgetConfigScreen(choice: WidgetChoice, onDone: () -> Unit) {
    val picks = remember { mutableStateListOf<Long?>().apply { repeat(choice.slots) { add(choice.chosen(it)) } } }
    Column(Modifier.fillMaxSize().background(ClimaColors.Background).safeDrawingPadding().readable().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.config_title), Modifier.padding(vertical = 16.dp), fontSize = 22.sp)
        if (choice.shown.isEmpty()) Text(stringResource(R.string.config_no_places), color = ClimaColors.Muted, fontSize = 15.sp)
        repeat(choice.slots) { slot ->
            if (choice.slots > 1) Caption(stringResource(if (slot == 0) R.string.config_first else R.string.config_second))
            Group {
                ChoiceRow(stringResource(if (slot == 0) R.string.config_follow else R.string.config_none), picks[slot] == null) { picks[slot] = null }
                choice.shown.forEach { c ->
                    Divider()
                    ChoiceRow(c.name, picks[slot] == c.id, subtitle = c.region.ifBlank { null }) { picks[slot] = c.id }
                }
            }
        }
        MainButton(stringResource(R.string.config_done), Modifier.padding(top = 12.dp)) {
            picks.forEachIndexed { slot, id -> choice.choose(slot, id) }
            onDone()
        }
    }
}
