package dev.viberbridge.logger

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The Signal Flags look: a navy shell, warm white ground, and code-flag colours that only ever carry meaning.
 * Flag C (blue, white, red stripes) means yes; flag N (blue and white checks) means no.
 */
class Palette(val dark: Boolean) {
    val shell = if (dark) 0xFF0B1F35.toInt() else 0xFF0E2A47.toInt()
    val onShell = Color.WHITE
    val onShellMuted = 0xD9FFFFFF.toInt()
    // Dark ground is derived from the navy shell, not a generic slate.
    val ground = if (dark) 0xFF0C1622.toInt() else 0xFFF4F1EA.toInt()
    val card = if (dark) 0xFF142233.toInt() else Color.WHITE
    val border = if (dark) 0xFF243650.toInt() else 0xFFE3DED3.toInt()
    val divider = if (dark) 0xFF1D2D42.toInt() else 0xFFEEE9DF.toInt()
    val ink = if (dark) 0xFFECE8DF.toInt() else 0xFF1C1C1C.toInt()
    val muted = if (dark) 0xFFADA89E.toInt() else 0xFF57544E.toInt()
    val heading = if (dark) 0xFFCFE0F5.toInt() else 0xFF0E2A47.toInt()
    // Interactive colour is the navy shell; flag blue appears only inside flags.
    val action = if (dark) 0xFFB9CDE6.toInt() else 0xFF0E2A47.toInt()
    val switchThumbOff = if (dark) 0xFFADA89E.toInt() else 0xFFFFFFFF.toInt()
    val onAction = if (dark) 0xFF0B1F35.toInt() else Color.WHITE
    val red = if (dark) 0xFFFF7A86.toInt() else 0xFFC21F35.toInt()
    val green = if (dark) 0xFF6FD69A.toInt() else 0xFF1F7A3A.toInt()
    val amber = if (dark) 0xFFF2C744.toInt() else 0xFF8A5A00.toInt()
    val inbound = if (dark) 0xFFB9CDE6.toInt() else 0xFF0E2A47.toInt()

    // Flag and badge colours stay true to the bunting in both themes.
    val flagBlue = 0xFF1F4E9C.toInt()
    val flagRed = 0xFFD7263D.toInt()
    val flagYellow = 0xFFF2B705.toInt()
    val navy = 0xFF0E2A47.toInt()

    companion object {
        fun of(c: Context) = Palette(
            (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES,
        )
    }
}

object Type {
    val regular: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    val medium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    val bold: Typeface = Typeface.create("sans-serif", Typeface.BOLD)
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
fun Context.dpf(v: Float): Float = v * resources.displayMetrics.density

fun Context.text(value: CharSequence, sp: Float, color: Int, face: Typeface = Type.regular) = TextView(this).apply {
    text = value
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
    setTextColor(color)
    typeface = face
}

fun Context.rounded(fill: Int, radiusDp: Int, stroke: Int = 0, strokeDp: Float = 1f) = GradientDrawable().apply {
    setColor(fill)
    cornerRadius = dpf(radiusDp.toFloat())
    if (stroke != 0) setStroke(dpf(strokeDp).toInt().coerceAtLeast(1), stroke)
}

fun Context.ripple(content: Drawable?, pressed: Int, radiusDp: Int): Drawable =
    RippleDrawable(ColorStateList.valueOf(pressed), content, rounded(Color.WHITE, radiusDp))

enum class ButtonKind { FILLED, OUTLINED, TEXT, DANGER_TEXT }

fun Context.actionButton(label: String, kind: ButtonKind, pal: Palette, onClick: () -> Unit) = Button(this).apply {
    text = label
    isAllCaps = false
    typeface = Type.medium
    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
    stateListAnimator = null
    minHeight = dp(48)
    minimumHeight = dp(48)
    minWidth = dp(64)
    minimumWidth = dp(64)
    val padH = if (kind == ButtonKind.TEXT || kind == ButtonKind.DANGER_TEXT) dp(12) else dp(20)
    setPadding(padH, 0, padH, 0)
    val (fg, bg) = when (kind) {
        ButtonKind.FILLED -> pal.onAction to rounded(pal.action, 8)
        ButtonKind.OUTLINED -> pal.action to rounded(Color.TRANSPARENT, 8, pal.action, 1.5f)
        ButtonKind.TEXT -> pal.action to null
        ButtonKind.DANGER_TEXT -> pal.red to null
    }
    setTextColor(fg)
    background = ripple(bg, (fg and 0x00FFFFFF) or 0x33000000, 8)
    setOnClickListener { onClick() }
}

/** One status row's flag, plus the halyard line that joins the three flags into a hoist. */
@android.annotation.SuppressLint("ViewConstructor")
class FlagView(context: Context, private val pal: Palette) : View(context) {
    enum class Signal { YES, NO, UNKNOWN }

    var signal: Signal = Signal.UNKNOWN
        set(value) {
            field = value
            contentDescription = when (value) {
                Signal.YES -> "Yes"
                Signal.NO -> "No"
                Signal.UNKNOWN -> "Not checked yet"
            }
            invalidate()
        }
    var first = false
    var last = false

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val flagW = context.dpf(52f)
    private val flagH = context.dpf(36f)
    private val lineX = context.dpf(3f)
    private val flagLeft = context.dpf(8f)
    private val flagTop = context.dpf(4f)
    private val r = RectF()
    private val dash = android.graphics.DashPathEffect(floatArrayOf(context.dpf(4f), context.dpf(3f)), 0f)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = (flagLeft + flagW + context.dpf(2f)).toInt()
        val h = (flagTop + flagH + context.dpf(4f)).toInt()
        setMeasuredDimension(w, resolveSize(h, heightMeasureSpec).coerceAtLeast(h))
    }

    override fun onDraw(canvas: Canvas) {
        // Halyard: joins the flags above and below, so the three rows read as one hoist.
        paint.style = Paint.Style.FILL
        paint.color = pal.heading
        val top = if (first) flagTop else 0f
        val bottom = if (last) flagTop + flagH else height.toFloat()
        canvas.drawRect(lineX - context.dpf(1f), top, lineX + context.dpf(1f), bottom, paint)
        canvas.drawRect(lineX, flagTop + context.dpf(3f), flagLeft, flagTop + context.dpf(5f), paint)
        canvas.drawRect(lineX, flagTop + flagH - context.dpf(5f), flagLeft, flagTop + flagH - context.dpf(3f), paint)

        r.set(flagLeft, flagTop, flagLeft + flagW, flagTop + flagH)
        when (signal) {
            Signal.YES -> {
                val colors = intArrayOf(pal.flagBlue, Color.WHITE, pal.flagRed, Color.WHITE, pal.flagBlue)
                val band = flagH / colors.size
                colors.forEachIndexed { i, c ->
                    paint.color = c
                    canvas.drawRect(r.left, r.top + i * band, r.right, r.top + (i + 1) * band, paint)
                }
            }
            Signal.NO -> {
                val cols = 4
                val rows = 4
                val cw = flagW / cols
                val ch = flagH / rows
                for (y in 0 until rows) for (x in 0 until cols) {
                    paint.color = if ((x + y) % 2 == 0) pal.flagBlue else Color.WHITE
                    canvas.drawRect(r.left + x * cw, r.top + y * ch, r.left + (x + 1) * cw, r.top + (y + 1) * ch, paint)
                }
            }
            Signal.UNKNOWN -> {
                paint.color = pal.card
                canvas.drawRect(r, paint)
            }
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = context.dpf(if (signal == Signal.UNKNOWN) 1.5f else 1f)
        paint.color = if (signal == Signal.UNKNOWN) pal.muted else pal.border
        if (signal == Signal.UNKNOWN) {
            paint.pathEffect = dash
        }
        canvas.drawRect(r, paint)
        paint.pathEffect = null
    }
}

/** A short horizontal bar whose length is a round-trip time. */
@android.annotation.SuppressLint("ViewConstructor")
class LatencyBar(context: Context, private val color: Int, private val fraction: Float) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = this@LatencyBar.color }
    private val rect = RectF()
    override fun onDraw(canvas: Canvas) {
        val h = context.dpf(6f)
        val top = (height - h) / 2f
        val w = (width * fraction.coerceIn(0f, 1f)).coerceAtLeast(context.dpf(4f))
        rect.set(0f, top, w, top + h)
        canvas.drawRoundRect(rect, h / 2, h / 2, paint)
    }
}

fun Context.hStack(vararg views: View, gravity: Int = Gravity.CENTER_VERTICAL) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    this.gravity = gravity
    views.forEach { addView(it) }
}

fun Context.vStack() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

fun Context.space(wDp: Int, hDp: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(wDp), dp(hDp)) }

fun Context.grow() = View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) }
