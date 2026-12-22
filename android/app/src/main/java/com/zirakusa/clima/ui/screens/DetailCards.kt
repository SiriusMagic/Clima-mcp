package com.zirakusa.clima.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.clima.R
import com.zirakusa.clima.data.Forecast
import com.zirakusa.clima.data.Levels
import com.zirakusa.clima.data.LifeIndex
import com.zirakusa.clima.data.SunArc
import com.zirakusa.clima.data.Units
import com.zirakusa.clima.ui.ClimaState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Ink = Color.White
private val Soft = Color(0xCCFFFFFF)
private val Glass = Color(0x26FFFFFF)

/** Precipitation, wind, UV, humidity and pressure, each with a phrase; then the sun's arc across the width. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun Details(f: Forecast, state: ClimaState) {
    val points = stringArrayResource(R.array.points)
    val uv = stringArrayResource(R.array.uv_levels)
    val t = f.today
    val items = listOf(
        Triple(stringResource(R.string.precipitation), stringResource(R.string.precip_value, "%.1f".format(t?.mm ?: f.now.precipitation), t?.rain ?: 0),
            stringArrayResource(R.array.rain_levels)[Levels.rain(t?.mm ?: 0.0, t?.rain ?: 0)]),
        Triple(stringResource(R.string.wind), "${Units.wind(f.now.wind, state.wind)} ${state.wind.symbol} ${points[Units.point(f.now.windFrom)]}",
            stringResource(R.string.wind_force, Levels.force(f.now.wind)) + " · " + stringArrayResource(R.array.wind_levels)[Levels.wind(f.now.wind)]),
        Triple(stringResource(R.string.uv), "${f.now.uv.toInt()} · ${uv[Units.uvLevel(f.now.uv)]}", stringArrayResource(R.array.uv_advice)[Levels.uv(t?.uv ?: f.now.uv)]),
        Triple(stringResource(R.string.humidity), "${f.now.humidity}%", stringArrayResource(R.array.humidity_levels)[Levels.humidity(f.now.humidity, f.now.temp)]),
        Triple(stringResource(R.string.pressure), "${f.now.pressure.toInt()} hPa", null),
    )
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = 2) {
        items.forEach { (label, value, phrase) ->
            Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Glass).padding(16.dp)) {
                Text(label, color = Soft, fontSize = 13.sp)
                Text(value, color = Ink, fontSize = 20.sp)
                if (phrase != null) Text(phrase, color = Soft, fontSize = 13.sp)
            }
        }
    }
    SunCard(f, state)
}

/** The sun's arc: where it is now between sunrise and sunset; after sunset, the next sunrise. */
@Composable private fun SunCard(f: Forecast, state: ClimaState) {
    val arc = SunArc.of(f) ?: return
    Pane(stringResource(R.string.sun)) {
        Canvas(Modifier.fillMaxWidth().height(90.dp)) {
            val r = minOf(size.width / 2.4f, size.height * 0.9f)
            val c = Offset(size.width / 2, size.height - 4f)
            drawArc(Color(0x66FFFFFF), 180f, 180f, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2),
                style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))))
            if (arc.day) {
                drawArc(Color(0xFFFFD58A), 180f, 180f * arc.progress, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(3.dp.toPx()))
                val a = PI * (1 - arc.progress)
                drawCircle(Color(0xFFFFD58A), 9.dp.toPx(), Offset(c.x + (r * cos(a)).toFloat(), c.y - (r * sin(a)).toFloat()))
            }
            drawLine(Color(0x66FFFFFF), Offset(0f, c.y), Offset(size.width, c.y), 1.dp.toPx())
        }
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(if (arc.day || arc.progress == 0f) R.string.sunrise else R.string.next_sunrise) + " " + (arc.rise?.let { clock(it, state.h24) } ?: "–"),
                Modifier.weight(1f), color = Ink, fontSize = 14.sp)
            Text(stringResource(R.string.sunset) + " " + (arc.set?.let { clock(it, state.h24) } ?: "–"), color = Ink, fontSize = 14.sp)
        }
        Text(stringResource(R.string.daylight, arc.daylightMinutes / 60, arc.daylightMinutes % 60), color = Soft, fontSize = 13.sp)
    }
}

fun indexName(i: LifeIndex) = when (i) {
    LifeIndex.SUN -> R.string.idx_sun; LifeIndex.COMFORT -> R.string.idx_comfort; LifeIndex.SPORT -> R.string.idx_sport
    LifeIndex.CLOTHES -> R.string.idx_clothes; LifeIndex.COLD -> R.string.idx_cold; LifeIndex.TRAVEL -> R.string.idx_travel
    LifeIndex.DRIVING -> R.string.idx_driving; LifeIndex.CAR_WASH -> R.string.idx_car_wash; LifeIndex.MOSQUITOES -> R.string.idx_mosquitoes
}

private fun indexInfo(i: LifeIndex) = when (i) {
    LifeIndex.SUN -> R.string.idx_sun_info; LifeIndex.COMFORT -> R.string.idx_comfort_info; LifeIndex.SPORT -> R.string.idx_sport_info
    LifeIndex.CLOTHES -> R.string.idx_clothes_info; LifeIndex.COLD -> R.string.idx_cold_info; LifeIndex.TRAVEL -> R.string.idx_travel_info
    LifeIndex.DRIVING -> R.string.idx_driving_info; LifeIndex.CAR_WASH -> R.string.idx_car_wash_info; LifeIndex.MOSQUITOES -> R.string.idx_mosquitoes_info
}

/** The words of a level: risks (sun, cold, mosquitoes), clothes, or how good the day is for it. */
/** The words for the levels 0–3 of an index (also for the widget). */
fun indexLevels(i: LifeIndex) = when (i) {
    LifeIndex.SUN, LifeIndex.COLD, LifeIndex.MOSQUITOES -> R.array.idx_risk
    LifeIndex.CLOTHES -> R.array.idx_clothes_levels
    else -> R.array.idx_good
}

@Composable fun indexLevel(i: LifeIndex, level: Int): String = stringArrayResource(indexLevels(i))[level.coerceIn(0, 3)]

/** «Para tu día»: everyday advice from our own rules; a tap says how each is worked out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun LifeCard(f: Forecast) {
    var open by remember { mutableStateOf<LifeIndex?>(null) }
    Pane(stringResource(R.string.life_title)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
            LifeIndex.all(f).forEach { (i, level) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Glass).clickable { open = i }.padding(10.dp)) {
                    Text(stringResource(indexName(i)), color = Soft, fontSize = 12.sp, maxLines = 1)
                    Text(indexLevel(i, level), color = Ink, fontSize = 15.sp, maxLines = 1)
                }
            }
        }
    }
    open?.let { i ->
        AlertDialog({ open = null }, confirmButton = { TextButton({ open = null }) { Text(stringResource(R.string.close)) } },
            title = { Text(stringResource(indexName(i))) }, text = { Text(stringResource(indexInfo(i))) })
    }
}
