package com.hvkeyn.ceditneuro.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.cos
import kotlin.math.sin

/** Draws the 16x16 Perklings pixel models with the same mood grammar as the Canvas chibis. */
fun DrawScope.drawPerkling(model: PerklingModel, mood: CompanionMood, now: Long, beat: Float, blink: Boolean, look: Float) {
    val w = size.width
    val h = size.height
    val s = minOf(w, h) / 17f
    val left = (w - s * 16f) / 2f
    val top = (h - s * 16f) / 2f + beat * s * 0.35f
    val ink = Color(0xFF1A1412)
    val eye = Color(model.eyeColor)
    fun pixel(x: Float, y: Float, color: Color, alpha: Float = 1f) {
        drawRect(color.copy(alpha = alpha), topLeft = Offset(left + x * s, top + y * s), size = Size(s * 1.04f, s * 1.04f))
    }
    fun rows(source: List<String>, palette: Map<Char, Long>, dx: Float = -8f, dy: Float = -15f, alpha: Float = 1f) {
        source.forEachIndexed { r, row ->
            row.forEachIndexed { c, ch ->
                if (ch == '.') return@forEachIndexed
                val color = palette[ch] ?: return@forEachIndexed
                pixel(c + dx, r + dy, Color(color), alpha)
            }
        }
    }

    // ground shadow and soft breathing for floating pets
    drawOval(
        Color.Black.copy(alpha = if (mood == CompanionMood.SLEEPING) 0.12f else 0.20f),
        topLeft = Offset(left + 2 * s, top + 15.2f * s),
        size = Size(12 * s, 2.2f * s),
    )
    if (model.floats && mood != CompanionMood.SLEEPING) {
        drawOval(Color(0xFF7FF0D0).copy(alpha = 0.22f), topLeft = Offset(left + 3 * s, top + 14.5f * s), size = Size(10 * s, 1.5f * s))
    }

    model.tail?.let { tail ->
        val wag = if (mood == CompanionMood.WORKING) sin(now / 90.0).toFloat() else sin(now / 420.0).toFloat()
        rows(tail.rows, tail.palette, tail.x - 8f, tail.y - 15f + wag)
    }
    model.tentacles?.let { tentacles ->
        tentacles.xs.forEachIndexed { i, x ->
            for (k in 0 until tentacles.len.toInt()) {
                val sway = (sin(now / 300.0 + i * 0.9 + k * 0.7) * (k / 2.5)).toFloat()
                pixel(
                    x - 8f + sway,
                    tentacles.y - 15f + k,
                    Color(if (k == tentacles.len.toInt() - 1) tentacles.tip else tentacles.color),
                    0.9f,
                )
            }
        }
    }
    if (mood == CompanionMood.SLEEPING) rows(model.rows, model.palette, alpha = 0.72f)
    else rows(model.rows, model.palette)

    model.feetY?.let { fy ->
        if (!model.floats) model.feetXs.forEach { fx ->
            val step = if (mood == CompanionMood.WORKING) (if ((now / 100) % 2L == 0L) -0.5f else 0.5f) else 0f
            rows(listOf("bb"), mapOf('b' to (model.feetColor ?: 0xFF1A1412)), fx - 8.5f, fy - 15f + step)
        }
    }
    model.propeller?.let { (px, py) ->
        val spin = mood != CompanionMood.SLEEPING && ((now / (if (mood == CompanionMood.WORKING) 35 else 70)) % 2L == 0L)
        val width = if (spin) 8f else 4f
        pixel(px - 8f - width / 2f, py - 15f, Color(0xFF1A1840))
        pixel(px - 8f - width / 2f + width - 1f, py - 15f, Color(0xFF1A1840))
    }
    model.antenna?.let { (ax, ay) ->
        val on = mood == CompanionMood.WORKING || mood == CompanionMood.THINKING || mood == CompanionMood.WAITING || mood == CompanionMood.HAPPY
        pixel(ax - 8f, ay - 15f, if (on) Color(0xFFFFB347) else Color(0xFF7A5520))
        pixel(ax - 8f + 1f, ay - 15f, if (on) Color(0xFFFFB347) else Color(0xFF7A5520))
    }
    model.blushColor?.takeIf { model.blush.isNotEmpty() && (mood == CompanionMood.IDLE || mood == CompanionMood.HAPPY) }?.let { color ->
        model.blush.forEach { (bx, by) -> pixel(bx - 8f, by - 15f, Color(color), 0.9f) }
    }

    val eyeRows = if (mood == CompanionMood.SLEEPING || blink) 0.55f else model.eyeH
    model.eyes.forEach { (ex, ey) ->
        val x = ex - 8f
        val y = ey - 15f + (if (mood == CompanionMood.THINKING) look * 0.5f else 0f)
        when (mood) {
            CompanionMood.SLEEPING -> pixel(x, y + eyeRows - 1f, eye, 0.85f)
            CompanionMood.HAPPY -> {
                pixel(x, y + 1f, eye)
                pixel(x + 1f, y, eye)
                pixel(x + 2f, y + 1f, eye)
            }
            CompanionMood.WORRIED, CompanionMood.STUCK -> {
                pixel(x - 1f, y - 1f, eye)
                pixel(x + 1f, y - 1f, eye)
                pixel(x, y, eye)
                pixel(x - 1f, y + 1f, eye)
                pixel(x + 1f, y + 1f, eye)
            }
            CompanionMood.WAITING -> {
                pixel(x - 0.5f, y - 0.5f, eye, 0.9f)
                pixel(x + 1.5f, y - 0.5f, eye, 0.9f)
                pixel(x - 0.5f, y + 1f, eye, 0.9f)
                pixel(x + 1.5f, y + 1f, eye, 0.9f)
                if (model.glowEyes) pixel(x + 0.5f, y, Color.White, 0.9f)
            }
            CompanionMood.OFFLINE -> pixel(x + 0.5f, y + 1f, eye, 0.55f)
            else -> {
                for (dy in 0 until eyeRows.toInt().coerceAtLeast(1)) pixel(x, y + dy, eye)
                if (mood == CompanionMood.WORKING || mood == CompanionMood.THINKING) pixel(x, y, Color.White, 0.65f)
            }
        }
    }
    model.prompt?.let { (px, py) ->
        if (mood != CompanionMood.SLEEPING && (now / 500) % 2L == 0L) {
            pixel(px - 8f, py - 15f, eye)
            pixel(px - 8f + 1f, py - 15f, eye)
        }
    }
    if (model.orbit && mood != CompanionMood.SLEEPING) {
        val a = now / 260.0
        val ox = cos(a).toFloat() * 10f
        val oy = sin(a).toFloat() * 3f
        pixel(8f + ox - 0.5f, 8f + oy - 15f, Color(0xFF7FF0D0))
    }
    if (mood == CompanionMood.WAITING) {
        val pulse = ((sin(now / 220.0) + 1.0) / 2.0).toFloat()
        drawCircle(Color(0xFFFFE14D).copy(alpha = 0.55f + pulse * 0.3f), radius = 1.4f * s, center = Offset(left + 16f * s, top + 2f * s))
    }
}
