package com.zirakusa.clima.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.clima.R
import com.zirakusa.clima.data.Places
import com.zirakusa.clima.data.Popular
import com.zirakusa.clima.ui.ClimaState
import com.zirakusa.clima.ui.Page
import com.zirakusa.clima.ui.theme.ClimaColors
import com.zirakusa.familia.ui.FamiliaEmptyState
import com.zirakusa.familia.ui.FamiliaErrorState
import com.zirakusa.familia.ui.FamiliaFieldError
import com.zirakusa.familia.ui.FamiliaOfflineBanner
import com.zirakusa.familia.ui.FamiliaSkeletonList
import kotlinx.coroutines.delay

/**
 * «Añadir lugar»: search (Open‑Meteo), popular cities of the phone's region (a tap searches the name) and «Ubicación
 * actual» (the location is asked only on that tap). Places already saved are not offered; full, it says so.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun AddPlaceScreen(state: ClimaState, toast: (String) -> Unit, onLocation: () -> Unit) {
    LaunchedEffect(state.query) { delay(400); state.search() }
    val full = stringResource(R.string.full, Places.MAX)
    Column(Modifier.fillMaxSize().background(ClimaColors.Background).safeDrawingPadding().readable().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PageTop(stringResource(R.string.add_place)) { state.query = ""; state.page = Page.PLACES }
        // The search asks Open‑Meteo: «Sin conexión» while the phone has no internet.
        FamiliaOfflineBanner()
        val noRoom = state.full
        Column {
            OutlinedTextField(state.query, { state.query = it.take(com.zirakusa.clima.data.Api.SEARCH_MAX) }, Modifier.fillMaxWidth(), singleLine = true, shape = CircleShape,
                leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text(stringResource(R.string.search_place)) },
                trailingIcon = { if (state.searching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }, isError = noRoom && state.query.isNotBlank())
            FamiliaFieldError(if (noRoom) full else null)
        }
        if (state.searchFailed) FamiliaErrorState(onBack = { state.query = "" }, title = stringResource(R.string.search_failed_title),
            message = stringResource(R.string.search_offline), icon = Icons.Outlined.CloudOff, onRetry = { state.search() },
            backLabel = stringResource(R.string.clear_search))
        else if (state.searching && state.results.isEmpty()) Group { FamiliaSkeletonList(rows = 3, avatar = 0.dp) }
        else if (state.query.trim().length >= 2 && state.results.isEmpty())
            FamiliaEmptyState(Icons.Outlined.SearchOff, stringResource(R.string.nothing_found), stringResource(R.string.nothing_found_text))
        if (state.results.isNotEmpty()) Group {
            state.results.forEachIndexed { i, c ->
                if (i > 0) Divider()
                Row(Modifier.fillMaxWidth().clickable { if (!state.add(c)) toast(full) }.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.name, fontSize = 18.sp)
                        if (c.region.isNotBlank()) Text(c.region, color = ClimaColors.Muted, fontSize = 14.sp)
                    }
                    Icon(Icons.Outlined.Add, stringResource(R.string.add_place), tint = ClimaColors.AccentText)
                }
            }
        }
        if (!state.hereOn) Group {
            Row(Modifier.fillMaxWidth().clickable(onClick = onLocation).padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.MyLocation, null, tint = ClimaColors.AccentText)
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(stringResource(R.string.use_current), fontSize = 18.sp)
                    Text(stringResource(R.string.use_current_hint), color = ClimaColors.Muted, fontSize = 14.sp)
                }
            }
        }
        if (state.query.isBlank()) {
            Caption(stringResource(R.string.popular))
            FlowRow(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Popular.forCountry(state.country).forEach { name ->
                    Text(name, Modifier.clip(CircleShape).background(ClimaColors.Chip).clickable { state.query = name }.padding(horizontal = 16.dp, vertical = 10.dp), fontSize = 15.sp)
                }
            }
        }
        Text("", Modifier.padding(bottom = 16.dp))
    }
}
