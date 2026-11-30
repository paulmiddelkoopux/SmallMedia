package com.smallmedia.yoti.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smallmedia.yoti.data.db.CardKind
import com.smallmedia.yoti.data.db.FolderEntity
import com.smallmedia.yoti.data.db.FolderType
import com.smallmedia.yoti.nfc.NfcStatus

/**
 * Debug-build-only stand-in for real cards and Parent Admin while the phone and cards are
 * on their way: pick the media folder, rescan, and "tap" any folder as if it were a card.
 * Opened by holding the bottom-right corner for 2 seconds.
 */
@Composable
fun DebugPanel(
    folders: List<FolderEntity>,
    mediaRoot: String?,
    nfcStatus: NfcStatus,
    lastUnknownUid: String?,
    message: String?,
    onChooseRoot: () -> Unit,
    onRescan: () -> Unit,
    onTapFolder: (FolderEntity) -> Unit,
    onMapLastCard: (FolderEntity) -> Unit,
    onTapUtility: (CardKind) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Test panel", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Close") }
        }
        Text("NFC: ${nfcStatus.name.lowercase()}", style = MaterialTheme.typography.bodyLarge)
        Text("Media folder: ${mediaRoot ?: "not chosen"}", style = MaterialTheme.typography.bodyLarge)
        if (lastUnknownUid != null) {
            Text("Unknown card: $lastUnknownUid (tap \"Link card\" on a folder)", style = MaterialTheme.typography.bodyLarge)
        }
        if (message != null) Text(message, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            Button(onClick = onChooseRoot) { Text("Choose folder") }
            OutlinedButton(onClick = onRescan) { Text("Rescan") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onTapUtility(CardKind.STOP) }) { Text("Stop card") }
            OutlinedButton(onClick = { onTapUtility(CardKind.NEXT) }) { Text("Next card") }
        }
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(folders, key = { it.folderId }) { folder ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(folder.title, style = MaterialTheme.typography.titleMedium)
                        val kind = when (folder.type) {
                            FolderType.AUDIO -> "audio"
                            FolderType.PHOTO_ALBUM -> "photo album"
                            FolderType.EMPTY -> "empty"
                        }
                        val extra = if (folder.hasSubfolders) ", subfolders ignored" else ""
                        Text("$kind, ${folder.itemCount} items$extra", style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            Button(onClick = { onTapFolder(folder) }, enabled = folder.type != FolderType.EMPTY) {
                                Text("Tap as card")
                            }
                            if (lastUnknownUid != null) {
                                OutlinedButton(onClick = { onMapLastCard(folder) }) { Text("Link card") }
                            }
                        }
                    }
                }
            }
        }
    }
}
