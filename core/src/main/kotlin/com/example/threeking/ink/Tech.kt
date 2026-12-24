package com.example.threeking.ink

enum class TechKind(val id: String, val label: String) {
    FARM("farm", "农桑"),
    IRON("iron", "铁器"),
    BOAT("boat", "舟船"),
}

/**
 * 第一版技术只做三项：农桑、铁器、舟船。
 * 每项只改一个已经存在的数字。画面字库没有「科技」「冶炼」「研究」，所以写成技术和铁器。
 */
object Tech {
    const val LEARN_GOLD = 500
    const val FOOD_DIVISOR = 4
    const val FARM_DIVISOR = 3
    const val WEAPON_ATTACK = 8
    const val IRON_ATTACK = 12
    const val FORD_COST = 3
    const val BOAT_FORD = 2

    fun has(state: FieldState, forceId: String?, kind: TechKind): Boolean {
        if (forceId == null) return false
        return kind.id in state.techs[forceId].orEmpty()
    }

    fun foodDivisor(state: FieldState, forceId: String?): Int {
        return if (has(state, forceId, TechKind.FARM)) FARM_DIVISOR else FOOD_DIVISOR
    }

    fun weaponAttack(state: FieldState, forceId: String?): Int {
        return if (has(state, forceId, TechKind.IRON)) IRON_ATTACK else WEAPON_ATTACK
    }

    fun fordCost(state: FieldState, forceId: String?): Int {
        return if (has(state, forceId, TechKind.BOAT)) BOAT_FORD else FORD_COST
    }

    fun notes(state: FieldState, forceId: String): List<String> {
        val learned = TechKind.entries.filter { has(state, forceId, it) }.map { it.label }
        return listOf(if (learned.isEmpty()) "技术 无" else "技术 ${learned.joinToString(" ")}")
    }

    fun facts(): List<String> {
        return listOf(
            "先点一项。",
            "农桑入粮按三分之一。",
            "铁器武器攻击加到$IRON_ATTACK。",
            "舟船渡河花费减到$BOAT_FORD。",
            "花费金钱$LEARN_GOLD。",
        )
    }

    fun learn(state: FieldState, siteId: String, id: String): FieldState {
        val kind = TechKind.entries.find { it.id == id } ?: return state.say("先点一项。")
        val hold = state.holds[siteId]
        if (hold == null || hold.forceId != state.humanId) return state.say("这不是自己的城。")
        val stock = state.stocks[siteId] ?: return state.say("这不是自己的城。")
        if (has(state, state.humanId, kind)) return state.say("${kind.label}已经学成。")
        if (stock.gold < LEARN_GOLD) return state.say("金钱不够。")
        val paid = stock.copy(gold = stock.gold - LEARN_GOLD)
        val learned = state.techs[state.humanId].orEmpty() + kind.id
        val name = hold.name
        return state.copy(
            stocks = state.stocks + (siteId to paid),
            techs = state.techs + (state.humanId to learned),
        ).say("${name}学成${kind.label}。")
    }

    private fun FieldState.say(line: String) = copy(log = (log + line).takeLast(FieldRules.LOG_KEEP))
}
