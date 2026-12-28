package com.example.game.ai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.core.content.ContextCompat
import com.example.game.multiplayer.GoogleSignInButton
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont
import com.google.firebase.auth.FirebaseUser

private val GUIDE_QUICK_PROMPTS = listOf(
    "Best Lv 45 tank?",
    "Mobile & TV controls",
    "Best store plan?",
    "How to change settings"
)

/**
 * Ultra-compact draggable floating AI Guide orb (44.dp visual circle inside a 48.dp touch target)
 * so it never blocks the tank, minimap, or joysticks. Clamps cleanly inside screen bounds in both
 * portrait & landscape and persists its last dragged position across sessions.
 */
@Composable
fun GameGuideFloatingPill(
    isSignedIn: Boolean,
    voiceState: GuideVoiceState,
    initialPosFrac: Pair<Float, Float>? = null,
    onSavePosition: (Float, Float) -> Unit = { _, _ -> },
    onToggleLiveMode: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onExpand: () -> Unit,
    onPermissionDenied: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var xFrac by remember { mutableFloatStateOf((initialPosFrac?.first ?: 1f).coerceIn(0f, 1f)) }
    var yFrac by remember { mutableFloatStateOf((initialPosFrac?.second ?: 0.84f).coerceIn(0f, 1f)) }

    LaunchedEffect(initialPosFrac) {
        if (!isDragging && initialPosFrac != null) {
            xFrac = initialPosFrac.first.coerceIn(0f, 1f)
            yFrac = initialPosFrac.second.coerceIn(0f, 1f)
        }
    }

    val borderColor by animateColorAsState(
        targetValue = when {
            voiceState.error != null || voiceState.ttsError -> Color(0xFFFF6B6B)
            voiceState.isSpeaking -> Color(0xFF43FF91)
            voiceState.isThinking -> Color(0xFFFFD54F)
            voiceState.isListening -> Color(0xFFFF5252)
            voiceState.liveMode -> Color(0xFFFFAB40)
            !voiceState.autoSpeakEnabled -> Color(0xFF64748B)
            isSignedIn -> Color(0xFF00E5FF)
            else -> Color(0xFF94A3B8)
        },
        label = "guide_orb_border"
    )

    val orbDescription = when {
        voiceState.error != null || voiceState.ttsError -> "AI Guide error — tap to open chat"
        voiceState.isSpeaking -> "AI Guide speaking — tap to open"
        voiceState.isThinking -> "AI Guide thinking — tap to open"
        voiceState.isListening -> "AI Guide listening live — tap to open"
        !voiceState.autoSpeakEnabled -> "AI Guide muted — tap to open"
        else -> "Open AI Guide"
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        val orbSizeDp = 48.dp
        val maxX = with(density) { (maxWidth - orbSizeDp).toPx().coerceAtLeast(0f) }
        val maxY = with(density) { (maxHeight - orbSizeDp).toPx().coerceAtLeast(0f) }
        val clampedX = (xFrac * maxX).coerceIn(0f, maxX)
        val clampedY = (yFrac * maxY).coerceIn(0f, maxY)

        Box(
            modifier = Modifier
                .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
                .size(orbSizeDp)
                .pointerInput(maxX, maxY) {
                    detectDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = {
                            isDragging = false
                            onSavePosition(xFrac, yFrac)
                        },
                        onDragCancel = {
                            isDragging = false
                            onSavePosition(xFrac, yFrac)
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        if (maxX > 0f) {
                            val nextX = (xFrac * maxX + dragAmount.x).coerceIn(0f, maxX)
                            xFrac = nextX / maxX
                        }
                        if (maxY > 0f) {
                            val nextY = (yFrac * maxY + dragAmount.y).coerceIn(0f, maxY)
                            yFrac = nextY / maxY
                        }
                    }
                }
                .clip(CircleShape)
                .clickable(onClickLabel = orbDescription) { onExpand() }
                .testTag("ai_guide_button"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = Color(0xEB0B142A),
                shape = CircleShape,
                border = BorderStroke(1.8.dp, borderColor),
                shadowElevation = 10.dp,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    GuideStatusOrb(voiceState = voiceState, idleColor = borderColor)
                    if (voiceState.error != null || voiceState.ttsError) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(5.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF5252))
                                .border(1.dp, Color(0xFF0B142A), CircleShape)
                        )
                    } else if (!voiceState.autoSpeakEnabled && !voiceState.liveMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(5.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF64748B))
                                .border(1.dp, Color(0xFF0B142A), CircleShape)
                        )
                    } else if (voiceState.liveMode && !voiceState.isListening && !voiceState.isSpeaking) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(5.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFFD54F))
                                .border(1.dp, Color(0xFF0B142A), CircleShape)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideStatusOrb(
    voiceState: GuideVoiceState,
    idleColor: Color
) {
    when {
        voiceState.isSpeaking -> {
            val anim = rememberInfiniteTransition(label = "ai_wave")
            val b1 by anim.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
                label = "w1"
            )
            val b2 by anim.animateFloat(
                initialValue = 1f,
                targetValue = 0.3f,
                animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
                label = "w2"
            )
            val b3 by anim.animateFloat(
                initialValue = 0.45f,
                targetValue = 0.95f,
                animationSpec = infiniteRepeatable(tween(300, easing = LinearEasing), RepeatMode.Reverse),
                label = "w3"
            )
            Row(
                modifier = Modifier.size(22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally)
            ) {
                Box(Modifier.width(3.dp).height((14 * b1).dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF43FF91)))
                Box(Modifier.width(3.dp).height((14 * b2).dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF43FF91)))
                Box(Modifier.width(3.dp).height((14 * b3).dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF43FF91)))
            }
        }
        voiceState.isListening -> {
            val anim = rememberInfiniteTransition(label = "ai_pulse")
            val scale by anim.animateFloat(
                initialValue = 0.85f,
                targetValue = 1.45f,
                animationSpec = infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Restart),
                label = "ring_scale"
            )
            val ringAlpha by anim.animateFloat(
                initialValue = 0.85f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Restart),
                label = "ring_alpha"
            )
            Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = ringAlpha
                        }
                        .border(2.dp, Color(0xFFFF5252), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF5252))
                )
            }
        }
        else -> {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF14284A)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.SmartToy,
                    contentDescription = null,
                    tint = idleColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * Non-blocking slide-in side drawer for reading chat history, switching EN / Tamil / Auto,
 * or toggling Live Voice Mode. Minimizing NEVER pauses the game or ends Live Voice Mode.
 */
@Composable
fun GameGuideOverlayDialog(
    currentUser: FirebaseUser?,
    messages: List<GuideChatMessage>,
    uiState: GuideAiUiState,
    remainingQuota: Int,
    voiceState: GuideVoiceState,
    onSendMessage: (String) -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onSelectLanguage: (GuideLanguage) -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onStopSpeaking: () -> Unit,
    onClearChat: () -> Unit,
    onDismissError: () -> Unit,
    onDismissVoiceError: () -> Unit,
    onPermissionDenied: () -> Unit,
    onRunVoiceTest: () -> Unit = {},
    onRefreshDiagnostics: () -> Unit = {},
    focusInputSignal: Int = 0,
    onSignOut: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    BackHandler { onDismiss() }
    var draft by remember { mutableStateOf("") }
    var authError by remember { mutableStateOf<String?>(null) }
    var permanentlyDenied by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val inputFocusRequester = remember { FocusRequester() }

    LaunchedEffect(focusInputSignal, currentUser?.uid) {
        if (focusInputSignal > 0 && currentUser != null) {
            runCatching { inputFocusRequester.requestFocus() }
        }
    }

    val openAppSettings = {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
        Unit
    }

    LaunchedEffect(Unit) {
        onRefreshDiagnostics()
    }

    val voicePopupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val text = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isNotEmpty() && uiState !is GuideAiUiState.Streaming) {
                onSendMessage(text)
            }
        }
    }

    val launchVoicePopup = {
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceState.language.resolveSpeechTag())
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your Poly Clash question…")
            }
            voicePopupLauncher.launch(intent)
        }.onFailure {
            onPermissionDenied()
        }
        Unit
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permanentlyDenied = false
            onRefreshDiagnostics()
            onStartListening()
        } else {
            onPermissionDenied()
            val activity = context as? Activity
            permanentlyDenied = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
        }
    }

    val isNearBottom by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            layout.totalItemsCount <= 1 || lastVisible >= layout.totalItemsCount - 2
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }
    LaunchedEffect(messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty() && isNearBottom) {
            listState.scrollToItem(messages.lastIndex)
        }
    }

    // Non-blocking overlay: outside taps fall straight through to the game canvas & joysticks!
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth >= 560.dp && maxWidth > maxHeight
        val targetHeight = (maxHeight * if (isLandscape) 0.90f else 0.86f)
            .coerceIn(minOf(260.dp, maxHeight), maxHeight)
        var langMenuOpen by remember { mutableStateOf(false) }

        val onToggleLiveClick = {
            if (voiceState.liveMode) {
                onStopListening()
            } else {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) onStartListening()
                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        val onAllowMicClick = {
            if (permanentlyDenied) openAppSettings()
            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }

        val renderHeader: @Composable (Boolean) -> Unit = { stacked ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        GuideStatusOrb(voiceState = voiceState, idleColor = Color(0xFF00E5FF))
                        Column {
                            Text(
                                text = "POLY CLASH • AI GUIDE",
                                fontFamily = TitanOneFont,
                                fontSize = if (stacked) 13.sp else 14.sp,
                                color = Color(0xFF00E5FF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (currentUser != null) {
                                    "Quota $remainingQuota/${GameGuideMetadata.MAX_SESSION_MESSAGES} • Play while talking"
                                } else {
                                    "Sign in for AI Chat & Live Voice"
                                },
                                fontFamily = FredokaFont,
                                fontSize = 10.sp,
                                color = Color(0xFF9FB2CC),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!stacked && currentUser != null) {
                        IconButton(
                            onClick = onToggleAutoSpeak,
                            modifier = Modifier.testTag("ai_guide_tts_toggle")
                        ) {
                            Icon(
                                imageVector = if (voiceState.autoSpeakEnabled) {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                },
                                contentDescription = if (voiceState.autoSpeakEnabled) "Mute AI voice" else "Enable AI voice",
                                tint = if (voiceState.autoSpeakEnabled) Color(0xFF43FF91) else Color(0xFF64748B),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = onClearChat,
                            modifier = Modifier.testTag("ai_guide_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Clear AI chat",
                                tint = Color(0xFF9FB2CC),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("ai_guide_signout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign out safely",
                                tint = Color(0xFFFFB74D),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("ai_guide_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Minimize,
                            contentDescription = "Minimize to floating pill",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                if (stacked && currentUser != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        IconButton(
                            onClick = onToggleAutoSpeak,
                            modifier = Modifier.testTag("ai_guide_tts_toggle")
                        ) {
                            Icon(
                                imageVector = if (voiceState.autoSpeakEnabled) {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                },
                                contentDescription = if (voiceState.autoSpeakEnabled) "Mute AI voice" else "Enable AI voice",
                                tint = if (voiceState.autoSpeakEnabled) Color(0xFF43FF91) else Color(0xFF64748B),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = onClearChat,
                            modifier = Modifier.testTag("ai_guide_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Clear AI chat",
                                tint = Color(0xFF9FB2CC),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("ai_guide_signout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign out safely",
                                tint = Color(0xFFFFB74D),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }

        val renderControls: @Composable (Boolean) -> Unit = { stacked ->
            val micReady = voiceState.micPermissionGranted
            val engineReady = voiceState.recognitionAvailable

            if (stacked) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onToggleLiveClick,
                        color = if (voiceState.liveMode) Color(0xFFC62828) else Color(0xFF132C4A),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.4.dp,
                            if (voiceState.liveMode) Color(0xFFFF8A80) else Color(0xFF00E5FF)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ai_guide_live_toggle")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (voiceState.liveMode) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (voiceState.liveMode) "Stop Live" else "Live Voice",
                                fontFamily = FredokaFont,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box {
                        Surface(
                            onClick = { langMenuOpen = true },
                            color = Color(0xFF13223E),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.2.dp, Color(0xFF00E5FF)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_lang_dropdown_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Language,
                                    contentDescription = "Select language",
                                    tint = Color(0xFF00E5FF),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = voiceState.language.label,
                                    fontFamily = FredokaFont,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFE0FAFF),
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Filled.ArrowDropDown,
                                    contentDescription = null,
                                    tint = Color(0xFF93C5FD),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = langMenuOpen,
                            onDismissRequest = { langMenuOpen = false },
                            modifier = Modifier.background(Color(0xFF0E1B36))
                        ) {
                            GuideLanguage.entries.forEach { lang ->
                                val selected = voiceState.language == lang
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = lang.displayLabel,
                                            fontFamily = FredokaFont,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) Color(0xFF00E5FF) else Color.White
                                        )
                                    },
                                    onClick = {
                                        langMenuOpen = false
                                        onSelectLanguage(lang)
                                    },
                                    modifier = Modifier.testTag("ai_lang_item_${lang.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // Quick language chips row in left panel
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GuideLanguage.entries.forEach { lang ->
                        val selected = voiceState.language == lang
                        Surface(
                            onClick = { onSelectLanguage(lang) },
                            color = if (selected) Color(0xFF00E5FF) else Color(0xFF13223E),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) Color(0xFFE0FAFF) else Color(0xFF2E4873)
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_lang_${lang.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lang.label,
                                    fontFamily = FredokaFont,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color(0xFF071120) else Color(0xFFCBD5E1),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            } else {
                // Portrait compact single horizontal row for Live Voice + Language dropdown + chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onToggleLiveClick,
                        color = if (voiceState.liveMode) Color(0xFFC62828) else Color(0xFF132C4A),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.4.dp,
                            if (voiceState.liveMode) Color(0xFFFF8A80) else Color(0xFF00E5FF)
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ai_guide_live_toggle")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (voiceState.liveMode) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (voiceState.liveMode) "Stop Live" else "Live Voice",
                                fontFamily = FredokaFont,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }

                    Box {
                        Surface(
                            onClick = { langMenuOpen = true },
                            color = Color(0xFF13223E),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.2.dp, Color(0xFF00E5FF)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_lang_dropdown_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Language,
                                    contentDescription = "Select language",
                                    tint = Color(0xFF00E5FF),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = voiceState.language.label,
                                    fontFamily = FredokaFont,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFE0FAFF),
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Filled.ArrowDropDown,
                                    contentDescription = null,
                                    tint = Color(0xFF93C5FD),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = langMenuOpen,
                            onDismissRequest = { langMenuOpen = false },
                            modifier = Modifier.background(Color(0xFF0E1B36))
                        ) {
                            GuideLanguage.entries.forEach { lang ->
                                val selected = voiceState.language == lang
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = lang.displayLabel,
                                            fontFamily = FredokaFont,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) Color(0xFF00E5FF) else Color.White
                                        )
                                    },
                                    onClick = {
                                        langMenuOpen = false
                                        onSelectLanguage(lang)
                                    },
                                    modifier = Modifier.testTag("ai_lang_item_${lang.name.lowercase()}")
                                )
                            }
                        }
                    }

                    GuideLanguage.entries.forEach { lang ->
                        val selected = voiceState.language == lang
                        Surface(
                            onClick = { onSelectLanguage(lang) },
                            color = if (selected) Color(0xFF00E5FF) else Color(0xFF13223E),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) Color(0xFFE0FAFF) else Color(0xFF2E4873)
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_lang_${lang.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lang.label,
                                    fontFamily = FredokaFont,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color(0xFF071120) else Color(0xFFCBD5E1),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Live status + audio meter strip
            val statusLine = when {
                voiceState.isSpeaking -> "Speaking reply… mic paused to avoid echo."
                voiceState.isThinking -> "Thinking… streaming reply fast."
                voiceState.partialTranscript.isNotBlank() -> "Hearing: \"${voiceState.partialTranscript}\""
                voiceState.isListening -> "Listening hands-free (${voiceState.effectiveLangTag})…"
                voiceState.liveMode -> "Live mode active • Streaming fast replies…"
                voiceState.diagnosticNote.isNotBlank() -> voiceState.diagnosticNote
                else -> "Minimize anytime to keep playing while talking."
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF11203D))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = statusLine,
                    fontFamily = FredokaFont,
                    fontSize = 10.5.sp,
                    color = when {
                        voiceState.isSpeaking -> Color(0xFF69F0AE)
                        voiceState.isThinking -> Color(0xFFFFD54F)
                        voiceState.partialTranscript.isNotBlank() -> Color(0xFF00E5FF)
                        voiceState.isListening -> Color(0xFFFF8A8A)
                        else -> Color(0xFF9EC5FA)
                    },
                    maxLines = if (stacked) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (voiceState.isListening) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF1A2A48))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(voiceState.micLevel.coerceIn(0.08f, 1f))
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (voiceState.micLevel > 0.25f) Color(0xFF43FF91) else Color(0xFF00E5FF))
                        )
                    }
                }
            }

            // Safety & Mic Diagnostic buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!micReady) {
                    Surface(
                        onClick = onAllowMicClick,
                        color = Color(0xFF3A1D24),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, Color(0xFFFF6B6B)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ai_allow_mic_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (permanentlyDenied) Icons.Filled.Settings else Icons.Filled.Mic,
                                contentDescription = if (permanentlyDenied) "Open app settings" else "Allow microphone",
                                tint = Color(0xFFFFB4B4),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (permanentlyDenied) "Open Settings" else "Allow Mic",
                                fontFamily = FredokaFont,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFE4E4)
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = onRunVoiceTest,
                        color = if (engineReady) Color(0xFF102A43) else Color(0xFF3A2914),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.dp,
                            if (engineReady) Color(0xFF00E5FF) else Color(0xFFFFB74D)
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ai_test_voice_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (engineReady) Icons.Filled.GraphicEq else Icons.Filled.Warning,
                                contentDescription = "Test Live AI voice",
                                tint = if (engineReady) Color(0xFF00E5FF) else Color(0xFFFFB74D),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (engineReady) "Test Voice" else "Check Speech",
                                fontFamily = FredokaFont,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                Surface(
                    onClick = launchVoicePopup,
                    color = Color(0xFF142A44),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("ai_voice_popup_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = "Voice pop-up fallback",
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Voice Pop-up",
                            fontFamily = FredokaFont,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE0F2FE)
                        )
                    }
                }

                Surface(
                    color = Color(0xFF0E2334),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, Color(0xFF43FF91).copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = "Account protected",
                            tint = Color(0xFF43FF91),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Account Safe",
                            fontFamily = FredokaFont,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC8FFE0)
                        )
                    }
                }

                Surface(
                    color = Color(0xFF121E36),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, Color(0xFF28426E))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val allOk = micReady && engineReady && voiceState.ttsReady && !voiceState.ttsError
                        val isAlert = !micReady || !engineReady || voiceState.ttsError || voiceState.noSpeechHint
                        Icon(
                            imageVector = if (allOk && !isAlert) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (isAlert) Color(0xFFFFD54F) else Color(0xFF43FF91),
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = when {
                                !micReady -> "Mic Blocked"
                                !engineReady -> "No Speech"
                                voiceState.ttsError -> "Speaker Error"
                                voiceState.isSpeaking -> "Speaking"
                                voiceState.isThinking -> "Thinking"
                                voiceState.noSpeechHint -> "No Speech"
                                voiceState.isListening -> "Listening"
                                !voiceState.ttsReady -> "Speaker…"
                                else -> "Ready"
                            },
                            fontFamily = FredokaFont,
                            fontSize = 9.5.sp,
                            color = if (isAlert) Color(0xFFFFE082) else Color(0xFFCBD5E1)
                        )
                    }
                }
            }
        }

        val renderQuickPrompts: @Composable (Boolean) -> Unit = { stacked ->
            if (stacked) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "QUICK PROMPTS",
                        fontFamily = FredokaFont,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF7EA2D4)
                    )
                    GUIDE_QUICK_PROMPTS.chunked(2).forEachIndexed { rowIdx, pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            pair.forEachIndexed { colIdx, label ->
                                val idx = rowIdx * 2 + colIdx
                                Surface(
                                    onClick = {
                                        if (uiState !is GuideAiUiState.Streaming) onSendMessage(label)
                                    },
                                    color = Color(0xFF17294C),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color(0xFF33558C)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("ai_quick_prompt_$idx")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            fontFamily = FredokaFont,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFE6F6FF),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GUIDE_QUICK_PROMPTS.forEachIndexed { idx, label ->
                        Surface(
                            onClick = {
                                if (uiState !is GuideAiUiState.Streaming) onSendMessage(label)
                            },
                            color = Color(0xFF17294C),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, Color(0xFF33558C)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_quick_prompt_$idx")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = FredokaFont,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFE6F6FF),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        val renderChatInputBar: @Composable () -> Unit = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(GameGuideMetadata.MAX_USER_INPUT_CHARS) },
                    textStyle = TextStyle(
                        fontFamily = FredokaFont,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = Color.White
                    ),
                    placeholder = {
                        Text(
                            text = "Ask or share a tank idea…",
                            fontFamily = FredokaFont,
                            fontSize = 13.sp,
                            color = Color(0xFF93AAC9),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00E5FF),
                        unfocusedBorderColor = Color(0xFF355180),
                        focusedContainerColor = Color(0xFF091022),
                        unfocusedContainerColor = Color(0xFF091022),
                        cursorColor = Color(0xFF00E5FF)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(inputFocusRequester)
                        .testTag("ai_guide_input_field")
                )

                val canSend = draft.isNotBlank() && uiState !is GuideAiUiState.Streaming
                Surface(
                    onClick = {
                        if (canSend) {
                            val outgoing = draft
                            draft = ""
                            onSendMessage(outgoing)
                        }
                    },
                    color = if (canSend) Color(0xFF00B2E1) else Color(0xFF1A2A48),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_guide_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (uiState is GuideAiUiState.Streaming) {
                            CircularProgressIndicator(
                                color = Color(0xFF00E5FF),
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send question",
                                tint = if (canSend) Color(0xFF071120) else Color(0xFF6B81A1),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        val renderErrorBanner: @Composable () -> Unit = {
            val activeError = (uiState as? GuideAiUiState.Error)?.message ?: voiceState.error
            if (activeError != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF3A1820))
                        .border(1.dp, Color(0xFFFF6B6B), RoundedCornerShape(8.dp))
                        .clickable {
                            onDismissError()
                            onDismissVoiceError()
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = activeError,
                        fontFamily = FredokaFont,
                        fontSize = 10.5.sp,
                        color = Color(0xFFFFD5D5),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "DISMISS",
                        fontFamily = FredokaFont,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF9B9B)
                    )
                }
            }
        }

        val renderMessagesList: @Composable (Modifier) -> Unit = { listModifier ->
            LazyColumn(
                state = listState,
                modifier = listModifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF080F20))
                    .border(1.2.dp, Color(0xFF28426E), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    GuideBubble(msg)
                }
            }
        }

        Surface(
            color = Color(0xF60B142A),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.8.dp, Color(0xFF00E5FF)),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .widthIn(max = if (isLandscape) 880.dp else 460.dp)
                .height(targetHeight)
                .testTag("ai_guide_dialog")
        ) {
            if (currentUser == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    renderHeader(false)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 420.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF091022))
                                .border(1.dp, Color(0xFF243456), RoundedCornerShape(14.dp))
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = "Protected AI Assistant",
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Sign In to Unlock AI Chat & Live Voice",
                                fontFamily = TitanOneFont,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Talk hands-free in English or Tamil about tanks, controls, settings, store plans, and rules while playing.",
                                fontFamily = FredokaFont,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = Color(0xFFC9D9F0)
                            )
                            GoogleSignInButton(
                                onAuthSuccess = { authError = null },
                                onAuthError = { authError = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (authError != null) {
                                Text(
                                    text = authError.orEmpty(),
                                    fontFamily = FredokaFont,
                                    fontSize = 11.sp,
                                    color = Color(0xFFFF6B6B)
                                )
                            }
                        }
                    }
                }
            } else if (isLandscape) {
                // Two-column landscape layout: ~40% Left Controls / ~60% Right Full-Height Chat
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.40f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(end = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        renderHeader(true)
                        renderControls(true)
                        renderQuickPrompts(true)
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(Color(0xFF223861))
                    )

                    Column(
                        modifier = Modifier
                            .weight(0.60f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = Color(0xFF00E5FF),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "CONVERSATION",
                                    fontFamily = FredokaFont,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF8BE9FD)
                                )
                            }
                            Text(
                                text = "${messages.size} msgs • scroll freely",
                                fontFamily = FredokaFont,
                                fontSize = 10.sp,
                                color = Color(0xFF88A3C7)
                            )
                        }
                        renderMessagesList(Modifier.weight(1f).heightIn(min = 0.dp))
                        renderErrorBanner()
                        renderChatInputBar()
                    }
                }
            } else {
                // Tall stacked portrait layout
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    renderHeader(false)
                    renderControls(false)
                    renderMessagesList(Modifier.weight(1f).heightIn(min = 160.dp))
                    renderErrorBanner()
                    renderQuickPrompts(false)
                    renderChatInputBar()
                }
            }
        }
    }
}

@Composable
private fun GuideBubble(msg: GuideChatMessage) {
    val bgColor = when {
        msg.isUser -> Color(0xFF007799)
        msg.isRefusal -> Color(0xFF3D2418)
        else -> Color(0xFF162749)
    }
    val borderColor = when {
        msg.isUser -> Color(0xFF66EEFF)
        msg.isRefusal -> Color(0xFFFFB74D)
        else -> Color(0xFF3A5C99)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(bgColor)
                .border(1.2.dp, borderColor, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            if (msg.text.isEmpty() && msg.isStreaming) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = Color(0xFF00E5FF),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Thinking…",
                        fontFamily = FredokaFont,
                        fontSize = 13.5.sp,
                        color = Color(0xFFD0E3FA)
                    )
                }
            } else {
                Text(
                    text = msg.text,
                    fontFamily = FredokaFont,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = if (msg.isUser) Color.White else Color(0xFFF3F8FF)
                )
            }
            if (msg.isRefusal) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Game Policy Guardrail",
                    fontFamily = FredokaFont,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFCC80)
                )
            }
        }
    }
}
