package com.example.threeking.ink

/**
 * 电脑在小地图上守城、攻城和野外交战。
 * 先打得到的敌军，再拆墙，走过去之后再打；仍未出手时才放火。
 */
object LocalCourt {
    const val AUTO_TURNS = 40

    fun act(state: FieldState, map: LocalBattleMap, allSides: Boolean = false): FieldState {
        var current = state
        val ids = current.bands.filter { band ->
            band.localQ != null && band.localR != null && band.soldiers > 0 && !band.supply &&
                (allSides || band.forceId != current.humanId)
        }.map { it.id }
        for (id in ids) current = actBand(current, live(map, current), id)
        return current
    }

    fun settleComputer(state: FieldState, sites: List<Site>): FieldState {
        var current = state
        val sieges = current.bands.mapNotNull { band ->
            val siteId = band.siteId ?: return@mapNotNull null
            if (band.inside || band.supply || band.soldiers <= 0 || RoadMarch.marching(band)) return@mapNotNull null
            if (!RoadMarch.opensLocal(current, band.forceId, siteId)) return@mapNotNull null
            siteId
        }.distinct()
        for (siteId in sieges) {
            if (humanInSiege(current, siteId)) continue
            val site = sites.firstOrNull { it.id == siteId } ?: continue
            val map = LocalBattleMap.generate(site, sites, current.stocks[siteId]?.walls)
            current = LocalFight.begin(current, map, sites)
            if (!LocalFight.fighting(current)) continue
            current = playOut(current, map)
        }
        var guard = 0
        while (guard++ < 8) {
            val meet = computerMeet(current, sites) ?: break
            val from = sites.firstOrNull { it.id == meet.fromId } ?: break
            val to = sites.firstOrNull { it.id == meet.toId } ?: break
            val map = LocalBattleMap.generateField(from, to, sites)
            current = LocalFight.beginField(current, map, meet)
            if (!LocalFight.fighting(current)) continue
            current = playOut(current, map)
        }
        return current
    }

    private fun playOut(state: FieldState, map: LocalBattleMap): FieldState {
        var current = state
        var liveMap = live(map, current)
        repeat(AUTO_TURNS) {
            if (!LocalFight.stillOpen(liveMap, current)) return LocalFight.finish(current, liveMap)
            current = LocalFire.settle(current, liveMap)
            current = act(current, liveMap, allSides = true)
            current = current.copy(
                bands = current.bands.map { band ->
                    if (band.localQ == null) band else band.copy(moved = false, acted = false)
                },
            )
            liveMap = live(liveMap, current)
            current = LocalFight.finish(current, liveMap)
        }
        return if (LocalFight.fighting(current)) LocalFight.leave(current, liveMap) else current
    }

    private fun humanInSiege(state: FieldState, siteId: String): Boolean {
        if (state.holds[siteId]?.forceId == state.humanId) return true
        return state.bands.any { band ->
            band.forceId == state.humanId && !band.supply && band.soldiers > 0 &&
                (band.siteId == siteId || band.marchTo == siteId)
        }
    }

    private fun computerMeet(state: FieldState, sites: List<Site>): RoadMeet? {
        val armies = state.bands.filter { RoadMarch.marching(it) && !it.supply && it.soldiers > 0 }
        val grouped = armies.groupBy { RoadMarch.hopOf(sites, it) }
        for ((hop, list) in grouped) {
            if (hop == null || list.size < 2) continue
            if (list.any { it.forceId == state.humanId }) continue
            val hostile = list.any { a -> list.any { b -> Diplomacy.wars(state, a.forceId, b.forceId) } }
            if (!hostile) continue
            val ids = list.map { it.id }
            if (ids.all { it in state.quietMeet }) continue
            return RoadMeet(hop.first, hop.second, ids)
        }
        return null
    }

    private fun actBand(state: FieldState, map: LocalBattleMap, bandId: String): FieldState {
        var current = state
        current = strikeNow(current, map, bandId)
        val afterHit = current.bands.find { it.id == bandId } ?: return current
        if (afterHit.acted || afterHit.soldiers <= 0 || afterHit.localQ == null) return current
        current = stepToward(current, map, bandId)
        current = strikeNow(current, map, bandId)
        val afterMove = current.bands.find { it.id == bandId } ?: return current
        if (afterMove.acted || afterMove.soldiers <= 0 || afterMove.localQ == null) return current
        return igniteNow(current, map, bandId)
    }

    private fun strikeNow(state: FieldState, map: LocalBattleMap, bandId: String): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state
        val q = band.localQ ?: return state
        val r = band.localR ?: return state
        val range = FieldRules.reachOf(band.kind)
        val prey = state.bands.filter { other ->
            other.localQ != null && other.localR != null && other.soldiers > 0 && !other.supply &&
                Diplomacy.wars(state, band.forceId, other.forceId) &&
                FieldRules.hexDist(q, r, other.localQ, other.localR) <= range
        }.minByOrNull { FieldRules.hexDist(q, r, it.localQ!!, it.localR!!) }
        if (prey != null) {
            val named = prey.leaderId ?: prey.deputyIds.firstOrNull() ?: ""
            val hit = LocalFight.strike(state, map, band.id, prey.localQ!!, prey.localR!!, named, byAi = true)
            if (hit.bands.find { it.id == band.id }?.acted == true) return hit
        }
        if (map.field) return state
        val owner = state.holds[map.site.id]?.forceId
        if (band.forceId == owner) return state
        val walls = state.stocks[map.site.id]?.walls ?: map.wallHp
        val wall = map.wallCells().firstOrNull { cell ->
            val side = cell.wallSide ?: return@firstOrNull false
            side in walls.indices && walls[side] > 0 && FieldRules.hexDist(q, r, cell.q, cell.r) <= range
        } ?: return state
        return LocalFight.strike(state, map, band.id, wall.q, wall.r, "", byAi = true)
    }

    private fun stepToward(state: FieldState, map: LocalBattleMap, bandId: String): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state
        val q = band.localQ ?: return state
        val r = band.localR ?: return state
        val goal = goalOf(state, map, band) ?: return state
        val staged = LocalFight.stage(state)
        val self = staged.bands.find { it.id == bandId } ?: return state
        val reach = FieldRules.reachable(staged, self, LocalFight.atlas(map, state))
        if (reach.isEmpty()) return state
        val dest = reach.keys.minByOrNull { FieldRules.hexDist(it.q, it.r, goal.q, goal.r) } ?: return state
        if (FieldRules.hexDist(dest.q, dest.r, goal.q, goal.r) >= FieldRules.hexDist(q, r, goal.q, goal.r)) return state
        return LocalFight.move(state, map, bandId, dest.q, dest.r, byAi = true)
    }

    private fun igniteNow(state: FieldState, map: LocalBattleMap, bandId: String): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state
        val q = band.localQ ?: return state
        val r = band.localR ?: return state
        if (band.leaderId == null) return state
        val range = FieldRules.reachOf(band.kind)
        val target = fireCell(state, map, band, q, r, range) ?: return state
        return LocalFight.ignite(state, map, bandId, target.q, target.r, byAi = true)
    }

    private fun fireCell(state: FieldState, map: LocalBattleMap, band: Band, q: Int, r: Int, range: Int): LocalCell? {
        val cells = map.cells.filter { cell ->
            FieldRules.hexDist(q, r, cell.q, cell.r) in 1..range && LocalFire.canBurn(map, state, cell)
        }
        val enemy = cells.firstOrNull { cell ->
            state.bands.any { other ->
                other.localQ == cell.q && other.localR == cell.r && other.soldiers > 0 &&
                    Diplomacy.wars(state, band.forceId, other.forceId)
            }
        }
        if (enemy != null) return enemy
        val wall = cells.firstOrNull { it.mark == LocalMark.WALL }
        if (wall != null) return wall
        return cells.firstOrNull { it.terrain == Terrain.FOREST || it.terrain == Terrain.GRASS || it.terrain == Terrain.HILL }
            ?: cells.firstOrNull()
    }

    private fun goalOf(state: FieldState, map: LocalBattleMap, band: Band): Hex? {
        val q = band.localQ ?: return null
        val r = band.localR ?: return null
        val enemies = state.bands.filter { other ->
            other.localQ != null && other.localR != null && other.soldiers > 0 && !other.supply &&
                Diplomacy.wars(state, band.forceId, other.forceId)
        }
        val nearestFoe = enemies.minByOrNull { FieldRules.hexDist(q, r, it.localQ!!, it.localR!!) }
        if (map.field) return nearestFoe?.let { Hex(it.localQ!!, it.localR!!) }
        val owner = state.holds[map.site.id]?.forceId
        if (band.forceId == owner) return nearestFoe?.let { Hex(it.localQ!!, it.localR!!) }
        val walls = state.stocks[map.site.id]?.walls ?: map.wallHp
        val intact = map.wallCells().filter { cell ->
            val side = cell.wallSide ?: return@filter false
            side in walls.indices && walls[side] > 0
        }
        if (intact.isNotEmpty()) {
            return intact.minBy { FieldRules.hexDist(q, r, it.q, it.r) }.let { Hex(it.q, it.r) }
        }
        if (nearestFoe != null) return Hex(nearestFoe.localQ!!, nearestFoe.localR!!)
        return Hex(LocalBattleMap.CENTER, LocalBattleMap.CENTER)
    }

    private fun live(map: LocalBattleMap, state: FieldState): LocalBattleMap =
        if (map.field) map else map.withWalls(state.stocks[map.site.id]?.walls ?: map.wallHp)
}
