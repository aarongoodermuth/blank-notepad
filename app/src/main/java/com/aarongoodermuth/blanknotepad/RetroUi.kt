package com.aarongoodermuth.blanknotepad

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Shared retro window chrome: gray windows, navy title bars, beveled buttons. */
object Retro {
    val teal: Int = Color.rgb(0, 128, 128)
    val gray: Int = Color.rgb(192, 192, 192)
    val lightGray: Int = Color.rgb(223, 223, 223)
    val darkGray: Int = Color.rgb(128, 128, 128)
    val navy: Int = Color.rgb(0, 0, 128)
    val white: Int = Color.WHITE
    val black: Int = Color.BLACK

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun button(context: Context, text: String, onClick: () -> Unit): Button {
        val b = Button(context)
        b.text = text
        b.isAllCaps = false
        b.textSize = 20f
        b.setTextColor(black)
        b.background = BevelDrawable(gray)
        b.minHeight = dp(context, 56)
        b.minimumHeight = dp(context, 56)
        b.setPadding(dp(context, 14), dp(context, 8), dp(context, 14), dp(context, 8))
        b.setOnClickListener { onClick() }
        // D-pad (TV) focus highlight; touch behavior unchanged.
        b.setOnFocusChangeListener { _, hasFocus ->
            b.background = BevelDrawable(if (hasFocus) Color.rgb(255, 255, 204) else gray)
        }
        return b
    }

    fun label(context: Context, text: String, sizeSp: Float = 20f, color: Int = black): TextView {
        val t = TextView(context)
        t.text = text
        t.textSize = sizeSp
        t.setTextColor(color)
        return t
    }

    /** Wraps [content] in a gray window with a navy title bar and an X close button. */
    fun window(context: Context, title: String, content: View, onClose: () -> Unit): LinearLayout {
        val root = LinearLayout(context)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(teal)
        root.setPadding(dp(context, 10), dp(context, 10), dp(context, 10), dp(context, 10))

        val frame = LinearLayout(context)
        frame.orientation = LinearLayout.VERTICAL
        frame.background = BevelDrawable(gray)
        frame.setPadding(dp(context, 5), dp(context, 5), dp(context, 5), dp(context, 5))
        root.addView(
            frame,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        )

        val titleBar = LinearLayout(context)
        titleBar.orientation = LinearLayout.HORIZONTAL
        titleBar.gravity = Gravity.CENTER_VERTICAL
        titleBar.setBackgroundColor(navy)
        titleBar.setPadding(dp(context, 12), dp(context, 4), dp(context, 4), dp(context, 4))

        val titleView = TextView(context)
        titleView.text = title
        titleView.textSize = 23f
        titleView.setTextColor(white)
        titleView.setTypeface(titleView.typeface, android.graphics.Typeface.BOLD)
        titleBar.addView(
            titleView,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )

        val close = button(context, "×") { onClose() }
        close.textSize = 24f
        close.minWidth = dp(context, 58)
        close.minimumWidth = dp(context, 58)
        titleBar.addView(
            close,
            LinearLayout.LayoutParams(dp(context, 58), dp(context, 50))
        )
        frame.addView(
            titleBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        frame.addView(
            content,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        return root
    }
}

/** Raised bevel: white/light top-left edges, dark bottom-right edges. */
class BevelDrawable(private val fill: Int) : Drawable() {
    private val paint = Paint()

    override fun draw(canvas: Canvas) {
        val b = bounds
        paint.style = Paint.Style.FILL
        paint.color = fill
        canvas.drawRect(b, paint)

        val w = maxOf(2, b.width() / 40)
        // Outer light edge (top + left)
        paint.color = Color.WHITE
        canvas.drawRect(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), (b.top + w).toFloat(), paint)
        canvas.drawRect(b.left.toFloat(), b.top.toFloat(), (b.left + w).toFloat(), b.bottom.toFloat(), paint)
        // Outer dark edge (bottom + right)
        paint.color = Color.rgb(64, 64, 64)
        canvas.drawRect(b.left.toFloat(), (b.bottom - w).toFloat(), b.right.toFloat(), b.bottom.toFloat(), paint)
        canvas.drawRect((b.right - w).toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(), paint)
        // Inner light edge
        paint.color = Retro.lightGray
        canvas.drawRect((b.left + w).toFloat(), (b.top + w).toFloat(), (b.right - w).toFloat(), (b.top + w * 2).toFloat(), paint)
        canvas.drawRect((b.left + w).toFloat(), (b.top + w).toFloat(), (b.left + w * 2).toFloat(), (b.bottom - w).toFloat(), paint)
        // Inner dark edge
        paint.color = Retro.darkGray
        canvas.drawRect((b.left + w).toFloat(), (b.bottom - w * 2).toFloat(), (b.right - w).toFloat(), (b.bottom - w).toFloat(), paint)
        canvas.drawRect((b.right - w * 2).toFloat(), (b.top + w).toFloat(), (b.right - w).toFloat(), (b.bottom - w).toFloat(), paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.OPAQUE
}

/** Sunken bevel for displays and wells. */
class SunkenDrawable(private val fill: Int) : Drawable() {
    private val paint = Paint()

    override fun draw(canvas: Canvas) {
        val b = bounds
        paint.style = Paint.Style.FILL
        paint.color = fill
        canvas.drawRect(b, paint)
        val w = maxOf(2, b.width() / 60)
        paint.color = Retro.darkGray
        canvas.drawRect(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), (b.top + w).toFloat(), paint)
        canvas.drawRect(b.left.toFloat(), b.top.toFloat(), (b.left + w).toFloat(), b.bottom.toFloat(), paint)
        paint.color = Color.WHITE
        canvas.drawRect(b.left.toFloat(), (b.bottom - w).toFloat(), b.right.toFloat(), b.bottom.toFloat(), paint)
        canvas.drawRect((b.right - w).toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(), paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.OPAQUE
}
