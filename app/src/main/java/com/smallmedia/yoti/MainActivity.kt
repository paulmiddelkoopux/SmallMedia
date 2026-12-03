package com.smallmedia.yoti

import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.smallmedia.yoti.child.ChildActions
import com.smallmedia.yoti.child.ChildScreenContent
import com.smallmedia.yoti.child.ChildViewModel
import com.smallmedia.yoti.debug.DebugPanel
import com.smallmedia.yoti.nfc.NfcCardReader
import com.smallmedia.yoti.ui.components.longHold
import com.smallmedia.yoti.ui.theme.YotiTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: ChildViewModel by viewModels()
    private lateinit var reader: NfcCardReader

    private val pickMediaRoot = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            viewModel.setMediaRoot(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()

        val container = (application as YotiApp).container
        reader = NfcCardReader(this) { uid -> container.cardEvents.onCardSeen(uid) }

        // A card tap that launched the app (it was closed). Skip on recreation, or the
        // same tap would be handled twice.
        if (savedInstanceState == null) handleNfcIntent(intent)

        // Lock task does not block Back; in Child Mode it does nothing.
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = Unit
            },
        )

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.keepScreenOn.collect { on ->
                        if (on) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                }
                launch { viewModel.screenOffRequests.collect { turnScreenOff() } }
            }
        }

        setContent {
            YotiTheme {
                YotiRoot(viewModel, onChooseRoot = { pickMediaRoot.launch(null) })
            }
        }
    }

    /** A card tap while the app was in the background brings this (singleTask) activity forward. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNfcIntent(intent)
    }

    private fun handleNfcIntent(intent: Intent?) {
        val uid = NfcCardReader.uidFromIntent(intent) ?: return
        (application as YotiApp).container.cardEvents.onCardSeen(uid)
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        reader.enable()
        viewModel.onScreenOn(reader.status)
    }

    override fun onPause() {
        reader.disable()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    /**
     * End of the Ready window. As device owner (Phase 5) the screen goes off right away and
     * wakes straight into Yoti; until then the keep-on flag is cleared and the system
     * screen timeout takes over.
     */
    private fun turnScreenOff() {
        val dpm = getSystemService(DevicePolicyManager::class.java) ?: return
        if (dpm.isDeviceOwnerApp(packageName)) {
            try {
                dpm.lockNow()
            } catch (e: SecurityException) {
                // Admin receiver lacks the force-lock policy; the system timeout still applies.
            }
        }
    }
}

@Composable
private fun YotiRoot(viewModel: ChildViewModel, onChooseRoot: () -> Unit) {
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val player by viewModel.player.collectAsStateWithLifecycle()
    val topDimmed by viewModel.topDimmed.collectAsStateWithLifecycle()
    var debugOpen by remember { mutableStateOf(false) }
    val actions = remember(viewModel) {
        ChildActions(
            onPlayPause = viewModel::onPlayPause,
            onNextTrack = viewModel::onNextTrack,
            onPreviousTrack = viewModel::onPreviousTrack,
            onNextPhoto = viewModel::onNextPhoto,
            onPreviousPhoto = viewModel::onPreviousPhoto,
        )
    }

    Box(Modifier.fillMaxSize()) {
        ChildScreenContent(screen = screen, player = player, topDimmed = topDimmed, actions = actions)

        if (BuildConfig.DEBUG) {
            // Hidden test button: hold the bottom-right corner for 2 seconds.
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(72.dp)
                    .longHold(holdMs = 2_000L) { debugOpen = true },
            )
            if (debugOpen) {
                val folders by viewModel.folders.collectAsStateWithLifecycle(initialValue = emptyList())
                val settings by viewModel.settings.collectAsStateWithLifecycle(initialValue = null)
                val nfcStatus by viewModel.nfcStatus.collectAsStateWithLifecycle()
                val lastUnknown by viewModel.lastUnknownUid.collectAsStateWithLifecycle()
                val message by viewModel.debugMessage.collectAsStateWithLifecycle()
                DebugPanel(
                    folders = folders,
                    mediaRoot = settings?.mediaRootUri,
                    nfcStatus = nfcStatus,
                    lastUnknownUid = lastUnknown,
                    message = message,
                    onChooseRoot = onChooseRoot,
                    onRescan = viewModel::rescan,
                    onTapFolder = { folder ->
                        debugOpen = false
                        viewModel.simulateFolderCard(folder)
                    },
                    onMapLastCard = viewModel::mapLastCardTo,
                    onTapUtility = { kind ->
                        debugOpen = false
                        viewModel.simulateUtilityCard(kind)
                    },
                    onClose = { debugOpen = false },
                )
            }
        }
    }
}
