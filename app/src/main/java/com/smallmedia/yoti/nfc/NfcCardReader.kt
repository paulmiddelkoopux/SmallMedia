package com.smallmedia.yoti.nfc

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle

enum class NfcStatus { UNAVAILABLE, DISABLED, READY }

/**
 * Reader mode only runs while the activity is resumed and the screen is on, which is
 * why the app keeps the screen on in Active and Ready (see the wake model in the plan).
 */
class NfcCardReader(
    private val activity: Activity,
    private val onCard: (uid: String) -> Unit,
) : NfcAdapter.ReaderCallback {
    private val adapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(activity)

    val status: NfcStatus
        get() = when {
            adapter == null -> NfcStatus.UNAVAILABLE
            !adapter.isEnabled -> NfcStatus.DISABLED
            else -> NfcStatus.READY
        }

    fun enable() {
        val nfc = adapter ?: return
        val extras = Bundle().apply { putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, PRESENCE_CHECK_MS) }
        nfc.enableReaderMode(activity, this, FLAGS, extras)
    }

    fun disable() {
        adapter?.disableReaderMode(activity)
    }

    override fun onTagDiscovered(tag: Tag) {
        val id = tag.id ?: return
        onCard(id.toHex())
    }

    companion object {
        // NTAG213/215 cards are NFC-A; NFC-V covers ICODE stickers. Skipping the NDEF check
        // makes detection faster, and platform sounds are replaced by the app's own chime.
        private const val FLAGS = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK or
            NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS
        private const val PRESENCE_CHECK_MS = 250

        fun ByteArray.toHex(): String = joinToString("") { "%02X".format(it.toInt() and 0xFF) }
    }
}
