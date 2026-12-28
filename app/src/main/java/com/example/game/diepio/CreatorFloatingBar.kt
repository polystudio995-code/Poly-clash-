package com.example.game.diepio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FredokaFont
import kotlin.math.roundToInt

/**
 * Purely visual aspect-ratio framing guide (letterbox/pillarbox matte + neon brackets).
 * Never consumes touch events so gameplay stays fully responsive.
 */
@Composable
fun CreatorAspectGuideOverlay(
    aspectRatio: StreamAspectRatio,
    isLive: Boolean,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val screenRatio = size.width / size.height.coerceAtLeast(1f)
        val target = aspectRatio.ratio
        if (kotlin.math.abs(screenRatio - target) < 0.03f) {
            return@Canvas
        }
        val frameW: Float
        val frameH: Float
        if (screenRatio > target) {
            frameH = size.height
            frameW = frameH * target
        } else {
            frameW = size.width
            frameH = frameW / target
        }
        val left = (size.width - frameW) * 0.5f
        val top = (size.height - frameH) * 0.5f
        val right = left + frameW
        val bottom = top + frameH
        val matte = Color(0x66060B18)
        val borderColor = if (isLive) Color(0xCCFF4D4D) else Color(0xAA00E5FF)

        if (left > 0.5f) {
            drawRect(matte, Offset.Zero, Size(left, size.height))
            drawRect(matte, Offset(right, 0f), Size(size.width - right, size.height))
        }
        if (top > 0.5f) {
            drawRect(matte, Offset(left, 0f), Size(frameW, top))
            drawRect(matte, Offset(left, bottom), Size(frameW, size.height - bottom))
        }

        // Crisp border & corner brackets
        val stroke = 2.dp.toPx()
        val bracket = 22.dp.toPx().coerceAtMost(frameW * 0.25f).coerceAtMost(frameH * 0.25f)
        drawRect(
            color = borderColor.copy(alpha = 0.35f),
            topLeft = Offset(left, top),
            size = Size(frameW, frameH),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
        )
        // Top-left
        drawLine(borderColor, Offset(left, top), Offset(left + bracket, top), stroke)
        drawLine(borderColor, Offset(left, top), Offset(left, top + bracket), stroke)
        // Top-right
        drawLine(borderColor, Offset(right, top), Offset(right - bracket, top), stroke)
        drawLine(borderColor, Offset(right, top), Offset(right, top + bracket), stroke)
        // Bottom-left
        drawLine(borderColor, Offset(left, bottom), Offset(left + bracket, bottom), stroke)
        drawLine(borderColor, Offset(left, bottom), Offset(left, bottom - bracket), stroke)
        // Bottom-right
        drawLine(borderColor, Offset(right, bottom), Offset(right - bracket, bottom), stroke)
        drawLine(borderColor, Offset(right, bottom), Offset(right, bottom - bracket), stroke)
    }
}

/**
 * Clean, draggable floating Creator Mode control bar during gameplay with:
 * Start/Stop Stream, Pause/Resume, Save Clip, Aspect Ratio Switch, Mic Mute, Studio & Collapse.
 */
@Composable
fun CreatorFloatingControlBar(
    config: CreatorStreamConfig,
    sessionState: CreatorStreamSessionState,
    isGamePaused: Boolean,
    onToggleStream: () -> Unit,
    onTogglePause: () -> Unit,
    onSaveClip: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onToggleMicMute: () -> Unit,
    onOpenStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(true) }
    var offsetX by remember { mutableFloatStateOf(-1f) }
    var offsetY by remember { mutableFloatStateOf(-1f) }
    var barWidthPx by remember { mutableFloatStateOf(0f) }
    var barHeightPx by remember { mutableFloatStateOf(0f) }

    val pulse = rememberInfiniteTransition(label = "live_dot_pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "live_dot_alpha"
    )
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }
        val marginPx = with(density) { 8.dp.toPx() }

        val defaultX = ((maxW - barWidthPx) * 0.5f).coerceAtLeast(marginPx)
        val defaultY = with(density) { 58.dp.toPx() }.coerceIn(marginPx, (maxH - barHeightPx - marginPx).coerceAtLeast(marginPx))

        val curX = (if (offsetX < 0f) defaultX else offsetX)
            .coerceIn(marginPx, (maxW - barWidthPx - marginPx).coerceAtLeast(marginPx))
        val curY = (if (offsetY < 0f) defaultY else offsetY)
            .coerceIn(marginPx, (maxH - barHeightPx - marginPx).coerceAtLeast(marginPx))

        val accentBorder = when {
            sessionState.isLive && !sessionState.isPaused -> Color(0xFFFF4D4D)
            sessionState.isPaused -> Color(0xFFFFD54F)
            else -> Color(0xFF00E5FF)
        }

        Surface(
            color = Color(0xE80C152B),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.5.dp, accentBorder),
            shadowElevation = 10.dp,
            modifier = Modifier
                .offset { IntOffset(curX.roundToInt(), curY.roundToInt()) }
                .onSizeChanged {
                    barWidthPx = it.width.toFloat()
                    barHeightPx = it.height.toFloat()
                }
                .pointerInput(maxW, maxH, barWidthPx, barHeightPx) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val startX = if (offsetX < 0f) defaultX else offsetX
                        val startY = if (offsetY < 0f) defaultY else offsetY
                        offsetX = (startX + dragAmount.x).coerceIn(
                            marginPx,
                            (maxW - barWidthPx - marginPx).coerceAtLeast(marginPx)
                        )
                        offsetY = (startY + dragAmount.y).coerceIn(
                            marginPx,
                            (maxH - barHeightPx - marginPx).coerceAtLeast(marginPx)
                        )
                    }
                }
                .testTag("creator_floating_bar")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                // Drag Handle + Live Status Pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(start = 6.dp, end = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DragIndicator,
                        contentDescription = "Drag creator bar",
                        tint = Color(0xFF7CE8FF),
                        modifier = Modifier.size(18.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .alpha(if (sessionState.isLive && !sessionState.isPaused) dotAlpha else 1f)
                            .background(
                                when {
                                    sessionState.isLive && !sessionState.isPaused -> Color(0xFFFF3D3D)
                                    sessionState.isPaused -> Color(0xFFFFD54F)
                                    else -> Color(0xFF43FF91)
                                }
                            )
                    )
                    Text(
                        text = when {
                            sessionState.isLive && sessionState.isPaused -> "PAUSED"
                            sessionState.isLive -> "LIVE ${sessionState.formattedElapsed}"
                            else -> "READY"
                        },
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                AnimatedVisibility(visible = expanded) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        // Start / Stop Stream
                        IconButton(
                            onClick = onToggleStream,
                            modifier = Modifier.testTag("floating_stream_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (sessionState.isLive) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                                contentDescription = if (sessionState.isLive) "Stop stream" else "Start stream",
                                tint = if (sessionState.isLive) Color(0xFFFF5252) else Color(0xFF43FF91),
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        // Pause / Resume Stream (also pauses game)
                        IconButton(
                            onClick = onTogglePause,
                            modifier = Modifier.testTag("floating_pause_button")
                        ) {
                            Icon(
                                imageVector = if (sessionState.isPaused || isGamePaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                contentDescription = if (sessionState.isPaused || isGamePaused) "Resume" else "Pause",
                                tint = if (sessionState.isPaused || isGamePaused) Color(0xFFFFD54F) else Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        // Save Highlight Clip
                        IconButton(
                            onClick = onSaveClip,
                            modifier = Modifier.testTag("floating_save_clip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MovieCreation,
                                contentDescription = "Save highlight clip",
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Aspect Ratio Switch (cycles 16:9 -> 9:16 -> 1:1 -> 4:3)
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable(onClick = onCycleAspectRatio)
                                .padding(horizontal = 6.dp)
                                .testTag("floating_aspect_switch_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = Color(0xFF142544),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFF00E5FF))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AspectRatio,
                                        contentDescription = "Switch aspect ratio",
                                        tint = Color(0xFF00E5FF),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = config.aspectRatio.label,
                                        fontFamily = FredokaFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Mic Mute Toggle (shows active glow when speaking)
                        IconButton(
                            onClick = onToggleMicMute,
                            modifier = Modifier.testTag("floating_mic_mute_button")
                        ) {
                            Icon(
                                imageVector = if (config.micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                contentDescription = if (config.micMuted) "Unmute microphone" else "Mute microphone",
                                tint = when {
                                    config.micMuted -> Color(0xFFFF5252)
                                    sessionState.micRmsNormalized > 0.25f -> Color(0xFF43FF91)
                                    else -> Color.White
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Open Full Go Live Studio
                        IconButton(
                            onClick = onOpenStudio,
                            modifier = Modifier.testTag("floating_studio_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = "Open Go Live Studio settings",
                                tint = Color(0xFFFFD54F),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // Collapse / Expand Bar
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("floating_collapse_button")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight,
                        contentDescription = if (expanded) "Collapse creator bar" else "Expand creator bar",
                        tint = Color(0xFFB5C7E0),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
