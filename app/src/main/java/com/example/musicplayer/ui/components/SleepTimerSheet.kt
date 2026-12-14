package com.example.musicplayer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.musicplayer.domain.model.SleepTimerMode
import com.example.musicplayer.domain.model.SleepTimerState
import com.example.musicplayer.playback.SleepTimerController
import com.example.musicplayer.ui.theme.ErrorRed
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen
import com.example.musicplayer.utils.TimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(
    sleepTimerState: SleepTimerState,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onCancelTimer: () -> Unit
) {
    var customMinutesInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = VibrantGreen,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Таймер сна",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when (sleepTimerState.mode) {
                            SleepTimerMode.COUNTDOWN ->
                                "Осталось: ${TimeFormatter.formatDuration(sleepTimerState.remainingMs)}"
                            SleepTimerMode.END_OF_TRACK ->
                                "Воспроизведение остановится после текущего трека"
                            SleepTimerMode.OFF ->
                                "Плеер автоматически остановится по истечении времени"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (sleepTimerState.isActive) VibrantGreen else TextSecondary
                    )
                }
            }

            if (sleepTimerState.isActive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minecraftPanel(backgroundColor = VibrantGreen.copy(alpha = 0.16f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = VibrantGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = when (sleepTimerState.mode) {
                                    SleepTimerMode.COUNTDOWN ->
                                        "Активен: ${TimeFormatter.formatDuration(sleepTimerState.remainingMs)}"
                                    SleepTimerMode.END_OF_TRACK ->
                                        "Остановка в конце трека"
                                    SleepTimerMode.OFF -> ""
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = VibrantGreen
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onCancelTimer()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = ErrorRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Отменить", color = ErrorRed)
                        }
                    }
                }
            }

            Text(
                text = "Быстрый выбор",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SleepTimerController.PRESET_MINUTES.forEach { minutes ->
                    val isSelected = sleepTimerState.mode == SleepTimerMode.COUNTDOWN &&
                        sleepTimerState.totalDurationMs == minutes * 60_000L
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onSelectMinutes(minutes)
                            onDismiss()
                        },
                        label = { Text("$minutes мин") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VibrantGreen,
                            selectedLabelColor = OnAccentBlack,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = null,
                        shape = RoundedCornerShape(2.dp)
                    )
                }
            }

            // Stop after current track option
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .minecraftPanel(
                        backgroundColor = if (sleepTimerState.mode == SleepTimerMode.END_OF_TRACK) {
                            VibrantGreen.copy(alpha = 0.2f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                    .clickable {
                        onSelectEndOfTrack()
                        onDismiss()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = VibrantGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Остановить после текущего трека",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Дослушайте текущую композицию до конца, затем пауза",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Custom minutes input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customMinutesInput,
                    onValueChange = { raw ->
                        customMinutesInput = raw.filter { it.isDigit() }.take(3)
                    },
                    label = { Text("Своё время (мин)") },
                    placeholder = { Text("Например, 25") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(2.dp)
                )
                val parsed = customMinutesInput.toIntOrNull()
                val validCustom = parsed != null &&
                    parsed in SleepTimerController.MIN_CUSTOM_MINUTES..SleepTimerController.MAX_CUSTOM_MINUTES
                Button(
                    onClick = {
                        if (parsed != null && validCustom) {
                            onSelectMinutes(parsed)
                            onDismiss()
                        }
                    },
                    enabled = validCustom,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VibrantGreen,
                        contentColor = OnAccentBlack
                    ),
                    shape = RoundedCornerShape(2.dp)
                ) {
                    Text("Задать")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
