package com.example.threeking.ink

enum class Outcome { OPEN, UNITED, FALLEN }

/** 占有全部城关港算统一。一座城都不剩算败亡。无主的城关港也要占下来才算统一。 */
object Verdict {
    fun of(state: FieldState): Outcome {
        if (state.holds.isEmpty()) return Outcome.OPEN
        val mine = state.holds.values.count { it.forceId == state.humanId }
        if (mine == 0) return Outcome.FALLEN
        if (state.holds.values.all { it.forceId == state.humanId }) return Outcome.UNITED
        return Outcome.OPEN
    }

    fun title(outcome: Outcome): String = when (outcome) {
        Outcome.UNITED -> "统一"
        Outcome.FALLEN -> "败亡"
        Outcome.OPEN -> ""
    }

    fun line(outcome: Outcome): String = when (outcome) {
        Outcome.UNITED -> "你占有全部城关港。"
        Outcome.FALLEN -> "你一座城都不剩。"
        Outcome.OPEN -> ""
    }
}
