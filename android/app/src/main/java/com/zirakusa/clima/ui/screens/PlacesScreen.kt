package com.zirakusa.clima.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.clima.R
import com.zirakusa.clima.data.City
import com.zirakusa.clima.data.Places
import com.zirakusa.clima.ui.ClimaState
import com.zirakusa.clima.ui.Page
import com.zirakusa.clima.ui.theme.ClimaColors
import com.zirakusa.familia.ui.FamiliaEmptyState

/**
 * «Lugares»: a card per place on its own sky (tap: show it). Swipe a card to remove it («Deshacer» brings it back);
 * a long press starts choosing several: boxes, «Seleccionar todo», remove the chosen ones and drag the handle to
 * order. «Mi ubicación» stays first and is turned off from Ajustes. «+» opens «Añadir lugar». Up to [Places.MAX].
 */
@Composable fun PlacesScreen(state: ClimaState) {
    var chosen by remember { mutableStateOf<Set<Long>?>(null) }
    val snack = remember { SnackbarHostState() }
    val removedText = pluralStringResource(R.plurals.removed, state.undo.size.coerceAtLeast(1), state.undo.size)
    val undoText = stringResource(R.string.undo)
    LaunchedEffect(state.undo) {
        if (state.undo.isEmpty()) return@LaunchedEffect
        if (snack.showSnackbar(removedText, undoText, withDismissAction = true) == SnackbarResult.ActionPerformed) state.undoRemove() else state.forgetUndo()
    }
    BackHandler(chosen != null) { chosen = null }
    val saved = state.shown.filter { it.id != City.HERE }
    val here = state.shown.firstOrNull { it.id == City.HERE }
    Box(Modifier.fillMaxSize().background(ClimaColors.Background)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().readable().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val sel = chosen
            if (sel == null) Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { PageTop(stringResource(R.string.places)) { state.page = Page.MAIN } }
                RoundButton(Icons.Outlined.Add, stringResource(R.string.add_place), size = 48.dp, enabled = !state.full) { state.page = Page.ADD }
            } else Row(Modifier.padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.Outlined.Close, stringResource(R.string.exit_selection), size = 52.dp) { chosen = null }
                Text(pluralStringResource(R.plurals.selected, sel.size, sel.size), Modifier.weight(1f).padding(start = 16.dp), fontSize = 22.sp)
                RoundButton(Icons.Outlined.DoneAll, stringResource(R.string.select_all), size = 48.dp, on = sel.size == saved.size && saved.isNotEmpty()) {
                    chosen = if (sel.size == saved.size) emptySet() else saved.map { it.id }.toSet()
                }
            }
            if (state.full) Text(stringResource(R.string.full, Places.MAX), Modifier.padding(horizontal = 8.dp), color = ClimaColors.Muted, fontSize = 14.sp)
            here?.let { PlaceCard(state, it, selecting = sel != null, picked = false) }
            if (saved.isEmpty()) FamiliaEmptyState(Icons.Outlined.Place, stringResource(R.string.places_empty_title), stringResource(R.string.no_places))
            else {
                if (sel == null) Text(stringResource(R.string.places_hint), Modifier.padding(horizontal = 8.dp), color = ClimaColors.Muted, fontSize = 13.sp)
                PlaceList(state, saved, sel, onChosen = { chosen = it })
            }
            Text("", Modifier.padding(bottom = 88.dp))
        }
        chosen?.let { sel ->
            DeleteButton(stringResource(R.string.delete_selected), sel.isNotEmpty(), Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 16.dp)) {
                state.removeAll(saved.filter { it.id in sel }); chosen = null
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
    }
}

/** The saved places: swipe one away, or (choosing) tick boxes and drag handles. */
@Composable private fun PlaceList(state: ClimaState, saved: List<City>, chosen: Set<Long>?, onChosen: (Set<Long>?) -> Unit) =
    DragColumn(saved, key = { it.id }, enabled = chosen != null, onMoved = { order -> state.reorder(order.map { it.id }) }) { c, handle ->
        if (chosen == null) Swipeable(stringResource(R.string.remove), onRemove = { state.remove(c) }) {
            PlaceCard(state, c, selecting = false, picked = false, onLong = { onChosen(setOf(c.id)) })
        } else PlaceCard(state, c, selecting = true, picked = c.id in chosen, handle = handle,
            onPick = { onChosen(if (c.id in chosen) chosen - c.id else chosen + c.id) })
    }
