package com.kaizm.shortstoptime.ui.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import com.kaizm.shortstoptime.R

class CountdownOverlayView(
    private val context: Context,
    private val initialSeconds: Int,
    private val onDismiss: () -> Unit
) {
    companion object {
        private const val MARGIN_DP = 24
    }

    private val windowManager: WindowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var rootView: FrameLayout? = null
    private var timer: CountDownTimer? = null

    private val windowParams: WindowManager.LayoutParams by lazy {
        val density = context.resources.displayMetrics.density
        val size = (120 * density).toInt()

        WindowManager.LayoutParams(
            size,
            size,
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
            gravity = Gravity.TOP or Gravity.END
            x = (MARGIN_DP * density).toInt()
            y = (MARGIN_DP * density).toInt()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (rootView != null) return

        val density = context.resources.displayMetrics.density
        val size = (120 * density).toInt()

        rootView = FrameLayout(context).apply {
            setBackgroundResource(R.drawable.countdown_background)
            elevation = 8f
            layoutParams = FrameLayout.LayoutParams(size, size)
        }

        val container = createContentView(initialSeconds, initialSeconds)
        rootView?.addView(container)

        windowManager.addView(rootView, windowParams)
        timer?.start()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createContentView(secs: Int, total: Int): FrameLayout {
        val density = context.resources.displayMetrics.density
        val size = (120 * density).toInt()

        val container = FrameLayout(context)
        container.layoutParams = FrameLayout.LayoutParams(size, size)

        val progressView = CircularProgressView(context, total)
        container.addView(progressView)

        val textView = TextView(context)
        textView.text = secs.toString()
        textView.textSize = 32f
        textView.setTextColor(0xFFFFFFFF.toInt())
        textView.gravity = android.view.Gravity.CENTER
        container.addView(textView)

        val dismissBtn = TextView(context)
        dismissBtn.text = "×"
        dismissBtn.textSize = 22f
        dismissBtn.setTextColor(0xFF888888.toInt())
        textView.setTypeface(null, Typeface.BOLD)
        dismissBtn.gravity = android.view.Gravity.CENTER
        val btnSize = (32 * density).toInt()
        val btnParams = FrameLayout.LayoutParams(btnSize, btnSize)
        btnParams.gravity = Gravity.TOP or Gravity.END
        btnParams.topMargin = (8 * density).toInt()
        btnParams.rightMargin = (8 * density).toInt()
        dismissBtn.layoutParams = btnParams

        dismissBtn.setOnClickListener {
            dismiss()
        }
        container.addView(dismissBtn)
        progressView.showOnce()
        timer = object : CountDownTimer((secs * 1000).toLong(), 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val remaining = (millisUntilFinished / 1000).toInt() + 1
                textView.text = remaining.toString()
                progressView.setRemainingSeconds(remaining)

                if (remaining <= 8) {
                    progressView.showOnce()
                    Handler(Looper.getMainLooper()).postDelayed({
                        progressView.hide()
                    }, 700)
                }
            }

            override fun onFinish() {
                dismiss()
            }
        }

        return container
    }

    fun dismiss() {
        timer?.cancel()
        timer = null

        try {
            rootView?.let { windowManager.removeView(it) }
        } catch (e: Exception) {
        }
        rootView = null
        onDismiss()
    }

    private inner class CircularProgressView(
        ctx: Context,
        private val totalSecs: Int
    ) : View(ctx) {
        private var remainingSecs: Int = totalSecs
        private var showProgress: Boolean = false
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = 0x33FFFFFF.toInt()
        }
        private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = 0xFFFF4444.toInt()
            strokeCap = Paint.Cap.ROUND
        }
        private val rect = RectF()

        fun setRemainingSeconds(seconds: Int) {
            remainingSecs = seconds
            invalidate()
        }

        fun showOnce() {
            showProgress = true
            invalidate()
        }

        fun hide() {
            showProgress = false
            invalidate()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            val padding = 8f
            rect.set(padding, padding, w - padding, h - padding)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val radius = (minOf(width, height) / 2f) - 8f
            canvas.drawCircle(cx, cy, radius, bgPaint)
            if (showProgress) {
                val progress = remainingSecs.toFloat() / totalSecs.toFloat()
                val sweep = progress * 360f
                canvas.drawArc(rect, -90f, sweep, false, progressPaint)
            }
        }
    }
}