package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.SamiVoiceMode
import com.example.ai.SamiVoiceOption
import com.example.model.SamiLanguage
import com.example.model.SamiVoicePreset

data class SamiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

data class SamiUiState(
    val isOpen: Boolean = false,
    val orbMood: SamiOrbMood = SamiOrbMood.IDLE,
    val voiceMode: SamiVoiceMode = SamiVoiceMode.IDLE,
    val liveTranscript: String = "",
    val voiceRms: Float = 0f,
    val messages: List<SamiChatMessage> = emptyList(),
    val streamingReply: String = "",
    val isThinking: Boolean = false,
    val errorMessage: String? = null,
    val hasMicPermission: Boolean = false,
    val isRecognitionSupported: Boolean = true,
    val availableVoices: List<SamiVoiceOption> = emptyList()
)

@Composable
fun SamiFloatingOrbButton(
    mood: SamiOrbMood,
    voiceRms: Float,
    wakeWordEnabled: Boolean,
    recognitionSupported: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("sami_floating_orb"),
        shape = CircleShape,
        color = Color(0xCC0B132B),
        border = BorderStroke(
            width = 1.dp,
            color = if (wakeWordEnabled) {
                Color(0xFF38BDF8).copy(alpha = 0.65f)
            } else {
                Color.White.copy(alpha = 0.22f)
            }
        ),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SamiOrbFace(
                mood = mood,
                voiceRms = voiceRms,
                size = 44.dp
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = "Sami",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                Text(
                    text = if (wakeWordEnabled && recognitionSupported) "Say \"Sami\"" else "Ask Sami",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFBAE6FD)
                )
            }
        }
    }
}

@Composable
fun SamiAssistantOverlay(
    samiState: SamiUiState,
    wakeWordEnabled: Boolean,
    isOfflineMode: Boolean,
    isNightMicMuted: Boolean,
    isMusicMicPaused: Boolean,
    speakRepliesEnabled: Boolean,
    voicePitch: Float,
    voiceSpeed: Float,
    selectedVoiceName: String,
    selectedLanguage: SamiLanguage,
    onDismiss: () -> Unit,
    onOrbTap: () -> Unit,
    onToggleWakeWord: () -> Unit,
    onToggleSpeakReplies: () -> Unit,
    onApplyVoicePreset: (SamiVoicePreset) -> Unit,
    onVoicePitchChange: (Float) -> Unit,
    onVoiceSpeedChange: (Float) -> Unit,
    onVoiceNameSelect: (String) -> Unit,
    onLanguageSelect: (SamiLanguage) -> Unit,
    onPreviewVoice: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSendText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = samiState.isOpen,
        enter = fadeIn() + scaleIn(initialScale = 0.94f),
        exit = fadeOut() + scaleOut(targetScale = 0.94f),
        modifier = modifier.fillMaxSize()
    ) {
        var textInput by remember { mutableStateOf("") }
        var showVoiceCustomizer by remember { mutableStateOf(false) }
        val listState = rememberLazyListState()

        val totalItems = samiState.messages.size + if (samiState.streamingReply.isNotBlank()) 1 else 0
        LaunchedEffect(totalItems, samiState.streamingReply) {
            if (totalItems > 0) {
                listState.animateScrollToItem(totalItems - 1)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xEB050916),
                            Color(0xF5091024),
                            Color(0xFA040711)
                        )
                    )
                )
                .safeDrawingPadding()
                .imePadding()
                .testTag("sami_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = selectedLanguage != SamiLanguage.AUTO,
                            onClick = { showVoiceCustomizer = true },
                            label = {
                                Text(
                                    text = selectedLanguage.displayName,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("sami_language_chip")
                        )

                        IconButton(
                            onClick = onToggleSpeakReplies,
                            modifier = Modifier.testTag("sami_voice_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (speakRepliesEnabled) {
                                    Icons.Rounded.VolumeUp
                                } else {
                                    Icons.Rounded.VolumeOff
                                },
                                contentDescription = stringResource(R.string.sami_toggle_voice),
                                tint = Color.White
                            )
                        }

                        if (isOfflineMode) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF34D399).copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = "Offline Ready",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFA7F3D0),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { showVoiceCustomizer = true },
                            modifier = Modifier.testTag("sami_voice_customize_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.sami_customize_voice),
                                tint = Color(0xFFBAE6FD)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("sami_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.sami_close),
                            tint = Color.White
                        )
                    }
                }

                // Prominent Hands-Free ("Hello Sami") Switch Bar
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (wakeWordEnabled) {
                            Color(0xFF38BDF8).copy(alpha = 0.55f)
                        } else {
                            Color.White.copy(alpha = 0.14f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onToggleWakeWord)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = if (wakeWordEnabled) Color(0xFF38BDF8) else Color(0xFFBAE6FD),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.sami_wake_word_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White
                                )
                                Text(
                                    text = when {
                                        isNightMicMuted && wakeWordEnabled ->
                                            "Off at night (9 PM – 6 AM) • Tap Sami below to talk"
                                        isMusicMicPaused && wakeWordEnabled ->
                                            "Paused while music plays • Tap Sami below to talk"
                                        wakeWordEnabled ->
                                            "Listening for \"Sami\" • Auto-closes mic on silence"
                                        else ->
                                            "Off — tap Sami below to talk"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFBAE6FD).copy(alpha = 0.85f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = wakeWordEnabled,
                            onCheckedChange = { onToggleWakeWord() },
                            modifier = Modifier.testTag("sami_wake_word_chip")
                        )
                    }
                }

                // Hero Siri-like Glowing Face Orb (Tap to speak!)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onOrbTap)
                        .testTag("sami_hero_orb"),
                    contentAlignment = Alignment.Center
                ) {
                    SamiOrbFace(
                        mood = samiState.orbMood,
                        voiceRms = samiState.voiceRms,
                        size = 136.dp
                    )
                }

                // Status Caption
                val statusText = when (samiState.orbMood) {
                    SamiOrbMood.LISTENING -> samiState.liveTranscript.ifBlank {
                        "I'm listening… closes automatically on silence"
                    }
                    SamiOrbMood.WAKE_LISTENING ->
                        "Listening steadily for \"Sami\" • Say \"Goodbye\" to exit"
                    SamiOrbMood.THINKING -> "Sami is thinking…"
                    SamiOrbMood.SPEAKING -> "Sami is speaking…"
                    SamiOrbMood.ERROR -> samiState.errorMessage ?: "Something went wrong"
                    SamiOrbMood.IDLE -> if (!samiState.isRecognitionSupported) {
                        "Device speech service unavailable — type below to chat"
                    } else if (isNightMicMuted) {
                        "Night quiet hours (9 PM – 6 AM): wake mic is off"
                    } else if (isMusicMicPaused) {
                        "Music playing — wake mic paused so Spotify isn't interrupted"
                    } else {
                        "Tap Sami to speak, or type a command below"
                    }
                }

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (samiState.orbMood == SamiOrbMood.ERROR) {
                        Color(0xFFFCA5A5)
                    } else {
                        Color(0xFFBAE6FD)
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )

                if (samiState.voiceMode == SamiVoiceMode.SPEAKING) {
                    Spacer(modifier = Modifier.height(4.dp))
                    SuggestionChip(
                        onClick = onStopSpeaking,
                        label = { Text("Stop speaking") },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Conversation History or Quick Suggestions
                if (samiState.messages.isEmpty() && samiState.streamingReply.isBlank()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Hi, I'm Sami! Ask me anything or try:",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            val quickPrompts = listOf(
                                "Set alarm for 7:00 AM",
                                "Remind me in 15 minutes",
                                "Play music",
                                "What's my battery and time?",
                                "Preview alarm"
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp)
                            ) {
                                items(quickPrompts) { prompt ->
                                    SuggestionChip(
                                        onClick = { onSendText(prompt) },
                                        label = { Text(prompt) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(samiState.messages, key = { it.id }) { msg ->
                            SamiMessageBubble(
                                isUser = msg.isUser,
                                text = msg.text
                            )
                        }
                        if (samiState.streamingReply.isNotBlank()) {
                            item(key = "streaming") {
                                SamiMessageBubble(
                                    isUser = false,
                                    text = samiState.streamingReply
                                )
                            }
                        }
                    }
                }

                if (samiState.errorMessage != null && samiState.orbMood != SamiOrbMood.ERROR) {
                    Text(
                        text = samiState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFCA5A5),
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Bottom Input Bar (Type or Tap Mic)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onOrbTap,
                        modifier = Modifier.testTag("sami_mic_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.sami_speak_prompt),
                            tint = if (samiState.orbMood == SamiOrbMood.LISTENING) {
                                Color(0xFF34D399)
                            } else {
                                Color(0xFF38BDF8)
                            }
                        )
                    }

                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = {
                            Text(
                                text = "Ask Sami anything…",
                                color = Color.White.copy(alpha = 0.55f)
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF38BDF8),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                            cursorColor = Color(0xFF38BDF8)
                        ),
                        shape = RoundedCornerShape(24.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                val trimmed = textInput.trim()
                                if (trimmed.isNotEmpty()) {
                                    onSendText(trimmed)
                                    textInput = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sami_text_input")
                    )

                    IconButton(
                        onClick = {
                            val trimmed = textInput.trim()
                            if (trimmed.isNotEmpty()) {
                                onSendText(trimmed)
                                textInput = ""
                            }
                        },
                        modifier = Modifier.testTag("sami_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.sami_send),
                            tint = Color(0xFFFBBF24)
                        )
                    }
                }
            }
        }

        if (showVoiceCustomizer) {
            AlertDialog(
                onDismissRequest = { showVoiceCustomizer = false },
                containerColor = Color(0xFF0E1730),
                titleContentColor = Color.White,
                title = {
                    Text("Customize Sami's Voice")
                },
                text = {
                    SamiVoiceCustomizer(
                        pitch = voicePitch,
                        speed = voiceSpeed,
                        selectedVoiceName = selectedVoiceName,
                        selectedLanguage = selectedLanguage,
                        availableVoices = samiState.availableVoices,
                        onApplyPreset = onApplyVoicePreset,
                        onPitchChange = onVoicePitchChange,
                        onSpeedChange = onVoiceSpeedChange,
                        onVoiceSelect = onVoiceNameSelect,
                        onLanguageSelect = onLanguageSelect,
                        onPreviewVoice = onPreviewVoice,
                        onDarkSurface = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showVoiceCustomizer = false }) {
                        Text("Done", color = Color(0xFF38BDF8))
                    }
                }
            )
        }
    }
}

@Composable
private fun SamiMessageBubble(
    isUser: Boolean,
    text: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) {
                    Color(0xFF1D4ED8).copy(alpha = 0.72f)
                } else {
                    Color(0xFF17213B).copy(alpha = 0.90f)
                }
            ),
            border = BorderStroke(
                1.dp,
                if (isUser) Color(0xFF60A5FA).copy(alpha = 0.4f) else Color.White.copy(alpha = 0.14f)
            ),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}
