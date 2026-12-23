package com.aarongoodermuth.blanknotepad

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.math.BigDecimal
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Simple calculator state machine.
 * - entering: user is typing digits into the display
 * - operandReady: display holds a fresh value (typed, constant, or unary result)
 * - accumulator + pendingOp: the left side of a binary operation
 */
class CalculatorActivity : AppCompatActivity() {

    private lateinit var displayView: TextView
    private lateinit var historyView: TextView
    private lateinit var memoryView: TextView
    private lateinit var scientificGrid: GridLayout

    private var display: String = "0"
    private var accumulator: Double? = null
    private var pendingOp: String? = null
    private var entering: Boolean = false
    private var operandReady: Boolean = false
    private var error: Boolean = false
    private var memory: Double = 0.0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setBackgroundColor(Retro.gray)
        content.setPadding(
            Retro.dp(this, 10), Retro.dp(this, 10),
            Retro.dp(this, 10), Retro.dp(this, 10)
        )

        // Display well.
        val displayWell = LinearLayout(this)
        displayWell.orientation = LinearLayout.VERTICAL
        displayWell.background = SunkenDrawable(Color.WHITE)
        displayWell.setPadding(
            Retro.dp(this, 14), Retro.dp(this, 8),
            Retro.dp(this, 14), Retro.dp(this, 8)
        )

        val topLine = LinearLayout(this)
        topLine.orientation = LinearLayout.HORIZONTAL
        memoryView = TextView(this)
        memoryView.textSize = 20f
        memoryView.setTextColor(Retro.black)
        memoryView.setTypeface(memoryView.typeface, Typeface.BOLD)
        topLine.addView(
            memoryView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        historyView = TextView(this)
        historyView.textSize = 20f
        historyView.setTextColor(Color.rgb(90, 90, 90))
        historyView.gravity = Gravity.END
        topLine.addView(
            historyView,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        displayWell.addView(
            topLine,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        displayView = TextView(this)
        displayView.textSize = 52f
        displayView.setTextColor(Retro.black)
        displayView.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        displayView.setSingleLine(true)
        displayWell.addView(
            displayView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        content.addView(
            displayWell,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        // Memory + scientific toggle row.
        val memoryRow = LinearLayout(this)
        memoryRow.orientation = LinearLayout.HORIZONTAL
        val memoryButtons = listOf<Pair<String, () -> Unit>>(
            "MC" to { memory = 0.0; refresh() },
            "MR" to {
                if (!error) {
                    display = format(memory)
                    entering = false
                    operandReady = true
                    refresh()
                }
            },
            "MS" to {
                if (!error) {
                    memory = currentValue()
                    entering = false
                    refresh()
                }
            },
            "M+" to {
                if (!error) {
                    memory += currentValue()
                    entering = false
                    refresh()
                }
            },
            "Sci" to {
                scientificGrid.visibility =
                    if (scientificGrid.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            }
        )
        for ((label, action) in memoryButtons) {
            val b = calcButton(label, action)
            memoryRow.addView(b, LinearLayout.LayoutParams(0, Retro.dp(this, 58), 1f))
        }
        content.addView(
            memoryRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        // Scientific grid (hidden until Sci is tapped).
        scientificGrid = makeGrid(
            listOf(
                listOf("sin", "cos", "tan", "log"),
                listOf("ln", "π", "e", "^")
            ),
            fixedRowHeightDp = 72
        ) { label -> onScientific(label) }
        scientificGrid.visibility = View.GONE
        content.addView(
            scientificGrid,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        // Main keypad.
        val keypad = makeGrid(
            listOf(
                listOf("C", "CE", "⌫", "÷"),
                listOf("7", "8", "9", "×"),
                listOf("4", "5", "6", "−"),
                listOf("1", "2", "3", "+"),
                listOf("±", "0", ".", "="),
                listOf("%", "√", "x²", "1/x")
            )
        ) { label -> onKey(label) }
        content.addView(
            keypad,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(Retro.window(this, "Calculator", content) { finish() })
        refresh()
    }

    private fun calcButton(label: String, action: () -> Unit): Button {
        val b = Retro.button(this, label, action)
        b.textSize = 26f
        if (label.length == 1 && label[0].isDigit()) {
            b.setTypeface(b.typeface, Typeface.BOLD)
        }
        return b
    }

    private fun makeGrid(
        rows: List<List<String>>,
        fixedRowHeightDp: Int = 0,
        onTap: (String) -> Unit
    ): GridLayout {
        val grid = GridLayout(this)
        grid.columnCount = 4
        grid.rowCount = rows.size
        for ((r, row) in rows.withIndex()) {
            for ((c, label) in row.withIndex()) {
                val b = calcButton(label) { onTap(label) }
                val params = GridLayout.LayoutParams(
                    GridLayout.spec(r, 1f),
                    GridLayout.spec(c, 1f)
                )
                params.width = 0
                params.height =
                    if (fixedRowHeightDp > 0) Retro.dp(this, fixedRowHeightDp) else 0
                params.setMargins(3, 3, 3, 3)
                grid.addView(b, params)
            }
        }
        return grid
    }

    // ---- State machine ----

    private fun currentValue(): Double = display.toDoubleOrNull() ?: 0.0

    private fun setError() {
        error = true
        display = "Error"
        accumulator = null
        pendingOp = null
        entering = false
        operandReady = false
        refresh()
    }

    private fun clearAll() {
        display = "0"
        accumulator = null
        pendingOp = null
        entering = false
        operandReady = false
        error = false
        refresh()
    }

    private fun onKey(label: String) {
        when {
            label.length == 1 && label[0].isDigit() -> inputDigit(label)
            label == "." -> inputDecimal()
            label == "C" -> clearAll()
            label == "CE" -> {
                if (error) {
                    clearAll()
                } else {
                    display = "0"
                    entering = false
                    operandReady = false
                    refresh()
                }
            }
            label == "⌫" -> {
                if (!error && entering) {
                    display = when {
                        display.length <= 1 -> "0"
                        display.length == 2 && display.startsWith("-") -> "0"
                        else -> display.dropLast(1)
                    }
                    if (display == "0") entering = false
                    refresh()
                }
            }
            label == "±" -> {
                if (!error && currentValue() != 0.0) {
                    display = if (display.startsWith("-")) display.drop(1) else "-" + display
                    refresh()
                }
            }
            label == "+" || label == "−" || label == "×" || label == "÷" ->
                inputBinary(label)
            label == "=" -> inputEquals()
            label == "%" -> inputUnary { it / 100.0 }
            label == "√" -> inputUnary { if (it < 0.0) Double.NaN else sqrt(it) }
            label == "x²" -> inputUnary { it * it }
            label == "1/x" -> inputUnary { if (it == 0.0) Double.NaN else 1.0 / it }
            else -> Unit
        }
    }

    private fun onScientific(label: String) {
        when (label) {
            "sin" -> inputUnary { sin(it * PI / 180.0) }
            "cos" -> inputUnary { cos(it * PI / 180.0) }
            "tan" -> inputUnary { tan(it * PI / 180.0) }
            "log" -> inputUnary { if (it <= 0.0) Double.NaN else log10(it) }
            "ln" -> inputUnary { if (it <= 0.0) Double.NaN else ln(it) }
            "π" -> inputConstant(PI)
            "e" -> inputConstant(exp(1.0))
            "^" -> inputBinary("^")
            else -> Unit
        }
    }

    private fun inputDigit(digit: String) {
        if (error) clearAll()
        if (!entering) {
            display = digit
            entering = true
        } else if (display == "0") {
            display = digit
        } else if (display.replace("-", "").replace(".", "").length < 15) {
            display += digit
        }
        operandReady = true
        refresh()
    }

    private fun inputDecimal() {
        if (error) clearAll()
        if (!entering) {
            display = "0."
            entering = true
        } else if (!display.contains(".")) {
            display += "."
        }
        operandReady = true
        refresh()
    }

    private fun inputConstant(value: Double) {
        if (error) clearAll()
        display = format(value)
        entering = false
        operandReady = true
        refresh()
    }

    private fun inputUnary(f: (Double) -> Double) {
        if (error) return
        val result = f(currentValue())
        if (result.isNaN() || result.isInfinite()) {
            setError()
            return
        }
        display = format(result)
        entering = false
        operandReady = true
        refresh()
    }

    private fun compute(a: Double, b: Double, op: String): Double = when (op) {
        "+" -> a + b
        "−" -> a - b
        "×" -> a * b
        "÷" -> if (b == 0.0) Double.NaN else a / b
        "^" -> a.pow(b)
        else -> b
    }

    private fun inputBinary(op: String) {
        if (error) return
        val current = currentValue()
        val acc = accumulator
        val pending = pendingOp
        if (acc != null && pending != null && operandReady) {
            val result = compute(acc, current, pending)
            if (result.isNaN() || result.isInfinite()) {
                setError()
                return
            }
            accumulator = result
            display = format(result)
        } else if (acc == null) {
            accumulator = current
        }
        pendingOp = op
        entering = false
        operandReady = false
        refresh()
    }

    private fun inputEquals() {
        if (error) return
        val acc = accumulator ?: return
        val pending = pendingOp ?: return
        val result = compute(acc, currentValue(), pending)
        if (result.isNaN() || result.isInfinite()) {
            setError()
            return
        }
        display = format(result)
        accumulator = null
        pendingOp = null
        entering = false
        operandReady = true
        refresh()
    }

    /** Format without floating-point noise: 0.1 + 0.2 shows 0.3. */
    private fun format(value: Double): String {
        if (value == 0.0) return "0"
        val rounded = String.format(Locale.US, "%.12g", value)
        return try {
            BigDecimal(rounded).stripTrailingZeros().toPlainString()
        } catch (e: NumberFormatException) {
            rounded
        }
    }

    private fun refresh() {
        displayView.text = display
        memoryView.text = if (memory != 0.0) "M" else ""
        val acc = accumulator
        val pending = pendingOp
        historyView.text = if (acc != null && pending != null) {
            format(acc) + " " + pending
        } else {
            ""
        }
    }
}
