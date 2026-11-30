package com.smallmedia.yoti.child

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smallmedia.yoti.YotiApp
import com.smallmedia.yoti.data.db.CardKind
import com.smallmedia.yoti.data.db.CardMapping
import com.smallmedia.yoti.data.db.FolderEntity
import com.smallmedia.yoti.data.db.FolderType
import com.smallmedia.yoti.data.db.ItemType
import com.smallmedia.yoti.data.db.MediaItemEntity
import com.smallmedia.yoti.data.db.RetapAction
import com.smallmedia.yoti.data.settings.Settings
import com.smallmedia.yoti.nfc.NfcStatus
import com.smallmedia.yoti.playback.FeedbackSounds.Sound
import com.smallmedia.yoti.playback.PlayerUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** What the child sees. */
sealed interface ChildScreen {
    /** Warm screen with the pulsing glow, waiting for a card. */
    data object Ready : ChildScreen

    data class Audio(val folder: FolderEntity, val bedtime: Boolean) : ChildScreen

    data class Photos(
        val folder: FolderEntity,
        val photos: List<MediaItemEntity>,
        val index: Int,
        val bedtime: Boolean,
    ) : ChildScreen {
        val current: MediaItemEntity get() = photos[index]
    }
}

/**
 * Child Mode brain: turns card taps and button presses into playback and screens, and runs
 * the wake model (Active, Ready for [Settings.readyWindowSeconds], then screen off).
 */
class ChildViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as YotiApp).container
    private val cardDao = container.database.cardDao()
    private val folderDao = container.database.folderDao()
    private val playback = container.playback

    private val _screen = MutableStateFlow<ChildScreen>(ChildScreen.Ready)
    val screen: StateFlow<ChildScreen> = _screen.asStateFlow()

    val player: StateFlow<PlayerUiState> = playback.state

    /** Top zone fades back after 30 s of untouched playback, so a static screen doesn't burn in. */
    private val _topDimmed = MutableStateFlow(false)
    val topDimmed: StateFlow<Boolean> = _topDimmed.asStateFlow()

    private val _keepScreenOn = MutableStateFlow(true)
    val keepScreenOn: StateFlow<Boolean> = _keepScreenOn.asStateFlow()

    private val _screenOffRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val screenOffRequests: SharedFlow<Unit> = _screenOffRequests.asSharedFlow()

    // Debug panel state (Phases 1 and 2 only; Parent Admin replaces it in Phase 4).
    val folders: Flow<List<FolderEntity>> = folderDao.observeAll()
    val settings: Flow<Settings> = container.settings.settings
    private val _lastUnknownUid = MutableStateFlow<String?>(null)
    val lastUnknownUid: StateFlow<String?> = _lastUnknownUid.asStateFlow()
    private val _nfcStatus = MutableStateFlow(NfcStatus.UNAVAILABLE)
    val nfcStatus: StateFlow<NfcStatus> = _nfcStatus.asStateFlow()
    private val _debugMessage = MutableStateFlow<String?>(null)
    val debugMessage: StateFlow<String?> = _debugMessage.asStateFlow()

    private var currentSettings = Settings()
    private var activeCard: CardMapping? = null
    private var lastInteractionAt = now()
    private var lastActiveAt = now()
    private var screenOffSent = false

    init {
        viewModelScope.launch { playback.connect() }
        viewModelScope.launch { container.settings.settings.collect { currentSettings = it } }
        viewModelScope.launch { container.cardEvents.events.collect { uid -> onCard(uid) } }
        viewModelScope.launch {
            while (isActive) {
                delay(TICK_MS)
                tick()
            }
        }
    }

    // ---- Cards ----

    private suspend fun onCard(uid: String) {
        markInteraction()
        val card = cardDao.byUid(uid)
        if (card == null) {
            _lastUnknownUid.value = uid
            container.sounds.play(Sound.UNKNOWN_CARD)
            return
        }
        when (card.kind) {
            CardKind.STOP -> {
                container.sounds.play(Sound.CHIME)
                goReady(fadeMs = STOP_FADE_MS)
            }
            CardKind.NEXT -> {
                container.sounds.play(Sound.CHIME)
                next()
            }
            // Opens Parent Admin from Phase 4.
            CardKind.PARENT -> container.sounds.play(Sound.CHIME)
            CardKind.FOLDER -> onFolderCard(card)
        }
    }

    private suspend fun onFolderCard(card: CardMapping) {
        val folderId = card.folderId
        val folder = folderId?.let { folderDao.byId(it) }
        if (folder == null || folder.type == FolderType.EMPTY) {
            container.sounds.play(Sound.MISSING_FOLDER)
            return
        }
        if (activeCard?.uid == card.uid && _screen.value != ChildScreen.Ready) {
            onRetap(card)
            return
        }
        container.sounds.play(Sound.CHIME)
        activeCard = card
        val items = folderDao.items(folder.folderId)
        when (folder.type) {
            FolderType.AUDIO -> startAudio(card, folder, items)
            FolderType.PHOTO_ALBUM -> startPhotos(card, folder, items)
            FolderType.EMPTY -> Unit
        }
    }

    private fun onRetap(card: CardMapping) {
        when (card.retapAction) {
            RetapAction.TOGGLE -> if (_screen.value is ChildScreen.Photos) showPhoto(+1) else playback.togglePlayPause()
            RetapAction.RESTART -> if (_screen.value is ChildScreen.Photos) showPhoto(0, absolute = true) else playback.restart()
            RetapAction.NEXT -> next()
            RetapAction.IGNORE -> Unit
        }
    }

    private suspend fun startAudio(card: CardMapping, folder: FolderEntity, items: List<MediaItemEntity>) {
        _screen.value = ChildScreen.Audio(folder, bedtime = card.bedtimeMode)
        playback.playFolder(
            folderId = folder.folderId,
            items = items.filter { it.type == ItemType.AUDIO },
            albumTitle = folder.title,
            artworkUri = folder.coverUri,
            resume = folder.resumeEnabled,
            repeatAll = false,
        )
        if (card.screenOffDuringAudio) {
            viewModelScope.launch {
                delay(SCREEN_OFF_AFTER_CHIME_MS)
                if (activeCard?.uid == card.uid) requestScreenOff()
            }
        }
    }

    private suspend fun startPhotos(card: CardMapping, folder: FolderEntity, items: List<MediaItemEntity>) {
        val photos = items.filter { it.type == ItemType.IMAGE }
        val background = items.filter { it.type == ItemType.AUDIO }
        _screen.value = ChildScreen.Photos(folder, photos, index = 0, bedtime = card.bedtimeMode)
        playback.playFolder(
            folderId = folder.folderId,
            items = background,
            albumTitle = folder.title,
            artworkUri = null,
            resume = false,
            repeatAll = true,
        )
        photos.firstOrNull()?.pairedAudioUri?.let { playback.playEffect(it) }
    }

    // ---- Buttons ----

    fun onPlayPause() {
        markInteraction()
        playback.togglePlayPause()
    }

    fun onNextTrack() {
        markInteraction()
        playback.next()
    }

    fun onPreviousTrack() {
        markInteraction()
        playback.previous()
    }

    fun onNextPhoto() {
        markInteraction()
        showPhoto(+1)
    }

    fun onPreviousPhoto() {
        markInteraction()
        showPhoto(-1)
    }

    private fun next() {
        when (_screen.value) {
            is ChildScreen.Audio -> playback.next()
            is ChildScreen.Photos -> showPhoto(+1)
            ChildScreen.Ready -> Unit
        }
    }

    /** Moves by [step] photos, looping at both ends; with [absolute], jumps to index [step]. */
    private fun showPhoto(step: Int, absolute: Boolean = false) {
        val state = _screen.value as? ChildScreen.Photos ?: return
        val count = state.photos.size
        if (count == 0) return
        val target = if (absolute) step.coerceIn(0, count - 1) else Math.floorMod(state.index + step, count)
        _screen.value = state.copy(index = target)
        val sound = state.photos[target].pairedAudioUri
        if (sound != null) playback.playEffect(sound) else playback.stopEffect()
    }

    private fun goReady(fadeMs: Long) {
        activeCard = null
        playback.stop(fadeMs)
        _screen.value = ChildScreen.Ready
        _topDimmed.value = false
    }

    // ---- Wake model ----

    /** Called by the activity whenever the screen comes back on (power button). */
    fun onScreenOn(nfc: NfcStatus) {
        _nfcStatus.value = nfc
        markInteraction()
    }

    private fun markInteraction() {
        lastInteractionAt = now()
        _topDimmed.value = false
        if (screenOffSent) {
            screenOffSent = false
            _keepScreenOn.value = true
        }
    }

    private fun requestScreenOff() {
        screenOffSent = true
        _keepScreenOn.value = false
        _screenOffRequests.tryEmit(Unit)
    }

    private fun tick() {
        val now = now()
        val state = _screen.value
        val playerState = player.value

        if (state is ChildScreen.Photos) {
            val timeoutMs = currentSettings.photoTimeoutSeconds * 1000L
            if (timeoutMs > 0 && now - lastInteractionAt > timeoutMs) goReady(fadeMs = PHOTO_FADE_MS)
        }
        if (state is ChildScreen.Audio && playerState.ended) {
            activeCard = null
            _screen.value = ChildScreen.Ready
        }

        val active = playerState.isPlaying || _screen.value is ChildScreen.Photos
        if (active) lastActiveAt = now
        _topDimmed.value = _screen.value is ChildScreen.Audio && playerState.isPlaying &&
            now - lastInteractionAt > DIM_AFTER_MS

        val idleSince = maxOf(lastInteractionAt, lastActiveAt)
        if (!active && !screenOffSent && now - idleSince > currentSettings.readyWindowSeconds * 1000L) {
            requestScreenOff()
        }
    }

    // ---- Debug panel (test button standing in for real cards) ----

    fun setMediaRoot(uri: Uri) {
        viewModelScope.launch {
            container.settings.setMediaRoot(uri.toString())
            rescan(uri)
        }
    }

    fun rescan() {
        viewModelScope.launch {
            val root = currentSettings.mediaRootUri
            if (root == null) {
                _debugMessage.value = "Choose the media folder first"
            } else {
                rescan(Uri.parse(root))
            }
        }
    }

    private suspend fun rescan(root: Uri) {
        _debugMessage.value = "Scanning..."
        _debugMessage.value = try {
            val result = container.indexer.index(root)
            "Found ${result.folders} folders, ${result.items} items" +
                if (result.emptyFolders > 0) " (${result.emptyFolders} empty)" else ""
        } catch (e: Exception) {
            "Scan failed: ${e.message}"
        }
    }

    /** Simulates tapping a card for [folder], creating a test mapping on first use. */
    fun simulateFolderCard(folder: FolderEntity) {
        viewModelScope.launch {
            val uid = "TEST-${folder.folderId}"
            ensureMapping(uid, CardKind.FOLDER, folder)
            container.cardEvents.onCardSeen(uid)
        }
    }

    fun simulateUtilityCard(kind: CardKind) {
        viewModelScope.launch {
            val uid = "TEST-${kind.name}"
            ensureMapping(uid, kind, folder = null)
            container.cardEvents.onCardSeen(uid)
        }
    }

    /** Links the last unknown real card to [folder]. */
    fun mapLastCardTo(folder: FolderEntity) {
        val uid = _lastUnknownUid.value ?: return
        viewModelScope.launch {
            ensureMapping(uid, CardKind.FOLDER, folder)
            _lastUnknownUid.value = null
            _debugMessage.value = "Card $uid now plays ${folder.title}"
        }
    }

    private suspend fun ensureMapping(uid: String, kind: CardKind, folder: FolderEntity?) {
        val existing = cardDao.byUid(uid)
        val number = existing?.displayNumber ?: (cardDao.maxDisplayNumber() + 1)
        val retap = if (folder?.type == FolderType.PHOTO_ALBUM) RetapAction.NEXT else RetapAction.TOGGLE
        cardDao.upsert(
            CardMapping(
                uid = uid,
                displayNumber = number,
                kind = kind,
                folderId = folder?.folderId,
                retapAction = existing?.retapAction ?: retap,
                bedtimeMode = existing?.bedtimeMode ?: false,
                screenOffDuringAudio = existing?.screenOffDuringAudio ?: false,
            ),
        )
    }

    private fun now() = SystemClock.elapsedRealtime()

    private companion object {
        const val TICK_MS = 1_000L
        const val STOP_FADE_MS = 5_000L
        const val PHOTO_FADE_MS = 2_000L
        const val DIM_AFTER_MS = 30_000L
        const val SCREEN_OFF_AFTER_CHIME_MS = 3_000L
    }
}
