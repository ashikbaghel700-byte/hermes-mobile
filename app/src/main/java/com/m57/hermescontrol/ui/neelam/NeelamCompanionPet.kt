package com.m57.hermescontrol.ui.neelam

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.theme.NeelamBg
import com.m57.hermescontrol.theme.NeelamBlue
import com.m57.hermescontrol.theme.NeelamCyan
import com.m57.hermescontrol.theme.NeelamEmerald
import com.m57.hermescontrol.theme.NeelamPink
import com.m57.hermescontrol.theme.NeelamSilver
import com.m57.hermescontrol.theme.NeelamStatusConnected
import com.m57.hermescontrol.theme.NeelamStatusOffline
import com.m57.hermescontrol.theme.NeelamSurface
import com.m57.hermescontrol.theme.NeelamSurfaceBorder
import com.m57.hermescontrol.theme.NeelamText
import com.m57.hermescontrol.theme.NeelamTextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/**
 * NEELAM mini companion — procedural holographic chibi orb.
 *
 * Zero external assets: everything is drawn with Compose Canvas. The state
 * enum is the single contract for Step 3 voice/TTS/barge-in wiring:
 * LISTENING / THINKING / SPEAKING each have a distinct aura, eye set and
 * motion, so the voice layer can drive it directly.
 */
enum class CompanionState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    HAPPY,
    OFFLINE,
    ;

    val aura: Color
        get() =
            when (this) {
                IDLE -> NeelamCyan
                LISTENING -> NeelamEmerald
                THINKING -> NeelamPink
                SPEAKING -> NeelamBlue
                HAPPY -> NeelamStatusConnected
                OFFLINE -> NeelamStatusOffline
            }

    val bubbleText: String
        get() =
            when (this) {
                IDLE -> "NEELAM"
                LISTENING -> "Listening..."
                THINKING -> "Thinking..."
                SPEAKING -> "Speaking..."
                HAPPY -> "Happy!"
                OFFLINE -> "Hermes offline"
            }
}

@Composable
fun NeelamCompanionPet(
    state: CompanionState = CompanionState.IDLE,
    hermesConnected: Boolean = true,
    modifier: Modifier = Modifier,
    onTap: () -> Unit = {},
) {
    var baseState by remember { mutableStateOf(state) }
    var happy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(state) { baseState = state }

    val effective =
        when {
            !hermesConnected -> CompanionState.OFFLINE
            happy -> CompanionState.HAPPY
            else -> baseState
        }

    val blink by produceState(initialValue = 0f) {
        while (true) {
            value = 0f
            delay(2600L)
            value = 1f
            delay(130L)
            value = 0f
            delay(2200L)
        }
    }

    val transition = rememberInfiniteTransition(label = "neelam-companion")
    val bob by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "pet-bob",
    )
    val glow by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "pet-glow",
    )
    val orbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000), RepeatMode.Restart),
        label = "pet-orbit",
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pet-pulse",
    )

    Box(
        modifier = modifier.size(172.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier =
                Modifier
                    .size(120.dp)
                    .offset(y = -(bob * 6).dp)
                    .clickable {
                        onTap()
                        happy = true
                        scope.launch {
                            delay(900L)
                            happy = false
                        }
                    },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCompanion(
                    state = effective,
                    glow = glow,
                    pulse = pulse,
                    orbit = orbit,
                    blink = blink,
                )
            }
        }

        Box(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .background(NeelamSurface, RoundedCornerShape(12.dp))
                    .border(1.dp, NeelamSurfaceBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                text = effective.bubbleText,
                color = NeelamText,
                fontSize = 10.sp,
            )
        }
    }
}

private fun DrawScope.drawCompanion(
    state: CompanionState,
    glow: Float,
    pulse: Float,
    orbit: Float,
    blink: Float,
) {
    val s = size.minDimension / 120f
    val cx = size.width / 2f
    val cy = size.height / 2f + 2f * s
    val aura = state.aura

    // Ambient aura and listening/speaking pulse ring.
    drawCircle(aura.copy(alpha = 0.06f * glow), radius = 58f * s, center = Offset(cx, cy))
    drawCircle(aura.copy(alpha = 0.10f * glow), radius = 46f * s, center = Offset(cx, cy))
    drawCircle(
        color = aura.copy(alpha = 0.18f + 0.22f * pulse),
        radius = 38f * s + 10f * s * pulse,
        center = Offset(cx, cy),
        style = Stroke(width = 1.2f * s),
    )

    // Slowly orbiting particles; faster while thinking.
    val particleAlpha = if (state == CompanionState.THINKING) 0.85f else 0.45f
    repeat(6) { index ->
        val angle = Math.toRadians((index * 60f + orbit).toDouble()).toFloat()
        val radius = 64f * s
        val x = cx + cos(angle) * radius
        val y = cy + sin(angle) * radius
        drawCircle(aura.copy(alpha = particleAlpha), radius = 2.2f * s, center = Offset(x, y))
    }

    // Holographic orb.
    val orbBrush =
        Brush.radialGradient(
            colors = listOf(aura.copy(alpha = 0.95f), NeelamBg.copy(alpha = 0.95f)),
            center = Offset(cx - 10f * s, cy - 12f * s),
            radius = 34f * s,
        )
    drawCircle(brush = orbBrush, radius = 30f * s, center = Offset(cx, cy))
    drawCircle(aura.copy(alpha = 0.55f), radius = 28f * s, center = Offset(cx, cy), style = Stroke(width = 1.2f * s))
    drawCircle(NeelamSilver.copy(alpha = 0.22f), radius = 10f * s, center = Offset(cx - 10f * s, cy - 12f * s))

    // Eyes + mouth expression.
    val open = (1f - blink).coerceIn(0f, 1f)
    val eyeY = cy - 2f * s
    val eyeDx = 11f * s
    val eyeR = 5f * s
    val look =
        if (state == CompanionState.LISTENING || state == CompanionState.SPEAKING) {
            (pulse - 0.5f) * 2f
        } else {
            0f
        }

    when (state) {
        CompanionState.HAPPY -> {
            drawArc(
                color = aura.copy(alpha = 0.95f),
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - eyeDx - eyeR, eyeY - eyeR),
                size = Size(2f * eyeR, 2f * eyeR),
                style = Stroke(width = 1.8f * s),
            )
            drawArc(
                color = aura.copy(alpha = 0.95f),
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx + eyeDx - eyeR, eyeY - eyeR),
                size = Size(2f * eyeR, 2f * eyeR),
                style = Stroke(width = 1.8f * s),
            )
        }

        CompanionState.OFFLINE -> {
            val eyeColor = NeelamTextMuted
            drawLine(
                color = eyeColor,
                start = Offset(cx - eyeDx - eyeR, eyeY - eyeR),
                end = Offset(cx - eyeDx + eyeR, eyeY + eyeR),
                strokeWidth = 1.8f * s,
            )
            drawLine(
                color = eyeColor,
                start = Offset(cx - eyeDx + eyeR, eyeY - eyeR),
                end = Offset(cx - eyeDx - eyeR, eyeY + eyeR),
                strokeWidth = 1.8f * s,
            )
            drawLine(
                color = eyeColor,
                start = Offset(cx + eyeDx - eyeR, eyeY - eyeR),
                end = Offset(cx + eyeDx + eyeR, eyeY + eyeR),
                strokeWidth = 1.8f * s,
            )
            drawLine(
                color = eyeColor,
                start = Offset(cx + eyeDx + eyeR, eyeY - eyeR),
                end = Offset(cx + eyeDx - eyeR, eyeY + eyeR),
                strokeWidth = 1.8f * s,
            )
        }

        CompanionState.THINKING -> {
            drawCircle(NeelamText.copy(alpha = 0.9f), radius = eyeR * open, center = Offset(cx - eyeDx, eyeY))
            drawCircle(aura, radius = eyeR * 0.40f * open, center = Offset(cx - eyeDx + look, eyeY))
            drawCircle(NeelamText.copy(alpha = 0.9f), radius = eyeR * 0.70f * open, center = Offset(cx + eyeDx, eyeY))
        }

        else -> {
            drawCircle(NeelamText.copy(alpha = 0.9f), radius = eyeR * open, center = Offset(cx - eyeDx, eyeY))
            drawCircle(aura, radius = eyeR * 0.45f * open, center = Offset(cx - eyeDx + look, eyeY))
            drawCircle(NeelamText.copy(alpha = 0.9f), radius = eyeR * open, center = Offset(cx + eyeDx, eyeY))
            drawCircle(aura, radius = eyeR * 0.45f * open, center = Offset(cx + eyeDx + look, eyeY))
        }
    }

    when (state) {
        CompanionState.HAPPY -> {
            drawArc(
                color = NeelamText.copy(alpha = 0.85f),
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - 12f * s, cy + 8f * s),
                size = Size(24f * s, 20f * s),
                style = Stroke(width = 1.8f * s),
            )
        }

        CompanionState.OFFLINE -> {
            drawLine(
                color = NeelamTextMuted,
                start = Offset(cx - 8f * s, cy + 18f * s),
                end = Offset(cx + 8f * s, cy + 18f * s),
                strokeWidth = 1.8f * s,
            )
        }

        else -> {
            drawLine(
                color = NeelamText.copy(alpha = 0.7f),
                start = Offset(cx - 6f * s, cy + 16f * s),
                end = Offset(cx + 6f * s, cy + 16f * s),
                strokeWidth = 1.6f * s,
            )
        }
    }
}
