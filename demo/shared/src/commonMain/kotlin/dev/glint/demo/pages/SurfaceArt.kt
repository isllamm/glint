package dev.glint.demo.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

/** A payment card. Everything on it grows with [width], so it also works as a thumbnail. */
@Composable
internal fun PaymentCard(width: Dp, modifier: Modifier = Modifier) {
    val unit = width / 280
    val shape = RoundedCornerShape(unit * 20)
    val edge = Brush.linearGradient(listOf(Color(0x80FFFFFF), Color(0x1AFFFFFF), Color(0x40FFFFFF)))
    Box(modifier.size(width, unit * 176).clip(shape).border(unit, edge, shape)) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.linearGradient(listOf(Color(0xFF2B2A7A), Color(0xFF5B46E0), Color(0xFFB45CF0))))
            for (i in 0..17) {
                val t = i / 17f
                val line = Path()
                line.moveTo(-10f, size.height * (0.50f + 0.62f * t))
                line.cubicTo(
                    size.width * 0.34f,
                    size.height * (1.02f + 0.22f * t),
                    size.width * 0.50f,
                    size.height * (-0.38f + 0.92f * t),
                    size.width + 10f,
                    size.height * (0.02f + 0.74f * t * t),
                )
                drawPath(line, Color.White.copy(alpha = 0.20f - 0.15f * t), style = Stroke(1.dp.toPx()))
            }
        }
        Column(Modifier.fillMaxSize().padding(unit * 20), Arrangement.SpaceBetween) {
            Text("Harbor", color = Color.White, fontSize = (20 * unit.value).sp, fontWeight = FontWeight.Bold)
            Box(
                Modifier
                    .size(unit * 42, unit * 31)
                    .background(
                        Brush.linearGradient(listOf(Color(0xFFFFE9B0), Color(0xFFD9A347), Color(0xFFF7D78C))),
                        RoundedCornerShape(unit * 7),
                    ),
            )
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
                val quiet = Color.White.copy(alpha = 0.72f)
                Text("•••• 4417", color = quiet, fontSize = (14 * unit.value).sp)
                Text("09/29", color = quiet, fontSize = (14 * unit.value).sp)
            }
        }
    }
}

/** A collectible card with a ringed planet, 220 by 308 units. Bright and dark parts, so foil has something to work with. */
@Composable
internal fun PlanetCard(width: Dp, modifier: Modifier = Modifier) {
    val unit = width / 220
    val cream = Color(0xFFFFF1D8)
    Box(modifier.size(width, unit * 308).clip(RoundedCornerShape(unit * 14))) {
        Canvas(Modifier.fillMaxSize()) { scale(size.width / 220f, pivot = Offset.Zero) { planet() } }
        Column(Modifier.align(Alignment.BottomStart).padding(unit * 18)) {
            Text("Oriel", color = cream, fontSize = (24 * unit.value).sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                for (stat in listOf("Glow 88", "Orbit 214", "Calm 63")) {
                    Text(stat, color = cream.copy(alpha = 0.8f), fontSize = (11 * unit.value).sp)
                }
            }
        }
    }
}

private fun DrawScope.planet() {
    val sky = listOf(Color(0xFF120C3A), Color(0xFF3B2A8C), Color(0xFFB0479B), Color(0xFFFFA071))
    drawRect(Brush.verticalGradient(sky, 0f, 270f), size = Size(220f, 308f))
    val random = Random(4)
    repeat(60) {
        val at = Offset(random.nextFloat() * 220f, random.nextFloat() * 200f)
        drawCircle(Color.White.copy(alpha = 0.3f + 0.6f * random.nextFloat()), 0.4f + 0.7f * random.nextFloat(), at)
    }
    val center = Offset(110f, 122f)
    val ring = Brush.linearGradient(listOf(Color(0xFFFFE3A8), Color(0xFFFF8FB8), Color(0xFF8FD0FF)), Offset(20f, 90f), Offset(200f, 150f))
    val ringSize = Size(188f, 50f)

    // The far half of the ring, the planet, then the near half, so the ring goes around it.
    fun half(start: Float) =
        rotate(-18f, center) {
            val corner = Offset(center.x - ringSize.width / 2f, center.y - ringSize.height / 2f)
            drawArc(ring, start, 180f, useCenter = false, topLeft = corner, size = ringSize, style = Stroke(9f))
        }
    half(180f)
    val ball = listOf(Color(0xFFE6FFF4), Color(0xFF5FD8D0), Color(0xFF3A5FD0), Color(0xFF2A1A6E))
    drawCircle(Brush.radialGradient(ball, Offset(90f, 96f), 104f), 60f, center)
    half(0f)
    val hills = Path()
    hills.moveTo(0f, 236f)
    hills.cubicTo(60f, 208f, 130f, 252f, 220f, 224f)
    hills.lineTo(220f, 308f)
    hills.lineTo(0f, 308f)
    hills.close()
    drawPath(hills, Brush.verticalGradient(listOf(Color(0xFF4A2580), Color(0xFF160D3C)), 215f, 285f))
    val gold = listOf(Color(0xFFFBE7B2), Color(0xFFC08A3E), Color(0xFFFFF3CF), Color(0xFFB67B34), Color(0xFFF7DC9C))
    drawRoundRect(Brush.linearGradient(gold), Offset(3f, 3f), Size(214f, 302f), CornerRadius(11f), style = Stroke(6f))
}
