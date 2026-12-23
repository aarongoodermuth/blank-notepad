package com.aarongoodermuth.blanknotepad

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity

/**
 * The original Blank Notepad, unchanged in behavior: blank white canvas,
 * cursor/keyboard up on launch, single Clear button top right, autosave to
 * SharedPreferences file "blank-notepad" key "note", restored on launch.
 */
class NotepadActivity : AppCompatActivity() {

    private lateinit var noteText: EditText

    private val prefs by lazy {
        getSharedPreferences("blank-notepad", Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setBackgroundColor(Color.WHITE)

        val topBar = FrameLayout(this)
        topBar.setPadding(
            Retro.dp(this, 8), Retro.dp(this, 8),
            Retro.dp(this, 8), Retro.dp(this, 8)
        )
        val clearButton = Retro.button(this, "Clear") {
            noteText.setText("")
            noteText.requestFocus()
            showKeyboard()
        }
        val clearParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        )
        clearParams.gravity = Gravity.END
        topBar.addView(clearButton, clearParams)
        content.addView(
            topBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        noteText = EditText(this)
        noteText.setBackgroundColor(Color.WHITE)
        noteText.background = null
        noteText.gravity = Gravity.TOP or Gravity.START
        noteText.inputType =
            android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
        noteText.imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        noteText.setPadding(
            Retro.dp(this, 16), Retro.dp(this, 16),
            Retro.dp(this, 16), Retro.dp(this, 16)
        )
        noteText.setTextColor(Color.BLACK)
        noteText.textSize = 20f
        content.addView(
            noteText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(Retro.window(this, "Notepad", content) { finish() })

        // Restore the saved note (if any) and put the cursor at the end.
        noteText.setText(prefs.getString("note", ""))
        noteText.setSelection(noteText.text.length)

        // Save locally as you type. No account, no cloud.
        noteText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                prefs.edit().putString("note", s?.toString().orEmpty()).apply()
            }
        })

        noteText.requestFocus()
        noteText.post { showKeyboard() }
    }

    private fun showKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(noteText, InputMethodManager.SHOW_IMPLICIT)
    }
}
