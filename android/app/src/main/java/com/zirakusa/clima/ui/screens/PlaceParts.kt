package com.zirakusa.clima.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.zirakusa.clima.R
import com.zirakusa.clima.data.City
import com.zirakusa.clima.data.Units
import com.zirakusa.clima.ui.ClimaState
import com.zirakusa.clima.ui.theme.ClimaColors
import kotlin.math.roundToInt

/** A place on its own sky: name (pin for «Mi ubicación»), sky, max/min (a dash when unknown) and the temperature. */
@OptIn(ExperimentalFoundationApi::class)
/** The drag handle of a row being ordered (its gestures and screen-reader actions). */
class Handle(val modifier: Modifier)

@Composable fun PlaceCard(state: ClimaState, c: City, selecting: Boolean, picked: Boolean, handle: Handle? = null,
    onLong: (() -> Unit)? = null, onPick: (() -> Unit)? = null) {
    val f = state.forecasts[c.id]
    val canPick = selecting && c.id != City.HERE
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(skyBrush(f?.now?.sky, f?.now?.day ?: true))
        .combinedClickable(onClick = { if (canPick) onPick?.invoke() else if (!selecting) state.show(c.id) },
            onLongClick = if (!selecting && c.id != City.HERE) onLong else null)
        .padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        if (canPick) Box(Modifier.padding(end = 12.dp).size(24.dp).clip(RoundedCornerShape(6.dp)).background(if (picked) Color.White else Color.Transparent)
            .border(2.dp, Color.White, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
            if (picked) Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = Color.Black)
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (c.id == City.HERE) Icon(Icons.Outlined.MyLocation, stringResource(R.string.here), Modifier.padding(end = 6.dp).size(16.dp), tint = Color.White)
                Text(c.name, color = Color.White, fontSize = 19.sp, maxLines = 1)
            }
            Text(f?.let { stringResource(skyName(it.now.sky)) } ?: c.region.ifBlank { "–" }, color = Color(0xDDFFFFFF), fontSize = 14.sp, maxLines = 1)
            Text(f?.today?.let { stringResource(R.string.max_min, Units.temp(it.max, state.temp), Units.temp(it.min, state.temp)) } ?: "–",
                color = Color(0xDDFFFFFF), fontSize = 13.sp)
        }
        Text(f?.let { "${Units.temp(it.now.temp, state.temp)}°" } ?: "–", Modifier.padding(horizontal = 8.dp), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Light)
        if (handle != null && c.id != City.HERE) Icon(Icons.Outlined.DragHandle, null, handle.modifier.size(36.dp).padding(6.dp), tint = Color.White)
    }
}

/** Swipe from the end to remove (a red «Quitar» shows under the card). */
@Composable fun Swipeable(label: String, onRemove: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val swipe = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(swipe, backgroundContent = {
        Row(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(ClimaColors.Danger).padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White, fontSize = 16.sp)
            Icon(Icons.Outlined.Delete, null, Modifier.padding(start = 8.dp), tint = Color.White)
        }
    }, enableDismissFromStartToEnd = false, onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onRemove() }, content = content)
}

/**
 * A column whose rows are moved by dragging their handle (the handle also offers «Subir» and «Bajar» to screen
 * readers). [onMoved] gets the new order when the finger lifts.
 */
@Composable fun <T> DragColumn(items: List<T>, key: (T) -> Any, enabled: Boolean, onMoved: (List<T>) -> Unit, row: @Composable (T, Handle?) -> Unit) {
    var order by remember(items) { mutableStateOf(items) }
    var dragging by remember { mutableStateOf<Any?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableFloatStateOf(1f) }
    val gap = 10.dp.value * androidx.compose.ui.platform.LocalDensity.current.density
    val up = stringResource(R.string.move_up); val down = stringResource(R.string.move_down); val drag = stringResource(R.string.drag_handle)
    fun move(item: T, by: Int): Boolean {
        val i = order.indexOf(item); val to = (i + by).coerceIn(0, order.lastIndex)
        if (i < 0 || to == i) return false
        order = order.toMutableList().apply { add(to, removeAt(i)) }
        return true
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        order.forEach { item ->
            val k = key(item)
            val handle = if (!enabled) null else Handle(Modifier.semantics {
                contentDescription = drag
                customActions = listOf(CustomAccessibilityAction(up) { move(item, -1).also { if (it) onMoved(order) } },
                    CustomAccessibilityAction(down) { move(item, 1).also { if (it) onMoved(order) } })
            }.pointerInput(k) {
                detectDragGestures(onDragStart = { dragging = k; offset = 0f }, onDragEnd = { dragging = null; offset = 0f; onMoved(order) },
                    onDragCancel = { dragging = null; offset = 0f }) { change, amount ->
                    change.consume()
                    offset += amount.y
                    val steps = (offset / rowHeight).roundToInt()
                    if (steps != 0 && move(item, steps)) offset -= steps * rowHeight
                }
            })
            key(k) {
                Box(Modifier.onSizeChanged { rowHeight = it.height.toFloat() + gap }
                    .then(if (dragging == k) Modifier.zIndex(1f).graphicsLayer { translationY = offset; shadowElevation = 12f } else Modifier)) { row(item, handle) }
            }
        }
    }
}

/** The wide red button that removes the chosen places (greyed out with nothing chosen). */
@Composable fun DeleteButton(text: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Row(modifier.clip(CircleShape).background(if (enabled) ClimaColors.Danger else ClimaColors.Chip).clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 28.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Delete, null, tint = if (enabled) Color.White else ClimaColors.Muted)
        Text(text, Modifier.padding(start = 8.dp), color = if (enabled) Color.White else ClimaColors.Muted, fontSize = 17.sp, textAlign = TextAlign.Center)
    }
