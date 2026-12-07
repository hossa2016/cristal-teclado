package com.cristal.teclado

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { SettingsScreen() }
    }
}

private fun isEnabled(ctx: Context): Boolean {
    val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    return imm.enabledInputMethodList.any { it.packageName == ctx.packageName }
}

private fun isSelected(ctx: Context): Boolean =
    Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        ?.startsWith(ctx.packageName) == true

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    var s by remember { mutableStateOf(SettingsStore.load(ctx)) }
    var enabled by remember { mutableStateOf(isEnabled(ctx)) }
    var selected by remember { mutableStateOf(isSelected(ctx)) }
    var test by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            enabled = isEnabled(ctx)
            selected = isSelected(ctx)
            delay(1000)
        }
    }
    fun update(n: GlassSettings) {
        s = n
        SettingsStore.save(ctx, n)
    }

    val ink = inkOf(s)
    val scheme = if (s.light) lightColorScheme(primary = Color(0xFF3C78FF))
    else darkColorScheme(primary = Color.White, onPrimary = Color(0xFF141820))

    MaterialTheme(colorScheme = scheme) {
        Box(Modifier.fillMaxSize()) {
            GlassBackground(s.copy(blur = s.blur + 30f), Modifier.fillMaxSize())
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .systemBarsPadding()
                    .imePadding()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Cristal", color = ink, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                Text("Teclado de cristal líquido", color = ink.copy(alpha = 0.75f), fontSize = 17.sp)

                GlassCard(s) {
                    Step(1, "Activa Cristal", "Enciéndelo en la lista de teclados del sistema.", enabled, ink) {
                        ctx.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    Step(2, "Elígelo como teclado", "Selecciona Cristal en el selector.", selected, ink) {
                        (ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
                    }
                }

                GlassCard(s) {
                    Text("Pruébalo aquí", color = ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = test,
                        onValueChange = { test = it },
                        placeholder = { Text("Escribe algo…") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                GlassCard(s) {
                    Text("Fondo", color = ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PRESETS.forEachIndexed { i, p ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Brush.linearGradient(p.blobs.take(3)))
                                        .border(
                                            if (i == s.preset) 3.dp else 1.dp,
                                            if (i == s.preset) ink else Color.White.copy(alpha = 0.4f),
                                            RoundedCornerShape(16.dp),
                                        )
                                        .clickable { update(s.copy(preset = i, light = p.light)) }
                                )
                                Text(p.name, color = ink, fontSize = 13.sp)
                            }
                        }
                    }
                    SliderRow("Desenfoque", s.blur, 0f..40f, "${s.blur.toInt()}", ink) { update(s.copy(blur = it)) }
                    SliderRow("Transparencia", s.alpha, 0.04f..0.45f, "${(s.alpha * 100).toInt()}", ink) { update(s.copy(alpha = it)) }
                    SliderRow("Ondulación", s.wave, 0f..40f, "${s.wave.toInt()}", ink) { update(s.copy(wave = it)) }
                    SliderRow("Brillo", s.bright, 0.8f..1.4f, "${(s.bright * 100).toInt()}", ink) { update(s.copy(bright = it)) }
                    SwitchRow("Cristal claro", s.light, ink) { update(s.copy(light = it)) }
                    SwitchRow("Vibración al escribir", s.haptics, ink) { update(s.copy(haptics = it)) }
                    Text(
                        "La ondulación necesita Android 13 o superior y el desenfoque Android 12 o superior.",
                        color = ink.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                    )
                }
                Text("Versión 0.1.0 · todo se procesa en tu teléfono", color = ink.copy(alpha = 0.6f), fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun GlassCard(s: GlassSettings, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = if (s.light) 0.55f else 0.14f))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.1f))), shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun Step(n: Int, title: String, body: String, done: Boolean, ink: Color, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(34.dp).clip(CircleShape)
                .background(if (done) Color(0xFF2BC48A) else Color.White.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center,
        ) { Text(if (done) "✓" else "$n", color = if (done) Color.White else ink, fontWeight = FontWeight.Bold) }
        Column(Modifier.weight(1f)) {
            Text(title, color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = ink.copy(alpha = 0.75f), fontSize = 14.sp)
        }
        Button(onClick = onClick, colors = ButtonDefaults.buttonColors()) { Text(if (done) "Listo" else "Abrir") }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    shown: String,
    ink: Color,
    onChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = ink, fontSize = 14.sp, modifier = Modifier.width(110.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
        Text(shown, color = ink.copy(alpha = 0.7f), fontSize = 13.sp, modifier = Modifier.width(36.dp).padding(start = 6.dp))
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, ink: Color, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
