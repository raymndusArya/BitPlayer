package com.example.myapplication.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.myapplication.model.Song
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class PlayerState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val isPlaying: Boolean = false,
    val position: Long = 0L,
    val duration: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF
)

class PlayerController(private val context: Context) {

    private var controller: MediaController? = null
    private var queue: List<Song> = emptyList()

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = updateState()
    }

    fun connect() {
        if (controller != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            controller = future.get().also { it.addListener(listener) }
            updateState()
        }, ContextCompat.getMainExecutor(context))

        // Posisi lagu tidak punya callback, jadi dibaca berkala saat sedang diputar
        scope.launch {
            while (isActive) {
                if (controller?.isPlaying == true) updateState()
                delay(500)
            }
        }
    }

    fun play(songs: List<Song>, index: Int) {
        queue = songs
        controller?.apply {
            setMediaItems(songs.map { it.toMediaItem() }, index, 0L)
            prepare()
            play()
        }
    }

    fun togglePlayPause() {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    fun next() { controller?.seekToNextMediaItem() }
    fun previous() { controller?.seekToPreviousMediaItem() }
    fun seekTo(positionMs: Long) { controller?.seekTo(positionMs) }

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun release() {
        scope.cancel()
        controller?.release()
        controller = null
    }

    private fun updateState() {
        val c = controller ?: return
        val currentId = c.currentMediaItem?.mediaId?.toLongOrNull()
        val timeline = c.currentTimeline
        val queueInPlaybackOrder = buildList {
            var index = timeline.getFirstWindowIndex(c.shuffleModeEnabled)
            while (index in 0 until c.mediaItemCount) {
                val songId = c.getMediaItemAt(index).mediaId.toLongOrNull()
                queue.firstOrNull { it.id == songId }?.let(::add)
                index = timeline.getNextWindowIndex(
                    index,
                    Player.REPEAT_MODE_OFF,
                    c.shuffleModeEnabled
                )
            }
        }
        _state.value = PlayerState(
            currentSong = queue.find { it.id == currentId },
            queue = queueInPlaybackOrder,
            isPlaying = c.isPlaying,
            position = c.currentPosition,
            duration = c.duration.coerceAtLeast(0L),
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode
        )
    }

    private fun Song.toMediaItem() = MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(contentUri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setArtworkUri(albumArtUri)
                .build()
        )
        .build()
}