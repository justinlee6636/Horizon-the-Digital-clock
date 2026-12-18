package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.SamiVoiceOption
import com.example.model.SamiLanguage
import com.example.model.SamiVoicePreset
import kotlin.math.abs

@Composable
fun SamiVoiceCustomizer(
    pitch: Float,
    speed: Float,
    selectedVoiceName: String,
    selectedLanguage: SamiLanguage,
    availableVoices: List<SamiVoiceOption>,
    onApplyPreset: (SamiVoicePreset) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onVoiceSelect: (String) -> Unit,
    onLanguageSelect: (SamiLanguage) -> Unit,
    onPreviewVoice: () -> Unit,
    onDarkSurface: Boolean = false,
    modifier: Modifier = Modifier
) {
    val primaryTextColor = if (onDarkSurface) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (onDarkSurface) {
        Color(0xFFBAE6FD)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Speech & Wake Language",
            style = MaterialTheme.typography.labelLarge,
            color = primaryTextColor
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(SamiLanguage.entries) { language ->
                FilterChip(
                    selected = selectedLanguage == language,
                    onClick = { onLanguageSelect(language) },
                    label = { Text(language.displayName) },
                    modifier = Modifier.testTag("sami_lang_${language.name.lowercase()}")
                )
            }
        }

        Text(
            text = "Voice Style",
            style = MaterialTheme.typography.labelLarge,
            color = primaryTextColor
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(SamiVoicePreset.entries) { preset ->
                val isSelected = abs(pitch - preset.pitch) < 0.03f &&
                    abs(speed - preset.speed) < 0.03f
                FilterChip(
                    selected = isSelected,
                    onClick = { onApplyPreset(preset) },
                    label = { Text(preset.label) },
                    modifier = Modifier.testTag("sami_preset_${preset.name.lowercase()}")
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pitch",
                    style = MaterialTheme.typography.titleSmall,
                    color = primaryTextColor
                )
                Text(
                    text = String.format("%.2fx", pitch),
                    style = MaterialTheme.typography.labelMedium,
                    color = secondaryTextColor
                )
            }
            Slider(
                value = pitch,
                onValueChange = onPitchChange,
                valueRange = 0.70f..1.45f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sami_pitch_slider")
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Speed",
                    style = MaterialTheme.typography.titleSmall,
                    color = primaryTextColor
                )
                Text(
                    text = String.format("%.2fx", speed),
                    style = MaterialTheme.typography.labelMedium,
                    color = secondaryTextColor
                )
            }
            Slider(
                value = speed,
                onValueChange = onSpeedChange,
                valueRange = 0.75f..1.40f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sami_speed_slider")
            )
        }

        if (availableVoices.isNotEmpty()) {
            Text(
                text = "Voice Tone",
                style = MaterialTheme.typography.labelLarge,
                color = primaryTextColor
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item(key = "default_voice") {
                    FilterChip(
                        selected = selectedVoiceName.isBlank(),
                        onClick = { onVoiceSelect("") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("System Default") }
                    )
                }
                items(availableVoices, key = { it.name }) { option ->
                    FilterChip(
                        selected = selectedVoiceName == option.name,
                        onClick = { onVoiceSelect(option.name) },
                        label = { Text(option.label) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
        FilledTonalButton(
            onClick = onPreviewVoice,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sami_preview_voice_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Test Sami's Voice")
        }
    }
}
