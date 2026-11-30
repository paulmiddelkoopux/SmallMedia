package com.smallmedia.yoti.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.smallmedia.yoti.R

/** Soft app sounds that replace the system NFC beep. They use the media stream, so the parent's volume level applies. */
class FeedbackSounds(context: Context) {
    enum class Sound { CHIME, UNKNOWN_CARD, MISSING_FOLDER }

    private val pool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val soundIds: Map<Sound, Int> = mapOf(
        Sound.CHIME to pool.load(context, R.raw.chime, 1),
        Sound.UNKNOWN_CARD to pool.load(context, R.raw.unknown_card, 1),
        Sound.MISSING_FOLDER to pool.load(context, R.raw.missing_folder, 1),
    )

    fun play(sound: Sound) {
        val id = soundIds[sound] ?: return
        pool.play(id, 0.8f, 0.8f, 1, 0, 1f)
    }
}
