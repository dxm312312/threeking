package com.example.threeking.ink

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Sound

/** 第一版只留五声：点按钮、行军落地、交战、占城、结束回合。 */
enum class Cue(val path: String) {
    CLICK("sfx/click.ogg"),
    MARCH("sfx/march.ogg"),
    STRIKE("sfx/strike.ogg"),
    CAPTURE("sfx/capture.ogg"),
    TURN("sfx/turn.ogg"),
}

object Hear {
    const val CAPTURE_MARK = "城关易主"

    fun fresh(before: List<String>, after: List<String>): List<String> {
        for (skip in 0..before.size) {
            val tail = before.drop(skip)
            if (after.size >= tail.size && after.take(tail.size) == tail) {
                return after.drop(tail.size)
            }
        }
        return after
    }

    fun cues(lines: List<String>): List<Cue> {
        val found = ArrayList<Cue>(2)
        if (lines.any { fought(it) }) found += Cue.STRIKE
        if (lines.any { CAPTURE_MARK in it }) found += Cue.CAPTURE
        return found
    }

    fun fought(line: String): Boolean {
        if ("逃兵" in line || "哗变" in line) return false
        return "减兵" in line || "城外对杀" in line || "兵力耗尽" in line
    }
}

class SfxPlayer {
    private val sounds = HashMap<Cue, Sound>()

    fun load() {
        for (cue in Cue.entries) {
            val file = Gdx.files.internal(cue.path)
            if (!file.exists()) {
                Gdx.app.error("InkMap", "没有音效 ${cue.path}")
                continue
            }
            try {
                sounds[cue] = Gdx.audio.newSound(file)
            } catch (error: Throwable) {
                Gdx.app.error("InkMap", "音效读不进来 ${cue.path}", error)
            }
        }
    }

    fun play(cue: Cue) {
        sounds[cue]?.play(VOLUME)
    }

    fun dispose() {
        sounds.values.forEach { it.dispose() }
        sounds.clear()
    }

    companion object {
        const val VOLUME = 0.7f
    }
}
