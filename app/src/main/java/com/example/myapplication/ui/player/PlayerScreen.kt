package com.example.myapplication.ui.player

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import com.example.myapplication.core.CoverLoader
import com.example.myapplication.core.formatTime
import com.example.myapplication.model.Song
import com.example.myapplication.playback.PlayerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    viewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory)
) {
    val state by viewModel.state.collectAsState()
    val isFavorite by viewModel.isFavorite.collectAsState()

    PlayerContent(
        state = state,
        isFavorite = isFavorite,
        onBack = onBack,
        onTogglePlayPause = viewModel::togglePlayPause,
        onNext = viewModel::next,
        onPrevious = viewModel::previous,
        onSeek = viewModel::seekTo,
        onToggleShuffle = viewModel::toggleShuffle,
        onCycleRepeat = viewModel::cycleRepeat,
        onToggleFavorite = viewModel::toggleFavorite
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerContent(
    state: PlayerState,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val song = state.currentSong
    val context = LocalContext.current
    val density = LocalDensity.current
    val dismissThreshold = with(density) { 120.dp.toPx() }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var showQueue by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    val coverBitmap by produceState<Bitmap?>(initialValue = null, song?.contentUri) {
        value = song?.contentUri?.let { CoverLoader.load(context, it) }
    }

    var coverColor by remember(song?.id) { mutableStateOf(fallbackCoverColor(song?.id)) }
    LaunchedEffect(coverBitmap, song?.id) {
        coverColor = coverBitmap?.let { extractCoverColor(it) } ?: fallbackCoverColor(song?.id)
    }
    val animatedColor by animateColorAsState(
        targetValue = coverColor,
        animationSpec = tween(durationMillis = 600),
        label = "cover-color"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        PlayerBackground(color = animatedColor)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .offset { IntOffset(0, dragOffset.roundToInt()) }
                .pointerInput(dismissThreshold) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragOffset >= dismissThreshold) {
                                onBack()
                            } else {
                                dragOffset = 0f
                            }
                        },
                        onDragCancel = { dragOffset = 0f },
                        onVerticalDrag = { change, amount ->
                            if (amount > 0f || dragOffset > 0f) {
                                change.consume()
                                dragOffset = (dragOffset + amount).coerceAtLeast(0f)
                            }
                        }
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DragHandle()

            if (song == null) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada lagu yang diputar",
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
            } else {
                AlbumArt(
                    bitmap = coverBitmap,
                    isPlaying = state.isPlaying,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                )

                Spacer(Modifier.height(20.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                ) {
                    TrackInfo(
                        title = song.title,
                        artist = song.artist,
                        isFavorite = isFavorite,
                        onToggleFavorite = onToggleFavorite
                    )

                    Spacer(Modifier.height(18.dp))

                    AppleSeekBar(
                        position = state.position,
                        duration = state.duration,
                        onSeek = onSeek
                    )

                    Spacer(Modifier.height(6.dp))

                    PlayerControls(
                        isPlaying = state.isPlaying,
                        onPrevious = onPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = onNext
                    )

                    Spacer(Modifier.height(10.dp))

                    BottomActions(
                        shuffle = state.shuffle,
                        repeatMode = state.repeatMode,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeat = onCycleRepeat,
                        onOpenQueue = { showQueue = true }
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = Build.MODEL,
                        modifier = Modifier.fillMaxWidth(),
                        color = Color.White.copy(alpha = 0.4f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        if (showQueue) {
            QueueSheet(
                queue = state.queue,
                currentSongId = song?.id,
                onDismiss = { showQueue = false }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(
    queue: List<Song>,
    currentSongId: Long?,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Antrean putar",
                modifier = Modifier.padding(horizontal = 24.dp),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${queue.size} lagu",
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 13.sp
            )

            if (queue.isEmpty()) {
                Text(
                    text = "Antrean masih kosong",
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 14.sp
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    itemsIndexed(
                        items = queue,
                        key = { index, queued -> "$index:${queued.id}" }
                    ) { index, queued ->
                        val isCurrent = queued.id == currentSongId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${index + 1}",
                                modifier = Modifier.width(32.dp),
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 13.sp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = queued.title,
                                    color = Color.White.copy(alpha = if (isCurrent) 1f else 0.9f),
                                    fontSize = 15.sp,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold
                                    else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = queued.artist,
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isCurrent) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Sedang diputar",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerBackground(color: Color) {
    val bottom = scaleBrightness(color, 0.35f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(Brush.verticalGradient(listOf(color, bottom)))
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(color.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.02f),
                        radius = size.maxDimension * 0.85f
                    )
                )
            }
    )
}

@Composable
private fun DragHandle() {
    Box(
        modifier = Modifier
            .padding(top = 8.dp, bottom = 12.dp)
            .size(width = 36.dp, height = 5.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.4f))
    )
}

@Composable
private fun AlbumArt(
    bitmap: Bitmap?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.88f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "album-scale"
    )

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight).coerceAtLeast(0.dp)

        Box(
            modifier = Modifier
                .size(side)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = 24.dp,
                    shape = RoundedCornerShape(12.dp),
                    clip = false,
                    ambientColor = Color.Black,
                    spotColor = Color.Black
                )
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.size(64.dp)
                )
            }
        }
    }
}

@Composable
private fun TrackInfo(
    title: String,
    artist: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = artist,
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(12.dp))

        RoundActionButton(
            icon = if (isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
            description = "Favorite",
            active = isFavorite,
            onClick = onToggleFavorite
        )

        Spacer(Modifier.width(10.dp))

        RoundActionButton(
            icon = Icons.Default.MoreHoriz,
            description = "Other Options",
            onClick = {}
        )
    }
}

@Composable
private fun RoundActionButton(
    icon: ImageVector,
    description: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.2f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = Color.White.copy(alpha = if (active) 1f else 0.9f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun AppleSeekBar(
    position: Long,
    duration: Long,
    onSeek: (Long) -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    val progress = if (duration > 0) {
        (position.toFloat() / duration).coerceIn(0f, 1f)
    } else {
        0f
    }
    val shown = if (dragging) dragValue else progress
    val shownMs = (shown * duration).toLong()
    val trackHeight by animateDpAsState(
        targetValue = if (dragging) 10.dp else 6.dp,
        label = "seek-height"
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(duration) {
                if (duration <= 0L) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dragging = true
                    dragValue = (down.position.x / size.width).coerceIn(0f, 1f)

                    var change = down
                    do {
                        val event = awaitPointerEvent()
                        change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.pressed) {
                            dragValue = (change.position.x / size.width).coerceIn(0f, 1f)
                            change.consume()
                        }
                    } while (change.pressed)

                    dragging = false
                    onSeek((dragValue * duration).toLong())
                }
            }
    ) {
        val h = trackHeight.toPx()
        val top = (size.height - h) / 2f
        val radius = CornerRadius(h / 2f)

        drawRoundRect(
            color = Color.White.copy(alpha = 0.3f),
            topLeft = Offset(0f, top),
            size = Size(size.width, h),
            cornerRadius = radius
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.9f),
            topLeft = Offset(0f, top),
            size = Size(size.width * shown, h),
            cornerRadius = radius
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = formatTime(shownMs),
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp
        )
        Text(
            text = "-" + formatTime((duration - shownMs).coerceAtLeast(0L)),
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp
        )
    }
}

@Composable
private fun PlayerControls(
    isPlaying: Boolean,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.size(64.dp)) {
            Icon(
                imageVector = Icons.Default.FastRewind,
                contentDescription = "Sebelumnya",
                tint = Color.White,
                modifier = Modifier.size(40.dp)
            )
        }

        IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(88.dp)) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Jeda" else "Putar",
                tint = Color.White,
                modifier = Modifier.size(72.dp)
            )
        }

        IconButton(onClick = onNext, modifier = Modifier.size(64.dp)) {
            Icon(
                imageVector = Icons.Default.FastForward,
                contentDescription = "Berikutnya",
                tint = Color.White,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}

@Composable
private fun BottomActions(
    shuffle: Boolean,
    repeatMode: Int,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQueue: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BottomActionIcon(
            icon = Icons.Default.Shuffle,
            description = "Acak",
            active = shuffle,
            onClick = onToggleShuffle
        )
        BottomActionIcon(
            icon = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne
            else Icons.Default.Repeat,
            description = "Ulangi",
            active = repeatMode != Player.REPEAT_MODE_OFF,
            onClick = onCycleRepeat
        )
        BottomActionIcon(
            icon = Icons.AutoMirrored.Filled.QueueMusic,
            description = "Antrean",
            active = false,
            onClick = onOpenQueue
        )
    }
}

@Composable
private fun BottomActionIcon(
    icon: ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = Color.White.copy(alpha = if (active) 1f else 0.6f),
            modifier = Modifier.size(24.dp)
        )
    }
}

/* ---------- Warna cover ---------- */

private suspend fun extractCoverColor(bitmap: Bitmap): Color? = withContext(Dispatchers.Default) {
    val source = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        bitmap.config == Bitmap.Config.HARDWARE
    ) {
        bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return@withContext null
    } else {
        bitmap
    }

    val small = Bitmap.createScaledBitmap(source, 64, 64, true)
    val palette = Palette.from(small).generate()
    val swatch = palette.vibrantSwatch
        ?: palette.mutedSwatch
        ?: palette.dominantSwatch
        ?: return@withContext null

    clampBrightness(Color(swatch.rgb), 0.30f, 0.50f)
}

private fun clampBrightness(color: Color, min: Float, max: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[2] = hsv[2].coerceIn(min, max)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun scaleBrightness(color: Color, factor: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[2] = (hsv[2] * factor).coerceIn(0f, 1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun fallbackCoverColor(songId: Long?): Color {
    val hue = Math.floorMod(songId ?: 0L, 360L).toFloat()
    return Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.35f, 0.35f)))
}

/* ---------- Preview ---------- */

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PlayerScreenPreview() {
    val song = Song(
        id = 42L,
        title = "Judul Lagu",
        artist = "Nama Artis",
        duration = 214_000L,
        contentUri = Uri.parse("content://preview/song"),
        albumArtUri = null,
        dateAdded = 0L
    )

    PlayerContent(
        state = PlayerState(
            currentSong = song,
            isPlaying = true,
            position = 83_000L,
            duration = 214_000L
        ),
        isFavorite = true,
        onBack = {},
        onTogglePlayPause = {},
        onNext = {},
        onPrevious = {},
        onSeek = {},
        onToggleShuffle = {},
        onCycleRepeat = {},
        onToggleFavorite = {}
    )
}
