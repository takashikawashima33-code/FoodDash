package com.fooddash.app.screens.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.max

/**
 * Animated isometric city map for the login screen.
 * A delivery rider drives from the restaurant pin (red) to the customer pin (amber),
 * the remaining route is highlighted, and the destination pulses. Loops forever.
 *
 * Pure Canvas: no images / assets needed.
 *
 * @param focusY vertical position of the route as a fraction of the height (0..1).
 *               Raise it if the bottom sheet covers the route, lower it if it's too high.
 */
@Composable
fun AnimatedFoodMapBackground(
    modifier: Modifier = Modifier,
    focusY: Float = 0.42f,
) {
    val transition = rememberInfiniteTransition(label = "foodMap")

    val rider by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
        label = "rider"
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulse"
    )
    val bob by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawFoodCity(rider, pulse, bob, focusY)
    }
}

// ---------- palette ----------
private val Sidewalk = Color(0xFFF7EFE4)
private val Road = Color(0xFFB8B0A8)
private val Grass = Color(0xFFA8DA7E)
private val BrandOrange = Color(0xFFF26B00)
private val PinRed = Color(0xFFD62F3F)
private val PinAmber = Color(0xFFFFB300)

private class Shade(val top: Color, val left: Color, val right: Color)

private val Shades = listOf(
    Shade(Color(0xFFF8F1E7), Color(0xFFE6D7C3), Color(0xFFD2BFA6)), // cream
    Shade(Color(0xFFFFE0C2), Color(0xFFF2C195), Color(0xFFE0A874)), // peach
    Shade(Color(0xFFF2F6FA), Color(0xFFD5E0EC), Color(0xFFB9C9DB)), // white-blue
    Shade(Color(0xFFF6C7A8), Color(0xFFE5A47D), Color(0xFFCF8A63)), // terracotta
    Shade(Color(0xFFFFF4CC), Color(0xFFF1DE9A), Color(0xFFDCC578)), // butter
)

// building height per block "kind" (in tile widths); 0 = park
private val Heights = floatArrayOf(1.1f, 1.8f, 0.8f, 0f, 1.4f)

// ---------- main drawing ----------
private fun DrawScope.drawFoodCity(rider: Float, pulse: Float, bob: Float, focusY: Float) {
    val w = size.width
    val h = size.height
    val tw = w / 8f          // half-width of one iso tile
    val th = tw / 2f         // half-height of one iso tile
    val cx = w / 2f
    val cy = h * focusY

    fun iso(gx: Float, gy: Float) = Offset(cx + (gx - gy) * tw, cy + (gx + gy - 9f) * th)

    // ground
    drawRect(Sidewalk)

    // roads
    val lo = -3f
    val hi = 15f
    for (k in -1..5) {
        val c = 3f * k
        fillPoly(Road, listOf(iso(c - .4f, lo), iso(c + .4f, lo), iso(c + .4f, hi), iso(c - .4f, hi)))
        fillPoly(Road, listOf(iso(lo, c - .4f), iso(hi, c - .4f), iso(hi, c + .4f), iso(lo, c + .4f)))
    }
    val dash = PathEffect.dashPathEffect(floatArrayOf(tw * .25f, tw * .25f))
    for (k in -1..5) {
        val c = 3f * k
        drawLine(Color.White.copy(alpha = .7f), iso(c, lo), iso(c, hi), strokeWidth = tw * .03f, pathEffect = dash)
        drawLine(Color.White.copy(alpha = .7f), iso(lo, c), iso(hi, c), strokeWidth = tw * .03f, pathEffect = dash)
    }

    // city blocks, drawn back-to-front
    for (s in -2..9) {
        for (i in -1..5) {
            val j = s - i
            if (j < -1 || j > 5) continue
            val x0 = 3f * i + .4f
            val x1 = 3f * i + 2.6f
            val y0 = 3f * j + .4f
            val y1 = 3f * j + 2.6f

            // sidewalk rim
            fillPoly(Color(0xFFFFFAF2), listOf(iso(x0, y0), iso(x1, y0), iso(x1, y1), iso(x0, y1)))

            val kind = Math.floorMod(i * 7 + j * 13, 5)
            if (kind == 3) {
                drawPark({ gx, gy -> iso(gx, gy) }, x0, x1, y0, y1, tw)
            } else {
                val shade = Shades[Math.floorMod(i * 3 + j * 5, Shades.size)]
                val inset = .35f
                drawBox(
                    iso(x0 + inset, y0 + inset), iso(x1 - inset, y0 + inset),
                    iso(x1 - inset, y1 - inset), iso(x0 + inset, y1 - inset),
                    hpx = Heights[kind] * tw, shade = shade, tw = tw
                )
            }
        }
    }

    // ---- route + rider ----
    val a = iso(3f, 6f)   // restaurant
    val m = iso(6f, 6f)   // corner
    val b = iso(6f, 3f)   // customer

    val route = Path().apply {
        moveTo(a.x, a.y); lineTo(m.x, m.y); lineTo(b.x, b.y)
    }
    val pm = PathMeasure()
    pm.setPath(route, false)
    val len = pm.length

    // rider drives for 85% of the loop, then waits at the destination
    val t = (rider / 0.85f).coerceIn(0f, 1f)
    val dist = len * t

    val remaining = Path()
    pm.getSegment(dist, len, remaining, true)
    val lineW = tw * .13f
    drawPath(remaining, Color.White.copy(alpha = .9f), style = Stroke(lineW * 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(remaining, BrandOrange, style = Stroke(lineW, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // destination pulse
    val ringR = tw * (.15f + .6f * pulse)
    drawOval(
        color = PinAmber.copy(alpha = (1f - pulse) * .6f),
        topLeft = Offset(b.x - ringR, b.y - ringR / 2f),
        size = Size(ringR * 2f, ringR),
        style = Stroke(tw * .05f)
    )

    // pins
    val pinR = tw * .3f
    drawPin(a, PinRed, pinR, 0f)
    drawPin(b, PinAmber, pinR, bob * tw * .05f)

    // rider
    val pos = pm.getPosition(dist)
    val tan = pm.getTangent(dist)
    val moving = t < 1f
    drawScooter(
        pos = pos,
        s = tw * .2f,
        faceRight = tan.x >= 0f,
        bobPx = if (moving) bob * tw * .03f else 0f
    )
}

// ---------- helpers ----------
private fun DrawScope.fillPoly(color: Color, pts: List<Offset>) {
    val p = Path()
    pts.forEachIndexed { i, o -> if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y) }
    p.close()
    drawPath(p, color)
}

private fun DrawScope.drawBox(a: Offset, b: Offset, c: Offset, d: Offset, hpx: Float, shade: Shade, tw: Float) {
    val up = Offset(0f, -hpx)
    fillPoly(shade.left, listOf(d, c, c + up, d + up))
    fillPoly(shade.right, listOf(c, b, b + up, c + up))
    fillPoly(shade.top, listOf(a + up, b + up, c + up, d + up))

    // window bands
    val rows = max(2, (hpx / (tw * .28f)).toInt())
    val glass = Color(0xFF7FA6C9).copy(alpha = .55f)
    for (r in 1 until rows) {
        val k = r / rows.toFloat()
        drawLine(glass, d + (c - d) * .12f + up * k, d + (c - d) * .88f + up * k, strokeWidth = tw * .06f)
        drawLine(glass.copy(alpha = .4f), c + (b - c) * .12f + up * k, c + (b - c) * .88f + up * k, strokeWidth = tw * .06f)
    }
}

private fun DrawScope.drawPark(
    iso: (Float, Float) -> Offset,
    x0: Float, x1: Float, y0: Float, y1: Float, tw: Float
) {
    val pad = .12f
    fillPoly(Grass, listOf(iso(x0 + pad, y0 + pad), iso(x1 - pad, y0 + pad), iso(x1 - pad, y1 - pad), iso(x0 + pad, y1 - pad)))
    // (fx, fy) positions inside the block, ordered back-to-front
    val spots = listOf(.3f to .3f, .7f to .3f, .3f to .7f, .7f to .7f, .5f to .5f)
        .sortedBy { it.first + it.second }
    for ((fx, fy) in spots) {
        val p = iso(x0 + (x1 - x0) * fx, y0 + (y1 - y0) * fy)
        drawTree(p, tw * .2f)
    }
}

private fun DrawScope.drawTree(base: Offset, r: Float) {
    drawOval(Color.Black.copy(alpha = .12f), Offset(base.x - r, base.y - r * .3f), Size(r * 2f, r * .6f))
    drawRect(Color(0xFF6D4C41), Offset(base.x - r * .12f, base.y - r * 1.0f), Size(r * .24f, r * 1.0f))
    drawCircle(Color(0xFF2E8B3D), r, Offset(base.x, base.y - r * 1.5f))
    drawCircle(Color(0xFF58B84B), r * .65f, Offset(base.x - r * .25f, base.y - r * 1.75f))
}

private fun DrawScope.drawPin(tip: Offset, color: Color, r: Float, lift: Float) {
    val t = Offset(tip.x, tip.y - lift)
    val c = Offset(t.x, t.y - r * 2.1f)
    drawOval(Color.Black.copy(alpha = .18f), Offset(tip.x - r * .6f, tip.y - r * .2f), Size(r * 1.2f, r * .45f))
    val p = Path().apply {
        moveTo(t.x, t.y)
        lineTo(c.x - r * .85f, c.y + r * .5f)
        lineTo(c.x + r * .85f, c.y + r * .5f)
        close()
    }
    drawPath(p, color)
    drawCircle(color, r, c)
    drawCircle(Color.White, r * .42f, c)
}

/** Delivery scooter with a food box. Origin (0,0) = ground contact point. */
private fun DrawScope.drawScooter(pos: Offset, s: Float, faceRight: Boolean, bobPx: Float) {
    withTransform({
        translate(pos.x, pos.y - bobPx)
        scale(if (faceRight) 1f else -1f, 1f, pivot = Offset.Zero)
    }) {
        val dark = Color(0xFF2B211C)

        // shadow
        drawOval(Color.Black.copy(alpha = .18f), Offset(-1.5f * s, -.2f * s), Size(3.2f * s, .7f * s))

        // wheels
        drawCircle(dark, .45f * s, Offset(-1.0f * s, -.45f * s))
        drawCircle(dark, .45f * s, Offset(1.0f * s, -.45f * s))
        drawCircle(Color.White, .15f * s, Offset(-1.0f * s, -.45f * s))
        drawCircle(Color.White, .15f * s, Offset(1.0f * s, -.45f * s))

        // body
        drawRoundRect(BrandOrange, Offset(-1.3f * s, -1.1f * s), Size(2.5f * s, .55f * s), CornerRadius(.25f * s))
        drawRoundRect(BrandOrange, Offset(.7f * s, -2.0f * s), Size(.45f * s, 1.5f * s), CornerRadius(.2f * s))
        drawRoundRect(dark, Offset(.5f * s, -2.15f * s), Size(.9f * s, .2f * s), CornerRadius(.1f * s))

        // delivery box (food!)
        drawRoundRect(Color(0xFFF9A825), Offset(-2.1f * s, -2.4f * s), Size(1.4f * s, 1.3f * s), CornerRadius(.2f * s))
        drawRect(Color.White.copy(alpha = .85f), Offset(-2.1f * s, -1.9f * s), Size(1.4f * s, .18f * s))

        // rider
        drawRoundRect(Color(0xFF5D4037), Offset(-.6f * s, -2.5f * s), Size(.85f * s, 1.4f * s), CornerRadius(.3f * s))
        drawLine(Color(0xFF5D4037), Offset(0f, -2.2f * s), Offset(.75f * s, -2.05f * s), strokeWidth = .22f * s, cap = StrokeCap.Round)
        drawCircle(Color(0xFFFFCC99), .42f * s, Offset(-.15f * s, -3.0f * s))
        drawArc(BrandOrange, 180f, 180f, true, Offset(-.57f * s, -3.42f * s), Size(.84f * s, .84f * s))
    }
}