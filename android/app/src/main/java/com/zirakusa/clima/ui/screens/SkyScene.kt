package com.zirakusa.clima.ui.screens

import android.provider.Settings as AndroidSettings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import com.zirakusa.clima.data.Scene
import kotlin.math.PI
import kotlin.math.sin

/** Whether the phone asks for no animations (Android › Accessibility › Remove animations). */
@Composable fun animationsOff(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { AndroidSettings.Global.getFloat(resolver, AndroidSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/**
 * The moving sky over the gradient, drawn by the phone (no video, nothing copied): drifting clouds, rain, snow, fog
 * bands, twinkling stars, a soft sun glow and lightning. Still when the phone asks for no animations.
 */
@Composable fun SkyScene(scene: Scene, modifier: Modifier = Modifier) {
    val still = animationsOff()
    val t by if (still) remember { androidx.compose.runtime.mutableFloatStateOf(0.3f) } else rememberInfiniteTransition(label = "sky")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(12_000, easing = LinearEasing)), label = "t")
    Canvas(modifier.fillMaxSize()) {
        when (scene) {
            Scene.CLEAR_DAY -> glow(t)
            Scene.CLEAR_NIGHT -> stars(t)
            Scene.FEW_CLOUDS -> { glow(t); clouds(t, 3, 0.18f) }
            Scene.CLOUDY -> clouds(t, 5, 0.22f)
            Scene.FOG -> fog(t)
            Scene.LIGHT_RAIN -> { clouds(t, 3, 0.15f); rain(t, 40, 0.35f) }
            Scene.RAIN -> { clouds(t, 4, 0.18f); rain(t, 90, 0.5f) }
            Scene.STORM -> { clouds(t, 5, 0.2f); rain(t, 110, 0.55f); flash(t) }
            Scene.SNOW -> snow(t)
        }
    }
}

/** A pseudo-random 0–1 from a seed (same seed, same place: the scene doesn't jump between frames). */
private fun r(seed: Int) = ((sin(seed * 12.9898) * 43758.5453) % 1.0).let { if (it < 0) it + 1 else it }.toFloat()

private fun DrawScope.glow(t: Float) {
    val pulse = 0.85f + 0.15f * sin(2 * PI * t).toFloat()
    drawCircle(Color(0x33FFF3C4), size.minDimension * 0.55f * pulse, Offset(size.width * 0.85f, size.height * 0.08f))
    drawCircle(Color(0x22FFFFFF), size.minDimension * 0.3f * pulse, Offset(size.width * 0.85f, size.height * 0.08f))
}

private fun DrawScope.stars(t: Float) = repeat(60) { i ->
    val a = 0.25f + 0.6f * ((sin(2 * PI * (t * (1 + r(i) * 3) + r(i + 99))) + 1) / 2).toFloat()
    drawCircle(Color.White.copy(alpha = a), 1.2f + r(i + 7) * 1.8f, Offset(r(i + 1) * size.width, r(i + 2) * size.height * 0.6f))
}

private fun DrawScope.clouds(t: Float, count: Int, alpha: Float) = repeat(count) { i ->
    val w = size.width * (0.5f + r(i + 3) * 0.4f)
    val x = ((r(i) + t * (0.3f + r(i + 5) * 0.4f)) % 1.4f - 0.2f) * size.width
    val y = size.height * (0.05f + r(i + 9) * 0.35f)
    val c = Color.White.copy(alpha = alpha)
    drawCircle(c, w * 0.22f, Offset(x, y)); drawCircle(c, w * 0.3f, Offset(x + w * 0.25f, y - w * 0.08f)); drawCircle(c, w * 0.2f, Offset(x + w * 0.5f, y))
}

private fun DrawScope.rain(t: Float, count: Int, alpha: Float) = repeat(count) { i ->
    val speed = 3f + r(i + 11) * 2f
    val x = r(i) * size.width
    val y = ((r(i + 1) + t * speed) % 1f) * size.height
    val len = 18f + r(i + 4) * 22f
    drawLine(Color(0xFFDDEEFF).copy(alpha = alpha * (0.5f + r(i + 6) / 2)), Offset(x, y), Offset(x - len * 0.2f, y + len), 2f, StrokeCap.Round)
}

private fun DrawScope.snow(t: Float) = repeat(70) { i ->
    val y = ((r(i + 1) + t * (0.6f + r(i + 2))) % 1f) * size.height
    val x = r(i) * size.width + sin(2 * PI * (t * 2 + r(i + 3))).toFloat() * 18f
    drawCircle(Color.White.copy(alpha = 0.5f + r(i + 4) * 0.4f), 2f + r(i + 5) * 3.5f, Offset(x, y))
}

private fun DrawScope.fog(t: Float) = repeat(6) { i ->
    val y = size.height * (0.15f + i * 0.14f)
    val shift = sin(2 * PI * (t + i * 0.17)).toFloat() * size.width * 0.08f
    drawLine(Color.White.copy(alpha = 0.10f + 0.04f * (i % 2)), Offset(-50f + shift, y), Offset(size.width + 50f + shift, y), size.height * 0.06f, StrokeCap.Round)
}

/** A short flash twice per cycle. */
private fun DrawScope.flash(t: Float) {
    val phase = (t * 2) % 1f
    if (phase in 0.70f..0.73f || phase in 0.76f..0.78f) drawRect(Color.White.copy(alpha = 0.22f))
}
