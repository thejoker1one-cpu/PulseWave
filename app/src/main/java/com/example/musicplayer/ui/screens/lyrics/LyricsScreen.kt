package com.example.musicplayer.ui.screens.lyrics

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicplayer.R
import com.example.musicplayer.data.remote.LrclibResponseParser
import com.example.musicplayer.data.remote.LyricsSearchCandidate
import com.example.musicplayer.domain.model.PlaybackState
import com.example.musicplayer.domain.model.TrackLyrics
import com.example.musicplayer.domain.usecase.LrcParser
import com.example.musicplayer.ui.components.MinecraftXpProgressBar
import com.example.musicplayer.ui.components.minecraftPanel
import com.example.musicplayer.ui.theme.OnAccentBlack
import com.example.musicplayer.ui.theme.TextSecondary
import com.example.musicplayer.ui.theme.VibrantGreen
import com.example.musicplayer.utils.TimeFormatter

data class LyricsUiState(
    val trackId: String? = null,
    val lyrics: TrackLyrics? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val searchCandidates: List<LyricsSearchCandidate> = emptyList(),
    val isSearchingCandidates: Boolean = false
)

/**
 * Computes a rich Spotify-style canvas color from the track's accent color so lyrics
 * always remain crisp, legible, and atmospheric.
 */
fun spotifyLyricsCanvasColor(accentColorHex: Long?): Color {
    val raw = accentColorHex?.let { Color(it) } ?: Color(0xFF1B5E20)
    return lerp(raw, Color(0xFF121212), 0.36f)
}

@Composable
fun SpotifyIntroBeatDots(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "spotify_intro_dots")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(0, 180, 360).forEach { delayMs ->
            val alpha by infinite.animateFloat(
                initialValue = 0.28f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 650, delayMillis = delayMs),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot_alpha_$delayMs"
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(VibrantGreen.copy(alpha = alpha))
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsScreen(
    playbackState: PlaybackState,
    lyricsUiState: LyricsUiState,
    onBack: () -> Unit,
    onRetryFetch: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSaveManualLyrics: (String, Long) -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onStampLineTimestamp: (Int, Long) -> Unit,
    onSearchLyricsCandidates: (String) -> Unit = {},
    onApplyLyricsCandidate: (LyricsSearchCandidate) -> Unit = {}
) {
    val track = playbackState.currentTrack
    val lyrics = lyricsUiState.lyrics

    var isManualSyncMode by remember { mutableStateOf(false) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var fontScale by remember { mutableFloatStateOf(1.0f) }

    val listState = rememberLazyListState()
    val parsed = remember(lyrics?.rawText) { LrcParser.parse(lyrics?.rawText) }
    val activeLineIndex = remember(parsed.lines, playbackState.positionMs, lyrics?.offsetMs) {
        if (parsed.isSynced) {
            LrcParser.findActiveLineIndex(
                lines = parsed.lines,
                positionMs = playbackState.positionMs,
                offsetMs = lyrics?.offsetMs ?: 0L
            )
        } else {
            -1
        }
    }

    // Smooth Spotify-style auto-centering scroll on active lyric line
    LaunchedEffect(activeLineIndex) {
        if (activeLineIndex >= 0 && !isManualSyncMode) {
            listState.animateScrollToItem(
                index = (activeLineIndex - 1).coerceAtLeast(0),
                scrollOffset = 0
            )
        }
    }

    val canvasTop = spotifyLyricsCanvasColor(track?.accentColorHex)
    val canvasBottom = lerp(canvasTop, Color.Black, 0.42f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors = listOf(canvasTop, canvasBottom)))
    ) {
        // Minimalist Spotify Lyrics Top Bar: close chevron, centered track title/artist, overflow menu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.back),
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = track?.title ?: stringResource(R.string.lyrics),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (track != null) {
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box {
                IconButton(onClick = { showMoreMenu = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Параметры текста",
                        tint = Color.White
                    )
                }
                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false }
                ) {
                    if (track != null && !track.isDemo) {
                        DropdownMenuItem(
                            text = { Text("Найти субтитры (LRCLIB)") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                showSearchSheet = true
                                val (cleanTitle, _) = LrclibResponseParser.cleanQueryMetadata(track.title, track.artist)
                                onSearchLyricsCandidates(cleanTitle)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Редактировать текст / LRC") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                showEditorSheet = true
                            }
                        )
                        if (lyrics != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(if (isManualSyncMode) "Завершить синхронизацию" else "Ручная синхронизация")
                                },
                                leadingIcon = { Icon(Icons.Rounded.Sync, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    isManualSyncMode = !isManualSyncMode
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Размер шрифта (${(fontScale * 100).toInt()}%)") },
                            leadingIcon = { Icon(Icons.Rounded.FormatSize, contentDescription = null) },
                            onClick = {
                                fontScale = when {
                                    fontScale < 1.0f -> 1.0f
                                    fontScale < 1.2f -> 1.2f
                                    else -> 0.85f
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Обновить из LRCLIB") },
                            leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onRetryFetch()
                            }
                        )
                    }
                }
            }
        }

        // Manual Sync Control Strip
        if (isManualSyncMode && lyrics != null && track != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.35f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Нажмите на строку, чтобы привязать к ${TimeFormatter.formatDuration(playbackState.positionMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Сдвиг: ${lyrics.offsetMs} мс",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { onAdjustOffset(lyrics.offsetMs - 250L) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) { Text("-250мс", color = Color.White) }
                            OutlinedButton(
                                onClick = { onAdjustOffset(0L) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) { Text("0", color = Color.White) }
                            OutlinedButton(
                                onClick = { onAdjustOffset(lyrics.offsetMs + 250L) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) { Text("+250мс", color = Color.White) }
                        }
                    }
                }
            }
        }

        // Main Spotify-style Lyrics Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                track == null -> {
                    EmptyLyricsView(
                        title = stringResource(R.string.no_track_selected),
                        subtitle = "Включите любую песню, чтобы увидеть субтитры.",
                        showActions = false,
                        onSearchOnline = {},
                        onAddManual = {}
                    )
                }

                lyricsUiState.isLoading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = Color.White)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Загрузка субтитров…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                lyrics == null || parsed.isEmpty -> {
                    EmptyLyricsView(
                        title = "Субтитры не найдены автоматически",
                        subtitle = lyricsUiState.errorMessage
                            ?: "Найдите субтитры по названию в LRCLIB или вставьте свой текст LRC.",
                        showActions = !track.isDemo,
                        onSearchOnline = {
                            showSearchSheet = true
                            val (cleanTitle, _) = LrclibResponseParser.cleanQueryMetadata(track.title, track.artist)
                            onSearchLyricsCandidates(cleanTitle)
                        },
                        onAddManual = { showEditorSheet = true }
                    )
                }

                isManualSyncMode -> {
                    val rawLines = remember(lyrics.rawText) { lyrics.rawText.lines().filter { it.isNotBlank() } }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(rawLines) { index, rawLine ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Black.copy(alpha = 0.25f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onStampLineTimestamp(index, playbackState.positionMs) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = rawLine,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                parsed.isSynced -> {
                    val isBeforeFirstLine = activeLineIndex == -1 && parsed.lines.isNotEmpty()
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 42.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp)
                    ) {
                        if (isBeforeFirstLine && playbackState.isPlaying) {
                            item(key = "intro_dots") {
                                SpotifyIntroBeatDots(modifier = Modifier.padding(bottom = 8.dp))
                            }
                        }
                        itemsIndexed(parsed.lines, key = { idx, line -> "${idx}_${line.timestampMs}" }) { index, line ->
                            val isActive = index == activeLineIndex
                            val isPast = activeLineIndex >= 0 && index < activeLineIndex

                            val targetColor = when {
                                isActive -> Color.White
                                isPast -> Color.White.copy(alpha = 0.45f)
                                else -> Color.Black.copy(alpha = 0.48f)
                            }
                            val animatedColor by animateColorAsState(
                                targetValue = targetColor,
                                animationSpec = tween(durationMillis = 240),
                                label = "lyric_color"
                            )
                            val targetSize = (if (isActive) 26f else 22f) * fontScale
                            val animatedFontSize by animateFloatAsState(
                                targetValue = targetSize,
                                animationSpec = tween(durationMillis = 220),
                                label = "lyric_size"
                            )

                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = animatedFontSize.sp,
                                    lineHeight = (animatedFontSize + 9f).sp
                                ),
                                color = animatedColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSeekTo(line.timestampMs) }
                                    .padding(vertical = 4.dp)
                            )
                        }
                        item {
                            Spacer(modifier = Modifier.height(72.dp))
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        itemsIndexed(parsed.plainLines) { _, line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (22f * fontScale).sp,
                                    lineHeight = (31f * fontScale).sp
                                ),
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }
        }

        // Spotify-Style Bottom Scrubbable Playback Bar inside Lyrics
        if (track != null) {
            val dur = playbackState.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(1L)
            var isDragging by remember(track.id) { mutableStateOf(false) }
            var dragFraction by remember(track.id) { mutableFloatStateOf(0f) }
            val liveFraction = (playbackState.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            val sliderVal = if (isDragging) dragFraction else liveFraction
            val shownPos = if (isDragging) (dragFraction * dur).toLong() else playbackState.positionMs

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.25f))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MinecraftXpProgressBar(
                    progress = sliderVal,
                    height = 8.dp,
                    segments = 16
                )
                Slider(
                    value = sliderVal,
                    onValueChange = {
                        isDragging = true
                        dragFraction = it
                    },
                    onValueChangeFinished = {
                        if (isDragging) {
                            onSeekTo((dragFraction * dur).toLong())
                            isDragging = false
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = VibrantGreen,
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = TimeFormatter.formatDuration(shownPos),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Text(
                        text = TimeFormatter.formatDuration(dur),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .minecraftPanel(
                            backgroundColor = VibrantGreen,
                            lightBevel = Color(0xFF9BFF9F),
                            darkBevel = Color(0xFF1E7E26),
                            bevelWidth = 2.5.dp
                        )
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (playbackState.isPlaying) R.string.pause else R.string.play),
                        tint = OnAccentBlack,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    // Interactive LRCLIB Search Sheet (lets user pick synced subtitles in 1 tap!)
    if (showSearchSheet && track != null) {
        val initialQuery = remember(track.id) {
            LrclibResponseParser.cleanQueryMetadata(track.title, track.artist).first
        }
        var queryText by remember(track.id) { mutableStateOf(initialQuery) }
        ModalBottomSheet(
            onDismissRequest = { showSearchSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Поиск субтитров (LRCLIB)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = queryText,
                        onValueChange = { queryText = it },
                        placeholder = { Text("Название песни или артист…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = { onSearchLyricsCandidates(queryText) },
                        enabled = queryText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = VibrantGreen, contentColor = OnAccentBlack),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    }
                }

                if (lyricsUiState.isSearchingCandidates) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = VibrantGreen)
                    }
                } else if (lyricsUiState.searchCandidates.isEmpty()) {
                    Text(
                        text = "Ничего не найдено. Попробуйте сократить запрос (только название песни).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(lyricsUiState.searchCandidates, key = { it.id }) { candidate ->
                            Surface(
                                onClick = {
                                    onApplyLyricsCandidate(candidate)
                                    showSearchSheet = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = candidate.trackName.ifBlank { "Без названия" },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${candidate.artistName} • ${TimeFormatter.formatDuration(candidate.durationSec * 1000L)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (candidate.hasSynced) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = VibrantGreen.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = "LRC",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VibrantGreen,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Manual LRC / Plain Lyrics Editor Sheet
    if (showEditorSheet && track != null) {
        var editorText by remember(lyrics?.rawText) { mutableStateOf(lyrics?.rawText.orEmpty()) }
        ModalBottomSheet(
            onDismissRequest = { showEditorSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Редактор текста / LRC",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Вставьте текст песни или формат LRC [00:12.00]. Сохраняется локально на устройстве.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = editorText,
                    onValueChange = { editorText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    placeholder = { Text("[00:10.00] Первая строка\n[00:15.50] Вторая строка") },
                    shape = RoundedCornerShape(12.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { showEditorSheet = false }) {
                        Text("Отмена")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSaveManualLyrics(editorText, lyrics?.offsetMs ?: 0L)
                            showEditorSheet = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VibrantGreen,
                            contentColor = OnAccentBlack
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text("Сохранить")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun EmptyLyricsView(
    title: String,
    subtitle: String,
    showActions: Boolean,
    onSearchOnline: () -> Unit,
    onAddManual: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Lyrics,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.8f),
            textAlign = TextAlign.Center
        )
        if (showActions) {
            Spacer(modifier = Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onSearchOnline,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VibrantGreen,
                        contentColor = OnAccentBlack
                    ),
                    shape = RoundedCornerShape(2.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Найти субтитры")
                }
                OutlinedButton(
                    onClick = onAddManual,
                    shape = RoundedCornerShape(2.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Вставить LRC", color = Color.White)
                }
            }
        }
    }
}
