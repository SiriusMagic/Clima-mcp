package com.zirakusa.clima.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.clima.R
import com.zirakusa.clima.data.Curve
import com.zirakusa.clima.data.Forecast
import com.zirakusa.clima.data.Outlook
import com.zirakusa.clima.data.Slot
import com.zirakusa.clima.data.Timeline
import com.zirakusa.clima.data.Units
import com.zirakusa.clima.ui.ClimaState
import java.time.format.TextStyle

private val Ink = Color.White
private val Soft = Color(0xCCFFFFFF)
private val RainBlue = Color(0xFFB3E5FC)
private val SLOT = 58.dp

/** A line through the points (0–1 high), one per slot of [slot] width, with a dot on each. */
@Composable private fun Line(heights: List<Float>, slot: Dp, color: Color, modifier: Modifier = Modifier) = Canvas(modifier.width(slot * heights.size).height(44.dp)) {
    if (heights.isEmpty()) return@Canvas
    val step = size.width / heights.size
    val pts = heights.mapIndexed { i, h -> Offset(step * (i + 0.5f), size.height * (0.9f - 0.8f * h)) }
    val path = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) {
            val a = pts[i - 1]; val b = pts[i]; val mid = (a.x + b.x) / 2
            cubicTo(mid, a.y, mid, b.y, b.x, b.y)
        }
    }
    drawPath(path, color, style = Stroke(width = 3.dp.toPx()))
    pts.forEach { drawCircle(color, 3.dp.toPx(), it) }
}

/** «Próximas 24 horas»: what changes (rain starting or stopping), then a curve of temperatures with sky, rain and sunrise/sunset marks. */
@Composable fun Hourly(f: Forecast, state: ClimaState) = Pane(stringResource(R.string.next_24)) {
    val o = Outlook.of(f)
    val at = o.at?.let { clock(it, state.h24) }.orEmpty()
    Text(when (o.kind) {
        Outlook.Kind.DRY -> stringResource(R.string.outlook_dry)
        Outlook.Kind.RAIN_STARTS -> stringResource(R.string.outlook_rain_starts, at)
        Outlook.Kind.RAIN_STOPS -> stringResource(R.string.outlook_rain_stops, at)
        Outlook.Kind.WET -> stringResource(R.string.outlook_wet)
        Outlook.Kind.STORM -> stringResource(R.string.outlook_storm, at)
    }, color = Ink, fontSize = 15.sp)
    val slots = Timeline.of(f)
    var last = f.now.temp
    val temps = slots.map { s -> (if (s is Slot.At) s.temp else last).also { last = it } }
    Column(Modifier.horizontalScroll(rememberScrollState())) {
        Row {
            slots.forEach { s ->
                Column(Modifier.width(SLOT), horizontalAlignment = Alignment.CenterHorizontally) {
                    val label = when {
                        s is Slot.At && s.now -> stringResource(R.string.now)
                        s is Slot.At && s.newDay -> stringResource(R.string.tomorrow)
                        else -> clock(s.time, state.h24)
                    }
                    Text(label, color = Soft, fontSize = 12.sp, maxLines = 1)
                    when (s) {
                        is Slot.At -> Icon(skyIcon(s.sky, s.day), null, Modifier.size(24.dp), tint = Ink)
                        is Slot.Sun -> Icon(painterResource(if (s.rise) R.drawable.ic_sky_sun else R.drawable.ic_sky_moon), null, Modifier.size(24.dp), tint = Color(0xFFFFD58A))
                    }
                    Text(if (s is Slot.At) "${Units.temp(s.temp, state.temp)}°" else stringResource(if (s is Slot.Sun && s.rise) R.string.sunrise else R.string.sunset),
                        color = Ink, fontSize = if (s is Slot.At) 16.sp else 10.sp, maxLines = 1)
                }
            }
        }
        Line(Curve.heights(temps), SLOT, Color(0xFFFFD58A))
        Row {
            slots.forEach { s ->
                Text(if (s is Slot.At && s.rain >= 20) "${s.rain}%" else " ", Modifier.width(SLOT), color = RainBlue, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Up to 16 days side by side: day, sky, rain chance and amount, and two curves (highest and lowest). */
@Composable fun Daily(f: Forecast, state: ClimaState) = Pane(pluralStringResource(R.plurals.daily, f.days.size, f.days.size)) {
    val locale = LocalConfiguration.current.locales[0]
    val low = f.days.minOf { it.min }; val high = f.days.maxOf { it.max }
    val today = f.now.time.toLocalDate()
    Column(Modifier.horizontalScroll(rememberScrollState())) {
        Row {
            f.days.forEach { d ->
                Column(Modifier.width(SLOT), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(when (d.date) {
                        today -> stringResource(R.string.today)
                        today.plusDays(1) -> stringResource(R.string.tomorrow)
                        else -> d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).replace(".", "").replaceFirstChar { it.titlecase(locale) }
                    }, color = Ink, fontSize = 13.sp, maxLines = 1)
                    Text("${d.date.dayOfMonth}/${d.date.monthValue}", color = Soft, fontSize = 11.sp)
                    Icon(skyIcon(d.sky), null, Modifier.size(24.dp), tint = Ink)
                    Text(if (d.rain >= 20) "${d.rain}%" else " ", color = RainBlue, fontSize = 12.sp)
                    Text(if (d.mm >= 0.1) "%.1f".format(d.mm) else " ", color = RainBlue, fontSize = 10.sp)
                    Text("${Units.temp(d.max, state.temp)}°", color = Ink, fontSize = 15.sp)
                }
            }
        }
        Line(Curve.heights(f.days.map { it.max }, low, high), SLOT, Color(0xFFFFC46B))
        Line(Curve.heights(f.days.map { it.min }, low, high), SLOT, Color(0xFF8FD3FE))
        Row { f.days.forEach { d -> Text("${Units.temp(d.min, state.temp)}°", Modifier.width(SLOT), color = Soft, fontSize = 15.sp, textAlign = TextAlign.Center) } }
    }
}
