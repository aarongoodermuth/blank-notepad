package com.aarongoodermuth.blanknotepad

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream

enum class PaintTool { PENCIL, ERASER, FILL, LINE, RECT, ELLIPSE }

class PaintView(context: android.content.Context) : View(context) {

    var tool: PaintTool = PaintTool.PENCIL
    var drawColor: Int = Color.BLACK
    var brushSize: Float = 10f

    private var bitmap: Bitmap? = null
    private var bitmapCanvas: Canvas? = null
    var pendingBitmap: Bitmap? = null

    private val undoStack = ArrayDeque<Bitmap>()

    private val strokePaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val previewPaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private var drawing = false
    private var startX = 0f
    private var startY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var curX = 0f
    private var curY = 0f
    private val path = Path()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        val old = bitmap
        if (old != null && old.width == w && old.height == h) return
        val fresh = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        fresh.eraseColor(Color.WHITE)
        val c = Canvas(fresh)
        when {
            old != null -> c.drawBitmap(old, 0f, 0f, null)
            pendingBitmap != null -> {
                c.drawBitmap(pendingBitmap!!, 0f, 0f, null)
                pendingBitmap = null
            }
        }
        bitmap = fresh
        bitmapCanvas = c
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bmp = bitmap
        if (bmp != null) {
            canvas.drawBitmap(bmp, 0f, 0f, null)
        } else {
            canvas.drawColor(Color.WHITE)
        }
        if (drawing && (tool == PaintTool.LINE || tool == PaintTool.RECT || tool == PaintTool.ELLIPSE)) {
            previewPaint.color = drawColor
            previewPaint.strokeWidth = brushSize
            drawShape(canvas, previewPaint, startX, startY, curX, curY)
        }
    }

    private fun drawShape(canvas: Canvas, paint: Paint, x1: Float, y1: Float, x2: Float, y2: Float) {
        when (tool) {
            PaintTool.LINE -> canvas.drawLine(x1, y1, x2, y2, paint)
            PaintTool.RECT -> canvas.drawRect(
                minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2), paint
            )
            PaintTool.ELLIPSE -> canvas.drawOval(
                RectF(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2)), paint
            )
            else -> Unit
        }
    }

    private fun pushUndo() {
        val bmp = bitmap ?: return
        undoStack.addLast(bmp.copy(Bitmap.Config.ARGB_8888, false))
        while (undoStack.size > 12) {
            undoStack.removeFirst().recycle()
        }
    }

    fun undo() {
        val bmp = bitmap ?: return
        if (undoStack.isEmpty()) return
        val snapshot = undoStack.removeLast()
        val c = bitmapCanvas ?: return
        c.drawColor(Color.WHITE)
        c.drawBitmap(snapshot, 0f, 0f, null)
        snapshot.recycle()
        invalidate()
    }

    fun clearCanvas() {
        if (bitmap == null) return
        pushUndo()
        bitmapCanvas?.drawColor(Color.WHITE)
        invalidate()
    }

    fun currentBitmap(): Bitmap? = bitmap

    private fun configureStroke() {
        strokePaint.color = if (tool == PaintTool.ERASER) Color.WHITE else drawColor
        strokePaint.strokeWidth = if (tool == PaintTool.ERASER) brushSize * 3f else brushSize
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val bmp = bitmap ?: return true
        val c = bitmapCanvas ?: return true
        val x = event.x.coerceIn(0f, (bmp.width - 1).toFloat())
        val y = event.y.coerceIn(0f, (bmp.height - 1).toFloat())
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pushUndo()
                drawing = true
                startX = x; startY = y; lastX = x; lastY = y; curX = x; curY = y
                when (tool) {
                    PaintTool.PENCIL, PaintTool.ERASER -> {
                        configureStroke()
                        path.reset()
                        path.moveTo(x, y)
                        c.drawPoint(x, y, strokePaint)
                    }
                    PaintTool.FILL -> {
                        floodFill(bmp, x.toInt(), y.toInt(), drawColor)
                        drawing = false
                    }
                    else -> Unit
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!drawing) return true
                curX = x; curY = y
                if (tool == PaintTool.PENCIL || tool == PaintTool.ERASER) {
                    configureStroke()
                    c.drawLine(lastX, lastY, x, y, strokePaint)
                    lastX = x; lastY = y
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (drawing &&
                    (tool == PaintTool.LINE || tool == PaintTool.RECT || tool == PaintTool.ELLIPSE)
                ) {
                    configureStroke()
                    drawShape(c, strokePaint, startX, startY, x, y)
                }
                drawing = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    /** Iterative flood fill (no recursion). */
    private fun floodFill(bmp: Bitmap, sx: Int, sy: Int, replacement: Int) {
        val w = bmp.width
        val h = bmp.height
        if (sx < 0 || sy < 0 || sx >= w || sy >= h) return
        val target = bmp.getPixel(sx, sy)
        if (target == replacement) return
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val visited = BooleanArray(w * h)
        val stack = ArrayDeque<Int>()
        val start = sy * w + sx
        stack.addLast(start)
        visited[start] = true
        while (stack.isNotEmpty()) {
            val idx = stack.removeLast()
            if (pixels[idx] != target) continue
            pixels[idx] = replacement
            val px = idx % w
            val py = idx / w
            if (px > 0 && !visited[idx - 1]) { visited[idx - 1] = true; stack.addLast(idx - 1) }
            if (px < w - 1 && !visited[idx + 1]) { visited[idx + 1] = true; stack.addLast(idx + 1) }
            if (py > 0 && !visited[idx - w]) { visited[idx - w] = true; stack.addLast(idx - w) }
            if (py < h - 1 && !visited[idx + w]) { visited[idx + w] = true; stack.addLast(idx + w) }
        }
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
    }
}

class PaintActivity : AppCompatActivity() {

    private lateinit var paintView: PaintView
    private val toolButtons = mutableMapOf<PaintTool, Button>()
    private val colorButtons = mutableListOf<Pair<Int, Button>>()
    private val sizeButtons = mutableListOf<Pair<Float, Button>>()

    private val palette = intArrayOf(
        Color.BLACK, Color.rgb(128, 128, 128), Color.rgb(128, 0, 0), Color.rgb(128, 128, 0),
        Color.rgb(0, 128, 0), Color.rgb(0, 128, 128), Color.rgb(0, 0, 128), Color.rgb(128, 0, 128),
        Color.rgb(128, 128, 64), Color.rgb(0, 64, 64), Color.rgb(0, 128, 255), Color.rgb(0, 64, 128),
        Color.rgb(64, 0, 255), Color.rgb(128, 64, 0), Color.WHITE, Color.rgb(192, 192, 192),
        Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN,
        Color.BLUE, Color.MAGENTA, Color.rgb(255, 255, 128), Color.rgb(128, 255, 128),
        Color.rgb(128, 255, 255), Color.rgb(128, 128, 255), Color.rgb(255, 128, 255), Color.rgb(255, 128, 64)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        paintView = PaintView(this)
        paintView.setBackgroundColor(Color.WHITE)
        // Restore autosaved drawing, if any.
        val autosave = File(filesDir, "paint_autosave.png")
        if (autosave.exists()) {
            try {
                paintView.pendingBitmap = BitmapFactory.decodeFile(autosave.absolutePath)
            } catch (e: Exception) {
                paintView.pendingBitmap = null
            }
        }

        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setBackgroundColor(Retro.gray)

        // Tool row.
        val toolRow = LinearLayout(this)
        toolRow.orientation = LinearLayout.HORIZONTAL
        val tools = listOf(
            PaintTool.PENCIL to "Pencil",
            PaintTool.ERASER to "Eraser",
            PaintTool.FILL to "Fill",
            PaintTool.LINE to "Line",
            PaintTool.RECT to "Rect",
            PaintTool.ELLIPSE to "Oval"
        )
        for ((tool, label) in tools) {
            val b = Retro.button(this, label) {
                paintView.tool = tool
                refreshSelection()
            }
            toolButtons[tool] = b
            toolRow.addView(
                b,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    Retro.dp(this, 58)
                )
            )
        }
        val undoButton = Retro.button(this, "Undo") { paintView.undo() }
        toolRow.addView(
            undoButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                Retro.dp(this, 58)
            )
        )
        val clearButton = Retro.button(this, "Clear") { paintView.clearCanvas() }
        toolRow.addView(
            clearButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                Retro.dp(this, 58)
            )
        )
        val saveButton = Retro.button(this, "Save") { savePng() }
        toolRow.addView(
            saveButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                Retro.dp(this, 58)
            )
        )
        val toolScroll = HorizontalScrollView(this)
        toolScroll.addView(toolRow)
        content.addView(
            toolScroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        // Canvas.
        val canvasFrame = LinearLayout(this)
        canvasFrame.background = SunkenDrawable(Color.WHITE)
        canvasFrame.setPadding(
            Retro.dp(this, 4), Retro.dp(this, 4),
            Retro.dp(this, 4), Retro.dp(this, 4)
        )
        canvasFrame.addView(
            paintView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        )
        content.addView(
            canvasFrame,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        // Palette + brush sizes row.
        val bottomRow = LinearLayout(this)
        bottomRow.orientation = LinearLayout.HORIZONTAL
        bottomRow.gravity = Gravity.CENTER_VERTICAL

        val paletteRow = LinearLayout(this)
        paletteRow.orientation = LinearLayout.HORIZONTAL
        for (color in palette) {
            val b = Button(this)
            b.text = ""
            b.setBackgroundColor(color)
            b.setOnClickListener {
                paintView.drawColor = color
                if (paintView.tool == PaintTool.ERASER) paintView.tool = PaintTool.PENCIL
                refreshSelection()
            }
            colorButtons.add(color to b)
            val p = LinearLayout.LayoutParams(Retro.dp(this, 52), Retro.dp(this, 52))
            p.setMargins(2, 2, 2, 2)
            paletteRow.addView(b, p)
        }
        val paletteScroll = HorizontalScrollView(this)
        paletteScroll.addView(paletteRow)
        bottomRow.addView(
            paletteScroll,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )

        val sizes = listOf(4f to "S", 10f to "M", 20f to "L", 36f to "XL")
        for ((size, label) in sizes) {
            val px = size * resources.displayMetrics.density / 2f
            val b = Retro.button(this, label) {
                paintView.brushSize = px
                refreshSelection()
            }
            sizeButtons.add(px to b)
            bottomRow.addView(
                b,
                LinearLayout.LayoutParams(Retro.dp(this, 64), Retro.dp(this, 58))
            )
        }
        content.addView(
            bottomRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        paintView.brushSize = 10f * resources.displayMetrics.density / 2f
        setContentView(Retro.window(this, "Paint", content) { finish() })
        refreshSelection()
    }

    private fun refreshSelection() {
        for ((tool, button) in toolButtons) {
            button.background = BevelDrawable(
                if (tool == paintView.tool) Color.rgb(255, 255, 192) else Retro.gray
            )
        }
        for ((color, button) in colorButtons) {
            button.text = if (color == paintView.drawColor) "✓" else ""
            button.textSize = 22f
            button.setTextColor(
                if (color == Color.WHITE || color == Color.YELLOW || color == Color.CYAN) {
                    Color.BLACK
                } else {
                    Color.WHITE
                }
            )
        }
        for ((size, button) in sizeButtons) {
            button.background = BevelDrawable(
                if (size == paintView.brushSize) Color.rgb(255, 255, 192) else Retro.gray
            )
        }
    }

    override fun onPause() {
        super.onPause()
        val bmp = paintView.currentBitmap() ?: return
        try {
            val file = File(filesDir, "paint_autosave.png")
            FileOutputStream(file).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        } catch (e: Exception) {
            // Autosave is best-effort; ignore failures.
        }
    }

    private fun savePng() {
        val bmp = paintView.currentBitmap()
        if (bmp == null) {
            Toast.makeText(this, "Nothing to save yet", Toast.LENGTH_SHORT).show()
            return
        }
        val name = "paint-" + System.currentTimeMillis() + ".png"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/RetroDesk")
                }
                val uri = contentResolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
                )
                if (uri == null) throw IllegalStateException("Could not create image")
                contentResolver.openOutputStream(uri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: throw IllegalStateException("Could not open image")
                Toast.makeText(this, "Saved to Pictures/RetroDesk", Toast.LENGTH_LONG).show()
            } else {
                val dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                    ?: filesDir
                val file = File(dir, name)
                FileOutputStream(file).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                Toast.makeText(this, "Saved to " + file.absolutePath, Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Save failed: " + e.message, Toast.LENGTH_LONG).show()
        }
    }
}
