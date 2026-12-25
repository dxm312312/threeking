package com.example.threeking.ink

import kotlin.math.hypot

/**
 * 全国概览上的出征。部队按道路和旬数推进，不再逐格走。
 * 抵达己方城就入城；抵达敌方或无主城关港则打开该处小地图。
 */
object RoadMarch {
    const val PICK_TARGET = "再点一座沿路能走到的城。"
    const val NO_ROAD = "这条路走不到。"
    const val NATIONAL_WALL = "全国图上不能攻城。"
    const val SAME_CITY = "已经在这座城里。"

    fun marching(band: Band): Boolean = band.marchTo != null && band.marchLeft > 0

    fun linksOf(sites: List<Site>): Map<String, List<String>> = sites.associate { it.id to it.links }

    fun path(sites: List<Site>, fromId: String, toId: String): List<String>? =
        path(linksOf(sites), fromId, toId)

    fun path(links: Map<String, List<String>>, fromId: String, toId: String): List<String>? {
        if (fromId == toId) return listOf(fromId)
        if (fromId !in links || toId !in links) return null
        val prev = HashMap<String, String?>()
        val queue = ArrayDeque<String>()
        queue.add(fromId)
        prev[fromId] = null
        while (queue.isNotEmpty()) {
            val here = queue.removeFirst()
            for (next in links[here].orEmpty()) {
                if (next in prev) continue
                prev[next] = here
                if (next == toId) {
                    val out = ArrayList<String>()
                    var cur: String? = toId
                    while (cur != null) {
                        out += cur
                        cur = prev[cur]
                    }
                    return out.reversed()
                }
                queue.add(next)
            }
        }
        return null
    }

    fun hops(sites: List<Site>, fromId: String, toId: String): Int {
        val road = path(sites, fromId, toId) ?: return 0
        return (road.size - 1).coerceAtLeast(0)
    }

    fun xunOf(sites: List<Site>, fromId: String, toId: String, kind: TroopKind, supply: Boolean = false): Int {
        val hops = hops(sites, fromId, toId)
        if (hops <= 0) return 0
        val base = hops.coerceAtLeast(1)
        if (!supply && kind == TroopKind.CAVALRY) return (base - 1).coerceAtLeast(1)
        return base
    }

    fun friendly(state: FieldState, forceId: String, siteId: String): Boolean =
        state.holds[siteId]?.forceId == forceId

    fun opensLocal(state: FieldState, forceId: String, siteId: String): Boolean =
        !friendly(state, forceId, siteId)

    fun depart(
        state: FieldState,
        siteId: String,
        targetId: String,
        sites: List<Site>,
        atlas: Atlas?,
    ): FieldState {
        if (siteId == targetId) return state.say(SAME_CITY)
        if (path(sites, siteId, targetId) == null) return state.say(NO_ROAD)
        val home = state.bands.find { it.inside && it.siteId == siteId && it.soldiers > 0 }
            ?: return state.say("城里没有部队。")
        if (home.forceId != state.humanId) return state.say("这不是自己的城。")
        val stock = state.stocks[siteId]
        if (stock == null || stock.food <= 0) return state.say("城里没有粮，不能出征。")
        val hex = atlas?.hexOf(siteId) ?: Hex(home.q, home.r)
        val name = state.fighters[home.leaderId]?.name ?: "守军"
        val deputy = home.deputyIds.firstOrNull()
        val marched = if (deputy == null || home.soldiers < 500) {
            val away = home.copy(
                id = "f${state.rng}-${home.id}",
                q = hex.q,
                r = hex.r,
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
                q = hex.q,
                r = hex.r,
                deputyIds = home.deputyIds.drop(1),
                soldiers = leave,
                food = 0,
                siteId = null,
                inside = false,
            )
            val guard = home.copy(leaderId = deputy, deputyIds = emptyList(), soldiers = stay, food = 0)
            state.copy(bands = state.bands.filter { it.id != home.id } + guard + away, rng = state.rng + 1) to away
        }
        val (split, away) = marched
        val total = xunOf(sites, siteId, targetId, away.kind)
        val started = split.copy(
            bands = split.bands.map { band ->
                if (band.id == away.id) startTrip(band, siteId, targetId, total) else band
            },
        )
        val load = stock.food.coerceAtMost(FieldRules.mealOf(away) * 4).coerceAtLeast(1)
        val cart = Band(
            id = "s${started.rng}",
            forceId = home.forceId,
            q = hex.q,
            r = hex.r,
            leaderId = null,
            deputyIds = emptyList(),
            kind = TroopKind.SWORD,
            soldiers = 0,
            morale = 100,
            food = load,
            siteId = null,
            inside = false,
            supply = true,
        )
        val cartTrip = startTrip(cart, siteId, targetId, xunOf(sites, siteId, targetId, cart.kind, supply = true))
        val withCart = started.copy(
            bands = started.bands + cartTrip,
            stocks = started.stocks + (siteId to stock.copy(food = stock.food - load)),
        )
        val dest = sites.first { it.id == targetId }.name
        val stay = withCart.bands.find { it.inside && it.siteId == siteId }?.soldiers ?: 0
        val line = if (stay > 0) {
            "${name}部出征，开往$dest，路上还剩 $total 旬，城内留下 $stay 兵，后勤装粮 $load。"
        } else {
            "${name}部出征，开往$dest，路上还剩 $total 旬，带着后勤，装粮 $load。"
        }
        return withCart.say(line)
    }

    fun begin(state: FieldState, bandId: String, fromId: String, targetId: String, sites: List<Site>): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state
        if (fromId == targetId) return state
        val total = xunOf(sites, fromId, targetId, band.kind, band.supply)
        if (total <= 0) return state.say(NO_ROAD)
        return state.copy(bands = state.bands.map { if (it.id == bandId) startTrip(it, fromId, targetId, total) else it })
    }

    fun advance(state: FieldState, sites: List<Site>, atlas: Atlas?, paused: Boolean = false): FieldState {
        if (paused) return state
        var current = if (state.quietMeet.isEmpty()) state else state.copy(quietMeet = emptySet())
        val ids = current.bands.filter { marching(it) }.map { it.id }
        for (id in ids) {
            val band = current.bands.find { it.id == id } ?: continue
            val left = band.marchLeft - 1
            current = if (left > 0) {
                current.copy(bands = current.bands.map { if (it.id == id) it.copy(marchLeft = left) else it })
            } else {
                arrive(current, band.copy(marchLeft = 0), sites, atlas)
            }
        }
        return current
    }

    fun hopOf(sites: List<Site>, band: Band): Pair<String, String>? {
        if (!marching(band)) return null
        val fromId = band.marchFrom ?: return null
        val toId = band.marchTo ?: return null
        val road = path(sites, fromId, toId) ?: return null
        if (road.size < 2) return null
        val hops = road.size - 1
        val total = band.marchTotal.coerceAtLeast(1)
        val walked = (total - band.marchLeft).coerceAtLeast(0)
        val hop = ((walked * hops) / total).coerceIn(0, hops - 1)
        val a = road[hop]
        val b = road[hop + 1]
        return if (a <= b) a to b else b to a
    }

    fun meetToOpen(state: FieldState, sites: List<Site>): RoadMeet? {
        val armies = state.bands.filter { marching(it) && !it.supply && it.soldiers > 0 }
        val grouped = armies.groupBy { hopOf(sites, it) }
        for ((hop, list) in grouped) {
            if (hop == null || list.size < 2) continue
            val hostile = list.any { a -> list.any { b -> Diplomacy.wars(state, a.forceId, b.forceId) } }
            if (!hostile) continue
            if (list.none { it.forceId == state.humanId }) continue
            val humanIds = list.filter { it.forceId == state.humanId }.map { it.id }
            if (humanIds.isNotEmpty() && humanIds.all { it in state.quietMeet }) continue
            return RoadMeet(hop.first, hop.second, list.map { it.id })
        }
        return null
    }

    fun localToOpen(before: FieldState, after: FieldState, sites: List<Site>): String? {
        val beforeIds = before.bands.associateBy { it.id }
        for (band in after.bands) {
            val old = beforeIds[band.id] ?: continue
            if (!marching(old) || marching(band) || band.supply) continue
            val target = old.marchTo ?: continue
            if (sites.none { it.id == target }) continue
            val humanMarch = old.forceId == after.humanId
            val humanCity = after.holds[target]?.forceId == after.humanId
            if (!humanMarch && !humanCity) continue
            if (opensLocal(after, old.forceId, target) || (humanCity && old.forceId != after.humanId)) {
                if (!band.inside) return target
            }
        }
        return null
    }

    fun drawAt(state: FieldState, sites: List<Site>, band: Band): Pair<Float, Float>? {
        val byId = sites.associateBy { it.id }
        if (marching(band)) {
            val fromId = band.marchFrom ?: return null
            val toId = band.marchTo ?: return null
            val road = path(sites, fromId, toId) ?: return byId[fromId]?.let { it.x to it.y }
            val nodes = road.mapNotNull { byId[it] }
            if (nodes.size < 2) return nodes.firstOrNull()?.let { it.x to it.y }
            val total = band.marchTotal.coerceAtLeast(1)
            val walked = (total - band.marchLeft).coerceAtLeast(0)
            val t = ((walked + 0.45f) / total).coerceIn(0.12f, 0.92f)
            val along = pointAlong(nodes, t)
            val slot = slotOf(state, band)
            return offset(along, nodes.first(), nodes.last(), slot)
        }
        val siteId = band.siteId ?: band.marchTo ?: band.marchFrom
        val site = siteId?.let { byId[it] } ?: return null
        if (band.inside) return site.x to site.y
        val from = band.marchFrom?.let { byId[it] }
        if (from != null) {
            val slot = slotOf(state, band)
            val back = 0.08f
            val x = site.x + (from.x - site.x) * back
            val y = site.y + (from.y - site.y) * back
            return offset(x to y, from, site, slot)
        }
        return site.x to site.y
    }

    fun refuseNationalWall(atlas: Atlas?, q: Int, r: Int): Boolean = atlas?.siteAt(q, r) != null

    private fun startTrip(band: Band, fromId: String, toId: String, total: Int): Band = band.copy(
        inside = false,
        siteId = null,
        marchFrom = fromId,
        marchTo = toId,
        marchLeft = total,
        marchTotal = total,
        moved = true,
    )

    private fun arrive(state: FieldState, band: Band, sites: List<Site>, atlas: Atlas?): FieldState {
        val target = band.marchTo ?: return state
        val dest = sites.firstOrNull { it.id == target } ?: return state
        val hex = atlas?.hexOf(target) ?: Hex(band.q, band.r)
        val cleared = band.copy(
            q = hex.q,
            r = hex.r,
            marchLeft = 0,
            marchTotal = band.marchTotal,
            moved = false,
        )
        if (band.supply) {
            val parked = cleared.copy(siteId = target, marchTo = null, inside = false)
            return state.copy(bands = state.bands.map { if (it.id == band.id) parked else it })
                .say("后勤抵达${dest.name}。")
        }
        if (friendly(state, band.forceId, target)) {
            return enterCity(state, cleared, target, dest.name)
        }
        val waiting = cleared.copy(siteId = target, marchTo = null, inside = false)
        return state.copy(bands = state.bands.map { if (it.id == band.id) waiting else it })
            .say("${nameOf(state, band)}部抵达${dest.name}。")
    }

    private fun enterCity(state: FieldState, band: Band, siteId: String, siteName: String): FieldState {
        val home = state.bands.find { it.inside && it.siteId == siteId && it.forceId == band.forceId && it.id != band.id }
        val arrived = if (home == null) {
            state.copy(
                bands = state.bands.map {
                    if (it.id == band.id) {
                        band.copy(inside = true, siteId = siteId, marchTo = null, marchFrom = band.marchFrom)
                    } else it
                },
            )
        } else {
            val merged = home.copy(
                soldiers = home.soldiers + band.soldiers,
                deputyIds = (home.deputyIds + band.members()).distinct().filter { it != home.leaderId },
                morale = ((home.morale + band.morale) / 2).coerceIn(0, 100),
            )
            state.copy(bands = state.bands.filter { it.id != band.id }.map { if (it.id == home.id) merged else it })
        }
        return arrived.say("${nameOf(state, band)}部入${siteName}。")
    }

    private fun slotOf(state: FieldState, band: Band): Int {
        val peers = state.bands.filter {
            it.forceId == band.forceId &&
                it.marchFrom == band.marchFrom &&
                (it.marchTo == band.marchTo || it.siteId == band.siteId || it.marchTo == band.siteId) &&
                !it.inside
        }.sortedBy { it.id }
        return peers.indexOfFirst { it.id == band.id }.coerceAtLeast(0)
    }

    private fun pointAlong(nodes: List<Site>, t: Float): Pair<Float, Float> {
        val segs = nodes.size - 1
        val dist = (t * segs).coerceIn(0f, segs.toFloat())
        val index = dist.toInt().coerceAtMost(segs - 1)
        val local = dist - index
        val a = nodes[index]
        val b = nodes[index + 1]
        return (a.x + (b.x - a.x) * local) to (a.y + (b.y - a.y) * local)
    }

    private fun offset(at: Pair<Float, Float>, from: Site, to: Site, slot: Int): Pair<Float, Float> {
        if (slot <= 0) return at
        val dx = to.x - from.x
        val dy = to.y - from.y
        val len = hypot(dx, dy).coerceAtLeast(0.0001f)
        val gap = 0.012f * slot
        return (at.first + (-dy / len) * gap) to (at.second + (dx / len) * gap)
    }

    private fun nameOf(state: FieldState, band: Band): String {
        if (band.supply) return "后勤"
        val id = band.leaderId ?: return "守军"
        return state.fighters[id]?.name ?: "守军"
    }

    private fun FieldState.say(line: String) = copy(log = (log + line).takeLast(FieldRules.LOG_KEEP))
}

data class RoadMeet(
    val fromId: String,
    val toId: String,
    val bandIds: List<String>,
)
