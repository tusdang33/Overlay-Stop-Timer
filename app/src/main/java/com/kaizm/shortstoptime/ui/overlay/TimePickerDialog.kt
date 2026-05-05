package com.kaizm.shortstoptime.ui.overlay

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.TextView
import com.kaizm.shortstoptime.R

class TimePickerDialog(
    context: Context,
    private val initialSeconds: Int,
    private val onTimeSelected: (seconds: Int) -> Unit,
    private val onDismiss: () -> Unit
) : Dialog(context) {

    private lateinit var timeInput: EditText
    private lateinit var btnMinus: TextView
    private lateinit var btnPlus: TextView
    private lateinit var btnStart: TextView
    private lateinit var btnCancel: TextView
    private var selectedSeconds = initialSeconds

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_time_picker)

        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window?.setGravity(android.view.Gravity.CENTER)

        timeInput = findViewById(R.id.btnTime)
        btnMinus = findViewById(R.id.btnMinus)
        btnPlus = findViewById(R.id.btnPlus)
        btnStart = findViewById(R.id.btnStart)
        btnCancel = findViewById(R.id.btnCancel)

        timeInput.setText(selectedSeconds.toString())
        timeInput.selectAll()

        timeInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val value = s.toString().toIntOrNull()
                if (value != null && value in 1..3600) {
                    selectedSeconds = value
                }
            }
        })

        timeInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val value = timeInput.text.toString().toIntOrNull()
                if (value == null || value < 1) {
                    timeInput.setText("1")
                    timeInput.selectAll()
                } else if (value > 3600) {
                    timeInput.setText("3600")
                    timeInput.selectAll()
                }
                true
            } else {
                false
            }
        }

        btnMinus.setOnClickListener {
            if (selectedSeconds > 1) {
                selectedSeconds--
                timeInput.setText(selectedSeconds.toString())
            }
        }

        btnPlus.setOnClickListener {
            if (selectedSeconds < 3600) {
                selectedSeconds++
                timeInput.setText(selectedSeconds.toString())
            }
        }

        btnStart.setOnClickListener {
            val value = timeInput.text.toString().toIntOrNull() ?: selectedSeconds
            selectedSeconds = value.coerceIn(1, 3600)
            dismiss()
            onTimeSelected(selectedSeconds)
        }

        btnCancel.setOnClickListener {
            dismiss()
            onDismiss()
        }

        setCanceledOnTouchOutside(true)
        setCancelable(true)
    }

    override fun dismiss() {
        try {
            super.dismiss()
        } catch (e: Exception) {
        }
    }
}