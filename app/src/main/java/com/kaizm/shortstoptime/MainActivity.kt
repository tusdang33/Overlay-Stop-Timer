package com.kaizm.shortstoptime

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kaizm.shortstoptime.service.FloatingBubbleService
import com.kaizm.shortstoptime.ui.theme.ShortStopTimeTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    companion object {
        const val OVERLAY_PERMISSION_REQUEST_CODE = 1001
    }

    private val bubbleCloseReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            _bubbleCloseEvent.value = _bubbleCloseEvent.value + 1
        }
    }

    private val _bubbleCloseEvent = mutableStateOf(0)
    private val bubbleCloseEvent: Int get() = _bubbleCloseEvent.value

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(bubbleCloseReceiver, IntentFilter(FloatingBubbleService.ACTION_CLOSE), Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(bubbleCloseReceiver, IntentFilter(FloatingBubbleService.ACTION_CLOSE))
        }
        setContent {
            ShortStopTimeTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    BubbleToggleScreen(
                        onRequestPermission = { requestOverlayPermission() },
                        onToggleBubble = { enabled ->
                            if (enabled) startBubbleService() else stopBubbleService()
                        },
                        bubbleCloseEvent = bubbleCloseEvent
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(bubbleCloseReceiver)
    }

    private fun requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivityForResult(intent, OVERLAY_PERMISSION_REQUEST_CODE)
        }
    }

    private fun startBubbleService() {
        startService(Intent(this, FloatingBubbleService::class.java))
    }

    private fun stopBubbleService() {
        stopService(Intent(this, FloatingBubbleService::class.java))
    }
}

@Composable
private fun BubbleToggleScreen(
    onRequestPermission: () -> Unit,
    onToggleBubble: (Boolean) -> Unit,
    bubbleCloseEvent: Int
) {
    val context = LocalContext.current
    val hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        Settings.canDrawOverlays(context)
    } else {
        true
    }

    var isBubbleEnabled by remember { mutableStateOf(false) }
    var lastBubbleCloseEvent by remember { mutableIntStateOf(bubbleCloseEvent) }

    if (bubbleCloseEvent != lastBubbleCloseEvent) {
        lastBubbleCloseEvent = bubbleCloseEvent
        isBubbleEnabled = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "ShortStopTime",
            style = MaterialTheme.typography.headlineLarge
        )

        Text(
            text = "Floating Bubble Chat Head",
            style = MaterialTheme.typography.bodyLarge
        )

        if (!hasPermission) {
            Button(
                onClick = onRequestPermission,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Grant Overlay Permission")
            }
        }

        Switch(
            checked = isBubbleEnabled,
            onCheckedChange = { enabled ->
                if (!hasPermission) {
                    onRequestPermission()
                    return@Switch
                }
                isBubbleEnabled = enabled
                onToggleBubble(enabled)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = hasPermission
        )

        Text(
            text = when {
                !hasPermission -> "Please grant permission first"
                isBubbleEnabled -> "Bubble is ON"
                else -> "Bubble is OFF"
            },
            style = MaterialTheme.typography.bodyMedium
        )
    }
}