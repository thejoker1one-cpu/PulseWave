package com.example.musicplayer.ui.screens.recommendations

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicplayer.R
import com.example.musicplayer.ai.AiChatMessage
import com.example.musicplayer.ai.AiMoodPreset
import com.example.musicplayer.ai.AiTasteDna
import com.example.musicplayer.ai.AiTrackAnalysis
import com.example.musicplayer.ai.DeepLyricsBreakdown
import com.example.musicplayer.ai.SongHistoryCardData
import com.example.musicplayer.ai.SongTranslationResult
import com.example.musicplayer.domain.model.RecommendedTrack
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.ui.MainUiState
import com.example.musicplayer.ui.components.AlbumArtwork
import com.example.musicplayer.ui.components.McBlockArtType
import com.example.musicplayer.ui.components.MinecraftPixelBlockIcon
import com.example.musicplayer.ui.components.MinecraftXpProgressBar
import com.example.musicplayer.ui.components.SectionHeader
import com.example.musicplayer.ui.components.SquareTrackCard
import com.example.musicplayer.ui.components.TrackRowItem
import com.example.musicplayer.ui.components.minecraftPanel
import com.example.musicplayer.ui.components.minecraftSlot
import com.example.musicplayer.ui.theme.McDiamond
import com.example.musicplayer.ui.theme.McEnchantPurple
import com.example.musicplayer.ui.theme.McRedstone
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextMuted
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen

private enum class AiHubTab(val label: String) {
    ASSISTANT("Чат-бот"),
    DJ_AND_TASTE("ИИ-DJ и Вкус")
}

private val QUICK_PROMPTS = listOf(
    "Переведи песню Blinding Lights",
    "История песни Bohemian Rhapsody",
    "Разбери текст Blinding Lights",
    "Переведи эту песню",
    "История этой песни",
    "Кто поёт I've been tryna call",
    "Расскажи про The Weeknd",
    "Чем отличается фонк от трэпа?",
    "Фонк для тренировки в зале",
    "Покажи ДНК моего вкуса"
)

@Composable
fun RecommendationsScreen(
    uiState: MainUiState,
    onTrackClick: (Track, List<Track>) -> Unit,
    onPlayTrackList: (List<Track>, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRetryDownload: (Track) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onAddToQueueClick: (Track) -> Unit,
    onOpenSmartPlaylists: () -> Unit,
    onSendAiPrompt: (String) -> Unit = {},
    onClearAiChat: () -> Unit = {},
    onCancelAiThinking: () -> Unit = {},
    onShowNotice: (String) -> Unit = {},
    onLaunchAiDj: (AiMoodPreset?) -> Unit = {},
    onPivotAiDjVibe: () -> Unit = {},
    onSaveAiPlaylist: (String, String, Long, List<Track>) -> Unit = { _, _, _, _ -> },
    onDownloadAiTracks: (List<Track>, String) -> Unit = { _, _ -> },
    onAddAiTracksToQueue: (List<Track>) -> Unit = {},
    onSaveGeminiKey: (String) -> Unit = {}
) {
    var selectedTab by remember { mutableStateOf(AiHubTab.ASSISTANT) }
    var promptInput by remember { mutableStateOf("") }
    var showGeminiDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val aiState = uiState.aiState
    val chatListState = rememberLazyListState()

    fun copyToClipboard(text: String) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("PulseWave AI", text))
            onShowNotice("Скопировано в буфер обмена")
        }
    }

    LaunchedEffect(aiState.messages.size, aiState.isThinking) {
        if (selectedTab == AiHubTab.ASSISTANT && aiState.messages.isNotEmpty()) {
            val targetIdx = (aiState.messages.size + 1).coerceAtLeast(0)
            runCatching { chatListState.animateScrollToItem(targetIdx) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1D1533).copy(alpha = 0.65f),
                        Color.Transparent,
                        Color.Transparent
                    )
                )
            )
    ) {
        // Minecraft Enchanting Table AI Header: Pixel Enchanting Block + Title + Gemini Settings + Clear Chat
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .minecraftSlot(
                        backgroundColor = Color(0xFF141022),
                        selected = true,
                        accentColor = McDiamond
                    )
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                MinecraftPixelBlockIcon(
                    type = McBlockArtType.ENCHANTING_TABLE,
                    size = 28.dp
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PulseWave AI",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White
                )
                Text(
                    text = if (aiState.geminiKeyConfigured) {
                        "Gemini 2.5 Thinking + Spotify"
                    } else {
                        "Стол зачарований • Перевод, История, Чат"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (aiState.geminiKeyConfigured) VibrantGreen else McDiamond
                )
            }
            if (selectedTab == AiHubTab.ASSISTANT && aiState.messages.isNotEmpty()) {
                IconButton(onClick = onClearAiChat) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Очистить чат",
                        tint = TextSecondary
                    )
                }
            }
            IconButton(onClick = { showGeminiDialog = true }) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = "Настроить Gemini AI",
                        tint = if (aiState.geminiKeyConfigured) VibrantGreen else TextSecondary
                    )
                    if (aiState.geminiKeyConfigured) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(VibrantGreen)
                        )
                    }
                }
            }
        }

        // Mode Pills: Ассистент | ИИ-DJ и Вкус
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiHubTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                FilterChip(
                    selected = selected,
                    onClick = { selectedTab = tab },
                    label = {
                        Text(
                            text = tab.label,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = OnAccentBlack,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = Color.White
                    ),
                    border = null,
                    shape = RoundedCornerShape(2.dp)
                )
            }
        }

        if (selectedTab == AiHubTab.ASSISTANT) {
            // Quick Prompt Chips Row (Minecraft Enchanted Slots)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(QUICK_PROMPTS) { quick ->
                    Box(
                        modifier = Modifier
                            .minecraftSlot(
                                backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                                bevelWidth = 1.5.dp
                            )
                            .clickable { onSendAiPrompt(quick) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = McDiamond,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = quick,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Chat Feed
            LazyColumn(
                state = chatListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (aiState.messages.isEmpty()) {
                    item {
                        AiWelcomeCard(
                            currentTrack = uiState.playbackState.currentTrack,
                            onLaunchDj = {
                                selectedTab = AiHubTab.DJ_AND_TASTE
                                onLaunchAiDj(null)
                            },
                            onQuickPrompt = onSendAiPrompt
                        )
                    }
                }

                items(aiState.messages, key = { it.id }) { msg ->
                    AiMessageBubble(
                        message = msg,
                        currentTrackId = uiState.playbackState.currentTrack?.id,
                        onPlayTracks = { tracks -> onPlayTrackList(tracks, false) },
                        onPlaySingleTrack = { track, queue -> onTrackClick(track, queue) },
                        onSavePlaylist = { title, desc, colorHex, tracks ->
                            onSaveAiPlaylist(title, desc, colorHex, tracks)
                        },
                        onDownloadTracks = { tracks, label -> onDownloadAiTracks(tracks, label) },
                        onAddToQueue = onAddAiTracksToQueue,
                        onFollowUpClick = onSendAiPrompt,
                        onCopyMessage = ::copyToClipboard
                    )
                }

                if (aiState.isThinking) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minecraftPanel(
                                    backgroundColor = Color(0xFF1A2229),
                                    lightBevel = McEnchantPurple.copy(alpha = 0.6f),
                                    bevelWidth = 2.dp
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = VibrantGreen,
                                    strokeWidth = 2.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Мышление ИИ…",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = VibrantGreen
                                    )
                                    Text(
                                        text = aiState.thinkingStatus ?: "PulseWave AI анализирует запрос…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                }
                                TextButton(onClick = onCancelAiThinking) {
                                    Text("Стоп", color = McRedstone, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Active Track Quick-Action Shortcut Strip (explicitly targets currently playing track!)
            val playingTrack = uiState.playbackState.currentTrack
            if (playingTrack != null) {
                val trackLabel = "${playingTrack.artist} - ${playingTrack.title}"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = playingTrack.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = { onSendAiPrompt("Переведи песню $trackLabel") },
                        shape = RoundedCornerShape(2.dp),
                        color = VibrantGreen.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "Перевод",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = VibrantGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        onClick = { onSendAiPrompt("История песни $trackLabel") },
                        shape = RoundedCornerShape(2.dp),
                        color = McDiamond.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "История",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = McDiamond,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        onClick = { onSendAiPrompt("Разбери текст песни $trackLabel") },
                        shape = RoundedCornerShape(2.dp),
                        color = McEnchantPurple.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "Разбор",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Bottom Multi-Line Minecraft Command Block Input Bar (with imePadding!)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = { promptInput = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text(
                                text = "Спроси о песне, вставь текст или опиши вайб…",
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(2.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (promptInput.isNotBlank() && !aiState.isThinking) {
                                    onSendAiPrompt(promptInput)
                                    promptInput = ""
                                    focusManager.clearFocus()
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = Color(0xFF1D2026),
                            focusedBorderColor = VibrantGreen,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    val isBusy = aiState.isThinking
                    val canSend = promptInput.isNotBlank() && !isBusy
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .minecraftPanel(
                                backgroundColor = when {
                                    isBusy -> McRedstone
                                    canSend -> VibrantGreen
                                    else -> Color(0xFF2A2D34)
                                },
                                lightBevel = when {
                                    isBusy -> Color(0xFFFF8A80)
                                    canSend -> Color(0xFF9BFF9F)
                                    else -> Color(0xFF454954)
                                },
                                bevelWidth = 2.dp
                            )
                            .clickable {
                                if (isBusy) {
                                    onCancelAiThinking()
                                } else if (promptInput.isNotBlank()) {
                                    onSendAiPrompt(promptInput)
                                    promptInput = ""
                                    focusManager.clearFocus()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isBusy) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                            contentDescription = if (isBusy) "Остановить" else "Отправить",
                            tint = when {
                                isBusy -> Color.White
                                canSend -> OnAccentBlack
                                else -> TextMuted
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        } else {
            // TAB 2: AI DJ + Taste DNA + Personalized Picks
            AiDjAndTasteTab(
                uiState = uiState,
                onLaunchAiDj = onLaunchAiDj,
                onPivotAiDjVibe = onPivotAiDjVibe,
                onSaveAiPlaylist = onSaveAiPlaylist,
                onTrackClick = onTrackClick,
                onPlayTrackList = onPlayTrackList,
                onToggleFavorite = onToggleFavorite,
                onDownloadTrack = onDownloadTrack,
                onCancelDownload = onCancelDownload,
                onRetryDownload = onRetryDownload,
                onAddToPlaylistClick = onAddToPlaylistClick,
                onAddToQueueClick = onAddToQueueClick
            )
        }
    }

    if (showGeminiDialog) {
        var keyDraft by remember(uiState.settings.geminiApiKey) {
            mutableStateOf(uiState.settings.geminiApiKey)
        }
        AlertDialog(
            onDismissRequest = { showGeminiDialog = false },
            shape = RoundedCornerShape(2.dp),
            containerColor = Color(0xFF1D2026),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = VibrantGreen)
                    Text("Подключить Gemini AI", color = Color.White)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "PulseWave AI уже бесплатно и без ключей:\n" +
                            "• быстро переводит песни и фразы (Google Translate + MyMemory)\n" +
                            "• находит историю песен и факты в Wikipedia\n" +
                            "• разбирает тексты с переводом припева и управляет Spotify.\n\n" +
                            "Если вставить ключ Google AI Studio (Gemini 2.5 Flash Thinking), дополнительно включится глубокое рассуждение, художественный перевод и свободный диалог на любые темы.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text("Gemini API Key (необязательно)") },
                        placeholder = { Text("AIza...") },
                        singleLine = true,
                        shape = RoundedCornerShape(2.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveGeminiKey(keyDraft)
                        showGeminiDialog = false
                    },
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack)
                ) {
                    Text("Сохранить", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    if (uiState.settings.geminiApiKey.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onSaveGeminiKey("")
                                showGeminiDialog = false
                            }
                        ) {
                            Text("Сбросить", color = McRedstone)
                        }
                    }
                    TextButton(onClick = { showGeminiDialog = false }) {
                        Text("Закрыть", color = TextSecondary)
                    }
                }
            }
        )
    }
}

@Composable
private fun AiWelcomeCard(
    currentTrack: Track?,
    onLaunchDj: () -> Unit,
    onQuickPrompt: (String) -> Unit
) {
    val trackQuery = currentTrack?.let { "${it.artist} - ${it.title}" }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minecraftPanel(
                backgroundColor = Color(0xFF1A2229),
                lightBevel = McEnchantPurple.copy(alpha = 0.72f),
                bevelWidth = 2.dp
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            McEnchantPurple.copy(alpha = 0.14f),
                            VibrantGreen.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MinecraftPixelBlockIcon(
                    type = McBlockArtType.ENCHANTING_TABLE,
                    size = 34.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Стол зачарований PulseWave AI",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White
                    )
                    Text(
                        text = "Переводы • История из Wikipedia • Разбор • ИИ-DJ",
                        style = MaterialTheme.typography.labelSmall,
                        color = McDiamond,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = "• Мгновенный построчный перевод любых песен и отдельных фраз (RU / KK / EN)\n" +
                    "• Реальная история создания треков, факты и биографии артистов из Wikipedia\n" +
                    "• Глубокий разбор текстов с переводом припева, образов и метафор\n" +
                    "• Включение песен, подбор похожих треков и сборка плейлистов Spotify",
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                color = Color.White.copy(alpha = 0.88f)
            )

            if (currentTrack != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minecraftSlot(
                            backgroundColor = Color(0xFF13171D),
                            bevelWidth = 1.5.dp
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AlbumArtwork(
                        title = currentTrack.title,
                        accentColorHex = currentTrack.accentColorHex,
                        secondaryColorHex = currentTrack.secondaryColorHex,
                        artworkUrl = currentTrack.artworkUrl,
                        modifier = Modifier.size(36.dp),
                        shape = RoundedCornerShape(2.dp),
                        iconSize = 16.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Сейчас играет",
                            style = MaterialTheme.typography.labelSmall,
                            color = VibrantGreen
                        )
                        Text(
                            text = "${currentTrack.title} — ${currentTrack.artist}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 4 Quick 1-Tap Enchanting Actions (2x2 Grid)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (trackQuery != null) {
                                onQuickPrompt("Переведи песню $trackQuery")
                            } else {
                                onQuickPrompt("Переведи песню Blinding Lights")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                        shape = RoundedCornerShape(2.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Перевод", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            if (trackQuery != null) {
                                onQuickPrompt("История песни $trackQuery")
                            } else {
                                onQuickPrompt("История песни Bohemian Rhapsody")
                            }
                        },
                        shape = RoundedCornerShape(2.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.HistoryEdu, contentDescription = null, tint = McDiamond, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("История", color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (trackQuery != null) {
                                onQuickPrompt("Разбери текст песни $trackQuery")
                            } else {
                                onQuickPrompt("Разбери текст Blinding Lights")
                            }
                        },
                        shape = RoundedCornerShape(2.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = McEnchantPurple, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Разбор", color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onLaunchDj,
                        shape = RoundedCornerShape(2.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = VibrantGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ИИ-DJ", color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

private fun buildCopyableMessageText(message: AiChatMessage): String {
    val parts = mutableListOf<String>()
    if (message.text.isNotBlank()) {
        parts += message.text.trim()
    }
    message.songTranslation?.let { tr ->
        val header = "${tr.songTitle} — ${tr.artistName} (${tr.sourceLangLabel} → ${tr.targetLangLabel})"
        val lines = tr.pairs.joinToString("\n") { "${it.original}\n→ ${it.translated}" }
        parts += listOfNotNull(header, tr.meaningSummary, lines).joinToString("\n\n")
    }
    message.songHistory?.let { hist ->
        parts += listOfNotNull(
            "${hist.songTitle} — ${hist.artistName}",
            hist.overview,
            hist.creationStory?.let { "История создания:\n$it" },
            hist.impactAndFacts?.let { "Успех и факты:\n$it" }
        ).joinToString("\n\n")
    }
    message.lyricsBreakdown?.let { br ->
        val chorus = br.chorusLines.mapIndexed { idx, line ->
            val translated = br.translatedChorusLines.getOrNull(idx)
            if (!translated.isNullOrBlank() && !translated.equals(line, ignoreCase = true)) {
                "«$line»\n→ $translated"
            } else {
                "«$line»"
            }
        }.joinToString("\n")
        parts += listOfNotNull(
            "${br.songTitle} — ${br.artistName}",
            "Главный смысл:\n${br.coreMeaning}",
            "Эмоциональная дуга:\n${br.emotionalArc}",
            chorus.takeIf { it.isNotBlank() }?.let { "Припев:\n$it" }
        ).joinToString("\n\n")
    }
    return parts.joinToString("\n\n").ifBlank { message.text }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiMessageBubble(
    message: AiChatMessage,
    currentTrackId: String?,
    onPlayTracks: (List<Track>) -> Unit,
    onPlaySingleTrack: (Track, List<Track>) -> Unit,
    onSavePlaylist: (String, String, Long, List<Track>) -> Unit,
    onDownloadTracks: (List<Track>, String) -> Unit,
    onAddToQueue: (List<Track>) -> Unit,
    onFollowUpClick: (String) -> Unit,
    onCopyMessage: (String) -> Unit = {}
) {
    if (message.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .minecraftPanel(
                        backgroundColor = VibrantGreen,
                        lightBevel = Color(0xFF9BFF9F),
                        darkBevel = Color(0xFF1B5E20),
                        bevelWidth = 2.dp
                    )
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = OnAccentBlack,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
        return
    }

    var expandedAll by remember(message.id) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .minecraftPanel(
                    backgroundColor = Color(0xFF1D2026),
                    bevelWidth = 2.dp
                )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = VibrantGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (message.poweredByGemini) "Gemini AI" else "PulseWave AI",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = VibrantGreen
                    )
                    if (!message.actionBadge.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(2.dp),
                            color = VibrantGreen.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = message.actionBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = VibrantGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .minecraftSlot(
                                backgroundColor = Color(0xFF15181E),
                                bevelWidth = 1.dp
                            )
                            .clickable { onCopyMessage(buildCopyableMessageText(message)) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Скопировать ответ",
                            tint = TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Collapsible AI Chain-of-Thought ("Ход мыслей ИИ")
                if (message.thinkingSteps.isNotEmpty() || !message.thinkingSummary.isNullOrBlank()) {
                    AiThinkingTraceBlock(
                        steps = message.thinkingSteps,
                        geminiThoughts = message.thinkingSummary,
                        poweredByGemini = message.poweredByGemini
                    )
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = Color.White
                )

                // Line-by-Line Song Translation Card
                message.songTranslation?.let { translation ->
                    SongTranslationCard(
                        translation = translation,
                        onPlayTrack = translation.track?.let { tr -> { onPlaySingleTrack(tr, listOf(tr)) } }
                    )
                }

                // Real Song History & Creation Backstory Card
                message.songHistory?.let { history ->
                    SongHistoryCard(
                        history = history,
                        onPlayTrack = history.track?.let { tr -> { onPlaySingleTrack(tr, listOf(tr)) } }
                    )
                }

                // Deep Lyrics Breakdown Card (plot, chorus + translation, metaphors/quotes, emotional arc, full lyrics)
                message.lyricsBreakdown?.let { breakdown ->
                    DeepLyricsBreakdownCard(
                        breakdown = breakdown,
                        onPlayTrack = breakdown.track?.let { tr -> { onPlaySingleTrack(tr, listOf(tr) + message.tracks) } }
                    )
                }

                // Expandable Full Lyrics Block (when user asks "Покажи полный текст")
                if (!message.expandableLyricsText.isNullOrBlank()) {
                    ExpandableFullLyricsBlock(lyricsText = message.expandableLyricsText)
                }

                // Embedded Taste DNA visual card
                message.tasteDna?.let { dna ->
                    TasteDnaCard(tasteDna = dna, compact = true)
                }

                // Embedded Track Analysis card
                message.trackAnalysis?.let { analysis ->
                    AiTrackAnalysisCard(analysis = analysis)
                }

                // Actionable Generated Playlist Card
                if (message.tracks.isNotEmpty()) {
                    val plTitle = message.suggestedPlaylistTitle ?: "ИИ-подборка"
                    val plDesc = message.suggestedPlaylistDescription ?: "Создано PulseWave AI"
                    val visibleTracks = if (expandedAll) message.tracks else message.tracks.take(4)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minecraftSlot(
                                backgroundColor = Color(0xFF16191F),
                                bevelWidth = 1.5.dp
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(message.suggestedAccentHex), Color(0xFF141414))
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = plTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${message.tracks.size} треков • $plDesc",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            visibleTracks.forEach { tr ->
                                val isPlayingThis = tr.id == currentTrackId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(2.dp))
                                        .clickable { onPlaySingleTrack(tr, message.tracks) }
                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AlbumArtwork(
                                        title = tr.title,
                                        accentColorHex = tr.accentColorHex,
                                        secondaryColorHex = tr.secondaryColorHex,
                                        artworkUrl = tr.artworkUrl,
                                        modifier = Modifier.size(40.dp),
                                        shape = RoundedCornerShape(2.dp),
                                        iconSize = 18.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tr.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isPlayingThis) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isPlayingThis) VibrantGreen else Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = tr.artist,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Включить",
                                        tint = if (isPlayingThis) VibrantGreen else TextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            if (message.tracks.size > 4) {
                                Text(
                                    text = if (expandedAll) "Свернуть список" else "Показать все ${message.tracks.size} треков",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = VibrantGreen,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(2.dp))
                                        .clickable { expandedAll = !expandedAll }
                                        .padding(vertical = 4.dp, horizontal = 4.dp)
                                )
                            }

                            // Real 1-Tap Action Strip: Play, Save to Library, Download, Queue
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                item {
                                    Button(
                                        onClick = { onPlayTracks(message.tracks) },
                                        colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                                        shape = RoundedCornerShape(2.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Включить", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                    }
                                }
                                item {
                                    OutlinedButton(
                                        onClick = { onSavePlaylist(plTitle, plDesc, message.suggestedAccentHex, message.tracks) },
                                        shape = RoundedCornerShape(2.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("В медиатеку", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                    }
                                }
                                item {
                                    OutlinedButton(
                                        onClick = { onDownloadTracks(message.tracks, plTitle) },
                                        shape = RoundedCornerShape(2.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.DownloadForOffline, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Скачать", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                    }
                                }
                                item {
                                    OutlinedButton(
                                        onClick = { onAddToQueue(message.tracks) },
                                        shape = RoundedCornerShape(2.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("В очередь", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Interactive Follow-Up Conversation Chips right below the bot message
        if (message.followUpPrompts.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                message.followUpPrompts.take(4).forEach { followUp ->
                    Box(
                        modifier = Modifier
                            .minecraftSlot(
                                backgroundColor = Color(0xFF17241E),
                                bevelWidth = 1.dp
                            )
                            .clickable { onFollowUpClick(followUp) }
                    ) {
                        Text(
                            text = followUp,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = VibrantGreen,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiThinkingTraceBlock(
    steps: List<String>,
    geminiThoughts: String?,
    poweredByGemini: Boolean
) {
    var expanded by remember(steps, geminiThoughts) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minecraftSlot(
                backgroundColor = Color(0xFF141B1E),
                bevelWidth = 1.5.dp
            )
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = null,
                        tint = VibrantGreen,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (poweredByGemini && !geminiThoughts.isNullOrBlank()) {
                            "Ход мыслей Gemini 2.5 Thinking"
                        } else {
                            "Ход мыслей ИИ (${steps.size} шаг.)"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = VibrantGreen
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (expanded) {
                Spacer(modifier = Modifier.height(6.dp))
                steps.forEachIndexed { idx, step ->
                    Text(
                        text = "${idx + 1}. $step",
                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 1.dp)
                    )
                }
                if (!geminiThoughts.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = geminiThoughts,
                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 17.sp),
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }
}

@Composable
fun SongTranslationCard(
    translation: SongTranslationResult,
    onPlayTrack: (() -> Unit)? = null
) {
    var showAll by remember(translation.songTitle, translation.pairs.size) { mutableStateOf(false) }
    val shownPairs = if (showAll || translation.pairs.size <= 8) translation.pairs else translation.pairs.take(8)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minecraftSlot(
                backgroundColor = Color(0xFF171A21),
                bevelWidth = 1.5.dp
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (translation.track != null) {
                    AlbumArtwork(
                        title = translation.songTitle,
                        accentColorHex = translation.track.accentColorHex,
                        secondaryColorHex = translation.track.secondaryColorHex,
                        artworkUrl = translation.track.artworkUrl,
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(2.dp),
                        iconSize = 20.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(VibrantGreen.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, tint = VibrantGreen, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = translation.songTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${translation.artistName} • ${translation.sourceLangLabel} → ${translation.targetLangLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VibrantGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onPlayTrack != null) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .minecraftPanel(
                                backgroundColor = VibrantGreen,
                                lightBevel = Color(0xFF9BFF9F),
                                darkBevel = Color(0xFF1B5E20),
                                bevelWidth = 1.5.dp
                            )
                            .clickable(onClick = onPlayTrack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Включить", tint = OnAccentBlack, modifier = Modifier.size(20.dp))
                    }
                }
            }

            if (!translation.meaningSummary.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(2.dp),
                    color = VibrantGreen.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = translation.meaningSummary,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shownPairs.forEach { pair ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = pair.original,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = pair.translated,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }
                }
            }

            if (translation.pairs.size > 8) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(2.dp))
                        .clickable { showAll = !showAll }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showAll) "Свернуть перевод" else "Показать весь перевод (${translation.pairs.size} стр.)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = VibrantGreen
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showAll) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = VibrantGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SongHistoryCard(
    history: SongHistoryCardData,
    onPlayTrack: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minecraftSlot(
                backgroundColor = Color(0xFF171A21),
                bevelWidth = 1.5.dp
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (history.track != null) {
                    AlbumArtwork(
                        title = history.songTitle,
                        accentColorHex = history.track.accentColorHex,
                        secondaryColorHex = history.track.secondaryColorHex,
                        artworkUrl = history.track.artworkUrl,
                        modifier = Modifier.size(46.dp),
                        shape = RoundedCornerShape(2.dp),
                        iconSize = 20.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(VibrantGreen.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.HistoryEdu, contentDescription = null, tint = VibrantGreen, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = history.songTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${history.artistName} • ${history.sourceLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VibrantGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onPlayTrack != null) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .minecraftPanel(
                                backgroundColor = VibrantGreen,
                                lightBevel = Color(0xFF9BFF9F),
                                darkBevel = Color(0xFF1B5E20),
                                bevelWidth = 1.5.dp
                            )
                            .clickable(onClick = onPlayTrack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Включить", tint = OnAccentBlack, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "О песне",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Text(
                    text = history.overview,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                    color = Color.White.copy(alpha = 0.9f)
                )
            }

            if (!history.creationStory.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(2.dp),
                    color = Color.White.copy(alpha = 0.05f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "История создания",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = VibrantGreen
                        )
                        Text(
                            text = history.creationStory,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
            }

            if (!history.impactAndFacts.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(2.dp),
                    color = Color.White.copy(alpha = 0.04f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Успех, чарты и факты",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = history.impactAndFacts,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeepLyricsBreakdownCard(
    breakdown: DeepLyricsBreakdown,
    onPlayTrack: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minecraftSlot(
                backgroundColor = Color(0xFF171A21),
                bevelWidth = 1.5.dp
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Song Header + optional Play button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (breakdown.track != null) {
                    AlbumArtwork(
                        title = breakdown.songTitle,
                        accentColorHex = breakdown.track.accentColorHex,
                        secondaryColorHex = breakdown.track.secondaryColorHex,
                        artworkUrl = breakdown.track.artworkUrl,
                        modifier = Modifier.size(46.dp),
                        shape = RoundedCornerShape(2.dp),
                        iconSize = 20.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = breakdown.songTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = breakdown.artistName,
                        style = MaterialTheme.typography.bodySmall,
                        color = VibrantGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onPlayTrack != null) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .minecraftPanel(
                                backgroundColor = VibrantGreen,
                                lightBevel = Color(0xFF9BFF9F),
                                darkBevel = Color(0xFF1B5E20),
                                bevelWidth = 1.5.dp
                            )
                            .clickable(onClick = onPlayTrack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Включить трек",
                            tint = OnAccentBlack,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (breakdown.vibeTags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    breakdown.vibeTags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(2.dp),
                            color = VibrantGreen.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = VibrantGreen,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // 1. Core Meaning
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Главный смысл",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Text(
                    text = breakdown.coreMeaning,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                    color = Color.White.copy(alpha = 0.9f)
                )
            }

            // 2. Emotional Arc
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Эмоциональная дуга",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Text(
                    text = breakdown.emotionalArc,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = TextSecondary
                )
            }

            // 3. Chorus & Key Quotes (+ automatic Russian translation when available)
            if (breakdown.chorusLines.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(2.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (breakdown.translatedChorusLines.isNotEmpty()) {
                                "Припев и перевод ключевых строк"
                            } else {
                                "Припев / ключевые строки"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = VibrantGreen
                        )
                        breakdown.chorusLines.forEachIndexed { idx, line ->
                            val translated = breakdown.translatedChorusLines.getOrNull(idx)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "«$line»",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                                if (!translated.isNullOrBlank() && !translated.equals(line, ignoreCase = true)) {
                                    Text(
                                        text = "→ $translated",
                                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                                        color = McDiamond
                                    )
                                }
                            }
                        }
                        breakdown.chorusMeaning?.let { meaning ->
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = meaning,
                                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // 4. Motifs & Metaphors with direct song quotes
            if (breakdown.motifs.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Образы и метафоры",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    breakdown.motifs.forEach { motif ->
                        Surface(
                            shape = RoundedCornerShape(2.dp),
                            color = Color.White.copy(alpha = 0.04f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = motif.themeTitle,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = VibrantGreen
                                )
                                Text(
                                    text = motif.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                motif.quotedLine?.let { quote ->
                                    Text(
                                        text = "Цитата: «$quote»",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (breakdown.structureSummary.isNotBlank()) {
                Text(
                    text = breakdown.structureSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            // Expandable Full Lyrics right inside the breakdown card
            if (!breakdown.fullCleanLyrics.isNullOrBlank()) {
                ExpandableFullLyricsBlock(lyricsText = breakdown.fullCleanLyrics)
            }
        }
    }
}

@Composable
private fun ExpandableFullLyricsBlock(lyricsText: String) {
    var expanded by remember(lyricsText) { mutableStateOf(false) }
    val lines = remember(lyricsText) { lyricsText.lines() }
    val shownText = if (expanded || lines.size <= 6) lyricsText else lines.take(6).joinToString("\n") + "\n…"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minecraftSlot(
                backgroundColor = Color(0xFF12151B),
                bevelWidth = 1.5.dp
            )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (expanded) "Свернуть текст песни" else "Показать полный текст (${lines.size} стр.)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = VibrantGreen
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = VibrantGreen,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = shownText,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                color = Color.White.copy(alpha = 0.86f)
            )
        }
    }
}

@Composable
private fun AiDjAndTasteTab(
    uiState: MainUiState,
    onLaunchAiDj: (AiMoodPreset?) -> Unit,
    onPivotAiDjVibe: () -> Unit,
    onSaveAiPlaylist: (String, String, Long, List<Track>) -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
    onPlayTrackList: (List<Track>, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRetryDownload: (Track) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onAddToQueueClick: (Track) -> Unit
) {
    val aiState = uiState.aiState
    val bundle = uiState.recommendationBundle

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. PulseWave AI DJ Hero Card
        item {
            val moodAccent = Color(aiState.activeDjMood?.accentColorHex ?: 0xFF55FF55L)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .minecraftPanel(
                        backgroundColor = Color(0xFF1A2229),
                        lightBevel = moodAccent.copy(alpha = 0.65f),
                        bevelWidth = 2.dp
                    )
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    moodAccent.copy(alpha = 0.24f),
                                    Color(0xFF14181D)
                                )
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .minecraftPanel(
                                    backgroundColor = VibrantGreen,
                                    lightBevel = Color(0xFF9BFF9F),
                                    darkBevel = Color(0xFF1B5E20),
                                    bevelWidth = 2.dp
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = OnAccentBlack,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PulseWave AI DJ",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                            Text(
                                text = aiState.activeDjMood?.titleRu ?: "Адаптивный микс под время суток и твой вкус",
                                style = MaterialTheme.typography.bodySmall,
                                color = VibrantGreen
                            )
                        }
                    }

                    Text(
                        text = aiState.djCommentary
                            ?: "Выбери настроение ниже или нажми «Запустить» — ИИ-Диджей соберёт живой сет из Spotify и твоих любимых исполнителей.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f)
                    )

                    // Mood preset selector
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AiMoodPreset.entries) { preset ->
                            val active = aiState.activeDjMood == preset
                            FilterChip(
                                selected = active,
                                onClick = { onLaunchAiDj(preset) },
                                label = { Text(preset.shortChip, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(preset.accentColorHex),
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.White.copy(alpha = 0.1f),
                                    labelColor = Color.White
                                ),
                                border = null,
                                shape = RoundedCornerShape(2.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onLaunchAiDj(aiState.activeDjMood) },
                            enabled = !aiState.isLoadingDj,
                            colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                            shape = RoundedCornerShape(2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (aiState.isLoadingDj) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = OnAccentBlack,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Подбираем сет…", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Запустить ИИ-DJ", fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = onPivotAiDjVibe,
                            enabled = !aiState.isLoadingDj,
                            shape = RoundedCornerShape(2.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Вайб", color = Color.White)
                        }
                    }

                    if (aiState.djTracks.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Сет ИИ-Диджея (${aiState.djTracks.size} тр.)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            TextButton(
                                onClick = {
                                    val preset = aiState.activeDjMood
                                    onSaveAiPlaylist(
                                        preset?.titleRu ?: "Сет PulseWave AI DJ",
                                        aiState.djCommentary ?: "Собрано ИИ-Диджеем",
                                        preset?.accentColorHex ?: 0xFF1ED760L,
                                        aiState.djTracks
                                    )
                                }
                            ) {
                                Text("Сохранить плейлист", color = VibrantGreen)
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(aiState.djTracks.take(10), key = { "dj_${it.id}" }) { tr ->
                                SquareTrackCard(
                                    track = tr,
                                    cardSizeDp = 114,
                                    downloadState = uiState.downloadStates[tr.id],
                                    onClick = { onTrackClick(tr, aiState.djTracks) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Musical Taste DNA Card
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                TasteDnaCard(tasteDna = aiState.tasteDna, compact = false)
            }
        }

        // 3. Personalized For You section
        if (bundle.forYou.isNotEmpty()) {
            val forYouTracks = bundle.forYou.map { it.track }
            item {
                SectionHeader(title = if (bundle.isColdStart) "Рекомендации каталога" else "ИИ-подборка для тебя")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onPlayTrackList(forYouTracks, false) },
                        colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                        shape = RoundedCornerShape(2.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.play))
                    }
                    OutlinedButton(
                        onClick = { onPlayTrackList(forYouTracks, true) },
                        shape = RoundedCornerShape(2.dp)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.shuffle))
                    }
                }
            }
            items(bundle.forYou.take(6), key = { "ai_fy_${it.track.id}" }) { rec ->
                RecommendedTrackRow(
                    rec = rec,
                    uiState = uiState,
                    queue = forYouTracks,
                    onTrackClick = onTrackClick,
                    onToggleFavorite = onToggleFavorite,
                    onDownloadTrack = onDownloadTrack,
                    onCancelDownload = onCancelDownload,
                    onRetryDownload = onRetryDownload,
                    onAddToPlaylistClick = onAddToPlaylistClick,
                    onAddToQueueClick = onAddToQueueClick
                )
            }
        }

        if (bundle.similarTracks.isNotEmpty()) {
            val similarTracks = bundle.similarTracks.map { it.track }
            item {
                SectionHeader(title = "Похожие композиции")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(bundle.similarTracks, key = { "ai_sim_${it.track.id}" }) { rec ->
                        SquareTrackCard(
                            track = rec.track,
                            cardSizeDp = 136,
                            downloadState = uiState.downloadStates[rec.track.id],
                            onClick = { onTrackClick(rec.track, similarTracks) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasteDnaCard(
    tasteDna: AiTasteDna,
    compact: Boolean = false
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minecraftPanel(
                backgroundColor = Color(0xFF1D2026),
                bevelWidth = 2.dp
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ДНК твоего вкуса",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Surface(
                    shape = RoundedCornerShape(2.dp),
                    color = VibrantGreen.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = tasteDna.listenerArchetype,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = VibrantGreen,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            // Metrics Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DnaMetricPill("Любимых", "${tasteDna.favoritesCount}", Modifier.weight(1f))
                DnaMetricPill("Энергия", "${tasteDna.avgEnergyPercent}%", Modifier.weight(1f))
                DnaMetricPill("Темп", "${tasteDna.avgTempoBpm}", Modifier.weight(1f))
                DnaMetricPill("Офлайн", "${tasteDna.downloadedCount}", Modifier.weight(1f))
            }

            if (tasteDna.topGenres.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tasteDna.topGenres.take(if (compact) 3 else 4).forEach { (genre, ratio) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(genre, style = MaterialTheme.typography.labelMedium, color = Color.White)
                                Text("${(ratio * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = VibrantGreen)
                            }
                            MinecraftXpProgressBar(
                                progress = ratio,
                                height = 8.dp,
                                segments = 14
                            )
                        }
                    }
                }
            }

            if (tasteDna.topArtists.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tasteDna.topArtists.take(5).forEach { artist ->
                        Box(
                            modifier = Modifier.minecraftSlot(
                                backgroundColor = Color(0xFF15181E),
                                bevelWidth = 1.dp
                            )
                        ) {
                            Text(
                                text = artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = tasteDna.summaryInsight,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun DnaMetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.minecraftSlot(
            backgroundColor = Color(0xFF15181E),
            bevelWidth = 1.5.dp
        ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiTrackAnalysisCard(
    analysis: AiTrackAnalysis
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minecraftSlot(
                backgroundColor = Color(0xFF171A21),
                bevelWidth = 1.5.dp
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                analysis.vibeTags.forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(2.dp),
                        color = VibrantGreen.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = VibrantGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = analysis.moodSummary,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White
            )
            Text(
                text = "Когда лучше слушать: ${analysis.bestTimeToListen}",
                style = MaterialTheme.typography.labelMedium,
                color = VibrantGreen
            )
            Text(
                text = analysis.lyricsInsight,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            if (!analysis.highlightLine.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(2.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "«${analysis.highlightLine}»",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RecommendedTrackRow(
    rec: RecommendedTrack,
    uiState: MainUiState,
    queue: List<Track>,
    onTrackClick: (Track, List<Track>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRetryDownload: (Track) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onAddToQueueClick: (Track) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        TrackRowItem(
            track = rec.track,
            isCurrent = uiState.playbackState.currentTrack?.id == rec.track.id,
            isFavorite = rec.track.id in uiState.favoriteTrackIds,
            downloadState = uiState.downloadStates[rec.track.id],
            onClick = { onTrackClick(rec.track, queue) },
            onToggleFavorite = { onToggleFavorite(rec.track.id) },
            onDownloadClick = { onDownloadTrack(rec.track) },
            onCancelDownloadClick = { onCancelDownload(rec.track.id) },
            onRetryDownloadClick = { onRetryDownload(rec.track) },
            onAddToPlaylistClick = { onAddToPlaylistClick(rec.track) },
            onAddToQueueClick = { onAddToQueueClick(rec.track) },
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Text(
            text = "• ${rec.reason}",
            style = MaterialTheme.typography.labelSmall,
            color = VibrantGreen.copy(alpha = 0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 76.dp, end = 16.dp, bottom = 4.dp)
        )
    }
}
