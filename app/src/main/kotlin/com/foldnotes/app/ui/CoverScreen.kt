package com.foldnotes.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.font.Fonts
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * The closed notebook: leather cover, elastic band and a white label with the owner's name.
 * Tapping swings the cover open around its spine, then [onOpened] runs. [closing] plays it backwards first.
 */
@Composable
fun CoverScreen(owner: String, coverColor: Int, bandColor: Int, closing: Boolean, onOpened: () -> Unit) {
    val angle = remember { Animatable(if (closing) -115f else 0f) }
    val scope = rememberCoroutineScope()
    var opening by remember { mutableStateOf(false) }
    LaunchedEffect(closing) { if (closing) angle.animateTo(0f, tween(520, easing = FastOutSlowInEasing)) }
    val density = LocalDensity.current.density

    Box(Modifier.fillMaxSize().background(Color(0xFF2B2A28)), contentAlignment = Alignment.Center) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
            val ratio = 0.66f
            val w = if (maxWidth / maxHeight > ratio) maxHeight * ratio else maxWidth
            val h = w / ratio
            Box(
                Modifier.size(w, h)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        rotationY = angle.value
                        cameraDistance = 14f * density
                        alpha = if (angle.value < -100f) ((angle.value + 115f) / 15f).coerceIn(0f, 1f) else 1f
                    }
                    .shadow(18.dp, RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp, topStart = 6.dp, bottomStart = 6.dp))
                    .clip(RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp, topStart = 6.dp, bottomStart = 6.dp))
                    .background(Color(coverColor))
                    .pointerInput(Unit) {
                        detectTapGestures {
                            if (opening) return@detectTapGestures
                            opening = true
                            scope.launch { angle.animateTo(-115f, tween(560, easing = FastOutSlowInEasing)); onOpened() }
                        }
                    }
            ) {
                Leather(coverColor)
                // Elastic band.
                Box(
                    Modifier.fillMaxHeight().width(w * 0.055f).offset(x = w * 0.80f)
                        .background(Brush.horizontalGradient(listOf(Color(bandColor).copy(alpha = 0.85f), Color(bandColor), Color(bandColor).copy(alpha = 0.8f))))
                )
                // Label.
                Column(
                    Modifier.align(Alignment.BottomStart).padding(bottom = h * 0.16f).fillMaxWidth(0.9f)
                        .background(Color(0xFFF7F6F2)).padding(horizontal = w * 0.07f, vertical = h * 0.035f)
                ) {
                    Text("FoldNotes", fontWeight = FontWeight.Bold, fontSize = (w.value * 0.11f).sp, color = Color(0xFF151515), letterSpacing = (-0.5).sp)
                    Spacer(Modifier.height(h * 0.012f))
                    Box(Modifier.fillMaxWidth(0.85f)) {
                        Text(
                            owner.ifBlank { " " }, fontFamily = Fonts.all[0].family, fontSize = (w.value * 0.06f).sp,
                            color = Color(0xFF2A2A2A), modifier = Modifier.padding(bottom = 2.dp),
                        )
                        Canvas(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp)) {
                            drawLine(Color(0xFF8E8B84), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)))
                        }
                    }
                }
                Text(
                    "Ťukni a otvor", fontSize = 12.sp, color = Color.White.copy(alpha = 0.35f), fontFamily = FontFamily.Serif,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                )
            }
        }
    }
}

/** Subtle grain and a soft sheen so the cover reads as leather. */
@Composable
private fun Leather(base: Int) {
    val dots = remember { val r = Random(7); List(2600) { Triple(r.nextFloat(), r.nextFloat(), r.nextFloat()) } }
    Canvas(Modifier.fillMaxSize()) {
        val light = Color.White.copy(alpha = 0.035f)
        val dark = Color.Black.copy(alpha = 0.10f)
        for ((x, y, k) in dots) drawCircle(if (k > 0.5f) light else dark, 0.8f + k * 1.4f, Offset(x * size.width, y * size.height))
        drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent, Color.Black.copy(alpha = 0.18f)), Offset.Zero, Offset(size.width, size.height)))
        // Spine crease on the left.
        drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent), 0f, size.width * 0.06f))
    }
}
