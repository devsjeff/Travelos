// The rotating earth from the website's home page, with service chips floating around it.
package com.travelos.india.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.travelos.india.ui.theme.Tos
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class LandPoint(val sinLat: Float, val cosLat: Float, val lon: Float)

private fun rad(degrees: Double) = (degrees * PI / 180).toFloat()

/** Spreads dots evenly over land, read from the website's black and white world mask. */
private fun landPoints(bytes: ByteArray): List<LandPoint> {
    val mask = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return emptyList()
    val points = ArrayList<LandPoint>(4000)
    var lat = -58.0
    while (lat <= 80.0) {
        val step = 2.4 / max(0.2, cos(lat * PI / 180))
        var lon = -180.0
        while (lon < 180.0) {
            val x = ((lon + 180) / 360 * mask.width).toInt().coerceIn(0, mask.width - 1)
            val y = ((90 - lat) / 180 * mask.height).toInt().coerceIn(0, mask.height - 1)
            if ((mask.getPixel(x, y) and 0xFF) > 127) points += LandPoint(sin(rad(lat)), cos(rad(lat)), rad(lon))
            lon += step
        }
        lat += 2.4
    }
    mask.recycle()
    return points
}

@Composable
fun Globe(chips: List<Pair<String, () -> Unit>>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val land by produceState(emptyList<LandPoint>()) {
        value = withContext(Dispatchers.Default) { landPoints(context.assets.open("earth_mask.png").use { it.readBytes() }) }
    }
    val spin = rememberInfiniteTransition(label = "globe")
    val turn by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(48_000, easing = LinearEasing)), label = "turn")
    val bob by spin.animateFloat(-1f, 1f, infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "bob")
    var drag by remember { mutableFloatStateOf(0f) }
    val accent = Tos.c.accent
    val accent2 = Tos.c.accent2
    val saffron = Tos.c.saffron
    val light = Tos.c.light

    Box(modifier.fillMaxWidth().height(250.dp), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) { detectHorizontalDragGestures { _, amount -> drag -= amount / 4f } },
        ) {
            val radius = size.height * 0.37f
            val center = Offset(size.width / 2, size.height / 2)
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.45f), Color.Transparent), center, radius * 1.45f), radius * 1.45f, center)
            val ocean = if (light) listOf(Color(0xFF8EC5FF), Color(0xFF2F6FE0), Color(0xFF173F95)) else listOf(Color(0xFF2C5DB8), Color(0xFF123069), Color(0xFF060D26))
            drawCircle(Brush.radialGradient(ocean, center + Offset(-radius * 0.35f, -radius * 0.35f), radius * 1.6f), radius, center)

            // Orthographic projection, tilted towards the northern hemisphere. The spin starts over India.
            val centreLon = rad((78.0 + turn + drag) % 360)
            val tiltSin = sin(rad(18.0))
            val tiltCos = cos(rad(18.0))
            val front = ArrayList<Offset>(2200)
            val edge = ArrayList<Offset>(900)
            for (p in land) {
                val dl = p.lon - centreLon
                val cosDl = cos(dl)
                val depth = tiltSin * p.sinLat + tiltCos * p.cosLat * cosDl
                if (depth <= 0f) continue
                val point = Offset(
                    center.x + radius * p.cosLat * sin(dl),
                    center.y - radius * (tiltCos * p.sinLat - tiltSin * p.cosLat * cosDl),
                )
                if (depth > 0.45f) front += point else edge += point
            }
            val dot = radius / 34f
            val green = if (light) Color(0xFFE9FFF4) else Color(0xFF5FE0B0)
            drawPoints(front, PointMode.Points, green.copy(alpha = 0.92f), dot * 1.25f, StrokeCap.Round)
            drawPoints(edge, PointMode.Points, green.copy(alpha = 0.45f), dot, StrokeCap.Round)

            // Saffron marker on India whenever it faces us.
            val indiaLat = rad(22.0)
            val dl = rad(79.0) - centreLon
            if (tiltSin * sin(indiaLat) + tiltCos * cos(indiaLat) * cos(dl) > 0.15f) {
                val at = Offset(
                    center.x + radius * cos(indiaLat) * sin(dl),
                    center.y - radius * (tiltCos * sin(indiaLat) - tiltSin * cos(indiaLat) * cos(dl)),
                )
                drawCircle(saffron.copy(alpha = 0.35f), radius * (0.12f + 0.03f * bob), at)
                drawCircle(saffron, radius * 0.045f, at)
            }
            drawCircle(accent2.copy(alpha = 0.35f), radius, center, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
        }
        // Chips sit on an ellipse around the globe.
        val spots = listOf(-118 to -86, 112 to -78, -132 to -6, 130 to 6, -108 to 82, 104 to 88)
        chips.take(spots.size).forEachIndexed { index, (label, onClick) ->
            val (x, y) = spots[index]
            val side = if (index % 2 == 0) 1 else -1
            Text(
                label, style = MaterialTheme.typography.labelMedium, color = Color.White,
                // The lambda form moves the chip without recomposing on every animation frame.
                modifier = Modifier.offset { IntOffset(x.dp.roundToPx(), (y + side * bob * 5).dp.roundToPx()) }.clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF3D6BE0), Color(0xFFD2508A))))
                    .clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 6.dp),
            )
        }
    }
}
