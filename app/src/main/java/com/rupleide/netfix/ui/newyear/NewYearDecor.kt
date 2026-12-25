package com.rupleide.netfix.ui.newyear

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.os.PowerManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.rupleide.netfix.ui.main.rememberAnimationsEnabled
import com.rupleide.netfix.ui.main.rememberIsLowEndDevice
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val TAU = (2 * PI).toFloat()
private const val FLAKES = 70
private const val MAX_STEP = 0.1f
private const val WIND = 22f
private const val FLAKE_SPRITE = 9f
private const val BULB_WIDTH = 6.4f
private const val BULB_HEIGHT = 9.2f
private const val BULBS_PER_SEGMENT = 3

private val bulbColors = listOf(Color(0xFFEF4444), Color(0xFF22C55E), Color(0xFFEAB308), Color(0xFF3B82F6))
private val flakeColors = listOf(Color(0xFFE4EEFF), Color(0xFFEEF4FF), Color.White)
private val flakeAlphas = floatArrayOf(0.42f, 0.6f, 0.72f)

private class Flake(index: Int, random: Random, density: Float) {
    private val roll = index * 0.6180339887 % 1.0
    val layer = if (roll < 0.5) 0 else if (roll < 0.82) 1 else 2
    val radius = density * when (layer) {
        0 -> 1.2f + random.nextFloat() * 0.6f
        1 -> 2f + random.nextFloat() * 0.8f
        else -> 3.4f + random.nextFloat() * 1.1f
    }
    val speed = density * when (layer) {
        0 -> 18f + random.nextFloat() * 12f
        1 -> 35f + random.nextFloat() * 15f
        else -> 60f + random.nextFloat() * 25f
    }
    val phase = random.nextFloat() * TAU
    val amplitude = density * (6f + random.nextFloat() * 12f)
    val frequency = 0.35f + random.nextFloat() * 0.6f
    var x = random.nextFloat()
    var y = random.nextFloat()
}

private class SnowState(density: Float) {
    private val random = Random(20261231)
    private val edge = 24f * density
    private val gust = WIND * density
    val flakes = List(FLAKES) { Flake(it, random, density) }.sortedBy { it.layer }
    var time = 20f
        private set
    var size = Size.Zero
    private var last = 0L

    fun advance(now: Long) {
        if (last != 0L) step(((now - last) / 1_000_000_000f).coerceIn(0f, MAX_STEP))
        last = now
    }

    private fun step(dt: Float) {
        time += dt
        if (size.width <= 0f || size.height <= 0f) return
        val wind = sin(time * 0.11f) * 0.6f + sin(time * 0.27f + 1.3f) * 0.4f
        flakes.forEach { flake ->
            flake.y += flake.speed * dt / size.height
            flake.x += wind * gust * (0.5f + flake.layer * 0.5f) * dt / size.width
            if (flake.y * size.height > size.height + flake.radius * 2) {
                flake.y = -flake.radius * 2 / size.height
                flake.x = random.nextFloat()
            }
            val side = edge / size.width
            if (flake.x < -side) flake.x += 1f + side * 2
            if (flake.x > 1f + side) flake.x -= 1f + side * 2
        }
    }
}

private class NewYearSprites(private val density: Density) {
    private val unit = density.density
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val target = RectF()
    private val flakes = flakeColors.mapIndexed { layer, color ->
        val alpha = flakeAlphas[layer]
        sprite(FLAKE_SPRITE * unit, FLAKE_SPRITE * unit) {
            val radius = size.minDimension / 2
            drawCircle(
                Brush.radialGradient(
                    0f to color.copy(alpha = alpha),
                    0.55f to color.copy(alpha = alpha * 0.82f),
                    1f to color.copy(alpha = 0f),
                    center = center,
                    radius = radius
                ),
                radius
            )
        }
    }
    private val glows = bulbColors.map { color ->
        sprite(28f * unit, 28f * unit) {
            drawCircle(
                Brush.radialGradient(
                    0f to color,
                    0.45f to color.copy(alpha = 0.35f),
                    1f to color.copy(alpha = 0f),
                    center = center,
                    radius = 14f * unit
                ),
                14f * unit
            )
        }
    }
    private val dimBulbs = bulbColors.map { bulb(it, 0f) }
    private val litBulbs = bulbColors.map { bulb(it, 1f) }
    private var wire: Bitmap? = null
    private var wireWidth = 0f
    private var wireTop = -1f

    private fun sprite(width: Float, height: Float, draw: DrawScope.() -> Unit): Bitmap =
        picture(density, ceil(width).toInt(), ceil(height).toInt(), draw).asAndroidBitmap()

    private fun bulb(color: Color, level: Float): Bitmap = sprite(BULB_WIDTH * unit + 2f, BULB_HEIGHT * unit + 2f) {
        val base = lerp(Color(0xFF18181B), color, 0.45f + 0.55f * level)
        val body = Size(BULB_WIDTH * unit, BULB_HEIGHT * unit)
        drawOval(
            Brush.radialGradient(
                listOf(lerp(base, Color.White, 0.55f * level), base),
                center = center - Offset(0.6f * unit, 1.8f * unit),
                radius = 5f * unit
            ),
            Offset(center.x - body.width / 2, center.y - body.height / 2),
            body
        )
    }

    private fun put(canvas: android.graphics.Canvas, bitmap: Bitmap, x: Float, y: Float, halfWidth: Float, halfHeight: Float, alpha: Float) {
        paint.alpha = (alpha * 255).toInt().coerceIn(0, 255)
        target.set(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight)
        canvas.drawBitmap(bitmap, null, target, paint)
    }

    fun drawFlakes(canvas: android.graphics.Canvas, snow: SnowState) {
        val size = snow.size
        for (index in snow.flakes.indices) {
            val flake = snow.flakes[index]
            val x = flake.x * size.width + flake.amplitude * sin(flake.frequency * snow.time + flake.phase)
            put(canvas, flakes[flake.layer], x, flake.y * size.height, flake.radius, flake.radius, 1f)
        }
    }

    fun drawGarland(canvas: android.graphics.Canvas, width: Float, top: Float, time: Float) {
        val garland = Garland(width, top, unit)
        val strip = wire?.takeIf { wireWidth == width && wireTop == top } ?: sprite(width, top + 40f * unit) { drawWire(garland) }.also {
            wire = it
            wireWidth = width
            wireTop = top
        }
        paint.alpha = 255
        canvas.drawBitmap(strip, 0f, 0f, paint)
        val chaseMix = (0.5f + 0.9f * sin(time * 0.22f)).coerceIn(0f, 1f)
        repeat(garland.bulbs) { index ->
            val x = garland.bulbX(index)
            val y = garland.bulbY(index) + 8f * unit
            val twinkle = 0.55f + 0.45f * sin(time * 2.2f + index * 1.7f)
            val wave = sin(time * 3.2f - index * 0.75f).coerceAtLeast(0f)
            val chase = 0.2f + 0.8f * wave * wave
            val level = twinkle + (chase - twinkle) * chaseMix
            val color = index % bulbColors.size
            put(canvas, glows[color], x, y, 14f * unit, 14f * unit, 0.08f + 0.62f * level)
            val dim = dimBulbs[color]
            put(canvas, dim, x, y, dim.width / 2f, dim.height / 2f, 1f)
            put(canvas, litBulbs[color], x, y, dim.width / 2f, dim.height / 2f, level)
        }
    }
}

private class Garland(width: Float, top: Float, private val unit: Float) {
    val wireY = top + 3f * unit
    val sag = 7f * unit
    val segments = ceil(width / (130f * unit)).toInt().coerceAtLeast(2)
    val step = width / segments
    val bulbs = segments * BULBS_PER_SEGMENT

    private fun part(index: Int) = (index % BULBS_PER_SEGMENT + 0.5f) / BULBS_PER_SEGMENT
    fun bulbX(index: Int) = (index / BULBS_PER_SEGMENT + part(index)) * step
    fun bulbY(index: Int) = wireY + 4 * sag * part(index) * (1 - part(index))
}

private fun picture(density: Density, width: Int, height: Int, draw: DrawScope.() -> Unit): ImageBitmap {
    val image = ImageBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1))
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(width.toFloat(), height.toFloat()), draw)
    return image
}

@Composable
fun NewYearSky(garland: Boolean, clock: FloatState, modifier: Modifier = Modifier) {
    if (!NewYear.on) return
    val context = LocalContext.current
    val density = LocalDensity.current
    val saving = remember { (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true }
    val snowing = rememberAnimationsEnabled() && !rememberIsLowEndDevice() && !saving
    val snow = remember(density.density) { SnowState(density.density) }
    val sprites = remember(density.density) { NewYearSprites(density) }
    val top = WindowInsets.statusBars.getTop(density).toFloat()
    Canvas(modifier = modifier.graphicsLayer()) {
        snow.size = size
        if (snowing) {
            clock.floatValue
            snow.advance(System.nanoTime())
        }
        val canvas = drawContext.canvas.nativeCanvas
        if (garland) sprites.drawGarland(canvas, size.width, top, snow.time)
        if (snowing) sprites.drawFlakes(canvas, snow)
    }
}

private fun DrawScope.drawWire(garland: Garland) {
    val unit = density
    val wire = Path().apply {
        moveTo(0f, garland.wireY)
        repeat(garland.segments) { index ->
            quadraticTo((index + 0.5f) * garland.step, garland.wireY + garland.sag * 2, (index + 1) * garland.step, garland.wireY)
        }
    }
    drawPath(wire, Color(0xFF3F3F46), style = Stroke(1.4f * unit, join = StrokeJoin.Round))
    for (joint in 1 until garland.segments) {
        drawCircle(Color(0xFF2A2A30), 2.6f * unit, Offset(joint * garland.step, garland.wireY))
        drawCircle(Color.White, 0.9f * unit, Offset(joint * garland.step - 0.7f * unit, garland.wireY - 0.8f * unit), alpha = 0.56f)
    }
    repeat(garland.bulbs) { index ->
        drawRect(Color(0xFF2A2A30), Offset(garland.bulbX(index) - 1.8f * unit, garland.bulbY(index) - 0.5f * unit), Size(3.6f * unit, 4f * unit))
    }
}

internal class Bumps(random: Random, length: Float, minWidth: Float, maxWidth: Float, minHeight: Float, maxHeight: Float) {
    private val centers = mutableListOf<Float>()
    private val halves = mutableListOf<Float>()
    private val heights = mutableListOf<Float>()

    init {
        var x = random.nextFloat() * minWidth
        while (x < length) {
            val span = minWidth + random.nextFloat() * (maxWidth - minWidth)
            centers += x + span / 2
            halves += span / 2
            heights += minHeight + random.nextFloat() * (maxHeight - minHeight)
            x += span * (0.55f + random.nextFloat() * 0.5f)
        }
    }

    fun at(x: Float): Float {
        var sum = 0f
        for (index in centers.indices) {
            val part = (x - centers[index]) / halves[index]
            if (part > -1f && part < 1f) sum += heights[index] * 0.5f * (1 + cos(PI.toFloat() * part))
        }
        return sum
    }
}

private class SnowCap(val body: Path, val ridge: Path)

fun Modifier.newYearSnowCap(corner: Dp, seed: Int = 0): Modifier = drawWithCache {
    val side = ceil(4 * density).toInt()
    val above = ceil(8 * density).toInt()
    val image = if (NewYear.on && size.width > 60.dp.toPx()) {
        val cap = buildSnowCap(size.width / density, corner.value, density, seed)
        val height = above + ceil(corner.toPx() + 10 * density).toInt()
        picture(Density(density, fontScale), ceil(size.width).toInt() + side * 2, height) {
            translate(side.toFloat(), above.toFloat()) { drawSnowCap(cap) }
        }
    } else {
        null
    }
    onDrawWithContent {
        drawContent()
        if (image != null) drawImage(image, Offset(-side.toFloat(), -above.toFloat()))
    }
}

private fun DrawScope.drawSnowCap(cap: SnowCap) {
    val fill = Brush.verticalGradient(
        0f to Color(0xFFCDD2DB),
        0.45f to Color(0xFFBFC6D1),
        1f to Color(0xFF929DAF),
        startY = -5.dp.toPx(),
        endY = 14.dp.toPx()
    )
    translate(0f, 1.6.dp.toPx()) { drawPath(cap.body, Color.Black, alpha = 0.31f) }
    drawPath(cap.body, Color.White, alpha = 0.16f, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(cap.body, fill)
    drawPath(cap.ridge, Color.White, alpha = 0.35f, style = Stroke(1.dp.toPx()))
}

private fun buildSnowCap(width: Float, corner: Float, density: Float, seed: Int): SnowCap {
    val random = Random(width.toInt() * 7919 + corner.toInt() + seed * 104729)
    val p1 = random.nextFloat() * TAU
    val p2 = random.nextFloat() * TAU
    val p3 = random.nextFloat() * TAU
    val topBumps = Bumps(random, width, 7f, 15f, 0.3f, 1.1f)
    val bottomBumps = Bumps(random, width, 9f, 20f, 0.2f, 0.9f)
    val start = 0.6f
    val end = width - 0.6f
    val count = ceil((end - start) / 1.5f).toInt()
    val top = ArrayList<Offset>(count + 1)
    val bottom = ArrayList<Offset>(count + 1)
    for (index in 0..count) {
        val x = minOf(start + index * 1.5f, end)
        val side = minOf(x, width - x)
        val inside = (corner - side).coerceAtLeast(0f)
        val edge = if (inside > 0f) corner - sqrt((corner * corner - inside * inside).coerceAtLeast(0f)) else 0f
        val part = (side / (corner * 0.9f)).coerceIn(0.22f, 1f)
        val taper = part * part * (3 - 2 * part)
        val height = (2.9f + 1.1f * sin(x / 27f + p1) + 0.35f * sin(x / 11.3f + p2) + topBumps.at(x)) * taper
        val depth = (2f + 0.45f * sin(x / 17f + p3) + 0.3f * sin(x / 7.1f + p1) + bottomBumps.at(x)) * taper
        top += Offset(x, edge - height) * density
        bottom += Offset(x, edge + depth) * density
    }
    val body = Path().apply {
        moveTo(top[0].x, top[0].y)
        top.forEach { lineTo(it.x, it.y) }
        bottom.asReversed().forEach { lineTo(it.x, it.y) }
        close()
    }
    val skip = (corner * 0.6f / 1.5f).toInt()
    val ridge = Path().apply {
        for (index in skip..count - skip) {
            val y = top[index].y + 0.9f * density
            if (index == skip) moveTo(top[index].x, y) else lineTo(top[index].x, y)
        }
    }
    return SnowCap(body, ridge)
}
