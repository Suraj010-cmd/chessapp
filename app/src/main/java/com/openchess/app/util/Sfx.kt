package com.openchess.app.util

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.openchess.R

object Sfx {

    var enabled: Boolean = true
    private var soundPool: SoundPool? = null
    private val sounds = mutableMapOf<Sound, Int>()

    enum class Sound {

        ACHIEVEMENT,
        CAPTURE,
        CASTLE,
        UNDO,
        CLICK,
        CORRECT,
        DECLINE,
        DRAW_OFFER,
        EVENT_END,
        EVENT_START,
        EVENT_WARNING,
        GAME_DRAW,
        GAME_END,
        GAME_LOSE_LONG,
        GAME_LOSE,
        GAME_START,
        GAME_WIN_LONG,
        GAME_WIN,
        ILLEGAL,
        INCORRECT,
        LESSON_FAIL,
        LESSON_PASS,
        MOVE_CHECK,
        MOVE_OPPONENT,
        MOVE_SELF,
        NOTIFICATION,
        NOTIFY,
        PREMOVE,
        PROMOTE,
        PUZZLE_CORRECT_2,
        PUZZLE_CORRECT,
        PUZZLE_WRONG,
        SCATTER,
        SHOUTOUT,
        TEN_SECONDS
    }

    fun load(context: Context) {
        if (soundPool != null) return

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setAudioAttributes(audioAttributes)
            .setMaxStreams(4)
            .build()

        sounds[Sound.ACHIEVEMENT] = soundPool!!.load(context, R.raw.achievement, 1)
        sounds[Sound.CAPTURE] = soundPool!!.load(context, R.raw.capture, 1)
        sounds[Sound.UNDO] = soundPool!!.load(context, R.raw.undo_move, 1)
        sounds[Sound.CASTLE] = soundPool!!.load(context, R.raw.castle, 1)
        sounds[Sound.CLICK] = soundPool!!.load(context, R.raw.click, 1)
        sounds[Sound.CORRECT] = soundPool!!.load(context, R.raw.correct, 1)
        sounds[Sound.DECLINE] = soundPool!!.load(context, R.raw.decline, 1)
        sounds[Sound.DRAW_OFFER] = soundPool!!.load(context, R.raw.drawoffer, 1)
        sounds[Sound.EVENT_END] = soundPool!!.load(context, R.raw.event_end, 1)
        sounds[Sound.EVENT_START] = soundPool!!.load(context, R.raw.event_start, 1)
        sounds[Sound.EVENT_WARNING] = soundPool!!.load(context, R.raw.event_warning, 1)
        sounds[Sound.GAME_DRAW] = soundPool!!.load(context, R.raw.game_draw, 1)
        sounds[Sound.GAME_END] = soundPool!!.load(context, R.raw.game_end, 1)
        sounds[Sound.GAME_LOSE_LONG] = soundPool!!.load(context, R.raw.game_lose_long, 1)
        sounds[Sound.GAME_LOSE] = soundPool!!.load(context, R.raw.game_lose, 1)
        sounds[Sound.GAME_START] = soundPool!!.load(context, R.raw.game_start, 1)
        sounds[Sound.GAME_WIN_LONG] = soundPool!!.load(context, R.raw.game_win_long, 1)
        sounds[Sound.GAME_WIN] = soundPool!!.load(context, R.raw.game_win, 1)
        sounds[Sound.ILLEGAL] = soundPool!!.load(context, R.raw.illegal, 1)
        sounds[Sound.INCORRECT] = soundPool!!.load(context, R.raw.incorrect, 1)
        sounds[Sound.LESSON_FAIL] = soundPool!!.load(context, R.raw.lesson_fail, 1)
        sounds[Sound.LESSON_PASS] = soundPool!!.load(context, R.raw.lesson_pass, 1)
        sounds[Sound.MOVE_CHECK] = soundPool!!.load(context, R.raw.move_check, 1)
        sounds[Sound.MOVE_OPPONENT] = soundPool!!.load(context, R.raw.move_opponent, 1)
        sounds[Sound.MOVE_SELF] = soundPool!!.load(context, R.raw.move_self, 1)
        sounds[Sound.NOTIFICATION] = soundPool!!.load(context, R.raw.notification, 1)
        sounds[Sound.NOTIFY] = soundPool!!.load(context, R.raw.notify, 1)
        sounds[Sound.PREMOVE] = soundPool!!.load(context, R.raw.premove, 1)
        sounds[Sound.PROMOTE] = soundPool!!.load(context, R.raw.promote, 1)
        sounds[Sound.PUZZLE_CORRECT_2] = soundPool!!.load(context, R.raw.puzzle_correct_2, 1)
        sounds[Sound.PUZZLE_CORRECT] = soundPool!!.load(context, R.raw.puzzle_correct, 1)
        sounds[Sound.PUZZLE_WRONG] = soundPool!!.load(context, R.raw.puzzle_wrong, 1)
        sounds[Sound.SCATTER] = soundPool!!.load(context, R.raw.scatter, 1)
        sounds[Sound.SHOUTOUT] = soundPool!!.load(context, R.raw.shoutout, 1)
        sounds[Sound.TEN_SECONDS] = soundPool!!.load(context, R.raw.tenseconds, 1)
    }

    fun playSound(sound: Sound) {
        if (enabled) {
            sounds[sound]?.let { soundId ->
                soundPool?.play(soundId, 1f, 1f, 1, 0, 1f)
            }
        }
    }
}
