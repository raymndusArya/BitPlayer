package com.example.myapplication.ui.player

import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.myapplication.core.formatTime
import com.example.myapplication.ui.components.CoverImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun PlayerScreen(
    onBack: () -> Unit,
    viewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory)
) {
    val state by viewModel.state.collectAsState()
    val isFavorite by viewModel.isFavorite.collectAsState()
    val song = state.currentSong

    val context = LocalContext.current
    val density = LocalDensity.current
    val dismissThreshold = with(density) { 120.dp.toPx() }
    var verticalDragOffset by remember { mutableFloatStateOf(0f) }
    var showQueue by remember { mutableStateOf(false) }
    var targetColor by remember { mutableStateOf(Color(0xFF861735)) }

    LaunchedEffect(song?.albumArtUri) {
        targetColor = extractColor(context, song?.albumArtUri) ?: Color(0xFF861735)
    }
    val bgColor by animateColorAsState(targetColor, label = "bg")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(bgColor, Color(0xFF35101D), Color(0xFF14070C))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .offset { IntOffset(0, verticalDragOffset.roundToInt()) }
                .pointerInput(onBack) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (verticalDragOffset >= dismissThreshold) {
                                onBack()
                            } else {
                                verticalDragOffset = 0f
                            }
                        },
                        onDragCancel = { verticalDragOffset = 0f },
                        onVerticalDrag = { change, dragAmount ->
                            if (dragAmount > 0f || verticalDragOffset > 0f) {
                                change.consume()
                                verticalDragOffset =
                                    (verticalDragOffset + dragAmount).coerceAtLeast(0f)
                            }
                        }
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.KeyboardArrowDown, "Tutup", tint = Color.White)
                }
                Text(
                    text = "SEDANG DIPUTAR",
                    modifier = Modifier.weight(1f),
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                IconButton(
                    onClick = { showQueue = true },
                    enabled = state.queue.isNotEmpty()
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = "Lihat antrean"
                    )
                }
            }

            if (song == null) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Belum ada lagu yang diputar",
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
                return@Column
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val artworkSize = minOf(maxWidth, maxHeight)
                CoverImage(
                    uri = song.albumArtUri,
                    modifier = Modifier
                        .size(artworkSize)
                        .clip(RoundedCornerShape(18.dp))
                )
            }

            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        song.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        song.artist,
                        color = Color.White.copy(alpha = 0.68f),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                CircleButton(
                    icon = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                    description = "Favorit",
                    onClick = viewModel::toggleFavorite
                )
            }

            Spacer(Modifier.height(16.dp))
            SeekBar(
                position = state.position,
                duration = state.duration,
                onSeek = viewModel::seekTo
            )

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = viewModel::previous, modifier = Modifier.size(60.dp)) {
                    Icon(
                        Icons.Default.SkipPrevious,
                        "Sebelumnya",
                        tint = Color.White,
                        modifier = Modifier.size(42.dp)
                    )
                }
                IconButton(
                    onClick = viewModel::togglePlayPause,
                    modifier = Modifier
                        .size(76.dp)
                        .background(Color.White, CircleShape)
                ) {
                    Icon(
                        if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        if (state.isPlaying) "Jeda" else "Putar",
                        tint = Color(0xFF541326),
                        modifier = Modifier.size(48.dp)
                    )
                }
                IconButton(onClick = viewModel::next, modifier = Modifier.size(60.dp)) {
                    Icon(
                        Icons.Default.SkipNext,
                        "Berikutnya",
                        tint = Color.White,
                        modifier = Modifier.size(42.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = viewModel::toggleShuffle) {
                    Icon(
                        Icons.Default.Shuffle,
                        "Acak",
                        tint = Color.White.copy(alpha = if (state.shuffle) 1f else 0.55f)
                    )
                }
                IconButton(onClick = viewModel::cycleRepeat) {
                    Icon(
                        if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne
                        else Icons.Default.Repeat,
                        "Ulangi",
                        tint = Color.White.copy(
                            alpha = if (state.repeatMode == Player.REPEAT_MODE_OFF) 0.55f else 1f
                        )
                    )
                }
            }

            if (showQueue) {
                ModalBottomSheet(onDismissRequest = { showQueue = false }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 24.dp)
                    ) {
                        Text(
                            text = "Antrean putar",
                            modifier = Modifier.padding(horizontal = 24.dp),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${state.queue.size} lagu · " +
                                    if (state.shuffle) "Urutan acak" else "Urutan normal",
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 520.dp),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            itemsIndexed(
                                items = state.queue,
                                key = { index, queuedSong -> "$index:${queuedSong.id}" }
                            ) { index, queuedSong ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        modifier = Modifier.width(32.dp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = queuedSong.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (
                                                queuedSong.id == song?.id
                                            ) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                        Text(
                                            text = queuedSong.artist,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    if (queuedSong.id == song?.id) {
                                        Text(
                                            text = "SEDANG DIPUTAR",
                                            color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CircleButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(44.dp)
            .background(Color.White.copy(0.2f), CircleShape)
    ) {
        Icon(icon, description, tint = Color.White)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeekBar(position: Long, duration: Long, onSeek: (Long) -> Unit) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    val progress = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val shown = if (dragging) dragValue else progress
    val shownMs = (shown * duration).toLong()

    Slider(
        value = shown,
        onValueChange = { dragging = true; dragValue = it },
        onValueChangeFinished = {
            onSeek((dragValue * duration).toLong())
            dragging = false
        },
        colors = SliderDefaults.colors(
            thumbColor = Color(0xFFFFA0B1),
            activeTrackColor = Color(0xFFFFA0B1),
            inactiveTrackColor = Color(0xFFFFA0B1).copy(alpha = 0.3f)
        )
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatTime(shownMs), color = Color.White.copy(0.6f),
            style = MaterialTheme.typography.bodySmall)
        Text("-" + formatTime((duration - shownMs).coerceAtLeast(0)),
            color = Color.White.copy(0.6f), style = MaterialTheme.typography.bodySmall)
    }
}

private suspend fun extractColor(context: android.content.Context, uri: Uri?): Color? {
    if (uri == null) return null
    return withContext(Dispatchers.IO) {
        val request = ImageRequest.Builder(context)
            .data(uri)
            .allowHardware(false)        // Palette butuh bitmap software
            .size(128)                   // kecil saja, cukup untuk ambil warna
            .build()
        val result = Coil.imageLoader(context).execute(request) as? SuccessResult
        val bitmap = (result?.drawable as? BitmapDrawable)?.bitmap ?: return@withContext null
        val palette = Palette.from(bitmap).generate()
        val rgb = palette.getDarkMutedColor(
            palette.getDarkVibrantColor(palette.getDominantColor(0))
        )
        if (rgb == 0) null else Color(rgb)
    }
}