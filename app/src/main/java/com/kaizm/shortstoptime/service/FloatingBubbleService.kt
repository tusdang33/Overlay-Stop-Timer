package com.kaizm.shortstoptime.service

import android.animation.ObjectAnimator
import android.animation.AnimatorSet
import android.animation.AnimatorListenerAdapter
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.TextView
import com.kaizm.shortstoptime.MainActivity
import com.kaizm.shortstoptime.R
import com.kaizm.shortstoptime.ui.overlay.CountdownOverlayView
import com.kaizm.shortstoptime.ui.overlay.TimePickerOverlay
import kotlin.math.abs

class FloatingBubbleService : Service() {

    companion object {
        const val CHANNEL_ID = "FloatingBubbleChannel"
        const val NOTIFICATION_ID = 1
        const val ACTION_CLOSE = "CLOSE_BUBBLE"
        const val PREFS_NAME = "bubble_prefs"
        const val KEY_BUBBLE_X = "bubble_x"
        const val KEY_BUBBLE_Y = "bubble_y"
        private const val DISMISS_ZONE_HEIGHT = 160
        private const val DISMISS_ZONE_SIZE = 80
        private const val SHOW_ZONE_THRESHOLD = 150
        private const val MAGNETIC_RANGE = 120
    }

    private var windowManager: WindowManager? = null
    private var bubbleView: View? = null
    private var rootView: FrameLayout? = null
    private var countdownOverlay: CountdownOverlayView? = null
    private var timePickerOverlay: TimePickerOverlay? = null
    private var dismissZone: View? = null
    private lateinit var prefs: SharedPreferences

    private var bubbleX = 0
    private var bubbleY = 0
    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var isDragging = false
    private var isTimePickerShowing = false
    private var isInDismissZone = false
    private var isDismissedByDrag = false

    private val dismissZoneParams: WindowManager.LayoutParams by lazy {
        val density = resources.displayMetrics.density

        WindowManager.LayoutParams(
            (80 * density).toInt(),
            (80 * density).toInt(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = (DISMISS_ZONE_HEIGHT * density).toInt() / 2
        }
    }

    private val windowParams: WindowManager.LayoutParams by lazy {
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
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
            gravity = Gravity.TOP or Gravity.START
            x = bubbleX
            y = bubbleY
        }
    }

    private fun getDefaultPosition(): Pair<Int, Int> {
        val density = resources.displayMetrics.density
        val screenWidth = resources.displayMetrics.widthPixels
        val bubbleSize = (64 * density).toInt()

        val defaultX = screenWidth - bubbleSize - (16 * density).toInt()
        val defaultY = (40 * density).toInt()

        return Pair(defaultX, defaultY)
    }

    private fun loadPosition() {
        val defaultPos = getDefaultPosition()
        bubbleX = prefs.getInt(KEY_BUBBLE_X, defaultPos.first)
        bubbleY = prefs.getInt(KEY_BUBBLE_Y, defaultPos.second)
    }

    private fun savePosition() {
        prefs.edit()
            .putInt(KEY_BUBBLE_X, bubbleX)
            .putInt(KEY_BUBBLE_Y, bubbleY)
            .apply()
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())
        loadPosition()
        addBubbleView()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CLOSE) {
            savePosition()
            stopSelf()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        if (isDismissedByDrag) {
            prefs.edit()
                .remove(KEY_BUBBLE_X)
                .remove(KEY_BUBBLE_Y)
                .apply()
        } else {
            savePosition()
        }
        timePickerOverlay?.dismiss()
        timePickerOverlay = null
        removeBubbleView()
        removeDismissZone()
        dismissCountdownOverlay()
    }

    fun startCountdownOverlay(seconds: Int) {
        dismissCountdownOverlay()
        countdownOverlay = CountdownOverlayView(this, seconds) {
            countdownOverlay = null
        }
        countdownOverlay?.show()
    }

    fun dismissCountdownOverlay() {
        countdownOverlay?.dismiss()
        countdownOverlay = null
    }

    private fun addBubbleView() {
        if (bubbleView != null) return

        rootView = FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
        }

        bubbleView = createBubbleView()

        rootView?.addView(bubbleView)

        windowManager?.addView(rootView, windowParams)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createBubbleView(): View {
        return View(this).apply {
            val size = resources.displayMetrics.density * 64
            layoutParams = FrameLayout.LayoutParams(size.toInt(), size.toInt())

            setBackgroundResource(R.drawable.bubble_circle)

            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = windowParams.x
                        initialY = windowParams.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        isDragging = false
                        isInDismissZone = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (isTimePickerShowing) {
                            true
                        } else {
                            val dx = (event.rawX - initialTouchX).toInt()
                            val dy = (event.rawY - initialTouchY).toInt()

                            if (!isDragging && (abs(dx) > 10 || abs(dy) > 10)) {
                                isDragging = true
                            }

                            if (isDragging) {
                                var newX = initialX + dx
                                var newY = initialY + dy

                                val shouldShowZone = shouldShowDismissZone(newX, newY)
                                val (magneticX, magneticY) = calculateMagneticEffect(newX, newY, shouldShowZone)

                                newX = (newX + magneticX).toInt()
                                newY = (newY + magneticY).toInt()

                                isInDismissZone = isInsideDismissZone(newX, newY)

                                if (shouldShowZone) {
                                    showDismissZone()
                                } else {
                                    hideDismissZone()
                                }

                                windowParams.x = clampX(newX)
                                windowParams.y = clampY(newY)
                                bubbleX = windowParams.x
                                bubbleY = windowParams.y
                                windowManager?.updateViewLayout(rootView, windowParams)
                            }
                            true
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        hideDismissZone()
                        if (isTimePickerShowing) {
                            timePickerOverlay?.dismiss()
                            timePickerOverlay = null
                            isTimePickerShowing = false
                        } else if (isInDismissZone) {
                            isDismissedByDrag = true
                            sendBroadcast(Intent(ACTION_CLOSE))
                            stopSelf()
                            return@setOnTouchListener true
                        } else if (!isDragging) {
                            showTimePicker()
                            savePosition()
                        } else {
                            snapToEdge()
                            savePosition()
                        }
                        true
                    }
                    else -> false
                }
            }
        }
    }

    private fun isInsideDismissZone(bubbleX: Int, bubbleY: Int): Boolean {
        val density = resources.displayMetrics.density
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val bubbleSize = (64 * density).toInt()
        val dismissZoneSizePx = (DISMISS_ZONE_SIZE * density).toInt()

        val bubbleCenterX = bubbleX + bubbleSize / 2
        val bubbleCenterY = bubbleY + bubbleSize / 2

        val dismissZoneY = (DISMISS_ZONE_HEIGHT * density).toInt() / 2
        val dismissZoneCenterY = screenHeight - (dismissZoneY + dismissZoneSizePx / 2)
        val dismissZoneCenterX = screenWidth / 2

        val dx = abs(bubbleCenterX - dismissZoneCenterX)
        val dy = abs(bubbleCenterY - dismissZoneCenterY)

        return dx < dismissZoneSizePx / 2 && dy < dismissZoneSizePx / 2
    }

    private fun shouldShowDismissZone(bubbleX: Int, bubbleY: Int): Boolean {
        val density = resources.displayMetrics.density
        val screenHeight = resources.displayMetrics.heightPixels
        val bubbleSize = (64 * density).toInt()
        val thresholdPx = (SHOW_ZONE_THRESHOLD * density).toInt()

        val bubbleBottom = bubbleY + bubbleSize
        val distanceToBottom = screenHeight - bubbleBottom

        return distanceToBottom <= thresholdPx
    }

    private fun calculateMagneticEffect(bubbleX: Int, bubbleY: Int, zoneVisible: Boolean): Pair<Float, Float> {
        if (!zoneVisible) return Pair(0f, 0f)

        val density = resources.displayMetrics.density
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val bubbleSize = (64 * density).toInt()
        val magneticRangePx = (MAGNETIC_RANGE * density).toInt()

        val bubbleCenterX = bubbleX + bubbleSize / 2
        val bubbleCenterY = bubbleY + bubbleSize / 2

        val dismissZoneY = (DISMISS_ZONE_HEIGHT * density).toInt() / 2
        val dismissZoneCenterY = screenHeight - (dismissZoneY + (DISMISS_ZONE_SIZE * density).toInt() / 2)
        val dismissZoneCenterX = screenWidth / 2

        val dx = dismissZoneCenterX - bubbleCenterX
        val dy = dismissZoneCenterY - bubbleCenterY
        val distance = kotlin.math.sqrt((dx * dx + dy * dy).toFloat())

        if (distance > magneticRangePx || distance < 1f) {
            return Pair(0f, 0f)
        }

        val strength = (1f - distance / magneticRangePx)
        val magneticStrength = strength * strength * 2f

        return Pair(dx * magneticStrength, dy * magneticStrength)
    }

    private fun showDismissZone() {
        if (dismissZone != null) return

        dismissZone = FrameLayout(this).apply {
            val size = (DISMISS_ZONE_SIZE * resources.displayMetrics.density).toInt()
            layoutParams = FrameLayout.LayoutParams(size, size)
            alpha = 0f
            scaleX = 0.5f
            scaleY = 0.5f

            val bgView = View(context).apply {
                setBackgroundResource(R.drawable.dismiss_zone_bg)
            }
            addView(bgView)

            val xText = TextView(context).apply {
                text = "×"
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 40f
                gravity = android.view.Gravity.CENTER
            }
            addView(xText)
        }

        windowManager?.addView(dismissZone, dismissZoneParams)

        dismissZone?.animate()
            ?.alpha(1f)
            ?.scaleX(1f)
            ?.scaleY(1f)
            ?.setDuration(200)
            ?.setInterpolator(OvershootInterpolator())
            ?.start()
    }

    private fun hideDismissZone() {
        dismissZone?.animate()
            ?.alpha(0f)
            ?.scaleX(0.5f)
            ?.scaleY(0.5f)
            ?.setDuration(150)
            ?.setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    removeDismissZone()
                }
            })
            ?.start()
    }

    private fun removeDismissZone() {
        try {
            dismissZone?.let { windowManager?.removeView(it) }
        } catch (e: Exception) {
        }
        dismissZone = null
    }

    private fun clampX(x: Int): Int {
        val density = resources.displayMetrics.density
        val screenWidth = resources.displayMetrics.widthPixels
        val bubbleSize = (64 * density).toInt()
        val margin = (16 * density).toInt()

        return x.coerceIn(margin, screenWidth - bubbleSize - margin)
    }

    private fun clampY(y: Int): Int {
        val density = resources.displayMetrics.density
        val screenHeight = resources.displayMetrics.heightPixels
        val bubbleSize = (64 * density).toInt()

        return y.coerceIn(0, screenHeight - bubbleSize)
    }

    private fun showTimePicker() {
        timePickerOverlay?.dismiss()
        timePickerOverlay = TimePickerOverlay(
            context = this,
            anchorX = bubbleX,
            anchorY = bubbleY,
            onTimeSelected = { seconds ->
                isTimePickerShowing = false
                startCountdownOverlay(seconds)
            },
            onDismiss = {
                isTimePickerShowing = false
            }
        )
        isTimePickerShowing = true
        timePickerOverlay?.show()
    }

    private fun snapToEdge() {
        val density = resources.displayMetrics.density
        val screenWidth = resources.displayMetrics.widthPixels
        val bubbleSize = (64 * density).toInt()
        val centerX = screenWidth / 2

        val targetX = if (bubbleX + bubbleSize / 2 > centerX) {
            screenWidth - bubbleSize - (16 * density).toInt()
        } else {
            (16 * density).toInt()
        }

        val clampedTargetX = clampX(targetX)
        val clampedTargetY = bubbleY

        val animatorX = ObjectAnimator.ofInt(this, "bubbleXAnim", bubbleX, clampedTargetX)
        val animatorY = ObjectAnimator.ofInt(this, "bubbleYAnim", bubbleY, clampedTargetY)
        animatorX.duration = 200
        animatorY.duration = 200
        animatorX.addUpdateListener {
            bubbleX = it.animatedValue as Int
            windowParams.x = bubbleX
            windowManager?.updateViewLayout(rootView, windowParams)
        }
        animatorY.addUpdateListener {
            bubbleY = it.animatedValue as Int
            windowParams.y = bubbleY
            windowManager?.updateViewLayout(rootView, windowParams)
        }
        AnimatorSet().apply {
            playTogether(animatorX, animatorY)
            start()
        }
    }

    @Suppress("unused")
    private fun setBubbleXAnim(x: Int) {}

    @Suppress("unused")
    private fun setBubbleYAnim(y: Int) {}

    private fun removeBubbleView() {
        try {
            rootView?.let { windowManager?.removeView(it) }
        } catch (e: Exception) {
        }
        bubbleView = null
        rootView = null
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Floating Bubble",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Floating bubble overlay service"
        }
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        val closeIntent = Intent(this, FloatingBubbleService::class.java).apply {
            action = ACTION_CLOSE
        }
        val closePendingIntent = PendingIntent.getService(
            this,
            0,
            closeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openIntent = Intent(this, MainActivity::class.java)
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("ShortStopTime")
            .setContentText("Bubble is running")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(openPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Close", closePendingIntent)
            .build()
    }
}