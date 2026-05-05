package com.kaizm.shortstoptime.ui.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import com.kaizm.shortstoptime.R

class TimePickerOverlay(
    private val context: Context,
    private val anchorX: Int,
    private val anchorY: Int,
    private val onTimeSelected: (seconds: Int) -> Unit,
    private val onDismiss: () -> Unit
) {
    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var selectedSeconds = 15

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

        overlayView = LayoutInflater.from(context).inflate(R.layout.overlay_time_picker, null)

        val timeText = overlayView?.findViewById<TextView>(R.id.btnTime)
        val btnMinus = overlayView?.findViewById<TextView>(R.id.btnMinus)
        val btnPlus = overlayView?.findViewById<TextView>(R.id.btnPlus)
        val btnMinus5 = overlayView?.findViewById<TextView>(R.id.btnMinus5)
        val btnMinus10 = overlayView?.findViewById<TextView>(R.id.btnMinus10)
        val btnPlus5 = overlayView?.findViewById<TextView>(R.id.btnPlus5)
        val btnPlus10 = overlayView?.findViewById<TextView>(R.id.btnPlus10)
        val btnStart = overlayView?.findViewById<TextView>(R.id.btnStart)
        val btnCancel = overlayView?.findViewById<TextView>(R.id.btnCancel)

        timeText?.text = selectedSeconds.toString()

        btnMinus?.setOnClickListener {
            if (selectedSeconds > 1) {
                selectedSeconds--
                timeText?.text = selectedSeconds.toString()
            }
        }

        btnPlus?.setOnClickListener {
            if (selectedSeconds < 3600) {
                selectedSeconds++
                timeText?.text = selectedSeconds.toString()
            }
        }

        btnMinus5?.setOnClickListener {
            if (selectedSeconds > 5) {
                selectedSeconds -= 5
            } else {
                selectedSeconds = 1
            }
            timeText?.text = selectedSeconds.toString()
        }

        btnMinus10?.setOnClickListener {
            if (selectedSeconds > 10) {
                selectedSeconds -= 10
            } else {
                selectedSeconds = 1
            }
            timeText?.text = selectedSeconds.toString()
        }

        btnPlus5?.setOnClickListener {
            if (selectedSeconds < 3595) {
                selectedSeconds += 5
            } else {
                selectedSeconds = 3600
            }
            timeText?.text = selectedSeconds.toString()
        }

        btnPlus10?.setOnClickListener {
            if (selectedSeconds < 3590) {
                selectedSeconds += 10
            } else {
                selectedSeconds = 3600
            }
            timeText?.text = selectedSeconds.toString()
        }

        btnStart?.setOnClickListener {
            dismiss()
            onTimeSelected(selectedSeconds)
        }

        btnCancel?.setOnClickListener {
            dismiss()
            onDismiss()
        }

        overlayView?.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) {
                dismiss()
                onDismiss()
                true
            } else {
                false
            }
        }

        val density = context.resources.displayMetrics.density
        val screenHeight = context.resources.displayMetrics.heightPixels

        val overlayHeight = (300 * density).toInt()
        val bubbleSize = (64 * density).toInt()
        val margin = (16 * density).toInt()
        val systemBars = (48 * density).toInt()

        val spaceBelow = screenHeight - anchorY - bubbleSize - systemBars
        val spaceAbove = anchorY - systemBars

        val hasSpaceBelow = spaceBelow >= overlayHeight + margin
        val hasSpaceAbove = spaceAbove >= overlayHeight + margin

        val finalY = when {
            hasSpaceBelow -> anchorY + bubbleSize + margin
            hasSpaceAbove -> anchorY - overlayHeight - margin
            else -> anchorY + bubbleSize + margin
        }.coerceIn(systemBars, screenHeight - overlayHeight - systemBars)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            this.y = finalY
        }

        windowManager?.addView(overlayView, params)
    }

    fun dismiss() {
        try {
            overlayView?.let { windowManager?.removeView(it) }
        } catch (e: Exception) {
        }
        overlayView = null
        windowManager = null
    }
}