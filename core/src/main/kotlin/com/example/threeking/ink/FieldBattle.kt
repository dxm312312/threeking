package com.example.threeking.ink

import kotlin.math.abs
import kotlin.math.max

/**
 * 第 2 期：部队在六角大地图上移动和交战。
 * 城池只有城里的兵被清光才易主。占城不收走城外的部队，也不把整场仗自动结算掉。
 * 每次交战减对方的兵，对方主将有概率战死；兵力耗尽的人被俘，可以劝降。
 */
data class Hex(val q: Int, val r: Int)

enum class TroopKind(val label: String) {
    SWORD("剑兵"),
    SPEAR("枪兵"),
    HALBERD("戟兵"),
    CAVALRY("骑兵"),
    BOW("弩兵"),
}

enum class Tactic { NORMAL, CHARGE }

data class MarchRoute(val path: List<Hex>, val cost: Int)

/** 一格里的出征小人和运粮车。出征按兵力，后勤按民夫加兵马，都不按粮草。每满 1000 一个，不满 1000 仍是 1 个，最多 10 个。 */
object TroopMark {
    fun pieces(amount: Int): Int {
        if (amount < 1000) return 1
        return (amount / 1000).coerceAtMost(10)
    }

    fun marks(band: Band): Int = pieces(if (band.supply) band.laborers + band.escorts else band.soldiers)

    fun slots(count: Int): List<Pair<Int, Int>> {
        val n = count.coerceIn(1, 10)
        val cols = when {
            n <= 1 -> 1
            n <= 4 -> 2
            n <= 9 -> 3
            else -> 5
        }
        val spots = ArrayList<Pair<Int, Int>>(n)
        var left = n
        var row = 0
        while (left > 0) {
            val used = minOf(cols, left)
            val offset = (cols - used) / 2
            for (col in 0 until used) spots += (col + offset) to row
            left -= used
            row++
        }
        return spots
    }
}

/** 一名民夫或一兵负担 [FOOD_PER_HEAD] 份粮。粮草超出这个量，后勤移动力按容量比下降。 */
object SupplyMarch {
    const val FOOD_PER_HEAD = 1
    const val MOVE = 6

    fun capacity(laborers: Int, escorts: Int) = (laborers.coerceAtLeast(0) + escorts.coerceAtLeast(0)) * FOOD_PER_HEAD

    fun movePoints(laborers: Int, escorts: Int, food: Int): Int {
        val cap = capacity(laborers, escorts)
        val load = food.coerceAtLeast(0)
        if (load <= cap) return MOVE
        if (cap <= 0) return 1
        return (MOVE.toLong() * cap / load).toInt().coerceAtLeast(1)
    }
}

data class Fighter(
    val id: String,
    val name: String,
    val lead: Int,
    val war: Int,
    val intellect: Int,
    val politics: Int,
    val charm: Int,
    val spear: String,
    val halberd: String,
    val bow: String,
    val cavalry: String,
    val loyalty: String,
    val affinity: Int,
    val born: Int = 0,
    val died: Int = 300,
    val alive: Boolean = true,
    val forceId: String? = null,
    val city: String? = null,
    val captiveOf: String? = null,
    val leadXp: Int = 0,
    val warXp: Int = 0,
    val intellectXp: Int = 0,
    val politicsXp: Int = 0,
    val charmXp: Int = 0,
    val bio: String = "",
    val trait: String? = null,
    val loyaltyScore: Int = 60,
    val acted: Boolean = false,
    val weapon: Kit = Kit(),
    val horse: Kit = Kit(),
    val relic: Kit = Kit(),
    val gender: String = "男",
    val portrait: String = "",
)

enum class Practice { LEAD, WAR, INTELLECT, POLITICS, CHARM }

data class Band(
    val id: String,
    val forceId: String,
    val q: Int,
    val r: Int,
    val leaderId: String?,
    val deputyIds: List<String>,
    val kind: TroopKind,
    val soldiers: Int,
    val morale: Int,
    val food: Int,
    val siteId: String?,
    val inside: Boolean,
    val moved: Boolean = false,
    val acted: Boolean = false,
    val supply: Boolean = false,
    val dry: Int = 0,
    val starving: Boolean = false,
    /** 民夫。从城池人口扣除。 */
    val laborers: Int = 0,
    /** 跟后勤出动的兵马。没有将领时为 0，从城里的兵扣除。 */
    val escorts: Int = 0,
    /** 计策留下的移动限制。 */
    val drag: Drag = Drag.NONE,
    /** 全国图行军：从哪座城出发。 */
    val marchFrom: String? = null,
    /** 全国图行军：去哪座城。行军中非空。 */
    val marchTo: String? = null,
    /** 全国图行军：还剩几旬。 */
    val marchLeft: Int = 0,
    /** 全国图行军：全程几旬。 */
    val marchTotal: Int = 0,
    /** 小地图格子。开战时才有。 */
    val localQ: Int? = null,
    val localR: Int? = null,
) {
    fun members(): List<String> = listOfNotNull(leaderId) + deputyIds

    fun without(officerId: String): Band {
        if (leaderId == officerId) return copy(leaderId = deputyIds.firstOrNull(), deputyIds = deputyIds.drop(1))
        return copy(deputyIds = deputyIds.filter { it != officerId })
    }
}

data class Hold(val siteId: String, val name: String, val forceId: String?)

data class FieldState(
    val bands: List<Band>,
    val holds: Map<String, Hold>,
    val fighters: Map<String, Fighter>,
    val log: List<String>,
    val humanId: String,
    val rng: Int,
    val season: Int = 1,
    val stocks: Map<String, CityStock> = emptyMap(),
    val shipments: List<Shipment> = emptyList(),
    val pacts: List<Pact> = emptyList(),
    val techs: Map<String, Set<String>> = emptyMap(),
    /** 小地图着火格。键是格子，值是还烧几旬。离开小地图后清空。 */
    val fires: Map<Long, Int> = emptyMap(),
    /** 刚从野外遭遇撤回的部队。下一旬行军前不再立刻重开同一场。 */
    val quietMeet: Set<String> = emptySet(),
    /** 正在打的城池小地图。野外遭遇时为空。 */
    val localSiteId: String? = null,
    /** 野外小地图对应的那段路。 */
    val localRoadFrom: String? = null,
    val localRoadTo: String? = null,
)

interface Atlas {
    fun terrain(q: Int, r: Int): Terrain?
    fun neighbors(q: Int, r: Int): List<Hex>
    fun siteAt(q: Int, r: Int): String?
    fun hexOf(siteId: String): Hex?
    fun footprint(siteId: String): List<Hex> = listOfNotNull(hexOf(siteId))
}

object Assault {
    const val STEP = 25
    const val CAP = 50
    const val MORALE = 8
    const val HIT_MORALE = 8
    const val ASSIST_BASE = 40
    const val ASSIST_FLOOR = 5
    const val ASSIST_CEILING = 80
    const val ASSIST_DAMAGE = 40
    const val MAX_MATES = CAP / STEP

    fun bonus(extras: Int) = (extras.coerceAtLeast(0) * STEP).coerceAtMost(CAP)

    fun assistChance(ownIntellect: Int, foeIntellect: Int, ownLead: Int, foeLead: Int): Int {
        val rate = ASSIST_BASE + (ownIntellect - foeIntellect) / 2 + (ownLead - foeLead) / 2
        return rate.coerceIn(ASSIST_FLOOR, ASSIST_CEILING)
    }
}

object FieldRules {
    const val TASK_XP = 10
    const val SUPPLY_RANGE = 4
    const val SUPPLY_GRACE = 3

    fun movePoints(kind: TroopKind): Int = if (kind == TroopKind.CAVALRY) 10 else 8

    /** 上下左右都被敌方部队或敌城占住时，每旬扣的士气。己方、空地不算。 */
    const val SURROUND_DROP = 10

    fun moveBudget(band: Band): Int {
        val base = if (band.supply) SupplyMarch.movePoints(band.laborers, band.escorts, band.food) else movePoints(band.kind)
        return when (band.drag) {
            Drag.NONE -> base
            Drag.HALF -> (base / 2).coerceAtLeast(1)
            Drag.ONE -> 1
            Drag.STOP -> 0
        }
    }

    /** 敌军有将领的部队周围 4 格。后勤不产生范围。从外面走进去就停在那一格，己方部队不算。 */
    fun inInfluence(state: FieldState, mover: Band, hex: Hex): Boolean {
        return state.bands.any { other ->
            Diplomacy.wars(state, mover.forceId, other.forceId) && !other.supply && other.leaderId != null && other.soldiers > 0 &&
                hexDist(other.q, other.r, hex.q, hex.r) <= 4
        }
    }

    fun mealOf(band: Band): Int {
        if (band.supply || band.soldiers <= 0) return 0
        val horses = if (band.kind == TroopKind.CAVALRY) band.soldiers else 0
        return band.soldiers + horses * 2
    }

    fun commandOf(lead: Int): Int = lead.coerceAtLeast(0) * 100

    fun commandFactor(soldiers: Int, lead: Int): Int {
        val command = commandOf(lead)
        if (soldiers <= 0 || soldiers <= command) return 100
        if (command <= 0) return 0
        return command * 100 / soldiers
    }

    fun effectiveMorale(state: FieldState, band: Band): Int {
        val leader = band.leaderId?.let { state.fighters[it] }
        val lead = leader?.lead ?: 0
        val base = band.morale * commandFactor(band.soldiers, lead) / 100
        return (base + combatKit(leader).morale).coerceIn(0, 130)
    }

    fun combatKit(fighter: Fighter?): Kit {
        if (fighter == null) return Kit()
        return traitKit(fighter.trait) + fighter.weapon + fighter.horse + fighter.relic
    }

    fun traitKit(trait: String?): Kit = when (trait) {
        null, "" -> Kit()
        "tie_bi", "chi_zhong", "yin_ren", "gua_gu" -> Kit(defense = 10)
        "ji_cheng", "yin_ping", "yi_bing", "qing_mei", "she_jian", "nei_zheng", "mu_bing", "cai_hua", "an_min", "zhi_yi" -> Kit(morale = 10)
        else -> Kit(attack = 10)
    }

    fun grantTask(state: FieldState, fighterId: String, practice: Practice): FieldState {
        val fighter = state.fighters[fighterId] ?: return state
        if (!fighter.alive || fighter.captiveOf != null) return state
        val (stat, xp) = when (practice) {
            Practice.LEAD -> fighter.lead to fighter.leadXp
            Practice.WAR -> fighter.war to fighter.warXp
            Practice.INTELLECT -> fighter.intellect to fighter.intellectXp
            Practice.POLITICS -> fighter.politics to fighter.politicsXp
            Practice.CHARM -> fighter.charm to fighter.charmXp
        }
        if (stat >= 100) return state
        var nextStat = stat
        var nextXp = xp + TASK_XP
        while (nextStat < 100) {
            val need = (nextStat * nextStat).coerceAtLeast(1)
            if (nextXp < need) break
            nextXp -= need
            nextStat += 1
        }
        if (nextStat >= 100) {
            nextStat = 100
            nextXp = 0
        }
        val grown = when (practice) {
            Practice.LEAD -> fighter.copy(lead = nextStat, leadXp = nextXp)
            Practice.WAR -> fighter.copy(war = nextStat, warXp = nextXp)
            Practice.INTELLECT -> fighter.copy(intellect = nextStat, intellectXp = nextXp)
            Practice.POLITICS -> fighter.copy(politics = nextStat, politicsXp = nextXp)
            Practice.CHARM -> fighter.copy(charm = nextStat, charmXp = nextXp)
        }
        val updated = state.copy(fighters = state.fighters + (fighterId to grown))
        if (nextStat == stat) return updated
        val label = when (practice) {
            Practice.LEAD -> "统率"
            Practice.WAR -> "武力"
            Practice.INTELLECT -> "智力"
            Practice.POLITICS -> "政治"
            Practice.CHARM -> "魅力"
        }
        return updated.say("${fighter.name}${label}升到 $nextStat。")
    }

    fun train(state: FieldState, fighterId: String): FieldState = grantTask(state, fighterId, Practice.WAR)

    fun govern(state: FieldState, fighterId: String): FieldState = grantTask(state, fighterId, Practice.POLITICS)

    fun explore(state: FieldState, fighterId: String): FieldState = grantTask(state, fighterId, Practice.INTELLECT)

    fun envoy(state: FieldState, fighterId: String): FieldState = grantTask(state, fighterId, Practice.CHARM)

    fun stepCost(terrain: Terrain, kind: TroopKind, ford: Int = Tech.FORD_COST): Int? = when (terrain) {
        Terrain.ROAD -> 1
        Terrain.PLAIN, Terrain.GRASS -> 2
        Terrain.FOREST -> if (kind == TroopKind.CAVALRY) 4 else 3
        Terrain.HILL -> if (kind == TroopKind.CAVALRY) 4 else 3
        Terrain.FORD -> ford
        Terrain.PLANK -> 4
        Terrain.MOUNTAIN, Terrain.WATER, Terrain.SEA -> null
    }

    fun reachable(state: FieldState, band: Band, atlas: Atlas): Map<Hex, Int> = walk(state, band, atlas).first

    /** 按现在的方格寻路走出到目标格的路线，并给出花费。走不到就没有路线。 */
    fun route(state: FieldState, band: Band, dest: Hex, atlas: Atlas): MarchRoute? {
        val (best, prev) = walk(state, band, atlas)
        val cost = best[dest] ?: return null
        val start = Hex(band.q, band.r)
        val path = ArrayList<Hex>()
        var cursor: Hex? = dest
        while (cursor != null) {
            path += cursor
            if (cursor == start) break
            cursor = prev[cursor]
        }
        path.reverse()
        if (path.firstOrNull() != start) return MarchRoute(listOf(start, dest), cost)
        return MarchRoute(path, cost)
    }

    private fun walk(state: FieldState, band: Band, atlas: Atlas): Pair<Map<Hex, Int>, Map<Hex, Hex>> {
        if (band.moved || band.acted || (band.inside && band.localQ == null)) return emptyMap<Hex, Int>() to emptyMap()
        val budget = moveBudget(band)
        if (budget <= 0) return emptyMap<Hex, Int>() to emptyMap()
        val start = Hex(band.q, band.r)
        if (inInfluence(state, band, start) && !canLeaveInfluence(state, band, atlas, budget)) {
            val best = oneHex(state, band, atlas)
            val prev = best.keys.associateWith { start }
            return best to prev
        }
        return spread(state, band, atlas, budget, stopOnEntry = true)
    }

    /** 本旬从势力范围外走进去之后就停住。已经在里面时，走得出去就按正常移动力，走不出只能动一格。 */
    private fun spread(state: FieldState, band: Band, atlas: Atlas, budget: Int, stopOnEntry: Boolean): Pair<Map<Hex, Int>, Map<Hex, Hex>> {
        val best = HashMap<Hex, Int>()
        val prev = HashMap<Hex, Hex>()
        val queue = ArrayDeque<Hex>()
        val start = Hex(band.q, band.r)
        best[start] = 0
        queue.add(start)
        while (queue.isNotEmpty()) {
            val here = queue.removeFirst()
            val spent = best.getValue(here)
            if (here != start && inEnemyZone(state, band, here, atlas)) continue
            for (next in atlas.neighbors(here.q, here.r)) {
                val terrain = atlas.terrain(next.q, next.r) ?: continue
                val cost = stepCost(terrain, band.kind, Tech.fordCost(state, band.forceId)) ?: continue
                val total = spent + cost
                if (total > budget) continue
                if (blocked(state, band, next, atlas)) continue
                val known = best[next]
                if (known != null && known <= total) continue
                best[next] = total
                prev[next] = here
                val entered = stopOnEntry && !inInfluence(state, band, here) && inInfluence(state, band, next)
                if (!entered) queue.add(next)
            }
        }
        best.remove(start)
        return best to prev
    }

    private fun canLeaveInfluence(state: FieldState, band: Band, atlas: Atlas, budget: Int): Boolean {
        return spread(state, band, atlas, budget, stopOnEntry = false).first.keys.any { !inInfluence(state, band, it) }
    }

    private fun oneHex(state: FieldState, band: Band, atlas: Atlas): Map<Hex, Int> {
        val out = HashMap<Hex, Int>()
        for (next in atlas.neighbors(band.q, band.r)) {
            val terrain = atlas.terrain(next.q, next.r) ?: continue
            val cost = stepCost(terrain, band.kind, Tech.fordCost(state, band.forceId)) ?: continue
            if (blocked(state, band, next, atlas)) continue
            out[next] = cost
        }
        return out
    }

    fun move(state: FieldState, bandId: String, q: Int, r: Int, atlas: Atlas, byAi: Boolean = false): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state.say("没有这支部队。")
        if (!byAi && band.forceId != state.humanId) return state.say("只能指挥自己的部队。")
        if (band.drag == Drag.STOP) return state.say("这支部队这旬不能移动。")
        if (band.moved || band.acted) return state.say("这支部队本回合已经动过。")
        val dest = Hex(q, r)
        if (dest !in reachable(state, band, atlas)) return state.say("走不到这一格。")
        val stepped = band.copy(q = q, r = r, moved = true, drag = if (band.drag == Drag.HALF) Drag.NONE else band.drag)
        val supplied = if (!band.supply && ownSite(state, band.forceId, dest, atlas)) stepped.copy(morale = max(stepped.morale, 80)) else stepped
        val name = sideName(state, band)
        return state.put(supplied).say("${name}部沿格移动。")
    }

    fun reachOf(kind: TroopKind) = if (kind == TroopKind.BOW) 2 else 1

    fun strikeMates(state: FieldState, attacker: Band, q: Int, r: Int): List<Band> {
        return state.bands.filter { mate ->
            mate.id != attacker.id && mate.forceId == attacker.forceId && !mate.acted && !mate.inside &&
                !mate.supply && mate.soldiers > 0 && hexDist(mate.q, mate.r, q, r) <= reachOf(mate.kind)
        }.sortedWith(compareBy({ hexDist(it.q, it.r, q, r) }, { it.id }))
    }

    fun siegeReady(state: FieldState, band: Band): Boolean {
        if (band.supply || band.acted || band.inside || band.soldiers <= 0) return false
        return state.bands.any { foe ->
            Diplomacy.wars(state, band.forceId, foe.forceId) && !foe.inside && !foe.supply && foe.soldiers > 0 &&
                hexDist(band.q, band.r, foe.q, foe.r) <= reachOf(band.kind) &&
                strikeMates(state, band, foe.q, foe.r).isNotEmpty()
        }
    }

    fun strike(
        state: FieldState,
        bandId: String,
        q: Int,
        r: Int,
        officerId: String,
        atlas: Atlas,
        tactic: Tactic = Tactic.NORMAL,
        byAi: Boolean = false,
        siege: Boolean = false,
    ): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state.say("没有这支部队。")
        if (band.supply) return state.say("后勤不能交战。")
        if (!byAi && band.forceId != state.humanId) return state.say("只能指挥自己的部队。")
        if (band.acted) return state.say("这支部队本回合已经交过手。")
        if (band.inside) return state.say("城里的部队要先出征。")
        val range = reachOf(band.kind)
        if (hexDist(band.q, band.r, q, r) > range) return state.say("打不到这一格。")
        if (tactic == Tactic.CHARGE && effectiveMorale(state, band) < 20) return state.say("气力不足。")

        val fieldTarget = state.bands.find { !it.inside && it.q == q && it.r == r && Diplomacy.wars(state, band.forceId, it.forceId) }
        if (fieldTarget != null) {
            if (fieldTarget.supply) {
                if (siege) return state.say("围攻不打后勤。")
                return smashSupply(state, band, fieldTarget, atlas)
            }
            if (fieldTarget.members().isNotEmpty() && officerId.isNotEmpty() && officerId !in fieldTarget.members()) {
                return state.say("要打的人不在这支部队里。")
            }
            val ready = strikeMates(state, band, fieldTarget.q, fieldTarget.r)
            if (siege && ready.isEmpty()) return state.say("旁边没有能一起打的部队。")
            val extras = if (siege) ready.take(Assault.MAX_MATES) else emptyList()
            val fought = clash(state, band, fieldTarget, officerId, atlas, tactic, city = false, extras = extras)
            return if (siege) fought else assist(fought, band, fieldTarget, atlas)
        }
        if (siege) return state.say("围攻不攻城。")
        val siteId = atlas.siteAt(q, r) ?: return state.say("这一格没有敌军。")
        val hold = state.holds[siteId] ?: return state.say("这一格没有敌军。")
        if (!Diplomacy.canFight(state, band.forceId, hold.forceId)) return state.say("这一格没有敌军。")
        val garrison = garrisonOf(state, siteId, q, r, officerId)
        if (garrison == null) {
            val (taken, line) = takeSite(state.markActed(band.id), siteId, band.forceId, hold)
            return taken.say(line)
        }
        if (garrison.members().isNotEmpty() && officerId.isNotEmpty() && officerId !in garrison.members()) {
            return state.say("要打的人不在这支部队里。")
        }
        val originQ = garrison.q
        val originR = garrison.r
        val placed = if (originQ == q && originR == r) garrison else garrison.copy(q = q, r = r)
        val staged = if (placed === garrison) state else state.put(placed)
        val fought = clash(staged, band, placed, officerId, atlas, tactic, city = true)
        if (placed === garrison) return fought
        val kept = fought.bands.find { it.id == garrison.id } ?: return fought
        if (!kept.inside || kept.siteId != siteId) return fought
        return fought.put(kept.copy(q = originQ, r = originR))
    }

    fun deploy(state: FieldState, siteId: String, atlas: Atlas): FieldState {
        val home = state.bands.find { it.inside && it.siteId == siteId && it.soldiers > 0 }
            ?: return state.say("城里没有部队。")
        if (home.forceId != state.humanId) return state.say("这不是自己的城。")
        val stock = state.stocks[siteId]
        if (stock == null || stock.food <= 0) return state.say("城里没有粮，不能出征。")
        val foot = atlas.footprint(siteId).toSet()
        val beside = atlas.neighbors(home.q, home.r).filter { it !in foot }
        val outside = if (beside.isNotEmpty()) beside else {
            foot.flatMap { atlas.neighbors(it.q, it.r) }.distinct().filter { it !in foot }
        }
        val spot = outside.firstOrNull { next ->
            val terrain = atlas.terrain(next.q, next.r) ?: return@firstOrNull false
            stepCost(terrain, home.kind) != null && !blocked(state, home, next, atlas)
        } ?: return state.say("城外没有空格。")
        val name = sideName(state, home)
        val deputy = home.deputyIds.firstOrNull()
        val marched = if (deputy == null || home.soldiers < 500) {
            val away = home.copy(
                id = "f${state.rng}-${home.id}",
                q = spot.q,
                r = spot.r,
                siteId = null,
                inside = false,
                food = 0,
                moved = false,
                acted = false,
            )
            state.copy(bands = state.bands.filter { it.id != home.id } + away, rng = state.rng + 1) to away
        } else {
            val stay = home.soldiers * 4 / 10
            val leave = home.soldiers - stay
            val away = home.copy(
                id = "f${state.rng}-${home.id}",
                q = spot.q,
                r = spot.r,
                deputyIds = home.deputyIds.drop(1),
                soldiers = leave,
                food = 0,
                siteId = null,
                inside = false,
            )
            val guard = home.copy(leaderId = deputy, deputyIds = emptyList(), soldiers = stay, food = 0)
            state.copy(bands = state.bands.filter { it.id != home.id } + guard + away, rng = state.rng + 1) to away
        }
        val (next, away) = marched
        val load = stock.food.coerceAtMost(mealOf(away) * 4).coerceAtLeast(1)
        val origin = Hex(home.q, home.r)
        val cartHex = freeSupplyHex(next, origin, home.forceId, atlas, Hex(away.q, away.r)) ?: origin
        val cart = supplyCart(next, home.forceId, cartHex, load)
        val withCart = next.copy(bands = next.bands + cart)
        val paid = withCart.copy(stocks = withCart.stocks + (siteId to stock.copy(food = stock.food - load)))
        val stay = paid.bands.find { it.inside && it.siteId == siteId }?.soldiers ?: 0
        val line = if (stay > 0) "${name}部出征，城内留下 $stay 兵，后勤装粮 $load。" else "${name}部出征，带着后勤，装粮 $load。"
        return paid.say(line)
    }

    fun dispatchSupply(
        state: FieldState,
        siteId: String,
        atlas: Atlas,
        laborers: Int,
        leaderId: String?,
        escorts: Int,
    ): FieldState {
        val hold = state.holds[siteId] ?: return state.say("先点一座自己的城。")
        if (hold.forceId != state.humanId) return state.say("这不是自己的城。")
        val stock = state.stocks[siteId] ?: return state.say("城里没有人口。")
        if (laborers <= 0) return state.say("要派民夫。")
        if (laborers > stock.population) return state.say("人口不够。")
        if (leaderId == null && escorts > 0) return state.say("没有将领，不能带兵马。")
        val troops = if (leaderId == null) 0 else escorts.coerceAtLeast(0)
        if (troops > stock.soldiers) return state.say("城里的兵不够。")
        if (stock.food <= 0) return state.say("城里没有粮。")
        val home = if (leaderId == null) null else state.bands.find { it.inside && it.siteId == siteId && leaderId in it.members() }
        if (leaderId != null && (home == null || home.forceId != state.humanId)) return state.say("这个将领不在城里。")
        val origin = atlas.hexOf(siteId) ?: return state.say("这座城不在格子上。")
        val spot = freeSupplyHex(state, origin, hold.forceId, atlas, null) ?: return state.say("城外没有空格。")
        val load = stock.food.coerceAtMost(2000)
        val stripped = if (home == null || leaderId == null) state else state.put(home.without(leaderId))
        val cart = supplyCart(stripped, hold.forceId, spot, load, laborers, leaderId, troops)
        val who = leaderId?.let { stripped.fighters[it]?.name }
        val lead = if (who == null) "" else "由${who}带领，"
        return stripped.copy(
            bands = stripped.bands + cart,
            stocks = stripped.stocks + (siteId to stock.copy(
                food = stock.food - load,
                population = stock.population - laborers,
                soldiers = stock.soldiers - troops,
            )),
            rng = stripped.rng + 1,
        ).say("${hold.name}拨出后勤，${lead}民夫 $laborers，兵马 $troops，装粮 $load。")
    }

    fun persuade(state: FieldState, fighterId: String, persuaderId: String? = null): FieldState {
        val fighter = state.fighters[fighterId] ?: return state.say("没有这个人。")
        if (!fighter.alive || fighter.captiveOf != state.humanId) return state.say("不能劝降。")
        if (fighter.city != null && state.holds[fighter.city]?.forceId != state.humanId) return state.say("俘虏不在己方城里。")
        val persuader = persuaderId?.let { state.fighters[it] }
        if (persuaderId != null && (persuader == null || persuader.forceId != state.humanId)) return state.say("只能安排自己的人。")
        if (persuader?.acted == true) return state.say("${persuader.name}这旬已经有事。")
        val charm = persuader?.charm ?: fighter.charm
        val penalty = Season.loyaltyPenalty(fighter.loyalty)
        val chance = charm * 100 / (charm + 130 + penalty).coerceAtLeast(1)
        val (rolled, roll) = state.roll(100)
        val marked = if (persuader == null) rolled else rolled.copy(
            fighters = rolled.fighters + (persuader.id to persuader.copy(acted = true)),
        )
        if (roll >= chance) return marked.say("劝降${fighter.name}，他不从。")
        val home = fighter.city ?: marked.holds.values.firstOrNull { it.forceId == marked.humanId }?.siteId
        val joined = fighter.copy(captiveOf = null, forceId = marked.humanId, city = home, loyaltyScore = fighter.loyaltyScore.coerceAtLeast(50))
        val lord = Names.forceOf(marked.humanId)
        return marked.copy(fighters = marked.fighters + (fighter.id to joined)).say("劝降${fighter.name}，他归入$lord。")
    }

    fun schemeGate(scheme: Scheme, band: Band, atlas: Atlas, onPass: Boolean): SchemeGate {
        val terrain = atlas.terrain(band.q, band.r) ?: Terrain.PLAIN
        val around = atlas.neighbors(band.q, band.r).mapNotNull { atlas.terrain(it.q, it.r) }
        return SchemeRules.gate(scheme, terrain, around, onPass)
    }

    fun scheme(
        state: FieldState,
        bandId: String,
        q: Int,
        r: Int,
        scheme: Scheme,
        atlas: Atlas,
        onPass: Boolean = false,
    ): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state.say("没有这支部队。")
        if (band.supply) return state.say("后勤不能放计策。")
        if (band.forceId != state.humanId) return state.say("只能指挥自己的部队。")
        if (band.inside) return state.say("城里的部队要先出征。")
        if (band.leaderId == null) return state.say("没有主将。")
        if (band.acted) return state.say("这支部队本回合已经交过手。")
        val gate = schemeGate(scheme, band, atlas, onPass)
        if (!gate.allowed) return state.say(gate.reason)
        val range = if (band.kind == TroopKind.BOW) 2 else 1
        if (hexDist(band.q, band.r, q, r) > range) return state.say("打不到这一格。")
        val foe = state.bands.find { !it.inside && it.q == q && it.r == r && Diplomacy.wars(state, band.forceId, it.forceId) }
        if (foe == null) {
            return if (atlas.siteAt(q, r) != null) state.say("计策不攻城。") else state.say("这一格没有敌军。")
        }
        if (foe.supply) return state.say("后勤不能当目标。")
        val own = state.fighters[band.leaderId]
        val enemy = foe.leaderId?.let { state.fighters[it] }
        val rate = SchemeRules.chance(gate.matched, own?.intellect ?: 0, enemy?.intellect ?: 0)
        val (rolled, number) = state.roll(100)
        if (number >= rate) {
            val mood = (band.morale - SchemeRules.OWN_DOWN).coerceAtLeast(0)
            return rolled.edit(band.id) { it.copy(morale = mood) }.markActed(band.id).say("${scheme.label}未成。")
        }
        val terrain = atlas.terrain(foe.q, foe.r) ?: Terrain.PLAIN
        val dist = hexDist(band.q, band.r, foe.q, foe.r)
        val (rawDef, _) = blow(
            band, foe, own, enemy, terrain, dist, Tactic.NORMAL,
            own?.lead ?: 0, enemy?.lead ?: 0,
            combatKit(own), combatKit(enemy),
        )
        val loss = (rawDef.toLong() * scheme.damagePercent / 100).toInt().coerceIn(0, foe.soldiers)
        var current = rolled.edit(foe.id) {
            it.copy(
                soldiers = (it.soldiers - loss).coerceAtLeast(0),
                morale = (it.morale - SchemeRules.FOE_DOWN).coerceAtLeast(0),
                drag = scheme.drag,
            )
        }
        current = current.edit(band.id) { it.copy(morale = it.morale + SchemeRules.OWN_UP) }.markActed(band.id)
        val lines = ArrayList<String>()
        lines += "${scheme.label}成功，减兵 $loss。"
        when (scheme) {
            Scheme.FIRE -> lines += "敌军移动力减半。"
            Scheme.FLOOD -> lines += "敌军移动力降到 1。"
            Scheme.AMBUSH -> lines += "敌军不能反击。"
            Scheme.NIGHT -> lines += "敌军下一旬不能移动。"
        }
        if (scheme != Scheme.AMBUSH) current = schemeCounter(current, band.id, foe.id, atlas, lines)
        val foeNow = current.bands.find { it.id == foe.id }
        if (foeNow != null && foeNow.soldiers <= 0) {
            lines += "${sideName(current, foeNow)}部兵力耗尽。"
            val captives = foeNow.members().mapNotNull { current.fighters[it] }.filter { it.alive }
            current = imprison(current, foeNow, band.forceId)
            if (captives.isNotEmpty()) lines += captives.joinToString("、") { it.name } + "被俘。"
        }
        return lines.fold(current) { acc, line -> acc.say(line) }
    }

    /** 上下左右四格都是敌方部队或敌城。边角凑不满四格不算。己方和空地不算。 */
    fun fullySurrounded(state: FieldState, band: Band, atlas: Atlas): Boolean {
        val neighbors = atlas.neighbors(band.q, band.r)
        if (neighbors.size < 4) return false
        return neighbors.all { enemySeals(state, band, it, atlas) }
    }

    fun applySurroundMorale(state: FieldState, atlas: Atlas): FieldState {
        var current = state
        for (band in state.bands) {
            val now = current.bands.find { it.id == band.id } ?: continue
            if (!fullySurrounded(current, now, atlas)) continue
            val mood = (now.morale - SURROUND_DROP).coerceAtLeast(0)
            if (mood == now.morale) continue
            current = current.edit(now.id) { it.copy(morale = mood) }
            current = current.say("${sideName(current, now)}部被围，士气下降。")
        }
        return current
    }

    private fun enemySeals(state: FieldState, band: Band, hex: Hex, atlas: Atlas): Boolean {
        val unit = state.bands.any {
            it.id != band.id && !it.inside && Diplomacy.wars(state, band.forceId, it.forceId) &&
                it.q == hex.q && it.r == hex.r && (it.soldiers > 0 || it.supply)
        }
        if (unit) return true
        val site = atlas.siteAt(hex.q, hex.r) ?: return false
        val owner = state.holds[site]?.forceId
        return owner != null && Diplomacy.wars(state, band.forceId, owner)
    }

    private fun schemeCounter(
        state: FieldState,
        bandId: String,
        foeId: String,
        atlas: Atlas,
        lines: MutableList<String>,
    ): FieldState {
        val atk = state.bands.find { it.id == bandId } ?: return state
        val foe = state.bands.find { it.id == foeId } ?: return state
        if (atk.soldiers <= 0 || foe.soldiers <= 0) return state
        if (hexDist(atk.q, atk.r, foe.q, foe.r) > 1) return state
        val named = foe.leaderId?.let { state.fighters[it] }
        val atkLeader = atk.leaderId?.let { state.fighters[it] }
        val back = blow(
            foe, atk, named, atkLeader,
            atlas.terrain(atk.q, atk.r) ?: Terrain.PLAIN,
            1, Tactic.NORMAL,
            named?.lead ?: 0, atkLeader?.lead ?: 0,
            combatKit(named), combatKit(atkLeader),
        )
        val counter = (back.first * 5 / 10)
            .coerceAtLeast(10)
            .coerceAtMost((atk.soldiers / 3).coerceAtLeast(1))
        lines += "${sideName(state, foe)}反击，减兵 $counter。"
        return state.edit(atk.id) { it.copy(soldiers = (it.soldiers - counter).coerceAtLeast(1)) }
    }

    fun endTurn(
        state: FieldState,
        atlas: Atlas,
        links: Map<String, List<String>> = emptyMap(),
        sites: List<Site> = emptyList(),
        paused: Boolean = false,
    ): FieldState {
        val finished = state.season
        var current = Season.settle(state)
        current = applySurroundMorale(current, atlas)
        current = moraleTrouble(current)
        current = feed(current, atlas)
        current = current.copy(bands = current.bands.map { it.copy(moved = false, acted = false) })
        if (sites.isNotEmpty()) current = RoadMarch.advance(current, sites, atlas, paused)
        current = Court.act(current, atlas, links, sites)
        if (sites.isNotEmpty() && !paused) current = LocalCourt.settleComputer(current, sites)
        current = current.copy(bands = current.bands.map { band ->
            if (band.drag == Drag.ONE || band.drag == Drag.STOP) band.copy(drag = Drag.NONE) else band
        })
        return current.say("第 $finished 旬结束。城外的仗还在。")
    }

    /** 方格步数。只算上下左右，斜向要走两步。 */
    fun hexDist(aq: Int, ar: Int, bq: Int, br: Int): Int {
        return abs(aq - bq) + abs(ar - br)
    }

    private fun clash(
        state: FieldState,
        band: Band,
        foe: Band,
        officerId: String,
        atlas: Atlas,
        tactic: Tactic,
        city: Boolean,
        extras: List<Band> = emptyList(),
    ): FieldState {
        val namedId = officerId.ifBlank { foe.leaderId ?: foe.deputyIds.firstOrNull() ?: "" }
        val named = state.fighters[namedId]
        val atkLeader = band.leaderId?.let { state.fighters[it] }
        val terrain = atlas.terrain(foe.q, foe.r) ?: Terrain.PLAIN
        val dist = hexDist(band.q, band.r, foe.q, foe.r)
        val defLeaderLead = foe.leaderId?.let { state.fighters[it]?.lead } ?: 0
        val (rawDef, rawAtk) = blow(
            band, foe, atkLeader, named, terrain, dist, tactic,
            atkLeader?.lead ?: 0, defLeaderLead,
            combatKit(atkLeader), combatKit(named),
        )
        val bonus = Assault.bonus(extras.size)
        val defLoss = (rawDef.toLong() * (100 + bonus) / 100).toInt().coerceAtMost(foe.soldiers)
        val side = if (city && foe.siteId != null) wallSide(state, foe.siteId, Hex(band.q, band.r), atlas) else null
        val standing = side != null && (state.stocks[foe.siteId]?.walls?.getOrNull(side) ?: 0) > 0
        val atkLoss = CityWorks.covered(rawAtk.coerceAtMost(band.soldiers / 2), standing)
        var current = state.markActed(band.id)
        for (mate in extras) current = current.markActed(mate.id)
        if (tactic == Tactic.CHARGE) current = current.edit(band.id) { it.copy(morale = it.morale - 20) }
        val atkName = sideName(current, band)
        val lines = ArrayList<String>()
        lines += "减兵 $defLoss。"
        if (extras.isNotEmpty()) lines += "围攻，多了 ${extras.size} 支，伤害加 $bonus。"
        if (tactic == Tactic.CHARGE) lines += "冲锋。"
        val mood = Assault.HIT_MORALE + extras.size * Assault.MORALE
        current = current.edit(foe.id) { it.copy(soldiers = (it.soldiers - defLoss).coerceAtLeast(0), morale = (it.morale - mood).coerceAtLeast(0)) }
        current = current.edit(band.id) { it.copy(soldiers = (it.soldiers - atkLoss).coerceAtLeast(0)) }
        val (afterDeath, died) = if (named != null && namedId in foe.members()) {
            killRoll(current, namedId, defLoss, foe.soldiers, atkLeader?.war ?: 50, named.war)
        } else {
            current to false
        }
        current = afterDeath
        if (named != null && died) lines += "${named.name}战死。" else if (named != null) lines += "${named.name}未死。"

        val fought = (band.members() + foe.members()).distinct()
        val defBefore = foe.soldiers
        val atkBefore = band.soldiers
        current = shock(current, foe.id, defBefore, Hex(band.q, band.r), band.forceId, atlas, lines)
        val foeNow = current.bands.find { it.id == foe.id }
        val foeFled = foeNow != null && (foeNow.q != foe.q || foeNow.r != foe.r || foeNow.inside != foe.inside)
        if (foeNow != null && foeNow.soldiers <= 0 && !foeFled) {
            lines += "${sideName(current, foeNow)}部兵力耗尽。"
            val captives = foeNow.members().mapNotNull { current.fighters[it] }.filter { it.alive }
            current = imprison(current, foeNow, band.forceId)
            if (captives.isNotEmpty()) lines += captives.joinToString("、") { it.name } + "被俘。"
        } else if (foeNow != null && !city && foeNow.soldiers > 0) {
            lines += "城外对杀，不占城。"
        }
        if (city && foe.siteId != null && side != null) current = chipWall(current, foe.siteId, side, lines)
        if (city && foe.siteId != null && current.holds[foe.siteId]?.forceId != band.forceId) {
            val stillInside = current.bands.any { it.inside && it.siteId == foe.siteId && it.soldiers > 0 }
            if (!stillInside) {
                val hold = current.holds.getValue(foe.siteId)
                val (taken, line) = takeSite(current, foe.siteId, band.forceId, hold)
                current = taken
                lines += line
            }
        }

        val atkNow = current.bands.find { it.id == band.id }
        val foeStill = current.bands.find { it.id == foe.id }
        if (atkNow != null && atkNow.soldiers > 0 && foeStill != null && foeStill.soldiers > 0 && dist <= 1 && !foeFled) {
            val foeLead = foeStill.leaderId?.let { current.fighters[it]?.lead } ?: 0
            val atkLead = atkNow.leaderId?.let { current.fighters[it]?.lead } ?: 0
            val back = blow(
                foeStill,
                atkNow,
                current.fighters[namedId],
                atkLeader,
                atlas.terrain(atkNow.q, atkNow.r) ?: Terrain.PLAIN,
                1,
                Tactic.NORMAL,
                foeLead,
                atkLead,
            )
            val counter = CityWorks.covered(
                (back.first * 5 / 10)
                    .coerceAtLeast(10)
                    .coerceAtMost((atkNow.soldiers / 3).coerceAtLeast(1)),
                standing,
            )
            current = current.edit(atkNow.id) { it.copy(soldiers = (it.soldiers - counter).coerceAtLeast(1)) }
            lines += "${sideName(current, foeStill)}反击，减兵 $counter。"
        }
        current = shock(current, band.id, atkBefore, Hex(foe.q, foe.r), foe.forceId, atlas, lines)
        val atkLeftBand = current.bands.find { it.id == band.id }
        if (atkLeftBand != null && atkLeftBand.soldiers <= 0) {
            val captives = atkLeftBand.members().mapNotNull { current.fighters[it] }.filter { it.alive }
            current = imprison(current, atkLeftBand, foe.forceId)
            if (captives.isNotEmpty()) lines += captives.joinToString("、") { it.name } + "被俘。"
        }
        current = rewardLead(current, fought)
        val atkLeft = current.bands.find { it.id == band.id }?.soldiers ?: 0
        val defLeft = current.bands.find { it.id == foe.id }?.soldiers ?: 0
        lines += "${atkName}余 $atkLeft，${named?.name ?: "守军"}这边余 $defLeft。"
        return lines.fold(current) { acc, line -> acc.say(line) }
    }

    private fun assist(state: FieldState, attacker: Band, foe: Band, atlas: Atlas): FieldState {
        var current = state
        for (mate in strikeMates(state, attacker, foe.q, foe.r)) {
            val now = current.bands.find { it.id == foe.id } ?: return current
            if (now.soldiers <= 0) return current
            val leader = mate.leaderId?.let { current.fighters[it] }
            val foeLeader = now.leaderId?.let { current.fighters[it] }
            val chance = Assault.assistChance(
                leader?.intellect ?: 0, foeLeader?.intellect ?: 0, leader?.lead ?: 0, foeLeader?.lead ?: 0,
            )
            val (rolled, number) = current.roll(100)
            current = rolled
            val who = sideName(current, mate)
            if (number >= chance) {
                current = current.say("${who}协同未成。")
                continue
            }
            val terrain = atlas.terrain(foe.q, foe.r) ?: Terrain.PLAIN
            val dist = hexDist(mate.q, mate.r, foe.q, foe.r)
            val (raw, _) = blow(
                mate, now, leader, foeLeader, terrain, dist, Tactic.NORMAL,
                leader?.lead ?: 0, foeLeader?.lead ?: 0,
                combatKit(leader), combatKit(foeLeader),
            )
            val loss = (raw.toLong() * Assault.ASSIST_DAMAGE / 100).toInt().coerceIn(0, now.soldiers)
            val left = now.soldiers - loss
            current = current.edit(now.id) { it.copy(soldiers = left) }
            current = current.say("${who}协同，减兵 $loss。")
            if (left <= 0) {
                val gone = current.bands.find { it.id == now.id } ?: return current
                return imprison(current, gone, attacker.forceId).say("${who}协同，敌军兵力耗尽。")
            }
        }
        return current
    }

    private enum class Fate { DIE, RETREAT, STAY }

    private fun leaderFate(state: FieldState, war: Int, intellect: Int): Pair<FieldState, Fate> {
        val death = (100 - war.coerceIn(0, 100)) * 30 / 100
        val retreat = intellect.coerceIn(0, 100) * 70 / 100
        val (rolled, number) = state.roll(100)
        val fate = when {
            number < death -> Fate.DIE
            number < death + retreat -> Fate.RETREAT
            else -> Fate.STAY
        }
        return rolled to fate
    }

    private fun shock(
        state: FieldState,
        bandId: String,
        before: Int,
        enemy: Hex,
        captor: String,
        atlas: Atlas,
        lines: MutableList<String>,
    ): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state
        if (before <= 0) return state
        val lost = before - band.soldiers
        if (lost * 100 / before < 40) return state
        val leaderId = band.leaderId ?: return state
        val leader = state.fighters[leaderId] ?: return state
        if (!leader.alive || leader.captiveOf != null) return state
        val (rolled, fate) = leaderFate(state, leader.war, leader.intellect)
        return when (fate) {
            Fate.DIE -> {
                val dead = leader.copy(alive = false, forceId = null, city = null, captiveOf = null)
                var next = rolled.copy(fighters = rolled.fighters + (leaderId to dead))
                val now = next.bands.find { it.id == bandId } ?: return next
                val followers = now.members().mapNotNull { next.fighters[it] }.filter { it.alive }
                next = imprison(next, now, captor)
                lines += "${leader.name}阵亡。"
                if (followers.isNotEmpty()) lines += followers.joinToString("、") { it.name } + "被俘。"
                next
            }
            Fate.RETREAT -> {
                val now = rolled.bands.find { it.id == bandId } ?: return rolled
                lines += "${leader.name}败退，人还在。"
                if (now.soldiers <= 0) rolled.copy(bands = rolled.bands.filter { it.id != bandId })
                else flee(rolled, now, enemy, atlas)
            }
            Fate.STAY -> rolled
        }
    }

    private fun flee(state: FieldState, band: Band, enemy: Hex, atlas: Atlas): FieldState {
        val options = atlas.neighbors(band.q, band.r).filter { hex ->
            val terrain = atlas.terrain(hex.q, hex.r) ?: return@filter false
            stepCost(terrain, band.kind) != null && !blocked(state, band, hex, atlas)
        }
        val dest = options.maxByOrNull { hexDist(it.q, it.r, enemy.q, enemy.r) } ?: return state
        val left = band.copy(q = dest.q, r = dest.r, inside = false, siteId = null, acted = true, moved = true)
        return state.put(left)
    }

    private fun rewardLead(state: FieldState, ids: List<String>): FieldState {
        var current = state
        for (id in ids) {
            val fighter = current.fighters[id] ?: continue
            if (fighter.acted || !fighter.alive || fighter.captiveOf != null) continue
            current = grantTask(current, id, Practice.LEAD)
            val grown = current.fighters[id] ?: continue
            current = current.copy(fighters = current.fighters + (id to grown.copy(acted = true)))
        }
        return current
    }

    private fun moraleTrouble(state: FieldState): FieldState {
        var current = state
        for (band in state.bands) {
            val now = current.bands.find { it.id == band.id } ?: continue
            if (now.soldiers <= 0) continue
            val mood = effectiveMorale(current, now)
            if (mood >= 40) continue
            var loss = (now.soldiers / 20).coerceAtLeast(1)
            var mutiny = false
            if (mood < 20) {
                val (rolled, number) = current.roll(100)
                current = rolled
                if (number < (20 - mood) * 5) {
                    mutiny = true
                    loss += (now.soldiers / 5).coerceAtLeast(1)
                }
            }
            loss = loss.coerceAtMost(now.soldiers)
            val left = now.soldiers - loss
            current = current.edit(now.id) { it.copy(soldiers = left) }
            if (!now.inside) {
                val name = sideName(current, now)
                current = if (mutiny) current.say("${name}部哗变，减兵 $loss。") else current.say("${name}部逃兵，减兵 $loss。")
            }
            if (left <= 0) current = current.copy(bands = current.bands.filter { it.id != now.id })
        }
        return current
    }

    private fun takeSite(state: FieldState, siteId: String, newForce: String, hold: Hold): Pair<FieldState, String> {
        val old = hold.forceId
        var current = state.copy(holds = state.holds + (siteId to hold.copy(forceId = newForce)))
        val outside = current.bands.any { !it.inside && it.forceId == old && it.soldiers > 0 }
        val line = if (outside) "${hold.name}守军被打光，城关易主。城外仍在打。" else "${hold.name}守军被打光，城关易主。"
        if (old != null && old != newForce) {
            val refuge = current.holds.values.firstOrNull { it.siteId != siteId && it.forceId == old }?.siteId
            val busy = current.bands.flatMap { it.members() }.toSet()
            val updated = current.fighters.mapValues { (_, fighter) ->
                if (!fighter.alive || fighter.forceId != old || fighter.city != siteId || fighter.id in busy || fighter.captiveOf != null) {
                    fighter
                } else if (refuge != null) {
                    fighter.copy(city = refuge)
                } else {
                    fighter.copy(forceId = null, city = null, captiveOf = newForce)
                }
            }
            current = current.copy(fighters = updated)
        }
        return current to line
    }

    private fun killRoll(state: FieldState, officerId: String, loss: Int, soldiersBefore: Int, atkWar: Int, defWar: Int): Pair<FieldState, Boolean> {
        val fighter = state.fighters[officerId] ?: return state to false
        if (!fighter.alive) return state to false
        val ratio = loss * 1000 / soldiersBefore.coerceAtLeast(1)
        var chance = 50 + ratio / 5
        if (atkWar > defWar + 12) chance += 70
        chance = chance.coerceIn(40, 280)
        val (rolled, roll) = state.roll(1000)
        if (roll >= chance) return rolled to false
        val dead = fighter.copy(alive = false, forceId = null, city = null, captiveOf = null)
        val bands = rolled.bands.map { band -> if (officerId in band.members()) band.without(officerId) else band }
        return rolled.copy(fighters = rolled.fighters + (officerId to dead), bands = bands) to true
    }

    private fun imprison(state: FieldState, band: Band, captor: String): FieldState {
        var fighters = state.fighters
        for (id in band.members()) {
            val fighter = fighters[id] ?: continue
            if (!fighter.alive) continue
            fighters = fighters + (id to fighter.copy(forceId = null, city = null, captiveOf = captor))
        }
        return state.copy(fighters = fighters, bands = state.bands.filter { it.id != band.id })
    }

    fun blow(
        atk: Band,
        def: Band,
        atkLeader: Fighter?,
        named: Fighter?,
        terrain: Terrain,
        dist: Int,
        tactic: Tactic,
        atkCommandLead: Int,
        defCommandLead: Int,
        atkKit: Kit = Kit(),
        defKit: Kit = Kit(),
    ): Pair<Int, Int> {
        val atkApt = aptitude(atkLeader, atk.kind).toLong()
        val defApt = aptitude(named, def.kind).toLong()
        var atkPower = atk.soldiers.toLong() * ((atkLeader?.lead ?: 40) * 55 + (atkLeader?.war ?: 40) * 45) / 100 * atkApt / 100
        var defPower = def.soldiers.toLong() * ((named?.lead ?: 40) * 65 + (named?.war ?: 40) * 35) / 100 * defApt / 100
        atkPower = atkPower * edge(atk.kind, def.kind, dist) / 100
        if (atk.kind == TroopKind.CAVALRY && (terrain == Terrain.FOREST || terrain == Terrain.HILL)) atkPower = atkPower * 85 / 100
        defPower = defPower * terrainMod(terrain) / 100
        if (tactic == Tactic.CHARGE) atkPower = atkPower * 15 / 10
        atkPower = atkPower * commandFactor(atk.soldiers, atkCommandLead) / 100
        defPower = defPower * commandFactor(def.soldiers, defCommandLead) / 100
        atkPower = atkPower * (100 + atkKit.attack) / 100
        defPower = defPower * (100 + defKit.defense) / 100
        val total = (atkPower + defPower).coerceAtLeast(1)
        var defLoss = (def.soldiers.toLong() * atkPower / total * 42 / 100).toInt()
        var atkLoss = (atk.soldiers.toLong() * defPower / total * 24 / 100).toInt()
        defLoss = defLoss.coerceAtLeast(40).coerceAtMost(def.soldiers)
        atkLoss = atkLoss.coerceAtLeast(15).coerceAtMost(atk.soldiers / 2)
        return defLoss to atkLoss
    }

    private fun aptitude(fighter: Fighter?, kind: TroopKind): Int {
        if (fighter == null) return 100
        val letter = when (kind) {
            TroopKind.SPEAR -> fighter.spear
            TroopKind.HALBERD -> fighter.halberd
            TroopKind.BOW -> fighter.bow
            TroopKind.CAVALRY -> fighter.cavalry
            TroopKind.SWORD -> "C"
        }
        return when (letter) {
            "S" -> 120
            "A" -> 110
            "B" -> 100
            else -> 85
        }
    }

    private fun edge(atk: TroopKind, def: TroopKind, dist: Int): Int = when {
        atk == TroopKind.BOW && dist > 1 -> 115
        atk == TroopKind.BOW && dist <= 1 -> 80
        atk == TroopKind.SPEAR && def == TroopKind.CAVALRY -> 125
        atk == TroopKind.HALBERD && def == TroopKind.SPEAR -> 125
        atk == TroopKind.CAVALRY && def == TroopKind.HALBERD -> 125
        atk == TroopKind.SWORD -> 85
        else -> 100
    }

    private fun terrainMod(terrain: Terrain): Int = when (terrain) {
        Terrain.FOREST, Terrain.HILL -> 115
        Terrain.PLANK -> 135
        Terrain.FORD -> 85
        else -> 100
    }

    internal fun garrisonOf(state: FieldState, siteId: String, q: Int, r: Int, officerId: String): Band? {
        val inside = state.bands.filter { it.inside && it.siteId == siteId && it.soldiers > 0 }
        return inside.find { officerId.isNotEmpty() && officerId in it.members() }
            ?: inside.find { it.q == q && it.r == r }
            ?: inside.firstOrNull()
    }

    private fun feed(state: FieldState, atlas: Atlas): FieldState {
        var current = state
        for (band in state.bands.filter { !it.inside && !it.supply && it.soldiers > 0 }) {
            current = provision(current, band.id, atlas)
        }
        return current
    }

    private fun provision(state: FieldState, id: String, atlas: Atlas): FieldState {
        val band = state.bands.find { it.id == id } ?: return state
        if (band.supply || band.inside || band.soldiers <= 0) return state
        val carts = state.bands.filter { it.supply && it.forceId == band.forceId }
        val roadCarts = if (band.marchTo != null) {
            carts.filter { it.marchTo == band.marchTo || it.siteId == band.marchTo }
        } else emptyList()
        val near = if (roadCarts.isNotEmpty()) roadCarts else carts.filter { hexDist(band.q, band.r, it.q, it.r) <= SUPPLY_RANGE }
        val open = if (roadCarts.isNotEmpty()) roadCarts else near.filter { pathOpen(state, band, it, atlas) }
            .sortedBy { hexDist(band.q, band.r, it.q, it.r) }
        if (near.isNotEmpty() && open.isEmpty()) return cutOff(state, band, true)
        if (open.isNotEmpty()) {
            val paid = drawRations(state, band, open)
            return paid.edit(id) { it.copy(food = 0, dry = 0, starving = false) }
        }
        val dry = band.dry + 1
        if (band.starving || dry > SUPPLY_GRACE) return cutOff(state, band.copy(dry = dry), false)
        return state.edit(id) { it.copy(food = 0, dry = dry) }
    }

    private fun drawRations(state: FieldState, band: Band, carts: List<Band>): FieldState {
        var need = mealOf(band)
        var current = state
        for (cart in carts) {
            if (need <= 0) break
            val have = current.bands.find { it.id == cart.id }?.food ?: 0
            val take = have.coerceAtMost(need)
            if (take <= 0) continue
            current = current.edit(cart.id) { it.copy(food = it.food - take) }
            need -= take
        }
        return current
    }

    private fun cutOff(state: FieldState, band: Band, blocked: Boolean): FieldState {
        val now = state.bands.find { it.id == band.id } ?: return state
        val name = sideName(state, now)
        if (!now.starving) {
            val mood = (now.morale - 40).coerceAtLeast(0)
            val why = if (blocked) "被截断" else "断粮"
            return state.edit(now.id) { it.copy(food = 0, dry = band.dry, starving = true, morale = mood) }
                .say("${name}部$why，士气跌到 $mood。")
        }
        val left = now.soldiers / 2
        if (left <= 0) {
            return state.copy(bands = state.bands.filter { it.id != now.id }).say("${name}部溃逃，人散了。")
        }
        return state.edit(now.id) { it.copy(food = 0, dry = band.dry, starving = true, soldiers = left) }
            .say("${name}部溃逃，剩 $left 兵。")
    }

    private fun smashSupply(state: FieldState, attacker: Band, cart: Band, atlas: Atlas): FieldState {
        val hit = state.bands.filter { band ->
            !band.supply && !band.inside && band.forceId == cart.forceId && band.soldiers > 0 &&
                pathOpen(state, band, cart, atlas) && hexDist(band.q, band.r, cart.q, cart.r) <= SUPPLY_RANGE
        }
        var current = state.copy(bands = state.bands.filter { it.id != cart.id }).markActed(attacker.id)
        current = current.say("后勤被击溃，车上的粮没了。")
        for (band in hit) {
            val now = current.bands.find { it.id == band.id } ?: continue
            val mood = now.morale / 2
            val left = now.soldiers * 3 / 4
            val lost = now.soldiers - left
            val name = sideName(current, now)
            current = if (left <= 0) {
                current.copy(bands = current.bands.filter { it.id != now.id }).say("${name}部靠不上粮，人散了。")
            } else {
                current.edit(now.id) { it.copy(morale = mood, soldiers = left) }
                    .say("${name}部靠不上粮，士气砍半，溃兵 $lost。")
            }
        }
        return current
    }

    private fun pathOpen(state: FieldState, band: Band, cart: Band, atlas: Atlas): Boolean {
        val start = Hex(band.q, band.r)
        val goal = Hex(cart.q, cart.r)
        if (hexDist(start.q, start.r, goal.q, goal.r) > SUPPLY_RANGE) return false
        if (start == goal) return true
        val seen = HashSet<Hex>()
        val queue = ArrayDeque<Pair<Hex, Int>>()
        queue.add(start to 0)
        seen.add(start)
        while (queue.isNotEmpty()) {
            val (here, dist) = queue.removeFirst()
            if (dist >= SUPPLY_RANGE) continue
            for (next in atlas.neighbors(here.q, here.r)) {
                if (next in seen) continue
                if (next == goal) return true
                if (enemyHolds(state, next, band.forceId, atlas)) continue
                seen.add(next)
                queue.add(next to dist + 1)
            }
        }
        return false
    }

    private fun enemyHolds(state: FieldState, hex: Hex, forceId: String, atlas: Atlas): Boolean {
        if (state.bands.any { !it.supply && it.soldiers > 0 && Diplomacy.wars(state, forceId, it.forceId) && !it.inside && it.q == hex.q && it.r == hex.r }) {
            return true
        }
        val site = atlas.siteAt(hex.q, hex.r) ?: return false
        return state.bands.any { it.inside && it.siteId == site && Diplomacy.wars(state, forceId, it.forceId) && it.soldiers > 0 }
    }

    private fun supplyCart(
        state: FieldState,
        forceId: String,
        hex: Hex,
        food: Int,
        laborers: Int = 0,
        leaderId: String? = null,
        escorts: Int = 0,
    ) = Band(
        id = "s${state.rng}",
        forceId = forceId,
        q = hex.q,
        r = hex.r,
        leaderId = leaderId,
        deputyIds = emptyList(),
        kind = TroopKind.SWORD,
        soldiers = 0,
        morale = 100,
        food = food,
        siteId = null,
        inside = false,
        supply = true,
        laborers = laborers,
        escorts = if (leaderId == null) 0 else escorts,
    )

    private fun freeSupplyHex(state: FieldState, origin: Hex, forceId: String, atlas: Atlas, avoid: Hex?): Hex? {
        val home = atlas.siteAt(origin.q, origin.r)
        val foot = if (home == null) emptySet() else atlas.footprint(home).toSet()
        val near = atlas.neighbors(origin.q, origin.r).filter { it !in foot }
        val pool = if (near.isNotEmpty()) near else foot.flatMap { atlas.neighbors(it.q, it.r) }.distinct().filter { it !in foot }
        val around = pool.filter { hex ->
            hex != avoid && atlas.terrain(hex.q, hex.r) != null &&
                stepCost(atlas.terrain(hex.q, hex.r) ?: return@filter false, TroopKind.SWORD) != null &&
                state.bands.none { it.q == hex.q && it.r == hex.r && (it.soldiers > 0 || it.supply) } &&
                !enemyHolds(state, hex, forceId, atlas)
        }
        if (around.isNotEmpty()) return around.first()
        val homeClear = state.bands.none { it.q == origin.q && it.r == origin.r && (it.soldiers > 0 || it.supply) }
        return if (homeClear && avoid != origin && origin !in foot) origin else null
    }

    fun dropSiege(state: FieldState, siteId: String, atlas: Atlas): FieldState {
        val hold = state.holds[siteId] ?: return state.say("先点一座自己的城。")
        if (hold.forceId != state.humanId) return state.say("这不是自己的城。")
        val stock = state.stocks[siteId] ?: return state.say("没有守城物资。")
        if (stock.siege <= 0) return state.say("没有守城物资。")
        if (stock.walls.none { it > 0 }) return state.say("城墙都破了。")
        val center = atlas.hexOf(siteId) ?: return state.say("这座城不在格子上。")
        val foot = atlas.footprint(siteId).toSet()
        val outside = LinkedHashSet<Hex>()
        val seeds = if (foot.isEmpty()) listOf(center) else foot
        for (hex in seeds) {
            for (next in atlas.neighbors(hex.q, hex.r)) if (next !in foot) outside += next
        }
        val foes = state.bands.filter { band ->
            !band.inside && !band.supply && band.soldiers > 0 &&
                Diplomacy.wars(state, hold.forceId, band.forceId) && Hex(band.q, band.r) in outside
        }
        val grouped = foes.groupBy { band ->
            if (stock.walls.size == 1) 0 else CityWorks.sideOf(center, Hex(band.q, band.r))
        }
        val side = stock.walls.indices
            .filter { stock.walls[it] > 0 }
            .maxWithOrNull(compareBy<Int>({ grouped[it].orEmpty().sumOf { band -> band.soldiers } }, { -it }))
            ?: return state.say("城墙都破了。")
        val targets = grouped[side].orEmpty()
        if (targets.isEmpty()) return state.say("城外没有相邻敌军。")
        var current = state
        var total = 0
        for (band in targets) {
            val loss = (band.soldiers / 2).coerceAtLeast(1).coerceAtMost(band.soldiers)
            total += loss
            val left = band.soldiers - loss
            if (left <= 0) current = imprison(current, band, hold.forceId)
            else current = current.edit(band.id) { it.copy(soldiers = left) }
        }
        val leftStock = current.stocks[siteId] ?: stock
        current = current.copy(stocks = current.stocks + (siteId to leftStock.copy(siege = stock.siege - 1)))
        return current.say("${hold.name}从${CityWorks.wallName(stock.walls.size, side)}用了守城物资，减兵 $total。")
    }

    private fun wallSide(state: FieldState, siteId: String, from: Hex, atlas: Atlas): Int? {
        val stock = state.stocks[siteId] ?: return null
        if (stock.walls.isEmpty()) return null
        if (stock.walls.size == 1) return 0
        val center = atlas.hexOf(siteId) ?: return null
        val side = CityWorks.sideOf(center, from)
        return if (side in stock.walls.indices) side else null
    }

    private fun chipWall(state: FieldState, siteId: String, side: Int, lines: MutableList<String>): FieldState {
        val stock = state.stocks[siteId] ?: return state
        if (side !in stock.walls.indices) return state
        val before = stock.walls[side]
        if (before <= 0) return state
        val after = (before - CityWorks.WALL_HIT).coerceAtLeast(0)
        val walls = stock.walls.toMutableList()
        walls[side] = after
        val name = CityWorks.wallName(stock.walls.size, side)
        if (after == 0) lines += "${name}破了。" else lines += "${name}耐久剩 $after。"
        return state.copy(stocks = state.stocks + (siteId to stock.copy(walls = walls)))
    }

    private fun ownSite(state: FieldState, forceId: String, hex: Hex, atlas: Atlas?): Boolean {
        if (atlas == null) return false
        val site = atlas.siteAt(hex.q, hex.r) ?: return false
        return state.holds[site]?.forceId == forceId
    }

    private fun inEnemyZone(state: FieldState, band: Band, hex: Hex, atlas: Atlas): Boolean {
        return atlas.neighbors(hex.q, hex.r).any { next ->
            val foe = state.bands.any { !it.inside && Diplomacy.wars(state, band.forceId, it.forceId) && it.q == next.q && it.r == next.r }
            if (foe) return@any true
            val site = atlas.siteAt(next.q, next.r) ?: return@any false
            val owner = state.holds[site]?.forceId
            owner != null && Diplomacy.wars(state, band.forceId, owner)
        }
    }

    private fun blocked(state: FieldState, band: Band, hex: Hex, atlas: Atlas): Boolean {
        if (state.bands.any { it.id != band.id && it.q == hex.q && it.r == hex.r && (it.soldiers > 0 || it.supply) }) return true
        val site = atlas.siteAt(hex.q, hex.r) ?: return false
        val owner = state.holds[site]?.forceId
        return owner != null && Diplomacy.wars(state, band.forceId, owner)
    }

    private fun sideName(state: FieldState, band: Band): String {
        if (band.supply) return "后勤"
        val id = band.leaderId ?: return "守军"
        return state.fighters[id]?.name ?: "守军"
    }

    private fun FieldState.put(band: Band) = copy(bands = bands.map { if (it.id == band.id) band else it })

    private fun FieldState.edit(id: String, block: (Band) -> Band) = copy(bands = bands.map { if (it.id == id) block(it) else it })

    private fun FieldState.markActed(id: String) = edit(id) { it.copy(acted = true, moved = true) }

    internal fun FieldState.say(line: String) = copy(log = (log + line).takeLast(LOG_KEEP))

    const val LOG_KEEP = 80

    fun rollOf(rng: Int, mod: Int = 100): Int {
        val blank = FieldState(emptyList(), emptyMap(), emptyMap(), emptyList(), "cao", rng)
        return blank.roll(mod).second
    }

    fun nextRoll(state: FieldState, mod: Int = 100): Pair<FieldState, Int> = state.roll(mod)

    internal fun FieldState.roll(mod: Int): Pair<FieldState, Int> {
        var x = rng
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        if (x == 0) x = 1
        return copy(rng = x) to ((x and Int.MAX_VALUE) % mod)
    }
}
