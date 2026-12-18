package com.example.ui.screens

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsBluetooth
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AlarmReminder
import com.example.model.AlarmSoundStyle
import com.example.model.MusicServiceSource
import com.example.model.ReminderKind
import com.example.ui.HorizonUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlarmsMusicScreen(
    uiState: HorizonUiState,
    onAddAlarmReminder: (AlarmReminder) -> Unit,
    onUpdateAlarmReminder: (AlarmReminder) -> Unit,
    onToggleAlarm: (String, Boolean) -> Unit,
    onDeleteAlarm: (String) -> Unit,
    onPreviewRing: (AlarmReminder?) -> Unit,
    onPreviewAlarmSound: (AlarmSoundStyle, Float, Boolean, Boolean) -> Unit,
    onStopAlarmSoundPreview: () -> Unit,
    onSelectMusicService: (MusicServiceSource) -> Unit,
    onOpenMusicService: (MusicServiceSource, String) -> Unit,
    onAddMusicUris: (List<Uri>) -> Unit,
    onSelectAndPlayTrack: (String) -> Unit,
    onToggleMusicPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleBluetoothMicInput: (Boolean) -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val use24Hour = uiState.settings.use24HourFormat
    val musicState = uiState.musicState

    var showEditorDialog by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<AlarmReminder?>(null) }
    var dialogInitialKind by remember { mutableStateOf(ReminderKind.ALARM) }
    var serviceSearchQuery by remember { mutableStateOf("") }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddMusicUris(uris)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.alarms_music_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )

            // Alarms & Time Reminders Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Alarms & Time Reminders",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tap any alarm to customize repeat days, tone & snooze",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                editingAlarm = null
                                dialogInitialKind = ReminderKind.ALARM
                                showEditorDialog = true
                            },
                            modifier = Modifier.testTag("add_alarm_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Alarm")
                        }

                        FilledTonalButton(
                            onClick = {
                                editingAlarm = null
                                dialogInitialKind = ReminderKind.TIME_REMINDER
                                showEditorDialog = true
                            },
                            modifier = Modifier.testTag("add_reminder_button")
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Time Reminder")
                        }

                        OutlinedButton(
                            onClick = { onPreviewRing(uiState.alarms.firstOrNull()) },
                            modifier = Modifier.testTag("preview_alarm_ring_button")
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Preview Ring")
                        }
                    }

                    if (uiState.alarms.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No alarms or time reminders set. Add one above or say \"Sami, set an alarm for 7:00 AM\" or \"Remind me in 15 minutes\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.alarms.forEach { alarm ->
                                AlarmItemRow(
                                    alarm = alarm,
                                    use24Hour = use24Hour,
                                    onEdit = {
                                        editingAlarm = alarm
                                        dialogInitialKind = alarm.kind
                                        showEditorDialog = true
                                    },
                                    onToggle = { enabled -> onToggleAlarm(alarm.id, enabled) },
                                    onPreview = { onPreviewRing(alarm) },
                                    onDelete = { onDeleteAlarm(alarm.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Music & Bluetooth Player Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryMusic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Music & Anywhere Audio",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Built-in offline player, Spotify & YT Music",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("music_add_files_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Audio")
                        }
                    }

                    // Music Service Source Switcher (Built-in Offline / Spotify / YT Music)
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("music_service_selector")
                    ) {
                        MusicServiceSource.entries.forEachIndexed { idx, service ->
                            SegmentedButton(
                                selected = musicState.selectedService == service,
                                onClick = { onSelectMusicService(service) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    idx,
                                    MusicServiceSource.entries.size
                                ),
                                modifier = Modifier.testTag("music_service_${service.name.lowercase()}")
                            ) {
                                Text(
                                    text = service.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (musicState.selectedService != MusicServiceSource.BUILTIN_OFFLINE) {
                        val activeSvc = musicState.selectedService
                        val isInstalled = when (activeSvc) {
                            MusicServiceSource.SPOTIFY -> musicState.isSpotifyInstalled
                            MusicServiceSource.YOUTUBE_MUSIC -> musicState.isYouTubeMusicInstalled
                            MusicServiceSource.BUILTIN_OFFLINE -> true
                        }
                        val serviceDisplayName = if (activeSvc == MusicServiceSource.YOUTUBE_MUSIC) {
                            "YouTube Music"
                        } else {
                            activeSvc.label
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = serviceDisplayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isInstalled) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    ) {
                                        Text(
                                            text = if (isInstalled) "App Installed" else "Opens in Browser",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isInstalled) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "Search a song or open $serviceDisplayName, then use Play/Pause & Skip below over Bluetooth or speaker.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = serviceSearchQuery,
                                    onValueChange = { serviceSearchQuery = it },
                                    label = { Text("Search song, artist, or playlist") },
                                    singleLine = true,
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Search, contentDescription = null)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("music_service_query_input")
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onOpenMusicService(activeSvc, "") },
                                        modifier = Modifier.testTag("music_open_service_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Open ${activeSvc.label}")
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            onOpenMusicService(activeSvc, serviceSearchQuery.trim())
                                        },
                                        enabled = serviceSearchQuery.isNotBlank(),
                                        modifier = Modifier.testTag("music_search_service_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Search & Play")
                                    }
                                }
                            }
                        }
                    }

                    // Active Bluetooth / Speaker Output Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (musicState.isBluetoothOutputActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (musicState.isBluetoothOutputActive) {
                                            Icons.Rounded.BluetoothAudio
                                        } else {
                                            Icons.Rounded.Speaker
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Output: ${musicState.activeAudioOutput}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Input Mic: ${musicState.activeAudioInput}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (musicState.isBluetoothInputActive) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (musicState.pairedBluetoothDevices.isNotEmpty()) {
                                                "Paired: ${musicState.pairedBluetoothDevices.joinToString { it.name }}"
                                            } else {
                                                "Connect car or earbuds via Bluetooth Settings for audio & mic"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onToggleBluetoothMicInput(!uiState.settings.useBluetoothMicInput)
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Use Bluetooth Mic Input (Sami)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Route voice commands through headset/car mic when connected",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = uiState.settings.useBluetoothMicInput,
                                    onCheckedChange = onToggleBluetoothMicInput,
                                    modifier = Modifier.testTag("music_bluetooth_mic_switch")
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenBluetoothSettings,
                                    modifier = Modifier.testTag("music_bluetooth_settings_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.SettingsBluetooth,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Bluetooth Settings")
                                }

                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                    !musicState.hasBluetoothConnectPermission
                                ) {
                                    FilledTonalButton(
                                        onClick = onRequestBluetoothPermission,
                                        modifier = Modifier.testTag("music_bluetooth_permission_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Bluetooth,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Show Paired Devices")
                                    }
                                }
                            }
                        }
                    }

                    // Now Playing / Service Transport Bar
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val isExternalService = musicState.selectedService != MusicServiceSource.BUILTIN_OFFLINE
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isExternalService) {
                                    "Remote Control • ${musicState.selectedService.label}"
                                } else {
                                    musicState.currentTrack?.title ?: "Select a track"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isExternalService) {
                                    "Dispatches system Play/Pause & Skip to ${musicState.selectedService.label}"
                                } else {
                                    musicState.currentTrack?.subtitle ?: "Offline built-in audio"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = onPreviousTrack,
                                    modifier = Modifier.testTag("music_prev_button")
                                ) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track")
                                }

                                FilledTonalIconButton(
                                    onClick = onToggleMusicPlayPause,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .testTag("music_play_pause_button")
                                ) {
                                    Icon(
                                        imageVector = if (!isExternalService && musicState.isPlaying) {
                                            Icons.Rounded.Pause
                                        } else {
                                            Icons.Rounded.PlayArrow
                                        },
                                        contentDescription = if (isExternalService) {
                                            "Play or pause ${musicState.selectedService.label}"
                                        } else if (musicState.isPlaying) {
                                            "Pause"
                                        } else {
                                            "Play"
                                        },
                                        modifier = Modifier.size(28.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onNextTrack,
                                    modifier = Modifier.testTag("music_next_button")
                                ) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next track")
                                }

                                if (!isExternalService) {
                                    IconButton(
                                        onClick = onToggleRepeat,
                                        modifier = Modifier.testTag("music_repeat_button")
                                    ) {
                                        Icon(
                                            imageVector = if (musicState.isRepeatOne) {
                                                Icons.Rounded.RepeatOne
                                            } else {
                                                Icons.Rounded.Repeat
                                            },
                                            contentDescription = "Toggle loop",
                                            tint = if (musicState.isRepeatOne) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = "Volume",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Slider(
                                    value = musicState.volume,
                                    onValueChange = onVolumeChange,
                                    valueRange = 0.05f..1.0f,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("music_volume_slider")
                                )
                            }

                            musicState.statusMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    // Track List
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        musicState.tracks.forEach { track ->
                            val isSelected = track.id == musicState.currentTrack?.id
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectAndPlayTrack(track.id) }
                                    .testTag("music_track_${track.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = track.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isSelected && musicState.isPlaying) {
                                        Text(
                                            text = "Playing",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(76.dp))
        }
    }

    if (showEditorDialog) {
        AlarmEditorDialog(
            existing = editingAlarm,
            initialHour = editingAlarm?.hour ?: uiState.activeLocalDateTime.hour,
            initialMinute = editingAlarm?.minute ?: uiState.activeLocalDateTime.minute,
            initialKind = editingAlarm?.kind ?: dialogInitialKind,
            use24Hour = use24Hour,
            onPreviewSound = onPreviewAlarmSound,
            onStopSoundPreview = onStopAlarmSoundPreview,
            onConfirm = { result ->
                onStopAlarmSoundPreview()
                if (editingAlarm != null) {
                    onUpdateAlarmReminder(result)
                } else {
                    onAddAlarmReminder(result)
                }
                showEditorDialog = false
                editingAlarm = null
            },
            onDismiss = {
                onStopAlarmSoundPreview()
                showEditorDialog = false
                editingAlarm = null
            }
        )
    }
}

@Composable
private fun AlarmItemRow(
    alarm: AlarmReminder,
    use24Hour: Boolean,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onPreview: () -> Unit,
    onDelete: () -> Unit
) {
    val summaryDetails = buildList {
        add(alarm.repeatSummary())
        add(alarm.soundStyle.label)
        add("Snooze ${alarm.snoozeMinutes}m")
        if (alarm.ringDurationMinutes > 0) {
            add("Ring ${alarm.ringDurationMinutes}m")
        } else {
            add("Continuous")
        }
        if (alarm.gradualFadeIn && alarm.soundStyle != AlarmSoundStyle.SILENT_VOICE_ONLY) {
            add("Fade-in")
        }
        if (alarm.vibrate) {
            add("Vibrate")
        }
    }.joinToString(" • ")

    Surface(
        onClick = onEdit,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("alarm_item_${alarm.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatAlarmTime(alarm.hour, alarm.minute, use24Hour),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (alarm.enabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = alarm.kind.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = alarm.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Switch(
                    checked = alarm.enabled,
                    onCheckedChange = onToggle
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = summaryDetails,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("alarm_edit_${alarm.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Customize alarm",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onPreview) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = "Preview ring",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlarmEditorDialog(
    existing: AlarmReminder?,
    initialHour: Int,
    initialMinute: Int,
    initialKind: ReminderKind,
    use24Hour: Boolean,
    onPreviewSound: (AlarmSoundStyle, Float, Boolean, Boolean) -> Unit,
    onStopSoundPreview: () -> Unit,
    onConfirm: (AlarmReminder) -> Unit,
    onDismiss: () -> Unit
) {
    var hour by remember { mutableIntStateOf(existing?.hour ?: initialHour) }
    var minute by remember { mutableIntStateOf(existing?.minute ?: initialMinute) }
    var kind by remember { mutableStateOf(existing?.kind ?: initialKind) }
    var label by remember {
        mutableStateOf(
            existing?.label ?: if (initialKind == ReminderKind.ALARM) "Wake Up" else "Time Reminder"
        )
    }
    var samiVoice by remember { mutableStateOf(existing?.ringWithSamiVoice ?: true) }
    var repeatDays by remember { mutableStateOf(existing?.repeatDays ?: emptyList()) }
    var soundStyle by remember { mutableStateOf(existing?.soundStyle ?: AlarmSoundStyle.SYSTEM_DEFAULT) }
    var alarmVolume by remember { mutableFloatStateOf(existing?.alarmVolume ?: 0.85f) }
    var gradualFadeIn by remember { mutableStateOf(existing?.gradualFadeIn ?: true) }
    var vibrate by remember { mutableStateOf(existing?.vibrate ?: true) }
    var snoozeMinutes by remember { mutableIntStateOf(existing?.snoozeMinutes ?: 5) }
    var ringDurationMinutes by remember { mutableIntStateOf(existing?.ringDurationMinutes ?: 0) }
    var isTestingSound by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { onStopSoundPreview() }
    }

    val dayLabels = listOf(
        1 to "Mon",
        2 to "Tue",
        3 to "Wed",
        4 to "Thu",
        5 to "Fri",
        6 to "Sat",
        7 to "Sun"
    )
    val snoozeOptions = listOf(5, 10, 15)
    val ringDurationOptions = listOf(
        0 to "Until Off",
        1 to "1m",
        3 to "3m",
        5 to "5m"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing != null) "Customize ${kind.label}" else "New ${kind.label}"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ReminderKind.entries.forEachIndexed { idx, entry ->
                        SegmentedButton(
                            selected = kind == entry,
                            onClick = { kind = entry },
                            shape = SegmentedButtonDefaults.itemShape(idx, ReminderKind.entries.size)
                        ) {
                            Text(entry.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Hour & Minute selectors
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Hour", style = MaterialTheme.typography.labelSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { hour = (hour + 23) % 24 }) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease hour")
                            }
                            Text(
                                text = String.format("%02d", hour),
                                style = MaterialTheme.typography.headlineSmall
                            )
                            IconButton(onClick = { hour = (hour + 1) % 24 }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase hour")
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Minute", style = MaterialTheme.typography.labelSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { minute = (minute + 59) % 60 }) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease minute")
                            }
                            Text(
                                text = String.format("%02d", minute),
                                style = MaterialTheme.typography.headlineSmall
                            )
                            IconButton(onClick = { minute = (minute + 1) % 60 }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase minute")
                            }
                        }
                    }
                }

                if (!use24Hour) {
                    Text(
                        text = "Selected time: ${formatAlarmTime(hour, minute, false)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()

                // Repeat schedule customization
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Repeat", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = AlarmReminder(
                                id = "",
                                hour = 0,
                                minute = 0,
                                label = "",
                                repeatDays = repeatDays
                            ).repeatSummary(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = repeatDays.isEmpty(),
                            onClick = { repeatDays = emptyList() },
                            label = { Text("Once") },
                            modifier = Modifier.testTag("alarm_repeat_once")
                        )
                        FilterChip(
                            selected = repeatDays.sorted() == listOf(1, 2, 3, 4, 5),
                            onClick = { repeatDays = listOf(1, 2, 3, 4, 5) },
                            label = { Text("Weekdays") },
                            modifier = Modifier.testTag("alarm_repeat_weekdays")
                        )
                        FilterChip(
                            selected = repeatDays.sorted() == listOf(1, 2, 3, 4, 5, 6, 7),
                            onClick = { repeatDays = listOf(1, 2, 3, 4, 5, 6, 7) },
                            label = { Text("Every day") },
                            modifier = Modifier.testTag("alarm_repeat_everyday")
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        dayLabels.forEach { (dayNum, dayText) ->
                            val selected = dayNum in repeatDays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    repeatDays = if (selected) {
                                        repeatDays - dayNum
                                    } else {
                                        (repeatDays + dayNum).distinct().sorted()
                                    }
                                },
                                label = { Text(dayText) },
                                modifier = Modifier.testTag("alarm_day_$dayNum")
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Alarm Sound Style & Test preview
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Alarm Sound", style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(
                            onClick = {
                                if (isTestingSound) {
                                    onStopSoundPreview()
                                    isTestingSound = false
                                } else {
                                    onPreviewSound(soundStyle, alarmVolume, gradualFadeIn, vibrate)
                                    isTestingSound = true
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("alarm_test_sound_button")
                        ) {
                            Icon(
                                imageVector = if (isTestingSound) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isTestingSound) "Stop Test" else "Test Sound")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AlarmSoundStyle.entries.forEach { style ->
                            FilterChip(
                                selected = soundStyle == style,
                                onClick = {
                                    soundStyle = style
                                    if (isTestingSound) {
                                        onStopSoundPreview()
                                        isTestingSound = false
                                    }
                                },
                                label = { Text(style.label) },
                                modifier = Modifier.testTag("alarm_sound_${style.name.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = soundStyle.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (soundStyle != AlarmSoundStyle.SILENT_VOICE_ONLY) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Alarm Volume", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "${(alarmVolume * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = alarmVolume,
                            onValueChange = { alarmVolume = it },
                            valueRange = 0.2f..1.0f,
                            modifier = Modifier.testTag("alarm_volume_slider")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { gradualFadeIn = !gradualFadeIn }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Gentle Fade-In", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Start softly and raise volume over 8s",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = gradualFadeIn,
                            onCheckedChange = { gradualFadeIn = it },
                            modifier = Modifier.testTag("alarm_fade_in_switch")
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vibrate = !vibrate }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Vibrate", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = vibrate,
                        onCheckedChange = { vibrate = it },
                        modifier = Modifier.testTag("alarm_vibrate_switch")
                    )
                }

                // Snooze duration selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Snooze Duration", style = MaterialTheme.typography.bodyMedium)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        snoozeOptions.forEachIndexed { idx, mins ->
                            SegmentedButton(
                                selected = snoozeMinutes == mins,
                                onClick = { snoozeMinutes = mins },
                                shape = SegmentedButtonDefaults.itemShape(idx, snoozeOptions.size),
                                modifier = Modifier.testTag("alarm_snooze_${mins}m")
                            ) {
                                Text("$mins min", maxLines = 1)
                            }
                        }
                    }
                }

                // Ring duration selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ring Duration", style = MaterialTheme.typography.bodyMedium)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ringDurationOptions.forEachIndexed { idx, (mins, labelText) ->
                            SegmentedButton(
                                selected = ringDurationMinutes == mins,
                                onClick = { ringDurationMinutes = mins },
                                shape = SegmentedButtonDefaults.itemShape(idx, ringDurationOptions.size),
                                modifier = Modifier.testTag("alarm_ring_duration_${mins}m")
                            ) {
                                Text(
                                    text = labelText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { samiVoice = !samiVoice }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sami speaks reminder aloud", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = samiVoice, onCheckedChange = { samiVoice = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanLabel = label.trim().ifBlank { kind.label }
                    val result = AlarmReminder(
                        id = existing?.id ?: "",
                        hour = hour,
                        minute = minute,
                        label = cleanLabel,
                        kind = kind,
                        enabled = existing?.enabled ?: true,
                        ringWithSamiVoice = samiVoice,
                        repeatDays = repeatDays.distinct().sorted(),
                        soundStyle = soundStyle,
                        alarmVolume = alarmVolume.coerceIn(0.2f, 1.0f),
                        gradualFadeIn = gradualFadeIn,
                        vibrate = vibrate,
                        snoozeMinutes = snoozeMinutes,
                        ringDurationMinutes = ringDurationMinutes
                    )
                    onConfirm(result)
                },
                modifier = Modifier.testTag("save_alarm_dialog_button")
            ) {
                Text(if (existing != null) "Update" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

fun formatAlarmTime(hour: Int, minute: Int, use24Hour: Boolean): String {
    return if (use24Hour) {
        String.format("%02d:%02d", hour, minute)
    } else {
        val period = if (hour < 12) "AM" else "PM"
        val h12 = when (hour % 12) {
            0 -> 12
            else -> hour % 12
        }
        String.format("%d:%02d %s", h12, minute, period)
    }
}
