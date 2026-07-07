package com.launchoptics.osvirtualizer.vnc

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val BUTTON_LEFT = 1

/**
 * Renders a live guest framebuffer from an [RfbClient] and forwards touch as
 * pointer events, scaled from view coordinates back into guest pixel space.
 */
@Composable
fun VncView(socketPath: String, modifier: Modifier = Modifier) {
    val client = remember(socketPath) { RfbClient(socketPath) }
    val frame by client.frame.collectAsState()
    val size by client.frameSize.collectAsState()

    DisposableEffect(client) {
        onDispose { client.disconnect() }
    }

    LaunchedEffect(client) {
        withContext(Dispatchers.IO) { client.run() }
    }

    var viewSize by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(client, size) {
                val guestSize = size ?: return@pointerInput
                detectDragGestures(
                    onDragStart = { offset -> sendScaledPointer(client, offset, viewSize, guestSize, pressed = true) },
                    onDragEnd = { },
                    onDrag = { change, _ -> sendScaledPointer(client, change.position, viewSize, guestSize, pressed = true) },
                )
            }
            .pointerInput(client, size) {
                val guestSize = size ?: return@pointerInput
                detectTapGestures(
                    onTap = { offset ->
                        sendScaledPointer(client, offset, viewSize, guestSize, pressed = true)
                        sendScaledPointer(client, offset, viewSize, guestSize, pressed = false)
                    },
                )
            },
    ) {
        frame?.let { bmp: Bitmap ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Guest display",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        viewSize = Offset(coords.size.width.toFloat(), coords.size.height.toFloat())
                    },
            )
        }
    }
}

private fun sendScaledPointer(
    client: RfbClient,
    offset: Offset,
    viewSize: Offset,
    guestSize: RfbClient.FrameSize,
    pressed: Boolean,
) {
    if (viewSize.x <= 0f || viewSize.y <= 0f) return
    val scaleX = guestSize.width / viewSize.x
    val scaleY = guestSize.height / viewSize.y
    val gx = (offset.x * scaleX).roundToInt().coerceIn(0, guestSize.width - 1)
    val gy = (offset.y * scaleY).roundToInt().coerceIn(0, guestSize.height - 1)
    client.sendPointerEvent(gx, gy, if (pressed) BUTTON_LEFT else 0)
}
