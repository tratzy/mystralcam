package id.mystralcam.camera.ui.camera

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import id.mystralcam.camera.domain.model.FocusPhase
import id.mystralcam.camera.domain.model.FocusUi
import id.mystralcam.camera.domain.model.ZoomUi
import id.mystralcam.camera.ui.components.glass
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

private val Gold = Color(0xFFFFD54F)
private val Red = Color(0xFFFF6B6B)

// ---------------------------------------------------------------- fokus

@Composable
fun FocusIndicator(focus: FocusUi) {
    val scale = remember(focus.id) { Animatable(1.5f) }
    LaunchedEffect(focus.id) { scale.animateTo(1f, spring()) }
    val color = when (focus.phase) {
        FocusPhase.FOCUSING -> Color.White
        FocusPhase.SUCCESS, FocusPhase.LOCKED -> Gold
        FocusPhase.FAILED -> Red
    }
    val sizePx = with(LocalDensity.current) { 72.dp.toPx() }
    Box(
        modifier = Modifier
            .offset { IntOffset((focus.x - sizePx / 2).roundToInt(), (focus.y - sizePx / 2).roundToInt()) }
            .size(72.dp)
            .scale(scale.value)
            .border(2.dp, color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (focus.phase == FocusPhase.LOCKED) {
            Text("AE/AF", color = color, style = MaterialTheme.typography.labelSmall)
        }
    }
}

// ---------------------------------------------------------------- zoom dial

private fun fmtPreset(z: Float): String =
    if (abs(z - z.roundToInt()) < 0.05f) "${z.roundToInt()}x" else String.format(Locale.US, "%.1fx", z)

private fun fmtCurrent(z: Float): String = String.format(Locale.US, "%.1fx", z)

@Composable
fun ZoomDial(
    zoom: ZoomUi,
    note: String,
    onPreset: (Float) -> Unit,
    onDragFactor: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val dragCallback by rememberUpdatedState(onDragFactor)
    val presets = listOf(0.5f, 1f, 2f, 3f, 5f, 10f).filter { it >= zoom.min - 0.01f && it <= zoom.max + 0.01f }

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (expanded && zoom.isAdjustable) {
            Row(
                modifier = Modifier.glass(RoundedCornerShape(50)).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presets.forEach { p ->
                    val selected = abs(zoom.current - p) < 0.05f
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color.White else Color.Transparent)
                            .clickable(role = Role.Button) { onPreset(p) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            fmtPreset(p),
                            color = if (selected) Color.Black else Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            Text(
                note,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
            )
        }

        Box(
            modifier = Modifier
                .size(64.dp)
                .glass(CircleShape)
                .pointerInput(Unit) { detectTapGestures(onTap = { expanded = !expanded }) }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        dragCallback(exp(-dragAmount * 0.006f))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 3.dp.toPx()
                val inset = stroke
                val arcSize = Size(size.width - 2 * inset, size.height - 2 * inset)
                val topLeft = Offset(inset, inset)
                drawArc(
                    color = Color.White.copy(alpha = 0.25f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                val fraction = if (zoom.isAdjustable) {
                    (ln(zoom.current / zoom.min) / ln(zoom.max / zoom.min)).coerceIn(0f, 1f)
                } else 0f
                drawArc(
                    color = Color.White,
                    startAngle = 135f,
                    sweepAngle = 270f * fraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            Text(fmtCurrent(zoom.current), color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
}

// ---------------------------------------------------------------- mode

private val modes = listOf("FOTO", "VIDEO", "POTRET", "SINEMATIK", "MALAM", "SLOW MOTION", "SELANG WAKTU", "PRO")

/** Hanya FOTO yang sudah diimplementasikan. Mode lain tampil redup dan tidak bisa dipilih. */
@Composable
fun ModeSelector(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        modes.forEachIndexed { index, name ->
            val active = index == 0
            Text(
                name,
                color = if (active) Gold else Color.White.copy(alpha = 0.35f),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

// ---------------------------------------------------------------- shutter

@Composable
fun ShutterButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(), label = "shutterScale")
    Box(
        modifier = modifier
            .size(80.dp)
            .scale(scale)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .border(4.dp, Color.White, CircleShape)
            .padding(8.dp)
            .clip(CircleShape)
            .background(Color.White),
    )
}
