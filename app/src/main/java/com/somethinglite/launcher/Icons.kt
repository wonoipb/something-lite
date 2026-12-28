package com.somethinglite.launcher

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Every icon becomes one round bitmap at the exact size it is shown, so scrolling only copies pixels. */
object Icons {
    fun render(d: Drawable, px: Int, mono: Pair<Int, Int>?): Bitmap {
        val square = if (mono == null) colour(d, px) else mono(d, px, mono.first, mono.second)
        val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888); val r = px / 2f
        val c = Canvas(out); c.drawCircle(r, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) })
        // A hairline keeps black icons visible on black and white ones on white.
        if (mono == null) { val w = px / 90f; c.drawCircle(r, r, r - w / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = w; color = 0x59808080 }) }
        square.recycle()
        return out
    }

    /** Marks a second copy with a small "2" in the corner. */
    fun badge(b: Bitmap) {
        val n = b.width.toFloat(); val r = n * .17f; val x = n - r; val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE; c.drawCircle(x, x, r, p); p.color = 0xFF1F1F1F.toInt(); c.drawCircle(x, x, r * .86f, p)
        p.color = Color.WHITE; p.textSize = r * 1.3f; p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = true; c.drawText("2", x, x - (p.ascent() + p.descent()) / 2, p)
    }

    /** Adaptive layers are 108 units wide of which the middle 72 show. */
    private fun Drawable.layer(c: Canvas, px: Int) { val m = px / 4; setBounds(-m, -m, px + m, px + m); draw(c) }

    private fun colour(d: Drawable, px: Int): Bitmap {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        if (d is AdaptiveIconDrawable) { d.background?.layer(c, px); d.foreground?.layer(c, px) }
        else {
            d.setBounds(0, 0, px, px); d.draw(c); val plate = plate(b); b.eraseColor(Color.WHITE)
            if (plate != null) { c.scale(1.02f * px / plate.width(), 1.02f * px / plate.height(), px / 2f, px / 2f); c.translate(px / 2f - plate.exactCenterX(), px / 2f - plate.exactCenterY()) }
            else { val m = px * 16 / 100; d.setBounds(m, m, px - m, px - m) }
            d.draw(c)
        }
        return b
    }

    /** Where a plain picture has its own solid square or round plate, or null when it is a loose shape that needs one. */
    private fun plate(b: Bitmap): Rect? {
        val n = b.width; val p = IntArray(n * n); b.getPixels(p, 0, n, 0, 0, n, n); val r = Rect(n, n, -1, -1)
        fun solid(x: Int, y: Int) = p[y * n + x] ushr 24 > 200
        for (y in 0 until n) for (x in 0 until n) if (solid(x, y)) { if (x < r.left) r.left = x; if (x >= r.right) r.right = x + 1; if (y < r.top) r.top = y; if (y >= r.bottom) r.bottom = y + 1 }
        val w = r.width(); val h = r.height(); if (w < n / 2 || h < n / 2 || abs(w - h) > n / 12) return null
        // Solid all the way round, just inside a circle that touches the edges.
        return r.takeIf { (0 until 48).all { val a = it * PI / 24; solid((r.exactCenterX() + cos(a) * w * .47).toInt().coerceIn(0, n - 1), (r.exactCenterY() + sin(a) * h * .47).toInt().coerceIn(0, n - 1)) } }
    }

    private fun mono(d: Drawable, px: Int, bg: Int, fg: Int): Bitmap {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888); b.eraseColor(bg); val c = Canvas(b); val ink = PorterDuffColorFilter(fg, PorterDuff.Mode.SRC_IN)
        val own = (d as? AdaptiveIconDrawable)?.monochrome
        if (own != null) own.mutate().apply { colorFilter = ink; layer(c, px) }
        else c.drawBitmap(mark(colour(d, px)), 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ink })
        return b
    }

    /** Apps without a one-colour icon: whatever stands out from the icon's own background becomes the mark. */
    private fun mark(src: Bitmap): Bitmap {
        val n = src.width; val p = IntArray(n * n); src.getPixels(p, 0, n, 0, 0, n, n)
        val ring = (0 until 72).map { val a = it * PI / 36; p[(n / 2 + sin(a) * n * .45).toInt() * n + (n / 2 + cos(a) * n * .45).toInt()] }
        val r0 = ring.map { Color.red(it) }.sorted()[36]; val g0 = ring.map { Color.green(it) }.sorted()[36]; val b0 = ring.map { Color.blue(it) }.sorted()[36]
        val far = IntArray(p.size) { i -> val v = p[i]; abs(Color.red(v) - r0) * 3 + abs(Color.green(v) - g0) * 6 + abs(Color.blue(v) - b0) }
        val sorted = far.clone().also { it.sort() }; val top = sorted[(sorted.size * .985).toInt()].coerceAtLeast(60)
        for (i in p.indices) { val k = ((far[i].toFloat() / top - .14f) / .5f).coerceIn(0f, 1f); p[i] = Color.argb((k * 255).toInt(), 255, 255, 255) }
        return Bitmap.createBitmap(p, n, n, Bitmap.Config.ARGB_8888)
    }
}
