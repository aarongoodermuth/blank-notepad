package com.aarongoodermuth.blanknotepad

import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

data class Card(val rank: Int, val suit: Int, var faceUp: Boolean) {
    val isRed: Boolean get() = suit == 1 || suit == 2
    fun rankLabel(): String = when (rank) {
        1 -> "A"
        11 -> "J"
        12 -> "Q"
        13 -> "K"
        else -> rank.toString()
    }
    fun suitLabel(): String = when (suit) {
        0 -> "♠"
        1 -> "♥"
        2 -> "♦"
        else -> "♣"
    }
}

enum class PileKind { STOCK, WASTE, FOUNDATION, TABLEAU }

class SolitaireView(context: Context) : View(context) {

    var moves: Int = 0
    var onStateChanged: (() -> Unit)? = null
    var onWin: (() -> Unit)? = null

    private val stock = mutableListOf<Card>()
    private val waste = mutableListOf<Card>()
    private val foundations: Array<MutableList<Card>> = Array(4) { mutableListOf() }
    private val tableau: Array<MutableList<Card>> = Array(7) { mutableListOf() }
    private val undoStack = ArrayDeque<String>()
    private var winShown = false
    private var winPhase = 0

    private data class Drag(
        val cards: List<Card>,
        val fromKind: PileKind,
        val fromIndex: Int,
        val fromCardIndex: Int,
        var x: Float,
        var y: Float,
        val offsetX: Float,
        val offsetY: Float,
        var moved: Boolean
    )

    private var drag: Drag? = null
    private var downKind: PileKind? = null
    private var downIndex: Int = -1
    private var downCardIndex: Int = -1
    private var downX = 0f
    private var downY = 0f

    private val cardPaint = Paint().apply { isAntiAlias = true }
    private val textPaint = Paint().apply { isAntiAlias = true }
    private val linePaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
    }

    init {
        newGame(recordUndo = false)
    }

    // ---- Game setup / serialization ----

    fun newGame(recordUndo: Boolean = true) {
        if (recordUndo) pushUndo()
        val deck = mutableListOf<Card>()
        for (suit in 0..3) {
            for (rank in 1..13) deck.add(Card(rank, suit, false))
        }
        deck.shuffle()
        stock.clear(); waste.clear()
        for (f in foundations) f.clear()
        for (t in tableau) t.clear()
        for (i in 0..6) {
            for (j in 0..i) {
                val card = deck.removeAt(deck.lastIndex)
                card.faceUp = (j == i)
                tableau[i].add(card)
            }
        }
        stock.addAll(deck)
        moves = 0
        winShown = false
        drag = null
        invalidate()
        onStateChanged?.invoke()
    }

    private fun encodePile(pile: List<Card>): String =
        pile.joinToString(",") { it.rank.toString() + "." + it.suit + "." + if (it.faceUp) "1" else "0" }

    fun serialize(): String {
        val parts = mutableListOf<String>()
        parts.add(encodePile(stock))
        parts.add(encodePile(waste))
        for (f in foundations) parts.add(encodePile(f))
        for (t in tableau) parts.add(encodePile(t))
        return parts.joinToString("|")
    }

    private fun decodePile(text: String): MutableList<Card> {
        val result = mutableListOf<Card>()
        if (text.isEmpty()) return result
        for (token in text.split(",")) {
            val bits = token.split(".")
            if (bits.size == 3) {
                val rank = bits[0].toIntOrNull() ?: continue
                val suit = bits[1].toIntOrNull() ?: continue
                result.add(Card(rank, suit, bits[2] == "1"))
            }
        }
        return result
    }

    fun restore(state: String, savedMoves: Int): Boolean {
        val parts = state.split("|")
        if (parts.size != 13) return false
        stock.clear(); stock.addAll(decodePile(parts[0]))
        waste.clear(); waste.addAll(decodePile(parts[1]))
        for (i in 0..3) {
            foundations[i].clear()
            foundations[i].addAll(decodePile(parts[2 + i]))
        }
        for (i in 0..6) {
            tableau[i].clear()
            tableau[i].addAll(decodePile(parts[6 + i]))
        }
        val total = stock.size + waste.size +
            foundations.sumOf { it.size } + tableau.sumOf { it.size }
        if (total != 52) {
            newGame(recordUndo = false)
            return false
        }
        moves = savedMoves
        winShown = isWon()
        undoStack.clear()
        drag = null
        invalidate()
        return true
    }

    private fun pushUndo() {
        undoStack.addLast(serialize() + "#" + moves)
        while (undoStack.size > 100) undoStack.removeFirst()
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val entry = undoStack.removeLast()
        val hash = entry.lastIndexOf('#')
        if (hash < 0) return
        val state = entry.substring(0, hash)
        val savedMoves = entry.substring(hash + 1).toIntOrNull() ?: 0
        val keepUndo = ArrayDeque(undoStack)
        if (restore(state, savedMoves)) {
            undoStack.clear()
            undoStack.addAll(keepUndo)
        }
        onStateChanged?.invoke()
    }

    fun isWon(): Boolean = foundations.sumOf { it.size } == 52

    // ---- Rules ----

    private fun canPlaceOnTableau(card: Card, pile: List<Card>): Boolean {
        if (pile.isEmpty()) return card.rank == 13
        val top = pile.last()
        return top.faceUp && top.isRed != card.isRed && card.rank == top.rank - 1
    }

    private fun canPlaceOnFoundation(card: Card, pile: List<Card>): Boolean {
        if (pile.isEmpty()) return card.rank == 1
        val top = pile.last()
        return top.suit == card.suit && card.rank == top.rank + 1
    }

    private fun isValidStack(cards: List<Card>): Boolean {
        for (i in cards.indices) {
            if (!cards[i].faceUp) return false
            if (i > 0) {
                val prev = cards[i - 1]
                val cur = cards[i]
                if (prev.isRed == cur.isRed || cur.rank != prev.rank - 1) return false
            }
        }
        return true
    }

    private fun flipExposed(pile: MutableList<Card>) {
        val top = pile.lastOrNull()
        if (top != null && !top.faceUp) top.faceUp = true
    }

    private fun afterMove() {
        moves++
        invalidate()
        onStateChanged?.invoke()
        if (isWon() && !winShown) {
            winShown = true
            winPhase = 0
            invalidate()
            onWin?.invoke()
        }
    }

    private fun tryAutoFoundation(kind: PileKind, index: Int): Boolean {
        val source: MutableList<Card> = when (kind) {
            PileKind.WASTE -> waste
            PileKind.TABLEAU -> tableau[index]
            else -> return false
        }
        val card = source.lastOrNull() ?: return false
        if (!card.faceUp) return false
        // Prefer a matching foundation; use an empty one only for an ace.
        var target: MutableList<Card>? = null
        for (f in foundations) {
            if (f.isNotEmpty() && canPlaceOnFoundation(card, f)) {
                target = f
                break
            }
        }
        if (target == null && card.rank == 1) {
            for (f in foundations) {
                if (f.isEmpty()) {
                    target = f
                    break
                }
            }
        }
        val dest = target ?: return false
        pushUndo()
        source.removeAt(source.lastIndex)
        dest.add(card)
        if (kind == PileKind.TABLEAU) flipExposed(source)
        afterMove()
        return true
    }

    private fun drawFromStock() {
        if (stock.isEmpty() && waste.isEmpty()) return
        pushUndo()
        if (stock.isEmpty()) {
            // Redeal: waste back to stock, face down. Unlimited redeals.
            while (waste.isNotEmpty()) {
                val card = waste.removeAt(waste.lastIndex)
                card.faceUp = false
                stock.add(card)
            }
        } else {
            val card = stock.removeAt(stock.lastIndex)
            card.faceUp = true
            waste.add(card)
        }
        afterMove()
    }

    // ---- Geometry ----

    private fun gap(): Float = maxOf(6f, width * 0.012f)
    private fun cardW(): Float = (width - gap() * 8f) / 7f
    private fun cardH(): Float = cardW() * 1.4f
    private fun colX(col: Int): Float = gap() + col * (cardW() + gap())
    private fun topY(): Float = gap()
    private fun tableauY(): Float = topY() + cardH() + gap() * 2f
    private fun downOffset(): Float = cardH() * 0.16f
    private fun upOffset(): Float = cardH() * 0.27f

    private fun tableauCardY(pile: List<Card>, index: Int): Float {
        var y = tableauY()
        for (i in 0 until index) {
            y += if (pile[i].faceUp) upOffset() else downOffset()
        }
        return y
    }

    private fun slotRect(col: Int, y: Float): RectF =
        RectF(colX(col), y, colX(col) + cardW(), y + cardH())

    // ---- Drawing ----

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(0, 110, 0))
        if (width == 0 || height == 0) return

        // Stock
        drawSlot(canvas, slotRect(0, topY()), "↻")
        if (stock.isNotEmpty()) drawCardBack(canvas, slotRect(0, topY()))
        // Waste
        drawSlot(canvas, slotRect(1, topY()), "")
        waste.lastOrNull()?.let { drawCardFace(canvas, slotRect(1, topY()), it) }
        // Foundations (columns 3-6)
        for (i in 0..3) {
            val rect = slotRect(3 + i, topY())
            drawSlot(canvas, rect, Card(1, i, true).suitLabel())
            foundations[i].lastOrNull()?.let { drawCardFace(canvas, rect, it) }
        }
        // Tableau
        for (i in 0..6) {
            val pile = tableau[i]
            if (pile.isEmpty()) {
                drawSlot(canvas, slotRect(i, tableauY()), "K")
            } else {
                for ((index, card) in pile.withIndex()) {
                    if (drag != null && drag!!.fromKind == PileKind.TABLEAU &&
                        drag!!.fromIndex == i && index >= drag!!.fromCardIndex
                    ) {
                        continue
                    }
                    val y = tableauCardY(pile, index)
                    val rect = RectF(colX(i), y, colX(i) + cardW(), y + cardH())
                    if (card.faceUp) drawCardFace(canvas, rect, card) else drawCardBack(canvas, rect)
                }
            }
        }
        // Dragged stack on top.
        val d = drag
        if (d != null && d.moved) {
            var y = d.y - d.offsetY
            for (card in d.cards) {
                val rect = RectF(d.x - d.offsetX, y, d.x - d.offsetX + cardW(), y + cardH())
                drawCardFace(canvas, rect, card)
                y += upOffset()
            }
        }
        if (isWon()) {
            drawWinCelebration(canvas)
        }
    }

    private fun drawWinCelebration(canvas: Canvas) {
        winPhase++
        val suits = listOf("♠", "♥", "♦", "♣")
        textPaint.textAlign = Paint.Align.CENTER
        for (i in 0 until 12) {
            val x = (width * ((i * 37 % 100) / 100f))
            val bounce = kotlin.math.abs(
                kotlin.math.sin((winPhase + i * 7) * 0.15)
            ).toFloat()
            val y = height - bounce * height * 0.45f - cardH() * 0.4f
            textPaint.color = if (i % 2 == 0) Color.WHITE else Color.YELLOW
            textPaint.textSize = cardW() * 0.55f
            canvas.drawText(suits[i % 4], x, y, textPaint)
        }
        if (winPhase < 240) postInvalidateDelayed(50L)
    }

    private fun drawSlot(canvas: Canvas, rect: RectF, ghost: String) {
        cardPaint.style = Paint.Style.FILL
        cardPaint.color = Color.rgb(0, 90, 0)
        val radius = cardW() * 0.08f
        canvas.drawRoundRect(rect, radius, radius, cardPaint)
        linePaint.color = Color.rgb(170, 220, 170)
        linePaint.strokeWidth = maxOf(2f, cardW() * 0.02f)
        canvas.drawRoundRect(rect, radius, radius, linePaint)
        if (ghost.isNotEmpty()) {
            textPaint.color = Color.rgb(170, 220, 170)
            textPaint.textSize = cardW() * 0.45f
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(
                ghost,
                rect.centerX(),
                rect.centerY() + cardW() * 0.16f,
                textPaint
            )
        }
    }

    private fun drawCardFace(canvas: Canvas, rect: RectF, card: Card) {
        val radius = cardW() * 0.08f
        cardPaint.style = Paint.Style.FILL
        cardPaint.color = Color.WHITE
        canvas.drawRoundRect(rect, radius, radius, cardPaint)
        linePaint.color = Color.rgb(90, 90, 90)
        linePaint.strokeWidth = maxOf(1.5f, cardW() * 0.015f)
        canvas.drawRoundRect(rect, radius, radius, linePaint)

        val color = if (card.isRed) Color.rgb(200, 0, 0) else Color.BLACK
        textPaint.color = color
        textPaint.isFakeBoldText = true
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = cardW() * 0.30f
        canvas.drawText(
            card.rankLabel() + card.suitLabel(),
            rect.left + cardW() * 0.07f,
            rect.top + cardW() * 0.34f,
            textPaint
        )
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = cardW() * 0.62f
        canvas.drawText(
            card.suitLabel(),
            rect.centerX(),
            rect.centerY() + cardW() * 0.28f,
            textPaint
        )
        textPaint.textAlign = Paint.Align.RIGHT
        textPaint.textSize = cardW() * 0.30f
        canvas.drawText(
            card.rankLabel() + card.suitLabel(),
            rect.right - cardW() * 0.07f,
            rect.bottom - cardW() * 0.10f,
            textPaint
        )
        textPaint.isFakeBoldText = false
    }

    private fun drawCardBack(canvas: Canvas, rect: RectF) {
        val radius = cardW() * 0.08f
        cardPaint.style = Paint.Style.FILL
        cardPaint.color = Color.WHITE
        canvas.drawRoundRect(rect, radius, radius, cardPaint)
        val inner = RectF(
            rect.left + cardW() * 0.06f,
            rect.top + cardW() * 0.06f,
            rect.right - cardW() * 0.06f,
            rect.bottom - cardW() * 0.06f
        )
        cardPaint.color = Color.rgb(20, 60, 170)
        canvas.drawRoundRect(inner, radius, radius, cardPaint)
        // Original diagonal hatch pattern, clipped to the inner rect.
        canvas.save()
        val clip = Path()
        clip.addRoundRect(inner, radius, radius, Path.Direction.CW)
        canvas.clipPath(clip)
        linePaint.color = Color.rgb(140, 180, 255)
        linePaint.strokeWidth = maxOf(1.5f, cardW() * 0.02f)
        var x = inner.left - inner.height()
        while (x < inner.right) {
            canvas.drawLine(x, inner.bottom, x + inner.height(), inner.top, linePaint)
            x += cardW() * 0.14f
        }
        canvas.restore()
        linePaint.color = Color.rgb(90, 90, 90)
        linePaint.strokeWidth = maxOf(1.5f, cardW() * 0.015f)
        canvas.drawRoundRect(rect, radius, radius, linePaint)
    }

    // ---- Touch / drag-and-drop ----

    private data class Hit(val kind: PileKind, val index: Int, val cardIndex: Int)

    private fun hitTest(x: Float, y: Float): Hit? {
        // Tableau first (topmost cards first).
        for (i in 0..6) {
            val pile = tableau[i]
            for (index in pile.indices.reversed()) {
                val cy = tableauCardY(pile, index)
                val rect = RectF(colX(i), cy, colX(i) + cardW(), cy + cardH())
                if (rect.contains(x, y)) return Hit(PileKind.TABLEAU, i, index)
            }
            if (pile.isEmpty() && slotRect(i, tableauY()).contains(x, y)) {
                return Hit(PileKind.TABLEAU, i, -1)
            }
        }
        if (slotRect(0, topY()).contains(x, y)) return Hit(PileKind.STOCK, 0, -1)
        if (slotRect(1, topY()).contains(x, y)) {
            return Hit(PileKind.WASTE, 0, waste.lastIndex)
        }
        for (i in 0..3) {
            if (slotRect(3 + i, topY()).contains(x, y)) {
                return Hit(PileKind.FOUNDATION, i, foundations[i].lastIndex)
            }
        }
        return null
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = x; downY = y
                val hit = hitTest(x, y)
                downKind = hit?.kind
                downIndex = hit?.index ?: -1
                downCardIndex = hit?.cardIndex ?: -1
                drag = null
                if (hit != null) {
                    when (hit.kind) {
                        PileKind.WASTE -> {
                            val card = waste.lastOrNull()
                            if (card != null) {
                                drag = Drag(
                                    listOf(card), PileKind.WASTE, 0, waste.lastIndex,
                                    x, y, x - colX(1), y - topY(), false
                                )
                            }
                        }
                        PileKind.FOUNDATION -> {
                            val pile = foundations[hit.index]
                            val card = pile.lastOrNull()
                            if (card != null) {
                                drag = Drag(
                                    listOf(card), PileKind.FOUNDATION, hit.index,
                                    pile.lastIndex, x, y,
                                    x - colX(3 + hit.index), y - topY(), false
                                )
                            }
                        }
                        PileKind.TABLEAU -> {
                            val pile = tableau[hit.index]
                            if (hit.cardIndex >= 0 && hit.cardIndex < pile.size) {
                                val stack = pile.subList(hit.cardIndex, pile.size).toList()
                                if (isValidStack(stack)) {
                                    drag = Drag(
                                        stack, PileKind.TABLEAU, hit.index, hit.cardIndex,
                                        x, y, x - colX(hit.index),
                                        y - tableauCardY(pile, hit.cardIndex), false
                                    )
                                }
                            }
                        }
                        PileKind.STOCK -> Unit
                    }
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val d = drag
                if (d != null) {
                    if (kotlin.math.abs(x - downX) > 12f ||
                        kotlin.math.abs(y - downY) > 12f
                    ) {
                        d.moved = true
                    }
                    d.x = x; d.y = y
                    if (d.moved) invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val d = drag
                drag = null
                if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    invalidate()
                    return true
                }
                if (d != null && d.moved) {
                    dropDrag(d, x, y)
                } else {
                    // Tap.
                    when (downKind) {
                        PileKind.STOCK -> drawFromStock()
                        PileKind.WASTE -> tryAutoFoundation(PileKind.WASTE, 0)
                        PileKind.TABLEAU -> {
                            val pile = tableau[downIndex]
                            if (downCardIndex == pile.lastIndex) {
                                tryAutoFoundation(PileKind.TABLEAU, downIndex)
                            }
                        }
                        else -> Unit
                    }
                }
                downKind = null
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun dropDrag(d: Drag, x: Float, y: Float) {
        val cardLeft = x - d.offsetX
        val cardTop = y - d.offsetY
        val centerX = cardLeft + cardW() / 2f
        val centerY = cardTop + cardH() / 2f

        // Foundation drop (single card only).
        if (d.cards.size == 1) {
            for (i in 0..3) {
                if (slotRect(3 + i, topY()).contains(centerX, centerY)) {
                    if (canPlaceOnFoundation(d.cards[0], foundations[i])) {
                        pushUndo()
                        removeFromSource(d)
                        foundations[i].add(d.cards[0])
                        afterMove()
                        return
                    }
                }
            }
        }
        // Tableau drop: nearest column whose area contains the card center.
        for (i in 0..6) {
            val pile = tableau[i]
            val pileTop = if (pile.isEmpty()) {
                tableauY()
            } else {
                tableauCardY(pile, pile.lastIndex)
            }
            val area = RectF(
                colX(i) - gap() / 2f,
                tableauY() - gap(),
                colX(i) + cardW() + gap() / 2f,
                maxOf(pileTop + cardH(), tableauY() + cardH())
            )
            if (area.contains(centerX, centerY)) {
                if (canPlaceOnTableau(d.cards[0], pile)) {
                    pushUndo()
                    removeFromSource(d)
                    pile.addAll(d.cards)
                    afterMove()
                    return
                }
            }
        }
        invalidate()
    }

    private fun removeFromSource(d: Drag) {
        when (d.fromKind) {
            PileKind.WASTE -> if (waste.isNotEmpty()) waste.removeAt(waste.lastIndex)
            PileKind.FOUNDATION -> {
                val pile = foundations[d.fromIndex]
                if (pile.isNotEmpty()) pile.removeAt(pile.lastIndex)
            }
            PileKind.TABLEAU -> {
                val pile = tableau[d.fromIndex]
                repeat(d.cards.size) {
                    if (pile.isNotEmpty()) pile.removeAt(pile.lastIndex)
                }
                flipExposed(pile)
            }
            PileKind.STOCK -> Unit
        }
    }
}

class SolitaireActivity : AppCompatActivity() {

    private lateinit var gameView: SolitaireView
    private lateinit var statusView: TextView
    private val handler = Handler(Looper.getMainLooper())
    private var baseElapsedMs: Long = 0L
    private var startedAtMs: Long = 0L
    private var winDialogShown = false

    private val timerTick = object : Runnable {
        override fun run() {
            updateStatus()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        gameView = SolitaireView(this)

        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setBackgroundColor(Retro.gray)

        val toolbar = LinearLayout(this)
        toolbar.orientation = LinearLayout.HORIZONTAL
        toolbar.gravity = Gravity.CENTER_VERTICAL
        toolbar.setPadding(
            Retro.dp(this, 8), Retro.dp(this, 6),
            Retro.dp(this, 8), Retro.dp(this, 6)
        )

        val newButton = Retro.button(this, "New Game") {
            gameView.newGame()
            baseElapsedMs = 0L
            startedAtMs = System.currentTimeMillis()
            winDialogShown = false
            updateStatus()
            saveGame()
        }
        toolbar.addView(
            newButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                Retro.dp(this, 58)
            )
        )
        val undoButton = Retro.button(this, "Undo") {
            gameView.undo()
            updateStatus()
            saveGame()
        }
        toolbar.addView(
            undoButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                Retro.dp(this, 58)
            )
        )

        statusView = TextView(this)
        statusView.textSize = 22f
        statusView.setTextColor(Retro.black)
        statusView.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        statusView.setPadding(Retro.dp(this, 12), 0, Retro.dp(this, 8), 0)
        toolbar.addView(
            statusView,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        content.addView(
            toolbar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        content.addView(
            gameView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(Retro.window(this, "Solitaire", content) { finish() })

        gameView.onStateChanged = {
            updateStatus()
            saveGame()
        }
        gameView.onWin = {
            if (!winDialogShown) {
                winDialogShown = true
                AlertDialog.Builder(this)
                    .setTitle("You win!")
                    .setMessage(
                        "Finished in " + formatTime(elapsedMs()) +
                            " with " + gameView.moves + " moves."
                    )
                    .setPositiveButton("New Game") { _, _ ->
                        gameView.newGame()
                        baseElapsedMs = 0L
                        startedAtMs = System.currentTimeMillis()
                        winDialogShown = false
                        updateStatus()
                        saveGame()
                    }
                    .setNegativeButton("Keep Looking", null)
                    .show()
            }
        }

        // Restore a game in progress, if one was saved.
        val prefs = getSharedPreferences("solitaire", Context.MODE_PRIVATE)
        val savedState = prefs.getString("state", null)
        val savedMoves = prefs.getInt("moves", 0)
        baseElapsedMs = prefs.getLong("elapsed", 0L)
        if (savedState != null) {
            gameView.restore(savedState, savedMoves)
        }
        startedAtMs = System.currentTimeMillis()
        updateStatus()
    }

    private fun elapsedMs(): Long =
        baseElapsedMs + (System.currentTimeMillis() - startedAtMs)

    private fun formatTime(ms: Long): String {
        val totalSeconds = ms / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return minutes.toString() + ":" + seconds.toString().padStart(2, '0')
    }

    private fun updateStatus() {
        statusView.text = "Moves: " + gameView.moves + "   Time: " + formatTime(elapsedMs())
    }

    private fun saveGame() {
        val prefs = getSharedPreferences("solitaire", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("state", gameView.serialize())
            .putInt("moves", gameView.moves)
            .putLong("elapsed", elapsedMs())
            .apply()
    }

    override fun onResume() {
        super.onResume()
        startedAtMs = System.currentTimeMillis()
        handler.removeCallbacks(timerTick)
        handler.post(timerTick)
    }

    override fun onPause() {
        handler.removeCallbacks(timerTick)
        baseElapsedMs = elapsedMs()
        startedAtMs = System.currentTimeMillis()
        saveGame()
        super.onPause()
    }
}
