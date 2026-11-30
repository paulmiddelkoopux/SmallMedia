package com.smallmedia.yoti.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.smallmedia.yoti.data.db.MediaItemEntity
import com.smallmedia.yoti.data.db.PlaybackProgress
import com.smallmedia.yoti.data.db.ProgressDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

data class PlayerUiState(
    val isPlaying: Boolean = false,
    val index: Int = 0,
    val count: Int = 0,
    val trackTitle: String? = null,
    val ended: Boolean = false,
)

/**
 * App-wide playback front: starts folders, applies resume, saves progress every 5 s and
 * on pause, fades out for the Stop card, and plays per-photo sounds over a ducked
 * background track. Lives in the application scope; call from the main thread.
 */
class PlaybackCoordinator(
    context: Context,
    private val progressDao: ProgressDao,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private var controller: MediaController? = null
    private var connecting: Deferred<MediaController>? = null
    private var currentFolderId: String? = null
    private var resumeEnabled = false
    private var fadeJob: Job? = null

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
            if (events.contains(Player.EVENT_IS_PLAYING_CHANGED) && !player.isPlaying) {
                scope.launch { saveProgress() }
            }
        }
    }

    /** Short per-photo sounds; separate so they can play over the album's background track. */
    private val effectPlayer: ExoPlayer by lazy {
        ExoPlayer.Builder(appContext)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SONIFICATION).build(),
                /* handleAudioFocus = */ false,
            )
            .build()
            .also { player ->
                player.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                            controller?.volume = 1f
                        }
                    }
                })
            }
    }

    suspend fun connect(): MediaController {
        controller?.let { return it }
        val pending = connecting ?: scope.async {
            val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
            MediaController.Builder(appContext, token).buildAsync().await()
        }.also { connecting = it }
        val connected = pending.await()
        if (controller == null) {
            controller = connected
            connected.addListener(listener)
            publish(connected)
            startProgressLoop()
        }
        return connected
    }

    /** Plays [items] (audio only) from a folder, resuming where the child left off if [resume]. */
    suspend fun playFolder(
        folderId: String,
        items: List<MediaItemEntity>,
        albumTitle: String,
        artworkUri: String?,
        resume: Boolean,
        repeatAll: Boolean,
    ) {
        cancelFade()
        saveProgress()
        stopEffect()
        val c = connect()
        if (items.isEmpty()) {
            c.stop()
            c.clearMediaItems()
            currentFolderId = null
            return
        }
        val mediaItems = items.map { item -> item.toMediaItem(albumTitle, artworkUri) }
        val saved = if (resume) progressDao.get(folderId) else null
        val startIndex = saved?.itemIndex?.takeIf { it in mediaItems.indices } ?: 0
        val startPosition = if (saved != null && saved.itemIndex == startIndex) {
            (saved.positionMs - RESUME_REWIND_MS).coerceAtLeast(0L)
        } else {
            0L
        }
        currentFolderId = folderId
        resumeEnabled = resume
        c.volume = 1f
        c.repeatMode = if (repeatAll) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
        c.setMediaItems(mediaItems, startIndex, startPosition)
        c.prepare()
        c.play()
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0, 0L)
            c.play()
        }
    }

    fun restart() {
        val c = controller ?: return
        c.seekTo(0L)
        c.play()
    }

    fun next() {
        val c = controller ?: return
        if (c.hasNextMediaItem()) c.seekToNextMediaItem()
    }

    fun previous() {
        val c = controller ?: return
        // Always the previous track: "restart current track first" confuses toddlers.
        if (c.hasPreviousMediaItem()) c.seekToPreviousMediaItem() else c.seekTo(0L)
    }

    /** Stops playback, fading out over [fadeMs] when something is playing. */
    fun stop(fadeMs: Long) {
        cancelFade()
        stopEffect()
        fadeJob = scope.launch {
            val c = controller ?: return@launch
            if (fadeMs > 0 && c.isPlaying) {
                for (step in FADE_STEPS downTo 1) {
                    c.volume = step / FADE_STEPS.toFloat()
                    delay(fadeMs / FADE_STEPS)
                }
            }
            saveProgress()
            c.stop()
            c.clearMediaItems()
            c.volume = 1f
            currentFolderId = null
        }
    }

    /** Plays a photo's own sound, ducking the album's background track while it plays. */
    fun playEffect(uri: String) {
        controller?.volume = DUCK_VOLUME
        effectPlayer.setMediaItem(MediaItem.fromUri(uri))
        effectPlayer.prepare()
        effectPlayer.play()
    }

    fun stopEffect() {
        effectPlayer.stop()
        effectPlayer.clearMediaItems()
        controller?.volume = 1f
    }

    suspend fun saveProgress() {
        val c = controller ?: return
        val folderId = currentFolderId ?: return
        if (!resumeEnabled || c.mediaItemCount == 0) return
        progressDao.upsert(
            PlaybackProgress(
                folderId = folderId,
                itemIndex = c.currentMediaItemIndex,
                positionMs = c.currentPosition,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    private fun cancelFade() {
        fadeJob?.cancel()
        fadeJob = null
        controller?.volume = 1f
    }

    private fun startProgressLoop() {
        scope.launch {
            while (true) {
                delay(PROGRESS_SAVE_INTERVAL_MS)
                if (controller?.isPlaying == true) saveProgress()
            }
        }
    }

    private fun publish(player: Player) {
        _state.value = PlayerUiState(
            isPlaying = player.isPlaying,
            index = player.currentMediaItemIndex,
            count = player.mediaItemCount,
            trackTitle = player.currentMediaItem?.mediaMetadata?.title?.toString(),
            ended = player.playbackState == Player.STATE_ENDED,
        )
    }

    private fun MediaItemEntity.toMediaItem(albumTitle: String, artworkUri: String?): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(displayName)
            .setAlbumTitle(albumTitle)
            .apply { if (artworkUri != null) setArtworkUri(Uri.parse(artworkUri)) }
            .build()
        return MediaItem.Builder()
            .setMediaId("$folderId#$position")
            .setUri(uri)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(uri)).build())
            .setMediaMetadata(metadata)
            .build()
    }

    private companion object {
        const val RESUME_REWIND_MS = 5_000L
        const val PROGRESS_SAVE_INTERVAL_MS = 5_000L
        const val FADE_STEPS = 20
        const val DUCK_VOLUME = 0.3f
    }
}
