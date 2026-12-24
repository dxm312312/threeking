package com.example.threeking.ink

enum class PactKind { FRIEND, TRUCE }

/** 两方之间的结好或停战。结好不到期。停战看到 until 这一旬开始时结束。 */
data class Pact(
    val a: String,
    val b: String,
    val kind: PactKind,
    val until: Int = 0,
)

/**
 * 第一版外交只做三件事：结好、停战、进贡。
 * 花费和对方是否接受写成固定规则。结好或停战期间，双方不能交战。
 */
object Diplomacy {
    const val FRIEND_GOLD = 400
    const val TRUCE_GOLD = 200
    const val TRIBUTE_GOLD = 300
    const val TRIBUTE_FOOD = 400
    const val TRUCE_SEASONS = 6
    const val FRIEND_CHARM = 70
    const val TRUCE_CHARM = 50

    fun wars(state: FieldState, a: String, b: String?): Boolean {
        if (b == null || a == b) return false
        return pactOf(state, a, b) == null
    }

    fun canFight(state: FieldState, attacker: String, defender: String?): Boolean {
        if (defender == attacker) return false
        if (defender == null) return true
        return wars(state, attacker, defender)
    }

    fun pactOf(state: FieldState, a: String, b: String): Pact? {
        if (a == b) return null
        return state.pacts.find { same(it, a, b) && living(state, it) }
    }

    fun others(state: FieldState, forceId: String): List<String> {
        val ids = LinkedHashSet<String>()
        for (seat in Opening.seats) ids += seat.forceId
        for (hold in state.holds.values) hold.forceId?.let { ids += it }
        return ids.filter { it != forceId && state.holds.values.any { hold -> hold.forceId == it } }
    }

    fun notes(state: FieldState, forceId: String): List<String> {
        return state.pacts.filter { living(state, it) && (it.a == forceId || it.b == forceId) }.map { pact ->
            val other = if (pact.a == forceId) pact.b else pact.a
            val name = Names.forceOf(other)
            if (pact.kind == PactKind.FRIEND) "往来 ${name}结好"
            else "往来 ${name}停战，还剩 ${pact.until - state.season} 旬"
        }
    }

    fun friend(state: FieldState, siteId: String, envoyId: String, otherId: String): FieldState {
        val ready = ready(state, siteId, envoyId, otherId) ?: return refuseReady(state, siteId, envoyId, otherId)
        if (pactOf(state, state.humanId, otherId)?.kind == PactKind.FRIEND) {
            return state.say("已经和${Names.forceOf(otherId)}结好。")
        }
        if (ready.stock.gold < FRIEND_GOLD) return state.say("金钱不够。")
        if (ready.envoy.charm < FRIEND_CHARM) {
            return envoyTalk(state, envoyId).say("${Names.forceOf(otherId)}拒绝结好。")
        }
        val spent = pay(state, siteId, ready, gold = FRIEND_GOLD, food = 0)
        val spoken = envoyTalk(spent, envoyId)
        val pact = Pact(minOf(state.humanId, otherId), maxOf(state.humanId, otherId), PactKind.FRIEND)
        val kept = spoken.pacts.filterNot { same(it, state.humanId, otherId) } + pact
        return spoken.copy(pacts = kept).say("与${Names.forceOf(otherId)}结好。")
    }

    fun truce(state: FieldState, siteId: String, envoyId: String, otherId: String): FieldState {
        val ready = ready(state, siteId, envoyId, otherId) ?: return refuseReady(state, siteId, envoyId, otherId)
        val current = pactOf(state, state.humanId, otherId)
        if (current?.kind == PactKind.FRIEND) return state.say("已经和${Names.forceOf(otherId)}结好。")
        if (current?.kind == PactKind.TRUCE) return state.say("已经和${Names.forceOf(otherId)}停战。")
        if (ready.stock.gold < TRUCE_GOLD) return state.say("金钱不够。")
        if (ready.envoy.charm < TRUCE_CHARM) {
            return envoyTalk(state, envoyId).say("${Names.forceOf(otherId)}拒绝停战。")
        }
        val spent = pay(state, siteId, ready, gold = TRUCE_GOLD, food = 0)
        val spoken = envoyTalk(spent, envoyId)
        val pact = Pact(
            minOf(state.humanId, otherId),
            maxOf(state.humanId, otherId),
            PactKind.TRUCE,
            until = state.season + TRUCE_SEASONS,
        )
        return spoken.copy(pacts = spoken.pacts + pact).say("与${Names.forceOf(otherId)}停战 $TRUCE_SEASONS 旬。")
    }

    fun tribute(state: FieldState, siteId: String, envoyId: String, otherId: String): FieldState {
        val ready = ready(state, siteId, envoyId, otherId) ?: return refuseReady(state, siteId, envoyId, otherId)
        if (ready.stock.gold < TRIBUTE_GOLD || ready.stock.food < TRIBUTE_FOOD) return state.say("金钱或粮草不够。")
        val dest = state.holds.values.filter { it.forceId == otherId }.minByOrNull { it.siteId }?.siteId
            ?: return state.say("对方已经没有城池。")
        val paid = pay(state, siteId, ready, gold = TRIBUTE_GOLD, food = TRIBUTE_FOOD)
        val there = paid.stocks[dest] ?: CityStock()
        val filled = paid.copy(
            stocks = paid.stocks + (dest to there.copy(gold = there.gold + TRIBUTE_GOLD, food = there.food + TRIBUTE_FOOD)),
        )
        val spoken = envoyTalk(filled, envoyId)
        val fromName = state.holds.getValue(siteId).name
        val toName = state.holds.getValue(dest).name
        return spoken.say("${fromName}向${Names.forceOf(otherId)}进贡，送到$toName。")
    }

    fun expire(state: FieldState): FieldState {
        val gone = state.pacts.filter { it.kind == PactKind.TRUCE && it.until <= state.season }
        if (gone.isEmpty()) return state
        var current = state.copy(pacts = state.pacts.filterNot { it in gone })
        for (pact in gone) {
            if (pact.a != state.humanId && pact.b != state.humanId) continue
            val other = if (pact.a == state.humanId) pact.b else pact.a
            current = current.say("${Names.forceOf(other)}停战到期。")
        }
        return current
    }

    private data class Ready(val envoy: Fighter, val stock: CityStock)

    private fun ready(state: FieldState, siteId: String, envoyId: String, otherId: String): Ready? {
        if (otherId == state.humanId) return null
        if (state.holds.values.none { it.forceId == otherId }) return null
        val hold = state.holds[siteId] ?: return null
        if (hold.forceId != state.humanId) return null
        val stock = state.stocks[siteId] ?: return null
        val envoy = state.fighters[envoyId] ?: return null
        if (envoy.forceId != state.humanId || !envoy.alive || envoy.captiveOf != null) return null
        if (envoy.acted) return null
        val posted = state.bands.any { band ->
            band.inside && band.siteId == siteId && band.forceId == state.humanId && envoyId in band.members()
        }
        if (!posted && envoy.city != siteId) return null
        return Ready(envoy, stock)
    }

    private fun refuseReady(state: FieldState, siteId: String, envoyId: String, otherId: String): FieldState {
        if (otherId == state.humanId) return state.say("不能和自己往来。")
        if (state.holds.values.none { it.forceId == otherId }) return state.say("对方已经没有城池。")
        val hold = state.holds[siteId]
        if (hold == null || hold.forceId != state.humanId) return state.say("这不是自己的城。")
        val envoy = state.fighters[envoyId] ?: return state.say("没有这个人。")
        if (envoy.forceId != state.humanId || !envoy.alive || envoy.captiveOf != null) return state.say("只能安排自己的人。")
        if (envoy.acted) return state.say("${envoy.name}这旬已经有事。")
        return state.say("先点一名在城武将。")
    }

    private fun pay(state: FieldState, siteId: String, ready: Ready, gold: Int, food: Int): FieldState {
        val next = ready.stock.copy(gold = ready.stock.gold - gold, food = ready.stock.food - food)
        return state.copy(stocks = state.stocks + (siteId to next))
    }

    private fun envoyTalk(state: FieldState, envoyId: String): FieldState {
        val grown = FieldRules.envoy(state, envoyId)
        val envoy = grown.fighters[envoyId] ?: return grown
        return grown.copy(fighters = grown.fighters + (envoyId to envoy.copy(acted = true)))
    }

    private fun same(pact: Pact, a: String, b: String): Boolean {
        return (pact.a == a && pact.b == b) || (pact.a == b && pact.b == a)
    }

    private fun living(state: FieldState, pact: Pact): Boolean {
        return pact.kind == PactKind.FRIEND || pact.until > state.season
    }

    private fun FieldState.say(line: String) = copy(log = (log + line).takeLast(FieldRules.LOG_KEEP))
}
