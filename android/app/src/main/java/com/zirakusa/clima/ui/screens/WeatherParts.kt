package com.zirakusa.clima.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zirakusa.clima.R
import com.zirakusa.clima.data.Advice
import com.zirakusa.clima.data.Forecast
import com.zirakusa.clima.data.Highlight
import com.zirakusa.clima.data.Units
import com.zirakusa.clima.ui.ClimaState
import java.time.LocalDateTime
import java.time.format.TextStyle

private val Ink = Color.White
private val Soft = Color(0xCCFFFFFF)
private val Glass = Color(0x26FFFFFF)

/** A round see-through button over the sky. */
@Composable fun GlassButton(icon: ImageVector, label: String, onClick: () -> Unit) =
    Box(Modifier.padding(start = 8.dp).size(44.dp).clip(CircleShape).background(Glass).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center) { Icon(icon, label, tint = Ink) }

@Composable fun Pane(title: String? = null, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Glass).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (title != null) Text(title, color = Soft, fontSize = 14.sp)
        content()
    }

/** «14°», the sky, «Máx 19° · Mín 9°» and «Sensación 13°». The number counts up. */
@Composable fun Now(f: Forecast, state: ClimaState) = Column(Modifier.padding(top = 8.dp)) {
    val u = state.temp
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${countUp(Units.temp(f.now.temp, u))}°", color = Ink, fontSize = 104.sp, fontWeight = FontWeight.Light)
        Icon(skyIcon(f.now.sky, f.now.day), null, Modifier.padding(start = 12.dp).size(64.dp), tint = Ink)
    }
    Text(stringResource(skyName(f.now.sky)), color = Ink, fontSize = 22.sp)
    f.today?.let { Text(stringResource(R.string.max_min, Units.temp(it.max, u), Units.temp(it.min, u)), color = Soft, fontSize = 17.sp) }
    Text(stringResource(R.string.feels, Units.temp(f.now.feels, u)), color = Soft, fontSize = 17.sp)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun Tips(f: Forecast) {
    val tips = Advice.tips(f)
    if (tips.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tips.forEach { Text(stringResource(tipText(it)), Modifier.clip(CircleShape).background(Glass).padding(horizontal = 14.dp, vertical = 8.dp), color = Ink, fontSize = 15.sp) }
    }
}

/** «14:00» or «2 p. m.», as the phone shows the time. */
fun clock(t: LocalDateTime, h24: Boolean) = if (h24) "%02d:%02d".format(t.hour, t.minute) else "%d %s".format((t.hour % 12).let { if (it == 0) 12 else it }, if (t.hour < 12) "a. m." else "p. m.")

/** The most notable thing of today, when something stands out (heavy rain, strong wind, extreme UV…). */
@Composable fun HighlightCard(f: Forecast, state: ClimaState) {
    val h = Highlight.of(f) ?: return
    val text = when (h.kind) {
        Highlight.Kind.HEAVY_RAIN -> stringResource(R.string.highlight_heavy_rain, "%.1f".format(h.value))
        Highlight.Kind.STRONG_WIND -> stringResource(R.string.highlight_strong_wind, "${Units.wind(h.value, state.wind)} ${state.wind.symbol}")
        Highlight.Kind.EXTREME_UV -> stringResource(R.string.highlight_extreme_uv, h.value.toInt())
        Highlight.Kind.FEELS_APART -> stringResource(R.string.highlight_feels_apart, Units.temp(h.value, state.temp))
        Highlight.Kind.RAIN_LIKELY -> stringResource(R.string.highlight_rain_likely, h.value.toInt())
    }
    Pane(stringResource(R.string.highlight)) { Text(text, color = Ink, fontSize = 18.sp) }
}
