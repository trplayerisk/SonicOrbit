package com.sonicorbit.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.sonicorbit.app.audio.SpatialParams
import com.sonicorbit.app.audio.SpatialProcessor
import kotlin.math.max

private const val TRAIL = 48
private const val FIELD = 0.9f

/** Ses alanı: sürüklenebilir ses noktası, altı sanal hoparlör, yörünge izi. */
@Composable
fun SoundField(
    params: SpatialParams,
    pointX: Float,
    pointY: Float,
    onPoint: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var tick by remember { mutableLongStateOf(0L) }
    val trail = remember { FloatArray(TRAIL * 2) }
    val head = remember { IntArray(1) }

    LaunchedEffect(Unit) {
        var n = 0
        while (true) {
            withFrameNanosCompat { t ->
                n++
                if (n % 2 == 0) {
                    val h = head[0]
                    trail[h * 2] = params.effX
                    trail[h * 2 + 1] = params.effY
                    head[0] = (h + 1) % TRAIL
                }
                tick = t
            }
        }
    }

    val inf = rememberInfiniteTransition(label = "nabiz")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "nabiz"
    )

    val measurer = rememberTextMeasurer()
    val spkLabels = remember {
        SpatialProcessor.NAMES.map { measurer.measure(it, TextStyle(color = SO.Muted, fontSize = 10.sp)) }
    }
    val dirLabels = remember {
        listOf("ÖN", "ARKA", "SOL", "SAĞ").map {
            measurer.measure(it, TextStyle(color = SO.Muted.copy(alpha = 0.7f), fontSize = 11.sp))
        }
    }
    val currentOnPoint by rememberUpdatedState(onPoint)

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                val r = minOf(w, h) / 2f * FIELD
                fun map(o: Offset) = currentOnPoint((o.x - w / 2f) / r, -(o.y - h / 2f) / r)
                map(down.position)
                down.consume()
                do {
                    val ev = awaitPointerEvent()
                    ev.changes.forEach {
                        if (it.pressed) { map(it.position); it.consume() }
                    }
                } while (ev.changes.any { it.pressed })
            }
        }
    ) {
        @Suppress("UNUSED_VARIABLE") val observe = tick
        val c = center
        val r = minOf(size.width, size.height) / 2f * FIELD

        // Arka plan parıltısı + halkalar
        drawCircle(
            brush = Brush.radialGradient(
                listOf(SO.Purple.copy(alpha = 0.20f), Color.Transparent), center = c, radius = r * 1.3f
            ),
            radius = r * 1.3f, center = c
        )
        listOf(0.25f, 0.5f, 0.75f).forEach {
            drawCircle(color = SO.Turq.copy(alpha = 0.14f), radius = r * it, center = c, style = Stroke(1.5f))
        }
        drawCircle(
            brush = Brush.sweepGradient(listOf(SO.Turq, SO.Purple, SO.Turq), center = c),
            radius = r, center = c, style = Stroke(3f)
        )
        drawLine(SO.Turq.copy(alpha = 0.12f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1.5f)
        drawLine(SO.Turq.copy(alpha = 0.12f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1.5f)

        // Yön etiketleri
        drawText(dirLabels[0], topLeft = Offset(c.x - dirLabels[0].size.width / 2f, c.y - r - dirLabels[0].size.height - 2f))
        drawText(dirLabels[1], topLeft = Offset(c.x - dirLabels[1].size.width / 2f, c.y + r + 2f))
        drawText(dirLabels[2], topLeft = Offset(c.x - r - dirLabels[2].size.width - 6f, c.y - dirLabels[2].size.height / 2f))
        drawText(dirLabels[3], topLeft = Offset(c.x + r + 6f, c.y - dirLabels[3].size.height / 2f))

        // Altı sanal hoparlör
        val gains = params.gains
        var gmax = 0.0001f
        for (g in gains) gmax = max(gmax, g)
        for (i in 0 until SpatialProcessor.N) {
            val p = Offset(c.x + SpatialProcessor.SPK_X[i] * r, c.y - SpatialProcessor.SPK_Y[i] * r)
            val a = (gains[i] / gmax).coerceIn(0f, 1f)
            drawLine(SO.Purple.copy(alpha = 0.10f + 0.25f * a), c, p, 1.5f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(SO.Turq.copy(alpha = 0.55f * a), Color.Transparent), center = p, radius = r * 0.24f
                ),
                radius = r * 0.24f, center = p
            )
            val s = r * 0.075f
            drawRoundRect(
                color = lerp(SO.Muted.copy(alpha = 0.45f), SO.Turq, a),
                topLeft = Offset(p.x - s, p.y - s),
                size = Size(s * 2, s * 2),
                cornerRadius = CornerRadius(s * 0.45f)
            )
            val lb = spkLabels[i]
            drawText(lb, topLeft = Offset(p.x - lb.size.width / 2f, p.y + s + 4f))
        }

        // Dinleyici (baş)
        drawCircle(color = Color.White.copy(alpha = 0.85f), radius = r * 0.05f, center = c, style = Stroke(2f))
        val nose = Path().apply {
            moveTo(c.x, c.y - r * 0.09f)
            lineTo(c.x - r * 0.02f, c.y - r * 0.05f)
            lineTo(c.x + r * 0.02f, c.y - r * 0.05f)
            close()
        }
        drawPath(nose, Color.White.copy(alpha = 0.85f))

        // Hareket izi
        for (k in 0 until TRAIL) {
            val idx = (head[0] + k) % TRAIL
            val tx = trail[idx * 2]
            val ty = trail[idx * 2 + 1]
            if (tx == 0f && ty == 0f) continue
            val f = k / TRAIL.toFloat()
            drawCircle(
                color = SO.Purple.copy(alpha = f * f * 0.55f),
                radius = 2f + 5f * f,
                center = Offset(c.x + tx * r, c.y - ty * r)
            )
        }

        // Etkin ses kaynağı
        val e = Offset(c.x + params.effX * r, c.y - params.effY * r)
        val u = Offset(c.x + pointX * r, c.y - pointY * r)
        if ((u - e).getDistance() > 6f) {
            drawCircle(color = SO.Purple, radius = r * 0.03f, center = u, style = Stroke(2f))
        }
        drawCircle(
            brush = Brush.radialGradient(
                listOf(SO.Turq.copy(alpha = 0.5f), Color.Transparent), center = e, radius = r * 0.17f
            ),
            radius = r * 0.17f, center = e
        )
        drawCircle(
            color = SO.Turq.copy(alpha = (1f - pulse) * 0.7f),
            radius = r * 0.05f + r * 0.09f * pulse, center = e, style = Stroke(2f)
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White, SO.Turq), center = e, radius = r * 0.05f),
            radius = r * 0.045f, center = e
        )
    }
}

private suspend fun withFrameNanosCompat(block: (Long) -> Unit) {
    androidx.compose.runtime.withFrameNanos { block(it) }
}
