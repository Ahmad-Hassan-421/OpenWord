package com.openword.app.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.staticCompositionLocalOf
import com.openword.app.R

/** Every sound of the app. The recordings are as loud as they can be, [volume] sets how they compare. */
enum class Sound(val resource: Int, val volume: Float) {
    TAP(R.raw.sfx_tap, 0.55f),
    POP(R.raw.sfx_pop, 0.75f),
    CORRECT(R.raw.sfx_correct, 1f),
    WRONG(R.raw.sfx_wrong, 0.9f),
    COMBO(R.raw.sfx_combo, 1f),
    STREAK(R.raw.sfx_streak, 1f),
    LESSON_COMPLETE(R.raw.sfx_lesson_complete, 1f),
    PERFECT(R.raw.sfx_perfect, 1f),
    PIECE(R.raw.sfx_piece, 1f),
    UNLOCK(R.raw.sfx_unlock, 1f),
    GIFT(R.raw.sfx_gift, 1f),
    ACHIEVEMENT(R.raw.sfx_achievement, 1f),
    LEAGUE(R.raw.sfx_league, 1f),
    LIKE(R.raw.sfx_like, 0.9f),
    WHOOSH(R.raw.sfx_whoosh, 0.7f),
    HELLO(R.raw.sfx_hello, 0.9f),
    LISTEN(R.raw.sfx_listen, 0.9f),
}

class SoundEffectsManager(context: Context) {
    private val soundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val loaded = Sound.entries.associateWith { soundPool.load(context, it.resource, 1) }

    var enabled: Boolean = true

    fun play(sound: Sound, pitch: Float = 1f) {
        if (!enabled) return
        val priority = if (sound == Sound.TAP) 0 else 1
        soundPool.play(loaded.getValue(sound), sound.volume, sound.volume, priority, 0, pitch)
    }

    /** Rises with every right answer in a row. */
    fun playCorrect(comboCount: Int) = play(Sound.CORRECT, 1f + 0.03f * (comboCount - 1).coerceIn(0, 6))

    fun release() = soundPool.release()
}

/** Null in previews and tests, where nothing is played. */
val LocalSounds = staticCompositionLocalOf<SoundEffectsManager?> { null }
