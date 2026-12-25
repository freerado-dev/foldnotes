package com.foldnotes.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** Lets a finger anywhere on the page hold the turning leaf. Filled in by [CurlFlipper]. */
class PageTurner {
    /** Index the book shows (or will show once a released leaf has landed). */
    var shown: () -> Int = { 0 }
    /** Lands a leaf that is still falling, so the next one can be taken at once. */
    var land: () -> Unit = {}
    /** Takes the leaf: true = towards the next page. False when a leaf is being turned by a button. */
    var begin: (Boolean) -> Boolean = { false }
    /** Horizontal distance of the finger from where it took the leaf, in pixels. */
    var drag: (Float) -> Unit = {}
    /** Lets go: true = the leaf falls towards the next page. */
    var release: (Boolean) -> Unit = {}
}

/**
 * Turns pages like paper: the bottom outer corner lifts first, the leaf folds along a moving crease,
 * its back side shows (the next left page on a spread, plain paper on a single page) and the
 * crease casts a shadow on the page underneath.
 *
 * [target] is the (spread-aligned) index the parent wants to show; changing it plays the turn.
 * Through [turner] a finger can hold the leaf; [onDragTurn] reports a completed turn, [onDragBack] one that was let back.
 */
@Composable
fun CurlFlipper(
    target: Int,
    spread: Boolean,
    animate: Boolean = true,
    paperColor: (Int) -> Color,
    turner: PageTurner,
    onDragTurn: (Int) -> Unit,
    onDragBack: () -> Unit,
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
    val dragBack = rememberUpdatedState(onDragBack)
    val hand = remember { Hand() }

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

        // The leaf follows the finger; a bit less than its real way is enough, so one hand can turn it whole.
        val way = if (spread) leafW * 1.45f else leafW * 1.05f
        SideEffect {
            turner.shown = { shown }
            turner.land = { hand.land?.invoke() }
            turner.begin = { forward ->
                if (lo >= 0) false else {
                    hand.forward = forward; hand.t = if (forward) 0f else 1f
                    dragging = true
                    val s = shown
                    lo = if (forward) s else s - step
                    hi = if (forward) s + step else s
                    p = path(hand.t)
                    true
                }
            }
            turner.drag = { d ->
                if (dragging && hand.land == null) { hand.t = (if (hand.forward) -d / way else 1f - d / way).coerceIn(0f, 1f); p = path(hand.t) }
            }
            turner.release = { toNext ->
                if (dragging && hand.land == null) {
                    val index = if (toNext) hi else lo
                    val turned = toNext == hand.forward
                    var job: Job? = null
                    val done = {
                        hand.land = null
                        shown = index; lo = -1; dragging = false
                        if (turned) dragDone.value(index) else dragBack.value()
                    }
                    hand.land = { job?.cancel(); done() }
                    val to = if (toNext) 1f else 0f
                    job = scope.launch {
                        Animatable(hand.t).animateTo(to, tween((160 + 460 * abs(to - hand.t)).toInt(), easing = LinearOutSlowInEasing)) { p = path(value) }
                        done()
                    }
                }
            }
        }

        LaunchedEffect(target, spread) {
            if (spread != lastSpread) { lastSpread = spread; shown = target; hand.land = null; dragging = false; lo = -1; return@LaunchedEffect }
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
            val backColor = paperColor(if (spread) hi else lo)
            Canvas(Modifier.fillMaxSize().pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }) {
                if (spread) {
                    drawLayer(layerStatic)
                    translate(spine, 0f) { drawLayer(layerUnder) }
                } else drawLayer(layerUnder)
                // The fold in the middle lies under the leaf, never over it; otherwise the paper looks like glass.
                if (spread) drawSpine(spine)
                drawCurl(p, corner, spine, leafW, spread, layerFront, layerBack, backColor)
                // It only comes back while the leaf settles on the other side.
                if (spread) drawSpine(spine, 1f - ((corner.x + p.x) / 2 - spine) / (leafW * 0.12f))
            }
        }
    }
}

private class Hand { var forward = true; var t = 0f; var land: (() -> Unit)? = null }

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

private fun DrawScope.drawSpine(spine: Float, strength: Float = 1f) {
    val a = strength.coerceIn(0f, 1f)
    if (a == 0f) return
    val w = 15.dp.toPx()
    drawRect(
        Brush.horizontalGradient(listOf(Color.Transparent, Color(0x1A000000), Color(0x40000000), Color(0x1A000000), Color.Transparent), spine - w, spine + w),
        topLeft = Offset(spine - w, 0f), size = androidx.compose.ui.geometry.Size(2 * w, size.height), alpha = a,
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

/** False for slivers without any area; clipping to those makes some graphics drivers fail. */
private fun List<Offset>.visible(): Boolean {
    if (size < 3) return false
    var a = 0f
    for (i in indices) { val p = this[i]; val q = this[(i + 1) % size]; a += p.x * q.y - q.x * p.y }
    return abs(a) > 8f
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
    if (foldPoly.visible()) clipPath(foldPoly.toPath()) {
        drawRect(Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent), start = m, end = m + n * shadowW))
    }
    // Front of the leaf that still lies flat.
    if (frontPoly.visible()) clipPath(frontPoly.toPath()) {
        translate(spine, 0f) { drawLayer(front) }
        if (spread) drawSpine(spine)
        // Soft shadow of the flap lying on top of the front.
        drawRect(Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent), start = m, end = m - n * (shadowW * 0.8f)))
    }
    // The folded-over flap: back side of the leaf.
    val flap = flapPoly.toPath()
    // Shadow around the lifted paper, so its edge stands out from the page below.
    if (flapPoly.visible()) for (i in 1..4) drawPath(flap, Color.Black.copy(alpha = 0.045f), style = Stroke(i * 5.dp.toPx(), join = StrokeJoin.Round))
    if (flapPoly.visible()) clipPath(flap) {
        drawRect(backColor.copy(alpha = 1f))
        val theta = Math.toDegrees(atan2(-n.x.toDouble(), n.y.toDouble()).toDouble()).toFloat() // crease direction
        withTransform({
            rotate(theta, m); scale(1f, -1f, m); rotate(-theta, m)
            if (spread) { translate(spine + leafW, 0f); scale(-1f, 1f, Offset.Zero) } else translate(spine, 0f)
        }) {
            if (spread) drawLayer(back)
        }
        drawRect(
            Brush.linearGradient(
                0f to Color.Black.copy(alpha = 0.22f), 0.1f to Color.Transparent, 0.65f to Color.White.copy(alpha = 0.10f), 1f to Color.Black.copy(alpha = 0.10f),
                start = m, end = m - n * (len / 2f),
            )
        )
    }
}
