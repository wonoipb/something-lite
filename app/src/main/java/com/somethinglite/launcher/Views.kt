package com.somethinglite.launcher

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.TextView
import android.graphics.drawable.BitmapDrawable
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

class Palette(val dark: Boolean) {
    val bg = if (dark) 0xFF000000.toInt() else 0xFFF6F6F3.toInt()
    val ink = if (dark) 0xFFF2F2F0.toInt() else 0xFF141414.toInt()
    val soft = if (dark) 0xFFA3A3A0.toInt() else 0xFF5F5F5C.toInt()
    val field = if (dark) 0xFF1B1B1B.toInt() else 0xFFE8E8E3.toInt()
    val panel = if (dark) 0xFF222222.toInt() else 0xFFFFFFFF.toInt()
    val scrim = if (dark) 0x99000000.toInt() else 0x40000000
}

fun View.dp(v: Float) = (v * resources.displayMetrics.density + .5f).toInt()

/** One icon with its name. A single TextView, so a full screen of apps is only a few dozen views. */
class Cell(c: Context, ink: Int, private val iconPx: Int) : TextView(c) {
    var app: App? = null; private set
    init {
        gravity = Gravity.CENTER_HORIZONTAL; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; textSize = 12f
        setTextColor(ink); compoundDrawablePadding = dp(6f); setPadding(dp(4f), dp(8f), dp(4f), dp(8f))
    }
    fun show(a: App) {
        if (app === a) return
        app = a; text = a.label; contentDescription = a.label
        setCompoundDrawables(null, BitmapDrawable(resources, a.icon).apply { setBounds(0, 0, iconPx, iconPx) }, null, null)
    }
    override fun setPressed(p: Boolean) { super.setPressed(p); alpha = if (p) .6f else 1f }
}

/** Home's grid and dock. Hold an icon for its menu; hold and drag to move it, swapping with whatever is there. */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class Board(c: Context, private val onOpen: (Cell) -> Unit, private val onMenu: (Cell) -> Unit, private val onSwap: (Int, Int) -> Unit) : ViewGroup(c) {
    private val slop = ViewConfiguration.get(c).scaledTouchSlop
    private var cellW = 0; private var cellH = 0
    private val gap = dp(12f)
    private val at = HashMap<View, Int>()

    fun show(slots: List<String>, find: (String) -> App?, make: () -> Cell) {
        removeAllViews(); at.clear()
        slots.forEachIndexed { i, k -> if (k.isNotEmpty()) find(k)?.let { a -> val v = make(); v.show(a); hold(v); at[v] = i; addView(v) } }
    }

    private fun hold(v: Cell) {
        var x = 0f; var y = 0f; var up = false; var moved = false
        fun rest() { up = false; v.elevation = 0f; v.translationZ = 0f; v.animate().translationX(0f).translationY(0f).scaleX(1f).scaleY(1f).setDuration(140) }
        v.setOnClickListener { onOpen(v) }
        v.setOnLongClickListener {
            // A screen reader asks for the menu without touching the screen.
            if (!v.isPressed) { onMenu(v); return@setOnLongClickListener true }
            up = true; moved = false; v.isPressed = false; v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            parent.requestDisallowInterceptTouchEvent(true); v.translationZ = 8f; v.animate().scaleX(1.1f).scaleY(1.1f).setDuration(120); true
        }
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x = e.rawX; y = e.rawY; up = false; false }
                MotionEvent.ACTION_MOVE -> { if (up) { val dx = e.rawX - x; val dy = e.rawY - y; if (hypot(dx, dy) > slop) moved = true; if (moved) { v.translationX = dx; v.translationY = dy } }; up }
                MotionEvent.ACTION_UP -> if (!up) false else {
                    val from = at[v]; val to = slotAt(v.x + v.width / 2, v.y + v.height / 2); rest()
                    if (!moved) onMenu(v) else if (from != null && to != from) onSwap(from, to); true
                }
                MotionEvent.ACTION_CANCEL -> { if (up) rest(); false }
                else -> up
            }
        }
    }

    private fun slotAt(x: Float, y: Float): Int {
        val col = (x / cellW).toInt().coerceIn(0, COLS - 1); val shown = if (layoutDirection == LAYOUT_DIRECTION_RTL) COLS - 1 - col else col
        val row = if (y >= ROWS * cellH + gap / 2) ROWS else (y / cellH).toInt().coerceIn(0, ROWS - 1)
        return row * COLS + shown
    }

    override fun onMeasure(w: Int, h: Int) {
        val width = MeasureSpec.getSize(w); val room = MeasureSpec.getSize(h)
        cellW = width / COLS; cellH = ((room - gap - dp(230f)) / (ROWS + 1)).coerceIn(dp(72f), dp(96f))
        for (i in 0 until childCount) getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cellW, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(cellH, MeasureSpec.EXACTLY))
        setMeasuredDimension(width, cellH * (ROWS + 1) + gap)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        for (i in 0 until childCount) { val v = getChildAt(i); val s = at[v] ?: continue; val row = s / COLS; val col = if (layoutDirection == LAYOUT_DIRECTION_RTL) COLS - 1 - s % COLS else s % COLS
            val x = col * cellW; val y = row * cellH + if (row == ROWS) gap else 0; v.layout(x, y, x + cellW, y + cellH) }
    }
    override fun shouldDelayChildPressedState() = false
}

/** Holds Home and the app list. The list follows the finger up and down. */
@SuppressLint("ViewConstructor")
class Root(c: Context, private val onPull: () -> Unit, private val onClosed: () -> Unit, private val onMoving: () -> Unit) : FrameLayout(c) {
    lateinit var home: View; lateinit var drawer: View; var listAtTop: () -> Boolean = { true }; var blocked: () -> Boolean = { false }
    private val slop = ViewConfiguration.get(c).scaledTouchSlop; private val fling = ViewConfiguration.get(c).scaledMinimumFlingVelocity * 6
    private var x0 = 0f; private var y0 = 0f; private var start = 0f; private var mode = 0; private var speed: VelocityTracker? = null; private var anim: ValueAnimator? = null

    /** 0 is Home, 1 is the full list. */
    var progress = 0f; private set(v) {
        field = v; drawer.translationY = (1 - v) * height; home.alpha = 1 - v
        drawer.visibility = if (v == 0f) INVISIBLE else VISIBLE; home.visibility = if (v == 1f) INVISIBLE else VISIBLE
    }
    val isOpen get() = progress > .5f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); progress = progress }

    fun jump(open: Boolean) { anim?.cancel(); progress = if (open) 1f else 0f }

    fun settle(open: Boolean) {
        anim?.cancel(); val to = if (open) 1f else 0f
        if (!open) onMoving()
        if (progress == to) { if (!open) onClosed(); return }
        anim = ValueAnimator.ofFloat(progress, to).apply {
            duration = (120 + 160 * abs(to - progress)).toLong(); interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { progress = it.animatedValue as Float; if (progress == 0f && !open) onClosed() }; start()
        }
    }

    private fun decide(e: MotionEvent): Boolean {
        if (mode != 0) return true
        val dx = e.x - x0; val dy = e.y - y0; if (abs(dy) < slop || abs(dy) < abs(dx) * 1.2f) return false
        if (isOpen) { if (dy < 0 || !listAtTop()) return false; onMoving(); mode = 1 } else if (dy < 0) mode = 1 else { mode = 2; onPull() }
        if (mode == 1) { anim?.cancel(); start = progress; y0 = e.y }
        return true
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        if (blocked()) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { x0 = e.x; y0 = e.y; mode = 0; speed?.recycle(); speed = VelocityTracker.obtain().also { it.addMovement(e) } }
            MotionEvent.ACTION_MOVE -> { speed?.addMovement(e); return decide(e) }
        }
        return false
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (blocked()) return false
        speed?.addMovement(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> { decide(e); if (mode == 1) progress = (start - (e.y - y0) / max(1, height)).coerceIn(0f, 1f) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (mode == 1) { val v = speed?.let { it.computeCurrentVelocity(1000); it.yVelocity } ?: 0f; settle(if (abs(v) > fling) v < 0 else if (start < .5f) progress > .25f else progress > .75f) }
                mode = 0; speed?.recycle(); speed = null
            }
        }
        return true
    }

    fun boundsOf(v: View) = Rect(0, 0, v.width, v.height).also { offsetDescendantRectToMyCoords(v, it) }
}
