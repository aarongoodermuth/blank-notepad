package com.aarongoodermuth.blanknotepad

import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var noteText: EditText

    private val prefs by lazy {
        getSharedPreferences("blank-notepad", Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        noteText = findViewById(R.id.note_text)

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

        findViewById<Button>(R.id.clear_button).setOnClickListener {
            noteText.setText("")
            noteText.requestFocus()
            showKeyboard()
        }

        noteText.requestFocus()
        noteText.post { showKeyboard() }
    }

    private fun showKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(noteText, InputMethodManager.SHOW_IMPLICIT)
    }
}
