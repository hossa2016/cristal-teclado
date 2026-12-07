package com.cristal.teclado

import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Fondo vivo: manchas de color que se mueven despacio, desenfocadas (Android 12+)
 * y onduladas con un shader AGSL (Android 13+). Las teclas de cristal van encima.
 */
@Composable
fun GlassBackground(settings: KbSettings, modifier: Modifier = Modifier) {
    val preset = settings.preset
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(settings.animateBg) {
        if (!settings.animateBg) return@LaunchedEffect
        val start = withFrameMillis { it } - (time * 1000).toLong()
        while (true) {
            withFrameMillis { time = (it - start) / 1000f }
        }
    }
    val wave = remember { if (Build.VERSION.SDK_INT >= 33) Wave33() else null }

    Canvas(
        modifier.graphicsLayer {
            if (Build.VERSION.SDK_INT >= 31 && settings.glassEffects) {
                renderEffect = Effects31.make(
                    size = size,
                    time = time,
                    blurPx = settings.blur * density,
                    wavePx = settings.wave,
                    wave = wave,
                )
            }
        }
    ) {
        val w = size.width
        val h = size.height
        drawRect(Brush.linearGradient(preset.base, Offset.Zero, Offset(w, h)))
        val r = max(w, h) * 0.6f
        preset.blobs.forEachIndexed { i, c ->
            val center = Offset(
                w * (0.15f + 0.7f * (sin(time * 0.11f + i * 1.7f) + 1f) / 2f),
                h * (0.1f + 0.8f * (cos(time * 0.09f + i * 2.3f) + 1f) / 2f),
            )
            drawCircle(
                Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), center, r),
                radius = r,
                center = center,
            )
        }
        // Brillo general: blanco encima para aclarar, negro para oscurecer.
        val b = settings.bright - 1f
        if (b > 0f) drawRect(Color.White.copy(alpha = (b * 0.6f).coerceAtMost(0.4f)))
        if (b < 0f) drawRect(Color.Black.copy(alpha = (-b * 1.2f).coerceAtMost(0.4f)))
    }
}

@RequiresApi(31)
private object Effects31 {
    fun make(size: Size, time: Float, blurPx: Float, wavePx: Float, wave: Wave33?): RenderEffect? {
        var effect: android.graphics.RenderEffect? =
            if (blurPx >= 1f) {
                android.graphics.RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.MIRROR)
            } else null
        if (Build.VERSION.SDK_INT >= 33 && wave != null && wavePx >= 0.5f) {
            val w = wave.effect(size, time, wavePx)
            effect = if (effect == null) w else android.graphics.RenderEffect.createChainEffect(effect, w)
        }
        return effect?.asComposeRenderEffect()
    }
}

/** Refracción: desplaza los píxeles con ondas suaves, como un vidrio irregular. */
@RequiresApi(33)
private class Wave33 {
    private val shader = RuntimeShader(
        """
        uniform shader content;
        uniform float2 size;
        uniform float time;
        uniform float amount;
        half4 main(float2 p) {
            float2 uv = p / size;
            float2 off = float2(
                sin(uv.y * 9.0 + time * 0.7) + 0.5 * sin(uv.x * 17.0 - time * 0.4),
                cos(uv.x * 7.0 + time * 0.5) + 0.5 * cos(uv.y * 13.0 + time * 0.3)
            ) * amount;
            return content.eval(clamp(p + off, float2(0.0), size));
        }
        """.trimIndent()
    )

    fun effect(size: Size, time: Float, amount: Float): android.graphics.RenderEffect {
        shader.setFloatUniform("size", max(size.width, 1f), max(size.height, 1f))
        shader.setFloatUniform("time", time)
        shader.setFloatUniform("amount", amount)
        return android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
    }
}
