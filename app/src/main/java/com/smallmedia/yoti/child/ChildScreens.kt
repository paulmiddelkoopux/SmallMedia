package com.smallmedia.yoti.child

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.smallmedia.yoti.data.index.DisplayNames
import com.smallmedia.yoti.playback.PlayerUiState
import com.smallmedia.yoti.ui.components.PulsingGlow
import com.smallmedia.yoti.ui.components.ToddlerButton
import com.smallmedia.yoti.ui.components.ToddlerIcon
import com.smallmedia.yoti.ui.theme.BedtimePalette
import com.smallmedia.yoti.ui.theme.DayPalette
import com.smallmedia.yoti.ui.theme.LocalChildPalette

/** Callbacks from the fixed bottom controls. */
class ChildActions(
    val onPlayPause: () -> Unit,
    val onNextTrack: () -> Unit,
    val onPreviousTrack: () -> Unit,
    val onNextPhoto: () -> Unit,
    val onPreviousPhoto: () -> Unit,
)

/**
 * Portrait split, nothing scrolls or swipes: top 60% shows, bottom 40% holds the controls.
 * Controls never move between states; they are greyed out instead of hidden.
 */
@Composable
fun ChildScreenContent(
    screen: ChildScreen,
    player: PlayerUiState,
    topDimmed: Boolean,
    actions: ChildActions,
    modifier: Modifier = Modifier,
) {
    val bedtime = when (screen) {
        is ChildScreen.Audio -> screen.bedtime
        is ChildScreen.Photos -> screen.bedtime
        ChildScreen.Ready -> false
    }
    val palette = if (bedtime) BedtimePalette else DayPalette
    CompositionLocalProvider(LocalChildPalette provides palette) {
        Box(modifier.fillMaxSize().background(palette.background)) {
            when (screen) {
                ChildScreen.Ready -> ReadyContent()
                is ChildScreen.Audio -> SplitLayout(
                    top = { AudioTop(screen, player, topDimmed) },
                    bottom = { AudioControls(player, buttonsEnabled = !screen.bedtime, actions) },
                )
                is ChildScreen.Photos -> SplitLayout(
                    top = { PhotoTop(screen) },
                    bottom = { PhotoControls(enabled = screen.photos.size > 1 && !screen.bedtime, actions) },
                )
            }
        }
    }
}

@Composable
private fun SplitLayout(top: @Composable () -> Unit, bottom: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(0.6f), contentAlignment = Alignment.Center) { top() }
        Box(Modifier.fillMaxWidth().weight(0.4f), contentAlignment = Alignment.Center) { bottom() }
    }
}

@Composable
private fun ReadyContent() {
    PulsingGlow(color = LocalChildPalette.current.glow, modifier = Modifier.fillMaxSize())
}

@Composable
private fun AudioTop(screen: ChildScreen.Audio, player: PlayerUiState, dimmed: Boolean) {
    val palette = LocalChildPalette.current
    val contentAlpha by animateFloatAsState(if (dimmed) 0.25f else 1f, tween(1_500), label = "dim")
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp).alpha(contentAlpha),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(36.dp))
                .background(palette.surface),
            contentAlignment = Alignment.Center,
        ) {
            if (screen.folder.coverUri != null) {
                AsyncImage(
                    model = Uri.parse(screen.folder.coverUri),
                    contentDescription = screen.folder.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PulsingGlow(color = palette.glow, modifier = Modifier.fillMaxSize(), breathMillis = 4_000)
            }
        }
        Spacer(Modifier.height(20.dp))
        val folderTitle = screen.folder.title
        val title = DisplayNames.nowPlaying(player.trackTitle.takeIf { player.count > 0 }, folderTitle)
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = palette.text,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val subtitle = subtitleLine(folderTitle, title, player.index, player.count)
        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textSoft,
            )
        }
    }
}

@Composable
private fun AudioControls(player: PlayerUiState, buttonsEnabled: Boolean, actions: ChildActions) {
    val multiTrack = player.count > 1
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToddlerButton(ToddlerIcon.PREVIOUS_TRACK, "Vorige", buttonsEnabled && multiTrack, 88.dp, actions.onPreviousTrack)
        ToddlerButton(
            icon = if (player.isPlaying) ToddlerIcon.PAUSE else ToddlerIcon.PLAY,
            label = if (player.isPlaying) "Pauze" else "Spelen",
            enabled = buttonsEnabled,
            size = 136.dp,
            onTap = actions.onPlayPause,
        )
        ToddlerButton(ToddlerIcon.NEXT_TRACK, "Volgende", buttonsEnabled && multiTrack, 88.dp, actions.onNextTrack)
    }
}

@Composable
private fun PhotoTop(screen: ChildScreen.Photos) {
    val palette = LocalChildPalette.current
    val photo = screen.current
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsyncImage(
            model = Uri.parse(photo.uri),
            contentDescription = photo.caption ?: photo.displayName,
            // Fit, never crop: faces and animals stay whole.
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(24.dp)),
        )
        Spacer(Modifier.height(12.dp))
        val folderTitle = screen.folder.title
        val title = DisplayNames.nowPlaying(photo.caption ?: photo.displayName, folderTitle)
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = palette.text,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitleLine(folderTitle, title, screen.index, screen.photos.size),
            style = MaterialTheme.typography.titleMedium,
            color = palette.textSoft,
        )
    }
}

/** Secondary line under the song or photo name: the folder name, then "3 / 12". */
private fun subtitleLine(folderTitle: String, title: String, index: Int, count: Int): String =
    listOfNotNull(
        folderTitle.takeIf { it != title },
        "${index + 1} / $count".takeIf { count > 1 },
    ).joinToString("  ·  ")

@Composable
private fun PhotoControls(enabled: Boolean, actions: ChildActions) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToddlerButton(ToddlerIcon.PREVIOUS_PHOTO, "Vorige foto", enabled, 120.dp, actions.onPreviousPhoto)
        ToddlerButton(ToddlerIcon.NEXT_PHOTO, "Volgende foto", enabled, 120.dp, actions.onNextPhoto)
    }
}
