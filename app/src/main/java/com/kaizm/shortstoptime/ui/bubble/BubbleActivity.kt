package com.kaizm.shortstoptime.ui.bubble

import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kaizm.shortstoptime.ui.theme.ShortStopTimeTheme
import kotlin.math.abs
import kotlin.math.roundToInt

class BubbleActivity : ComponentActivity() {

    private var bubbleX = 100
    private var bubbleY = 300
    private var isExpanded = false

    private val windowParams: WindowManager.LayoutParams by lazy {
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = bubbleX
            y = bubbleY
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setFlags(
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        )

        setContent {
            ShortStopTimeTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (isExpanded) {
                        ExpandedBubble(
                            onCollapse = { isExpanded = false },
                            modifier = Modifier.offset { IntOffset(bubbleX, bubbleY) }
                        )
                    } else {
                        DraggableBubble(
                            onClick = { isExpanded = true },
                            onDrag = { dx, dy ->
                                bubbleX += dx.roundToInt()
                                bubbleY += dy.roundToInt()
                                updatePosition()
                            },
                            onDragEnd = { snapToEdge() },
                            modifier = Modifier.offset { IntOffset(bubbleX, bubbleY) }
                        )
                    }
                }
            }
        }
    }

    private fun updatePosition() {
        windowParams.x = bubbleX
        windowParams.y = bubbleY
        window.attributes = windowParams
    }

    private fun snapToEdge() {
        val screenWidth = resources.displayMetrics.widthPixels
        val targetX = if (bubbleX + 32 > screenWidth / 2) screenWidth - 100 else 0

        ObjectAnimator.ofInt(this, "bubbleXAnim", bubbleX, targetX).apply {
            duration = 200
            addUpdateListener { animation ->
                bubbleX = animation.animatedValue as Int
                updatePosition()
            }
            start()
        }
    }

    @Suppress("unused")
    private fun setBubbleXAnim(x: Int) {}

    override fun onDestroy() {
        super.onDestroy()
        finish()
    }
}

@Composable
private fun DraggableBubble(
    onClick: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    var totalDrag by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .size(64.dp)
            .shadow(if (isDragging) 24.dp else 16.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.tertiary
                    )
                )
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = {
                        totalDrag = 0f
                        isDragging = false
                    },
                    onDragEnd = {
                        if (!isDragging && totalDrag < 20f) {
                            onClick()
                        } else if (isDragging) {
                            onDragEnd()
                        }
                        isDragging = false
                        totalDrag = 0f
                    },
                    onDragCancel = {
                        isDragging = false
                        totalDrag = 0f
                    },
                    onVerticalDrag = { _, dragAmount ->
                        totalDrag += abs(dragAmount)
                        if (totalDrag > 20f && !isDragging) {
                            isDragging = true
                        }
                        if (isDragging) {
                            onDrag(0f, dragAmount)
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(text = "S", color = Color.White, fontSize = 24.sp)
    }
}

@Composable
private fun ExpandedBubble(
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(300.dp, 400.dp)
            .shadow(20.dp, RoundedCornerShape(28.dp))
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.25f),
                        Color.White.copy(alpha = 0.1f)
                    )
                )
            )
            .clickable(onClick = onCollapse)
            .padding(24.dp),
        contentAlignment = Alignment.TopStart
    ) {
        Text(
            text = "Sample UI\n\nTap to collapse",
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White
        )
    }
}