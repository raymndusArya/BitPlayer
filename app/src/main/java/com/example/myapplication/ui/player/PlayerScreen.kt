package com.example.myapplication.ui.player

import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    viewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory)
) {
    val state by viewModel.state.collectAsState()
    val isFavorite by viewModel.isFavorite.collectAsState()
    val song = state.currentSong

    val context = LocalContext.current
    var targetColor by remember { mutableStateOf(Color(0xFF2A2A2A)) }

    LaunchedEffect(song?.albumArtUri) {
        targetColor = extractColor(context, song?.albumArtUri) ?: Color(0xFF2A2A2A)
    }
    val bgColor by animateColorAsState(targetColor, label = "bg")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgColor, Color.Black)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Default.KeyboardArrowDown, "Tutup", tint = Color.White)
        }

        if (song == null) {
            Spacer(Modifier.weight(1f))
            Text("Belum ada lagu yang diputar", color = Color.White.copy(0.7f))
            Spacer(Modifier.weight(1f))
            return@Column
        }

        Spacer(Modifier.weight(1f))
        CoverImage(
            uri = song.albumArtUri,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
        )
        Spacer(Modifier.height(32.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    song.artist,
                    color = Color.White.copy(0.65f),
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

        Spacer(Modifier.weight(1f))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = viewModel::toggleShuffle) {
                Icon(
                    Icons.Default.Shuffle, "Acak",
                    tint = Color.White.copy(if (state.shuffle) 1f else 0.5f)
                )
            }
            IconButton(onClick = viewModel::previous, modifier = Modifier.size(64.dp)) {
                Icon(Icons.Default.SkipPrevious, "Sebelumnya",
                    tint = Color.White, modifier = Modifier.size(40.dp))
            }
            IconButton(onClick = viewModel::togglePlayPause, modifier = Modifier.size(80.dp)) {
                Icon(
                    if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    if (state.isPlaying) "Jeda" else "Putar",
                    tint = Color.White, modifier = Modifier.size(56.dp)
                )
            }
            IconButton(onClick = viewModel::next, modifier = Modifier.size(64.dp)) {
                Icon(Icons.Default.SkipNext, "Berikutnya",
                    tint = Color.White, modifier = Modifier.size(40.dp))
            }
            IconButton(onClick = viewModel::cycleRepeat) {
                Icon(
                    if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne
                    else Icons.Default.Repeat,
                    "Ulangi",
                    tint = Color.White.copy(if (state.repeatMode == Player.REPEAT_MODE_OFF) 0.5f else 1f)
                )
            }
        }
        Spacer(Modifier.height(24.dp))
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
            thumbColor = Color.White,
            activeTrackColor = Color.White,
            inactiveTrackColor = Color.White.copy(0.3f)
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