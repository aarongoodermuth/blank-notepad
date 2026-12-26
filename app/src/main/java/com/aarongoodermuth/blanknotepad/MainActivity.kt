package com.aarongoodermuth.blanknotepad

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Retro desktop launcher: teal desktop, four app icons, taskbar with Start menu and clock. */
class MainActivity : AppCompatActivity() {

    private lateinit var clockView: TextView
    private lateinit var startMenu: LinearLayout
    private val handler = Handler(Looper.getMainLooper())

    private val clockTick = object : Runnable {
        override fun run() {
            val format = SimpleDateFormat("h:mm a", Locale.US)
            clockView.text = format.format(Date())
            handler.postDelayed(this, 1000L)
        }
    }

    private data class AppEntry(val name: String, val glyph: String, val target: Class<*>)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val apps = listOf(
            AppEntry("Paint", "🎨", PaintActivity::class.java),
            AppEntry("Notepad", "✎", NotepadActivity::class.java),
            AppEntry("Solitaire", "♠", SolitaireActivity::class.java),
            AppEntry("Calculator", "÷", CalculatorActivity::class.java)
        )

        val root = FrameLayout(this)
        root.setBackgroundColor(Retro.teal)

        // Desktop icon grid (2 x 2), large touch targets.
        val grid = GridLayout(this)
        grid.columnCount = 2
        grid.rowCount = 2
        grid.setPadding(
            Retro.dp(this, 24), Retro.dp(this, 24),
            Retro.dp(this, 24), Retro.dp(this, 96)
        )
        var firstIcon: LinearLayout? = null
        for ((index, app) in apps.withIndex()) {
            val icon = makeIcon(app)
            if (firstIcon == null) firstIcon = icon
            val params = GridLayout.LayoutParams(
                GridLayout.spec(index / 2, 1f),
                GridLayout.spec(index % 2, 1f)
            )
            params.width = 0
            params.height = 0
            grid.addView(icon, params)
        }
        root.addView(
            grid,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // Start menu (hidden until Start is tapped).
        startMenu = LinearLayout(this)
        startMenu.orientation = LinearLayout.VERTICAL
        startMenu.background = BevelDrawable(Retro.gray)
        startMenu.setPadding(
            Retro.dp(this, 6), Retro.dp(this, 6),
            Retro.dp(this, 6), Retro.dp(this, 6)
        )
        startMenu.visibility = View.GONE
        for (app in apps) {
            val item = Retro.button(this, app.glyph + "  " + app.name) {
                startMenu.visibility = View.GONE
                startActivity(Intent(this, app.target))
            }
            item.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            item.textSize = 23f
            startMenu.addView(
                item,
                LinearLayout.LayoutParams(
                    Retro.dp(this, 300),
                    Retro.dp(this, 64)
                )
            )
        }
        val menuParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        )
        menuParams.gravity = Gravity.BOTTOM or Gravity.START
        menuParams.leftMargin = Retro.dp(this, 6)
        menuParams.bottomMargin = Retro.dp(this, 72)
        root.addView(startMenu, menuParams)

        // Taskbar.
        val taskbar = LinearLayout(this)
        taskbar.orientation = LinearLayout.HORIZONTAL
        taskbar.gravity = Gravity.CENTER_VERTICAL
        taskbar.background = BevelDrawable(Retro.gray)
        taskbar.setPadding(
            Retro.dp(this, 6), Retro.dp(this, 6),
            Retro.dp(this, 6), Retro.dp(this, 6)
        )

        val startButton = Retro.button(this, "Start") {
            startMenu.visibility =
                if (startMenu.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        startButton.textSize = 23f
        startButton.setTypeface(startButton.typeface, Typeface.BOLD)
        taskbar.addView(
            startButton,
            LinearLayout.LayoutParams(Retro.dp(this, 150), Retro.dp(this, 56))
        )

        val spacer = View(this)
        taskbar.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))

        clockView = TextView(this)
        clockView.textSize = 22f
        clockView.setTextColor(Retro.black)
        clockView.gravity = Gravity.CENTER
        clockView.background = SunkenDrawable(Retro.gray)
        clockView.setPadding(
            Retro.dp(this, 16), Retro.dp(this, 8),
            Retro.dp(this, 16), Retro.dp(this, 8)
        )
        taskbar.addView(
            clockView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                Retro.dp(this, 56)
            )
        )

        val barParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            Retro.dp(this, 68)
        )
        barParams.gravity = Gravity.BOTTOM
        root.addView(taskbar, barParams)

        setContentView(root)
        // On TV (leanback), start D-pad focus on the first desktop icon.
        if (packageManager.hasSystemFeature("android.software.leanback")) {
            firstIcon?.requestFocus()
        }
    }

    private fun makeIcon(app: AppEntry): LinearLayout {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER
        box.isClickable = true
        box.isFocusable = true
        box.setOnClickListener {
            startMenu.visibility = View.GONE
            startActivity(Intent(this, app.target))
        }

        val glyph = TextView(this)
        glyph.text = app.glyph
        glyph.textSize = 52f
        glyph.gravity = Gravity.CENTER
        glyph.setTextColor(Retro.black)
        glyph.background = BevelDrawable(Retro.gray)
        box.addView(
            glyph,
            LinearLayout.LayoutParams(Retro.dp(this, 128), Retro.dp(this, 128))
        )

        val label = TextView(this)
        label.text = app.name
        label.textSize = 26f
        label.gravity = Gravity.CENTER
        label.setTextColor(Color.WHITE)
        label.setTypeface(label.typeface, Typeface.BOLD)
        label.setShadowLayer(3f, 2f, 2f, Color.BLACK)
        label.setPadding(0, Retro.dp(this, 10), 0, 0)
        box.addView(
            label,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        // D-pad (TV) focus highlight; touch behavior unchanged.
        box.setOnFocusChangeListener { _, hasFocus ->
            glyph.background = BevelDrawable(
                if (hasFocus) Color.rgb(255, 255, 204) else Retro.gray
            )
            label.setBackgroundColor(if (hasFocus) Retro.navy else Color.TRANSPARENT)
        }
        return box
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(clockTick)
        handler.post(clockTick)
    }

    override fun onPause() {
        handler.removeCallbacks(clockTick)
        super.onPause()
    }
}
