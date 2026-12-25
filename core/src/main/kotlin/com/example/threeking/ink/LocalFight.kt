package com.example.threeking.ink

/**
 * 小地图上的移动和普通攻击。
 * 格子规则沿用现在的移动力、地形花费和射程。打部队、拆墙、占城分开做。
 */
object LocalFight {
    const val MOVE = "local-move"
    const val ATTACK = "local-attack"
    const val FIRE = "local-fire"
    const val SCHEME = "local-scheme"
    const val END = "local-turn"
    const val NEED_WALL = "先拆墙。"
    const val TITLE_SIEGE = "攻城"
    const val TITLE_FIELD = "官道遭遇"
    const val FIRE_LABEL = "放火"
    const val SCHEME_LABEL = "计策"
    const val FIRE_HINT = "再点要烧的格子。"

    fun fighting(state: FieldState): Boolean = state.bands.any { it.localQ != null }

    fun atlas(map: LocalBattleMap, state: FieldState): LocalAtlas =
        LocalAtlas(map.withWalls(state.stocks[map.site.id]?.walls ?: map.wallHp))

    fun flat(cells: Map<Hex, Terrain>): Atlas = FlatLocalAtlas(cells)

    fun stage(state: FieldState): FieldState = state.copy(
        bands = state.bands.filter { it.localQ != null && it.localR != null }.map { band ->
            band.copy(q = band.localQ!!, r = band.localR!!, inside = false)
        },
    )

    fun begin(state: FieldState, map: LocalBattleMap, sites: List<Site>): FieldState {
        val siteId = map.site.id
        val walls = state.stocks[siteId]?.walls ?: map.wallHp
        val live = map.withWalls(walls)
        var current = LocalFire.clear(state)
        val garrison = current.bands.filter { it.inside && it.siteId == siteId && it.soldiers > 0 }
        for (band in garrison) {
            current = putLocal(current, band.id, LocalBattleMap.CENTER, LocalBattleMap.CENTER)
        }
        val attackers = current.bands.filter {
            !it.inside && !it.supply && it.siteId == siteId && it.soldiers > 0 && it.localQ == null &&
                RoadMarch.opensLocal(current, it.forceId, siteId)
        }
        for (band in attackers) {
            val from = band.marchFrom?.let { id -> sites.firstOrNull { it.id == id } }
            val spot = entryCell(live, from, map.site, current)
            current = putLocal(current, band.id, spot.q, spot.r)
        }
        if (attackers.isEmpty()) {
            return current.copy(
                bands = current.bands.map { it.copy(localQ = null, localR = null) },
                localSiteId = null,
                localRoadFrom = null,
                localRoadTo = null,
            )
        }
        return current.copy(localSiteId = siteId, localRoadFrom = null, localRoadTo = null)
            .say("${map.site.name}$TITLE_SIEGE。")
    }

    fun beginField(state: FieldState, map: LocalBattleMap, meet: RoadMeet): FieldState {
        var current = LocalFire.clear(state)
        val ids = meet.bandIds.toSet()
        val armies = current.bands.filter { it.id in ids && !it.supply && it.soldiers > 0 }
        for (band in armies) {
            val edge = if (band.forceId == current.humanId) 0 else 1
            val spot = fieldEntry(map, edge, current)
            current = putLocal(current, band.id, spot.q, spot.r)
        }
        if (armies.size < 2) {
            return current.copy(
                bands = current.bands.map { it.copy(localQ = null, localR = null) },
                localSiteId = null,
                localRoadFrom = null,
                localRoadTo = null,
            )
        }
        return current.copy(localSiteId = null, localRoadFrom = meet.fromId, localRoadTo = meet.toId)
            .say("$TITLE_FIELD。")
    }

    fun restoreMap(state: FieldState, sites: List<Site>): LocalBattleMap? {
        val siteId = state.localSiteId
        if (siteId != null) {
            val site = sites.firstOrNull { it.id == siteId } ?: return null
            return LocalBattleMap.generate(site, sites, state.stocks[siteId]?.walls)
        }
        val fromId = state.localRoadFrom ?: return inferMap(state, sites)
        val toId = state.localRoadTo ?: return inferMap(state, sites)
        val from = sites.firstOrNull { it.id == fromId } ?: return null
        val to = sites.firstOrNull { it.id == toId } ?: return null
        return LocalBattleMap.generateField(from, to, sites)
    }

    private fun inferMap(state: FieldState, sites: List<Site>): LocalBattleMap? {
        if (!fighting(state)) return null
        val local = state.bands.filter { it.localQ != null && it.soldiers > 0 && !it.supply }
        val marching = local.filter { RoadMarch.marching(it) }
        if (marching.size >= 2) {
            val hop = marching.mapNotNull { RoadMarch.hopOf(sites, it) }.firstOrNull() ?: return null
            val from = sites.firstOrNull { it.id == hop.first } ?: return null
            val to = sites.firstOrNull { it.id == hop.second } ?: return null
            return LocalBattleMap.generateField(from, to, sites)
        }
        val siteId = local.mapNotNull { it.siteId }.firstOrNull { id ->
            local.any { band -> RoadMarch.opensLocal(state, band.forceId, id) }
        } ?: return null
        val site = sites.firstOrNull { it.id == siteId } ?: return null
        return LocalBattleMap.generate(site, sites, state.stocks[siteId]?.walls)
    }

    fun stillOpen(map: LocalBattleMap, state: FieldState): Boolean =
        if (map.field) fighting(state) && !fieldSettled(state) else fighting(state) && attackersHold(map, state)

    fun attackersHold(map: LocalBattleMap, state: FieldState): Boolean {
        if (map.field) return !fieldSettled(state)
        val owner = state.holds[map.site.id]?.forceId
        return state.bands.any { band ->
            band.localQ != null && band.soldiers > 0 && !band.supply && band.forceId != owner
        }
    }

    fun fieldSettled(state: FieldState): Boolean {
        val live = state.bands.filter { it.localQ != null && it.soldiers > 0 && !it.supply }
        return live.map { it.forceId }.distinct().size <= 1
    }

    fun place(state: FieldState, bandId: String, q: Int, r: Int): FieldState = putLocal(state, bandId, q, r)

    fun breachAll(state: FieldState, siteId: String): FieldState {
        val stock = state.stocks[siteId] ?: return state
        if (stock.walls.isEmpty()) return state
        return state.copy(stocks = state.stocks + (siteId to stock.copy(walls = stock.walls.map { 0 })))
    }

    fun move(state: FieldState, map: LocalBattleMap, bandId: String, q: Int, r: Int, byAi: Boolean = false): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state.say("没有这支部队。")
        if (band.localQ == null || band.localR == null) return state.say("这支部队不在小地图上。")
        val staged = stage(state)
        val atlas = atlas(map, state)
        val walked = FieldRules.move(staged, bandId, q, r, atlas, byAi)
        if (walked.bands.find { it.id == bandId }?.q != q || walked.bands.find { it.id == bandId }?.r != r) {
            return state.copy(log = walked.log, rng = walked.rng)
        }
        var current = merge(state, walked)
        current = current.copy(
            bands = current.bands.map { item ->
                if (item.id == bandId) item.copy(localQ = q, localR = r, moved = true, q = band.q, r = band.r, inside = band.inside) else item
            },
        )
        return occupyIfReady(current, map, bandId)
    }

    fun strike(
        state: FieldState,
        map: LocalBattleMap,
        bandId: String,
        q: Int,
        r: Int,
        officerId: String,
        tactic: Tactic = Tactic.NORMAL,
        byAi: Boolean = false,
    ): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state.say("没有这支部队。")
        if (band.localQ == null || band.localR == null) return state.say("这支部队不在小地图上。")
        val cell = map.at(q, r) ?: return state.say("打不到这一格。")
        val range = FieldRules.reachOf(band.kind)
        if (FieldRules.hexDist(band.localQ, band.localR, q, r) > range) return state.say("打不到这一格。")
        val walls = state.stocks[map.site.id]?.walls ?: map.wallHp
        if (cell.mark == LocalMark.WALL) {
            val side = cell.wallSide ?: 0
            if (side in walls.indices && walls[side] > 0) return chipWall(state, map, band, side)
        }
        val foe = state.bands.find { other ->
            other.localQ == q && other.localR == r && other.soldiers > 0 &&
                Diplomacy.wars(state, band.forceId, other.forceId)
        }
        if (foe != null) {
            if (!cityOpen(map, state, q, r) && cityCell(cell)) return state.say(NEED_WALL)
            return strikeTroop(state, map, band, foe, officerId, tactic, byAi)
        }
        if (cell.mark == LocalMark.WALL) return chipWall(state, map, band, cell.wallSide ?: 0)
        return state.say("这一格没有敌军。")
    }

    fun ignite(state: FieldState, map: LocalBattleMap, bandId: String, q: Int, r: Int, byAi: Boolean = false): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state.say("没有这支部队。")
        if (band.localQ == null || band.localR == null) return state.say("这支部队不在小地图上。")
        if (band.supply) return state.say("后勤不能放计策。")
        if (!byAi && band.forceId != state.humanId) return state.say("只能指挥自己的部队。")
        if (band.leaderId == null) return state.say("没有主将。")
        if (band.acted) return state.say("这支部队本回合已经交过手。")
        val cell = map.at(q, r) ?: return state.say("打不到这一格。")
        val range = FieldRules.reachOf(band.kind)
        if (FieldRules.hexDist(band.localQ, band.localR, q, r) > range) return state.say("打不到这一格。")
        if (LocalFire.wet(cell.terrain)) return state.say(LocalFire.WET)
        if (!LocalFire.canBurn(map, state, cell)) return state.say(LocalFire.HARD)
        val own = state.fighters[band.leaderId]
        val foe = state.bands.find { other ->
            other.localQ == q && other.localR == r && other.soldiers > 0 &&
                Diplomacy.wars(state, band.forceId, other.forceId)
        }
        val enemy = foe?.leaderId?.let { state.fighters[it] }
        val matched = cell.terrain == Terrain.FOREST && cell.mark == LocalMark.GROUND
        val rate = SchemeRules.chance(matched, own?.intellect ?: 0, enemy?.intellect ?: 0)
        val (rolled, number) = FieldRules.nextRoll(state, LocalFire.ROLL)
        val spent = rolled.copy(
            bands = rolled.bands.map { if (it.id == band.id) it.copy(acted = true, moved = true) else it },
        )
        if (number >= rate) {
            val mood = (band.morale - SchemeRules.OWN_DOWN).coerceAtLeast(0)
            return spent.copy(
                bands = spent.bands.map { if (it.id == band.id) it.copy(morale = mood, acted = true, moved = true) else it },
            ).say(LocalFire.MISS)
        }
        return LocalFire.light(spent, map, q, r).say(LocalFire.LIT)
    }

    fun scheme(
        state: FieldState,
        map: LocalBattleMap,
        bandId: String,
        q: Int,
        r: Int,
        scheme: Scheme,
    ): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state.say("没有这支部队。")
        if (band.localQ == null || band.localR == null) return state.say("这支部队不在小地图上。")
        val staged = stage(state).copy(
            bands = stage(state).bands.map { item ->
                if (item.id == bandId) item.copy(inside = false) else item
            },
        )
        val atlas = atlas(map, state)
        val acted = FieldRules.scheme(staged, bandId, q, r, scheme, atlas, onPass = false)
        var current = merge(state, acted)
        current = current.copy(
            bands = current.bands.map { item ->
                val now = acted.bands.find { it.id == item.id } ?: return@map item
                if (item.localQ == null) item
                else item.copy(
                    soldiers = now.soldiers,
                    morale = now.morale,
                    acted = now.acted,
                    moved = now.moved,
                    drag = now.drag,
                    localQ = now.q,
                    localR = now.r,
                    q = item.q,
                    r = item.r,
                    inside = item.inside,
                    leaderId = now.leaderId,
                    deputyIds = now.deputyIds,
                )
            }.filter { item ->
                acted.bands.any { it.id == item.id } || item.localQ == null
            },
            fighters = acted.fighters,
            rng = acted.rng,
            log = acted.log,
        )
        if (scheme == Scheme.FIRE && current.log.any { "火攻成功" in it }) {
            current = LocalFire.light(current, map, q, r)
        }
        return current
    }

    fun schemeGate(state: FieldState, map: LocalBattleMap, band: Band, scheme: Scheme): SchemeGate {
        val staged = band.copy(q = band.localQ ?: band.q, r = band.localR ?: band.r, inside = false)
        return FieldRules.schemeGate(scheme, staged, atlas(map, state), onPass = false)
    }

    fun endTurn(state: FieldState, map: LocalBattleMap): FieldState {
        val burned = LocalFire.settle(state, map)
        val live = if (map.field) map else map.withWalls(burned.stocks[map.site.id]?.walls ?: map.wallHp)
        val acted = LocalCourt.act(burned, live)
        val ready = acted.copy(
            bands = acted.bands.map { band ->
                if (band.localQ == null) band else band.copy(moved = false, acted = false)
            },
        )
        return finish(ready, live)
    }

    fun finish(state: FieldState, map: LocalBattleMap): FieldState {
        if (stillOpen(map, state) || !fighting(state)) return state
        return leave(state, map)
    }

    fun leave(state: FieldState, siteId: String): FieldState {
        val cleared = state.copy(
            fires = emptyMap(),
            localSiteId = null,
            localRoadFrom = null,
            localRoadTo = null,
            bands = state.bands.map { band ->
                if (band.localQ == null) band
                else band.copy(localQ = null, localR = null, siteId = band.siteId ?: siteId, moved = false, acted = false)
            },
        )
        return cleared.say("撤回全国图。")
    }

    fun leave(state: FieldState, map: LocalBattleMap): FieldState {
        if (!map.field) return leave(state, map.site.id)
        val quiet = state.bands.filter { it.localQ != null }.map { it.id }.toSet()
        val cleared = state.copy(
            fires = emptyMap(),
            quietMeet = state.quietMeet + quiet,
            localSiteId = null,
            localRoadFrom = null,
            localRoadTo = null,
            bands = state.bands.map { band ->
                if (band.localQ == null) band
                else band.copy(localQ = null, localR = null, moved = false, acted = false)
            },
        )
        return cleared.say("撤回全国图。")
    }

    fun titleOf(map: LocalBattleMap, state: FieldState): String {
        if (map.field) return TITLE_FIELD
        return if (fighting(state)) "${map.site.name}$TITLE_SIEGE" else map.site.name
    }

    private fun strikeTroop(
        state: FieldState,
        map: LocalBattleMap,
        band: Band,
        foe: Band,
        officerId: String,
        tactic: Tactic,
        byAi: Boolean,
    ): FieldState {
        val staged = stage(state)
        val atlas = TroopAtlas(atlas(map, state))
        val named = officerId.ifBlank { foe.leaderId ?: foe.deputyIds.firstOrNull() ?: "" }
        val fought = FieldRules.strike(staged, band.id, foe.localQ!!, foe.localR!!, named, atlas, tactic, byAi)
        var current = merge(state, fought)
        current = current.copy(
            bands = current.bands.map { item ->
                val now = fought.bands.find { it.id == item.id }
                when {
                    now == null && item.localQ != null -> item
                    now == null -> item
                    item.localQ == null -> item
                    else -> item.copy(
                        soldiers = now.soldiers,
                        morale = now.morale,
                        acted = now.acted,
                        moved = now.moved,
                        localQ = now.q,
                        localR = now.r,
                        q = item.q,
                        r = item.r,
                        inside = item.inside,
                        leaderId = now.leaderId,
                        deputyIds = now.deputyIds,
                    )
                }
            }.filter { item ->
                fought.bands.any { it.id == item.id } || item.localQ == null
            },
        )
        current = current.copy(fighters = fought.fighters, rng = fought.rng, log = fought.log, holds = fought.holds)
        return current
    }

    private fun chipWall(state: FieldState, map: LocalBattleMap, band: Band, side: Int): FieldState {
        if (band.acted) return state.say("这支部队本回合已经交过手。")
        val stock = state.stocks[map.site.id] ?: return state.say("这一格没有城墙。")
        if (side !in stock.walls.indices) return state.say("这一格没有城墙。")
        val before = stock.walls[side]
        if (before <= 0) return state.say("这面墙已经破了。")
        val after = (before - CityWorks.WALL_HIT).coerceAtLeast(0)
        val walls = stock.walls.toMutableList()
        walls[side] = after
        val name = CityWorks.wallName(stock.walls.size, side)
        val line = if (after == 0) "${name}破了。" else "${name}耐久剩 $after。"
        var current = state.copy(
            stocks = state.stocks + (map.site.id to stock.copy(walls = walls)),
            bands = state.bands.map { if (it.id == band.id) it.copy(acted = true, moved = true) else it },
        )
        if (before > 0) {
            val loss = CityWorks.covered(15, true).coerceAtMost((band.soldiers / 3).coerceAtLeast(1)).coerceAtLeast(1)
            current = current.copy(
                bands = current.bands.map {
                    if (it.id == band.id) it.copy(soldiers = (it.soldiers - loss).coerceAtLeast(1), acted = true, moved = true) else it
                },
            )
            current = current.say("${name}反击，减兵 $loss。")
        }
        return current.say(line)
    }

    private fun occupyIfReady(state: FieldState, map: LocalBattleMap, bandId: String): FieldState {
        if (map.field) return state
        val band = state.bands.find { it.id == bandId } ?: return state
        if (band.localQ != LocalBattleMap.CENTER || band.localR != LocalBattleMap.CENTER) return state
        val hold = state.holds[map.site.id] ?: return state
        if (hold.forceId == band.forceId) return state
        val garrison = state.bands.any { other ->
            other.soldiers > 0 && !other.supply && other.forceId != band.forceId &&
                other.siteId == map.site.id && (other.inside || other.localQ != null)
        }
        if (garrison) return state
        val taken = state.copy(holds = state.holds + (map.site.id to hold.copy(forceId = band.forceId)))
        val entered = LocalFire.clear(taken).copy(
            localSiteId = null,
            localRoadFrom = null,
            localRoadTo = null,
            bands = taken.bands.map { item ->
                when {
                    item.id == band.id -> item.copy(
                        inside = true,
                        siteId = map.site.id,
                        localQ = null,
                        localR = null,
                        marchTo = null,
                    )
                    item.localQ != null -> item.copy(localQ = null, localR = null)
                    else -> item
                }
            },
        )
        return entered.say("${hold.name}守军被打光，城关易主。")
    }

    private fun cityOpen(map: LocalBattleMap, state: FieldState, q: Int, r: Int): Boolean {
        val cell = map.at(q, r) ?: return false
        if (!cityCell(cell) && cell.mark != LocalMark.WALL) return true
        val walls = state.stocks[map.site.id]?.walls ?: map.wallHp
        if (walls.isEmpty()) return true
        return walls.any { it <= 0 }
    }

    private fun cityCell(cell: LocalCell): Boolean =
        cell.mark == LocalMark.CITY || cell.mark == LocalMark.GATE || cell.mark == LocalMark.DOCK

    private fun merge(before: FieldState, fought: FieldState): FieldState {
        val localIds = before.bands.filter { it.localQ != null }.map { it.id }.toSet()
        val kept = before.bands.filter { it.id !in localIds || fought.bands.any { now -> now.id == it.id } }
        return before.copy(
            bands = kept,
            fighters = fought.fighters,
            rng = fought.rng,
            log = fought.log,
            holds = fought.holds,
        )
    }

    private fun putLocal(state: FieldState, bandId: String, q: Int, r: Int): FieldState = state.copy(
        bands = state.bands.map { if (it.id == bandId) it.copy(localQ = q, localR = r) else it },
    )

    private fun entryCell(map: LocalBattleMap, from: Site?, site: Site, state: FieldState): Hex {
        val dx = (from?.x ?: site.x - 0.05f) - site.x
        val dy = (from?.y ?: site.y) - site.y
        val edge = when {
            kotlin.math.abs(dx) >= kotlin.math.abs(dy) && dx < 0f -> 0
            kotlin.math.abs(dx) >= kotlin.math.abs(dy) && dx > 0f -> 1
            dy < 0f -> 2
            else -> 3
        }
        val candidates = ArrayList<Hex>()
        when (edge) {
            0 -> for (r in 0 until LocalBattleMap.SIZE) candidates += Hex(1, r)
            1 -> for (r in 0 until LocalBattleMap.SIZE) candidates += Hex(LocalBattleMap.SIZE - 2, r)
            2 -> for (q in 0 until LocalBattleMap.SIZE) candidates += Hex(q, 1)
            else -> for (q in 0 until LocalBattleMap.SIZE) candidates += Hex(q, LocalBattleMap.SIZE - 2)
        }
        val taken = state.bands.mapNotNull { band ->
            val q = band.localQ ?: return@mapNotNull null
            val r = band.localR ?: return@mapNotNull null
            Hex(q, r)
        }.toSet()
        val mid = LocalBattleMap.CENTER
        return candidates
            .filter { hex -> hex !in taken && walkable(map, hex.q, hex.r) }
            .minByOrNull { FieldRules.hexDist(it.q, it.r, mid, mid) }
            ?: Hex(1, mid)
    }

    private fun fieldEntry(map: LocalBattleMap, edge: Int, state: FieldState): Hex {
        val candidates = ArrayList<Hex>()
        if (edge == 0) {
            for (r in 0 until LocalBattleMap.SIZE) candidates += Hex(1, r)
        } else {
            for (r in 0 until LocalBattleMap.SIZE) candidates += Hex(LocalBattleMap.SIZE - 2, r)
        }
        val taken = state.bands.mapNotNull { band ->
            val q = band.localQ ?: return@mapNotNull null
            val r = band.localR ?: return@mapNotNull null
            Hex(q, r)
        }.toSet()
        val mid = LocalBattleMap.CENTER
        return candidates
            .filter { hex -> hex !in taken && walkable(map, hex.q, hex.r) }
            .minByOrNull { FieldRules.hexDist(it.q, it.r, mid, mid) }
            ?: Hex(if (edge == 0) 1 else LocalBattleMap.SIZE - 2, mid)
    }

    private fun walkable(map: LocalBattleMap, q: Int, r: Int): Boolean {
        val cell = map.at(q, r) ?: return false
        if (cell.mark != LocalMark.GROUND) return cell.mark != LocalMark.WALL
        return FieldRules.stepCost(cell.terrain, TroopKind.SPEAR) != null
    }

    private fun FieldState.say(line: String) = copy(log = (log + line).takeLast(FieldRules.LOG_KEEP))
}

class LocalAtlas(private val map: LocalBattleMap) : Atlas {
    override fun terrain(q: Int, r: Int): Terrain? {
        val cell = map.at(q, r) ?: return null
        if (cell.mark == LocalMark.WALL) {
            val side = cell.wallSide ?: 0
            val hp = map.wallHp.getOrNull(side) ?: 0
            return if (hp > 0) Terrain.MOUNTAIN else Terrain.PLAIN
        }
        if (cell.mark != LocalMark.GROUND) return Terrain.PLAIN
        return cell.terrain
    }

    override fun neighbors(q: Int, r: Int): List<Hex> = map.neighbors(q, r)

    override fun siteAt(q: Int, r: Int): String? = null

    override fun hexOf(siteId: String): Hex? =
        if (siteId == map.site.id) Hex(LocalBattleMap.CENTER, LocalBattleMap.CENTER) else null
}

/** 打部队时不当成攻城，避免一下既拆墙又减兵。 */
private class TroopAtlas(private val inner: Atlas) : Atlas {
    override fun terrain(q: Int, r: Int): Terrain? = inner.terrain(q, r)
    override fun neighbors(q: Int, r: Int): List<Hex> = inner.neighbors(q, r)
    override fun siteAt(q: Int, r: Int): String? = null
    override fun hexOf(siteId: String): Hex? = inner.hexOf(siteId)
}

private class FlatLocalAtlas(
    private val cells: Map<Hex, Terrain>,
) : Atlas {
    override fun terrain(q: Int, r: Int): Terrain? = cells[Hex(q, r)]
    override fun neighbors(q: Int, r: Int): List<Hex> {
        val deltas = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        return deltas.map { Hex(q + it.first, r + it.second) }.filter { it in cells }
    }
    override fun siteAt(q: Int, r: Int): String? = null
    override fun hexOf(siteId: String): Hex? = null
}
