@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sakura.japanese.audio.Speaker

/** A scrolling page with a title and, optionally, a back button. */
@Composable
fun Page(
    title: String,
    onBack: (() -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = if (onBack == null) 20.dp else 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
        bottomBar?.invoke()
    }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** A tappable row used for menus and lists. */
@Composable
fun MenuCard(
    title: String,
    subtitle: String,
    leading: String,
    done: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Card(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(leading, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.widthIn(min = 52.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (subtitle.isNotEmpty()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (done) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "Completed", tint = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

@Composable
fun ProgressBar(value: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { value.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
    )
}

/** Normal and slow playback. Explains what to do when no Japanese voice is installed. */
@Composable
fun SpeakButtons(speaker: Speaker, text: String) {
    // A recording can be played even when the phone has no Japanese voice.
    val status = if (speaker.status == Speaker.Status.UNAVAILABLE && speaker.isRecorded(text)) Speaker.Status.READY else speaker.status
    when (status) {
        Speaker.Status.READY -> Column {
            val recorded = speaker.isRecorded(text)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { speaker.speak(text) }) { Text("🔊 Play") }
                // Slow playback is a feature of the synthetic voice only.
                if (!recorded) OutlinedButton(onClick = { speaker.speak(text, slow = true) }) { Text("🐢 Slow") }
            }
            VoiceLabel(recorded)
        }
        Speaker.Status.LOADING -> Text("Preparing voice…", style = MaterialTheme.typography.bodySmall)
        Speaker.Status.UNAVAILABLE -> VoiceMissing(speaker)
    }
}

/** Says whether the sound comes from a recording or from the phone's synthetic voice. */
@Composable
fun VoiceLabel(recorded: Boolean) {
    Text(
        if (recorded) "🎙 Recorded voice (from your audio pack)" else "🤖 Synthetic voice (phone text-to-speech)",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun VoiceMissing(speaker: Speaker) {
    Column {
        Text(
            "No Japanese voice is available on this phone. Install one in your text-to-speech settings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow {
            TextButton(onClick = { speaker.installVoice() }) { Text("Install voice") }
            TextButton(onClick = { speaker.connect() }) { Text("Check again") }
        }
    }
}

private fun DrawScope.petal(center: Offset, size: Float, angle: Float, color: Color) {
    rotate(angle, center) {
        val p = Path().apply {
            moveTo(center.x, center.y + size)
            cubicTo(center.x - size, center.y + size * 0.2f, center.x - size * 0.7f, center.y - size, center.x - size * 0.2f, center.y - size * 0.8f)
            lineTo(center.x, center.y - size * 0.5f)
            lineTo(center.x + size * 0.2f, center.y - size * 0.8f)
            cubicTo(center.x + size * 0.7f, center.y - size, center.x + size, center.y + size * 0.2f, center.x, center.y + size)
            close()
        }
        drawPath(p, color)
    }
}

/** Original illustration: sunrise, mountain, torii gate and drifting sakura petals. */
@Composable
fun SakuraBanner(modifier: Modifier = Modifier) {
    val drift by rememberInfiniteTransition(label = "petals").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "drift",
    )
    Canvas(modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(24.dp))) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFFF9C9D8), Color(0xFFFFEFE6))))
        drawCircle(Color(0xFFE8607F), radius = h * 0.2f, center = Offset(w * 0.78f, h * 0.34f))
        val mountain = Path().apply {
            moveTo(w * 0.12f, h)
            lineTo(w * 0.45f, h * 0.22f)
            lineTo(w * 0.55f, h * 0.22f)
            lineTo(w * 0.9f, h)
            close()
        }
        drawPath(mountain, Color(0xFF8C7BA8))
        val snow = Path().apply {
            moveTo(w * 0.45f, h * 0.22f)
            lineTo(w * 0.55f, h * 0.22f)
            lineTo(w * 0.62f, h * 0.38f)
            lineTo(w * 0.54f, h * 0.34f)
            lineTo(w * 0.50f, h * 0.42f)
            lineTo(w * 0.45f, h * 0.34f)
            lineTo(w * 0.385f, h * 0.38f)
            close()
        }
        drawPath(snow, Color.White)
        val red = Color(0xFFB8323F)
        val gx = w * 0.12f
        val gw = h * 0.6f
        drawLine(red, Offset(gx, h * 0.46f), Offset(gx + gw, h * 0.46f), strokeWidth = h * 0.07f)
        drawLine(red, Offset(gx + gw * 0.08f, h * 0.6f), Offset(gx + gw * 0.92f, h * 0.6f), strokeWidth = h * 0.045f)
        drawLine(red, Offset(gx + gw * 0.2f, h * 0.46f), Offset(gx + gw * 0.16f, h), strokeWidth = h * 0.06f)
        drawLine(red, Offset(gx + gw * 0.8f, h * 0.46f), Offset(gx + gw * 0.84f, h), strokeWidth = h * 0.06f)
        for (i in 0 until 9) {
            val t = (drift + i / 9f) % 1f
            val x = w * ((i * 0.137f + t * 0.18f) % 1f)
            val y = h * (t * 1.2f - 0.1f)
            petal(Offset(x, y), h * 0.045f, t * 360f + i * 40f, Color(0xFFE66A97))
        }
    }
}
