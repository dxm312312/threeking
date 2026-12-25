package com.example.threeking.ink

import kotlin.math.sin

/**
 * 点攻击之后，标出射程里能打的兵牌。
 * 城里的守军要等墙破了才算进范围。
 */
object AttackPick {
    const val HINT = "攻击范围内的兵牌会亮。点亮着的兵牌，或点城墙。"
    const val BLINK = 0.55f

    fun localTargets(state: FieldState, attacker: Band, map: LocalBattleMap): List<Band> {
        val aq = attacker.localQ ?: return emptyList()
        val ar = attacker.localR ?: return emptyList()
        if (attacker.acted || attacker.soldiers <= 0 || attacker.supply) return emptyList()
        val range = FieldRules.reachOf(attacker.kind)
        return state.bands.filter { foe ->
            foe.soldiers > 0 && !foe.supply && Diplomacy.wars(state, attacker.forceId, foe.forceId) &&
                foe.localQ != null && foe.localR != null &&
                FieldRules.hexDist(aq, ar, foe.localQ, foe.localR) <= range &&
                canHit(state, map, foe)
        }
    }

    fun flashing(bandId: String, targets: List<Band>): Boolean = targets.any { it.id == bandId }

    fun blink(clock: Float): Float {
        val wave = 0.5f + 0.5f * sin(clock * (Math.PI.toFloat() * 2f / BLINK))
        return 0.35f + 0.65f * wave
    }

    private fun canHit(state: FieldState, map: LocalBattleMap, foe: Band): Boolean {
        val q = foe.localQ ?: return false
        val r = foe.localR ?: return false
        val cell = map.at(q, r) ?: return false
        val city = cell.mark == LocalMark.CITY || cell.mark == LocalMark.GATE || cell.mark == LocalMark.DOCK
        if (!city) return true
        val walls = state.stocks[map.site.id]?.walls ?: map.wallHp
        return walls.isEmpty() || walls.any { it <= 0 }
    }
}
