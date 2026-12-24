package com.foldnotes.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Turns pages like paper: the bottom outer corner lifts first, the leaf folds along a moving crease,
 * its back side shows (the next left page on a spread, see-through paper on a single page) and the
 * crease casts a shadow on the page underneath.
 *
 * [target] is the (spread-aligned) index the parent wants to show; changing it plays the turn.
 * The bottom-right corner can also be dragged with a finger; [onDragTurn] reports a completed drag.
 */
@Composable
fun CurlFlipper(
    target: Int,
    spread: Boolean,
    canForward: Boolean,
    animate: Boolean = true,
    paperColor: (Int) -> Color,
    onDragTurn: (Int) -> Unit,
    page: @Composable (index: Int, interactive: Boolean, modifier: Modifier) -> Unit,
) {
    var shown by remember { mutableIntStateOf(target) }
    var lo by remember { mutableIntStateOf(-1) }   // pair being turned (forward from lo to hi); -1 = idle
    var hi by remember { mutableIntStateOf(-1) }
    var p by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    var lastSpread by remember { mutableStateOf(spread) }
    val scope = rememberCoroutineScope()
    val step = if (spread) 2 else 1
    val dragDone = rememberUpdatedState(onDragTurn)

    val layerStatic = rememberGraphicsLayer()  // left page that stays (spread only)
    val layerUnder = rememberGraphicsLayer()   // page revealed under the leaf
    val layerFront = rememberGraphicsLayer()   // front of the turning leaf
    val layerBack = rememberGraphicsLayer()    // back of the turning leaf (spread only)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val bw = constraints.maxWidth.toFloat()
        val bh = constraints.maxHeight.toFloat()
        val spine = if (spread) bw / 2 else 0f
        val leafW = bw - spine
        val corner = Offset(bw, bh)
        val end = Offset(spine - leafW, bh)
        val zonePx = with(LocalDensity.current) { 80.dp.toPx() }

        fun clampP(o: Offset): Offset {
            // The leaf stays attached to the spine: the corner can't move further than the page allows.
            var q = Offset(o.x, o.y.coerceIn(-bh, bh))
            val b = Offset(spine, bh)
            val d = q - b
            if (d.getDistance() > leafW) q = b + d * (leafW / d.getDistance())
            val t = Offset(spine, 0f)
            val diag = hypot(leafW, bh)
            val dt = q - t
            if (dt.getDistance() > diag) q = t + dt * (diag / dt.getDistance())
            return q
        }

        /** Automatic path of the corner: up-and-left first, settling flat on the other side. */
        fun path(t: Float): Offset {
            val lift = sin(PI * t).toFloat() * bh * 0.24f * (1f - 0.35f * t)
            return clampP(Offset(bw - 2 * leafW * t, bh - lift))
        }

        LaunchedEffect(target, spread) {
            if (spread != lastSpread) { lastSpread = spread; shown = target; lo = -1; return@LaunchedEffect }
            if (target == shown || dragging) return@LaunchedEffect
            if (!animate) { shown = target; lo = -1; return@LaunchedEffect }
            val fwd = target > shown
            lo = if (fwd) shown else target
            hi = if (fwd) target else shown
            shown = target
            val a = Animatable(if (fwd) 0f else 1f)
            p = path(a.value)
            a.animateTo(if (fwd) 1f else 0f, tween(if (spread) 950 else 800, easing = FastOutSlowInEasing)) { p = path(value) }
            lo = -1
        }

        if (lo < 0) {
            // Idle: real, interactive pages.
            if (spread) {
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxHeight()) { page(shown, true, Modifier) }
                    Box(Modifier.weight(1f).fillMaxHeight()) { page(shown + 1, true, Modifier) }
                }
                SpineShadow()
            } else page(shown, true, Modifier)
        } else {
            // Turning: pages are recorded (not drawn) and composed by the curl renderer below.
            if (spread) {
                Row(Modifier.fillMaxSize()) {
                    Recorder(layerStatic, Modifier.weight(1f)) { page(lo, false, Modifier) }
                    Recorder(layerUnder, Modifier.weight(1f)) { page(hi + 1, false, Modifier) }
                }
                Row(Modifier.fillMaxSize()) {
                    Recorder(layerBack, Modifier.weight(1f)) { page(hi, false, Modifier) }
                    Recorder(layerFront, Modifier.weight(1f)) { page(lo + 1, false, Modifier) }
                }
            } else {
                Recorder(layerUnder, Modifier.fillMaxSize()) { page(hi, false, Modifier) }
                Recorder(layerFront, Modifier.fillMaxSize()) { page(lo, false, Modifier) }
            }
            val backColor = paperColor(lo)
            Canvas(Modifier.fillMaxSize().pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }) {
                if (spread) {
                    drawLayer(layerStatic)
                    translate(spine, 0f) { drawLayer(layerUnder) }
                } else drawLayer(layerUnder)
                drawCurl(p, corner, spine, leafW, spread, layerFront, layerBack, backColor)
                if (spread) drawSpine(spine)
            }
        }

        // Grab the bottom-right corner to turn the page by hand.
        Box(
            Modifier.align(Alignment.BottomEnd).size(80.dp).pointerInput(shown, spread, canForward, bw, bh) {
                val origin = Offset(bw - zonePx, bh - zonePx)
                detectDragGestures(
                    onDragStart = { at ->
                        if (canForward && lo < 0) { dragging = true; lo = shown; hi = shown + step; p = clampP(origin + at) }
                    },
                    onDrag = { ch, _ -> if (dragging) { ch.consume(); p = clampP(origin + ch.position) } },
                    onDragEnd = {
                        if (dragging) scope.launch {
                            val complete = p.x < spine + leafW * 0.6f
                            val a = Animatable(p, Offset.VectorConverter)
                            a.animateTo(if (complete) end else corner, tween(420, easing = FastOutSlowInEasing)) { p = clampP(value) }
                            val newIndex = hi
                            if (complete) shown = newIndex
                            lo = -1; dragging = false
                            if (complete) dragDone.value(newIndex)
                        }
                    },
                    onDragCancel = { if (dragging) { lo = -1; dragging = false } },
                )
            }
        )
    }
}

@Composable
private fun Recorder(layer: GraphicsLayer, modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxHeight().drawWithContent { layer.record { this@drawWithContent.drawContent() } }) { content() }
}

@Composable
private fun SpineShadow() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.width(30.dp).fillMaxHeight().background(
                Brush.horizontalGradient(listOf(Color.Transparent, Color(0x1A000000), Color(0x40000000), Color(0x1A000000), Color.Transparent))
            )
        )
    }
}

private fun DrawScope.drawSpine(spine: Float) {
    val w = 15.dp.toPx()
    drawRect(
        Brush.horizontalGradient(listOf(Color.Transparent, Color(0x1A000000), Color(0x40000000), Color(0x1A000000), Color.Transparent), spine - w, spine + w),
        topLeft = Offset(spine - w, 0f), size = androidx.compose.ui.geometry.Size(2 * w, size.height),
    )
}

/** Keeps the part of a convex polygon on one side of the crease (Sutherland–Hodgman, one plane). */
private fun clip(poly: List<Offset>, m: Offset, n: Offset, keepFold: Boolean): List<Offset> {
    fun side(o: Offset): Float { val v = (o.x - m.x) * n.x + (o.y - m.y) * n.y; return if (keepFold) v else -v }
    val out = ArrayList<Offset>()
    for (i in poly.indices) {
        val a = poly[i]; val b = poly[(i + 1) % poly.size]
        val sa = side(a); val sb = side(b)
        if (sa >= 0) out += a
        if ((sa >= 0) != (sb >= 0)) { val t = sa / (sa - sb); out += a + (b - a) * t }
    }
    return out
}

private fun List<Offset>.toPath() = Path().apply {
    if (isEmpty()) return@apply
    moveTo(this@toPath[0].x, this@toPath[0].y)
    for (i in 1 until size) lineTo(this@toPath[i].x, this@toPath[i].y)
    close()
}

private fun DrawScope.drawCurl(
    p: Offset, corner: Offset, spine: Float, leafW: Float, spread: Boolean,
    front: GraphicsLayer, back: GraphicsLayer, backColor: Color,
) {
    val d = corner - p
    val len = d.getDistance()
    if (len < 1f) { translate(spine, 0f) { drawLayer(front) }; return }
    val n = d / len                       // points from the crease towards the lifted corner
    val m = (corner + p) / 2f             // a point on the crease
    val rect = listOf(Offset(spine, 0f), Offset(spine + leafW, 0f), Offset(spine + leafW, size.height), Offset(spine, size.height))
    val frontPoly = clip(rect, m, n, keepFold = false)
    val foldPoly = clip(rect, m, n, keepFold = true)
    fun reflect(o: Offset): Offset { val s = (o.x - m.x) * n.x + (o.y - m.y) * n.y; return o - n * (2 * s) }
    val flapPoly = foldPoly.map { reflect(it) }
    val shadowW = min(len * 0.5f, 110.dp.toPx())

    // Shadow the crease casts on the page being revealed.
    if (foldPoly.size >= 3) clipPath(foldPoly.toPath()) {
        drawRect(Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent), start = m, end = m + n * shadowW))
    }
    // Front of the leaf that still lies flat.
    if (frontPoly.size >= 3) clipPath(frontPoly.toPath()) {
        translate(spine, 0f) { drawLayer(front) }
        // Soft shadow of the flap lying on top of the front.
        drawRect(Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent), start = m, end = m - n * (shadowW * 0.8f)))
    }
    // The folded-over flap: back side of the leaf.
    if (flapPoly.size >= 3) clipPath(flapPoly.toPath()) {
        drawRect(backColor)
        val theta = Math.toDegrees(atan2(-n.x.toDouble(), n.y.toDouble()).toDouble()).toFloat() // crease direction
        withTransform({
            rotate(theta, m); scale(1f, -1f, m); rotate(-theta, m)
            if (spread) { translate(spine + leafW, 0f); scale(-1f, 1f, Offset.Zero) } else translate(spine, 0f)
        }) {
            drawLayer(if (spread) back else front)
        }
        if (!spread) drawRect(backColor.copy(alpha = 0.9f)) // paper seen from behind: ink barely shows through
        drawRect(
            Brush.linearGradient(
                0f to Color.Black.copy(alpha = 0.22f), 0.1f to Color.Transparent, 0.65f to Color.White.copy(alpha = 0.10f), 1f to Color.Black.copy(alpha = 0.10f),
                start = m, end = m - n * (len / 2f),
            )
        )
    }
}
