package com.openword.app.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.openword.app.R

class SoundEffectsManager(context: Context) {
    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val soundPool = SoundPool.Builder()
        .setMaxStreams(5)
        .setAudioAttributes(audioAttributes)
        .build()

    private val correctId = soundPool.load(context, R.raw.sfx_correct, 1)
    private val wrongId = soundPool.load(context, R.raw.sfx_wrong, 1)
    private val comboId = soundPool.load(context, R.raw.sfx_combo, 1)
    private val completeId = soundPool.load(context, R.raw.sfx_lesson_complete, 1)
    private val tapId = soundPool.load(context, R.raw.sfx_tap, 1)

    @Volatile
    var enabled: Boolean = true

    fun playTap() {
        if (!enabled) return
        soundPool.play(tapId, 0.32f, 0.32f, 0, 0, 1.0f)
    }

    fun playCorrect(comboCount: Int) {
        if (!enabled) return
        val pitchRate = when {
            comboCount >= 4 -> 1.15f
            comboCount == 3 -> 1.10f
            comboCount == 2 -> 1.05f
            else -> 1.0f
        }
        soundPool.play(correctId, 0.88f, 0.88f, 1, 0, pitchRate)
    }

    fun playWrong() {
        if (!enabled) return
        soundPool.play(wrongId, 0.78f, 0.78f, 1, 0, 1.0f)
    }

    fun playCombo() {
        if (!enabled) return
        soundPool.play(comboId, 0.92f, 0.92f, 1, 0, 1.04f)
    }

    fun playLessonComplete(isPerfect: Boolean) {
        if (!enabled) return
        val rate = if (isPerfect) 1.08f else 1.0f
        soundPool.play(completeId, 0.95f, 0.95f, 2, 0, rate)
    }

    fun release() {
        soundPool.release()
    }
}
