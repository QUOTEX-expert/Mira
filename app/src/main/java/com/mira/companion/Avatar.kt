package com.mira.companion
import android.graphics.BitmapFactory
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import java.io.File

@Composable fun Avatar(phase: String, hair: Color, photo: File, version: Int, onTap: () -> Unit) {
    val loop = rememberInfiniteTransition(label = "a")
    val pulse by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(if (phase == "idle") 2000 else 350), RepeatMode.Reverse), label = "p")
    val time by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "t")
    val glow = when (phase) { "listening" -> Color(0xFF72F1F8); "speaking" -> Color(0xFFFF79C6); else -> Color(0xFFC77DFF) }
    val image = remember(version) {
        BitmapFactory.decodeFile(photo.path, BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
    }
    val m = Modifier.size(190.dp).clickable(onClick = onTap)
    if (image != null) Image(image, "MIRA", m.scale(0.95f + 0.05f * pulse).border((3 + 4 * pulse).dp, glow, CircleShape)
        .clip(CircleShape), contentScale = ContentScale.Crop)
    else Canvas(m) {
        val u = size.width / 100
        fun p(x: Int, y: Int) = Offset(x * u, y * u)
        fun oval(x: Float, y: Float, w: Float, h: Float, c: Color) = drawOval(c, Offset(x * u, y * u), Size(w * u, h * u))
        drawCircle(glow.copy(alpha = 0.15f + 0.2f * pulse), (44 + 5 * pulse) * u)
        oval(19f, 10f, 62f, 82f, hair)
        oval(29f, 23f, 42f, 55f, Color(0xFFFFD9C7))
        drawArc(hair, 180f, 180f, true, p(27, 17), Size(46 * u, 30 * u))
        val open = if (time > 0.95f) 0.8f else if (phase == "listening") 8f else 6f
        val look = if (phase == "thinking") -2f else 0f
        listOf(37f, 55f).forEach { x ->
            oval(x, 48f - open / 2, 8f, open, Color.White)
            oval(x + 2, 48f + look - minOf(open, 5f) / 2, 4f, minOf(open, 5f), Color(0xFF5A189A))
        }
        oval(33f, 56f, 8f, 4f, Color(0x55FF5C8A)); oval(59f, 56f, 8f, 4f, Color(0x55FF5C8A))
        if (phase == "speaking") oval(45f, 63f, 10f, 2 + 6 * pulse, Color(0xFFB0305C))
        else drawArc(Color(0xFFB0305C), 20f, 140f, false, p(43, 59), Size(14 * u, 9 * u), style = Stroke(1.6f * u))
    }
}
