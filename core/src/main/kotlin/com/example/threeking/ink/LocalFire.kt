package com.example.threeking.ink

/**
 * 小地图上的火。着火只记格子和剩余旬数，画面用火贴图，不另写新字。
 */
object LocalFire {
    const val TEXTURE = "map/fire.png"
    const val FOREST_LEFT = 4
    const val GRASS_LEFT = 3
    const val PLAIN_LEFT = 2
    const val CITY_LEFT = 2
    const val FOREST_SPREAD = 40
    const val GRASS_SPREAD = 30
    const val PLAIN_SPREAD = 20
    const val OUT_CHANCE = 15
    const val WALL_BURN = 8
    const val STAND_MORALE = 8
    const val STAND_PERCENT = 10
    const val ROLL = 100
    const val LIT = "这一格有火。"
    const val WET = "河、海、渡口不能烧。"
    const val HARD = "这一格不能烧。"
    const val MISS = "放火未成。"
    const val STAND = "站在火上，减兵"
    const val WALL = "城墙着火，耐久剩"
    const val GONE = "火灭了。"

    fun key(q: Int, r: Int): Long = q.toLong() shl 32 or (r.toLong() and 0xffffffffL)

    fun qOf(key: Long): Int = (key shr 32).toInt()

    fun rOf(key: Long): Int = key.toInt()

    fun left(state: FieldState, q: Int, r: Int): Int = state.fires[key(q, r)] ?: 0

    fun burning(state: FieldState, q: Int, r: Int): Boolean = left(state, q, r) > 0

    fun wet(terrain: Terrain): Boolean =
        terrain == Terrain.WATER || terrain == Terrain.SEA || terrain == Terrain.FORD

    fun canBurn(map: LocalBattleMap, state: FieldState, cell: LocalCell): Boolean {
        if (wet(cell.terrain)) return false
        if (cell.mark == LocalMark.WALL) {
            val walls = state.stocks[map.site.id]?.walls ?: map.wallHp
            val side = cell.wallSide ?: 0
            return side in walls.indices && walls[side] > 0
        }
        if (cell.mark != LocalMark.GROUND) return true
        return cell.terrain == Terrain.FOREST || cell.terrain == Terrain.GRASS ||
            cell.terrain == Terrain.HILL || cell.terrain == Terrain.PLAIN
    }

    fun duration(cell: LocalCell): Int {
        if (cell.mark != LocalMark.GROUND) return CITY_LEFT
        return when (cell.terrain) {
            Terrain.FOREST -> FOREST_LEFT
            Terrain.GRASS, Terrain.HILL -> GRASS_LEFT
            else -> PLAIN_LEFT
        }
    }

    fun spreadChance(cell: LocalCell): Int {
        if (cell.mark != LocalMark.GROUND) return PLAIN_SPREAD
        return when (cell.terrain) {
            Terrain.FOREST -> FOREST_SPREAD
            Terrain.GRASS, Terrain.HILL -> GRASS_SPREAD
            else -> PLAIN_SPREAD
        }
    }

    fun light(state: FieldState, map: LocalBattleMap, q: Int, r: Int): FieldState {
        val cell = map.at(q, r) ?: return state
        if (!canBurn(map, state, cell)) return state
        return state.copy(fires = state.fires + (key(q, r) to duration(cell)))
    }

    fun clear(state: FieldState): FieldState =
        if (state.fires.isEmpty()) state else state.copy(fires = emptyMap())

    fun settle(state: FieldState, map: LocalBattleMap): FieldState {
        if (state.fires.isEmpty()) return state
        var current = burnStanding(state)
        current = burnWalls(current, map)
        val before = current.fires
        current = spread(current, map, before)
        current = fade(current, map, before)
        return current
    }

    private fun burnStanding(state: FieldState): FieldState {
        var current = state
        for (band in state.bands) {
            val q = band.localQ ?: continue
            val r = band.localR ?: continue
            if (band.soldiers <= 0 || !burning(current, q, r)) continue
            val loss = (band.soldiers / STAND_PERCENT).coerceAtLeast(1)
            val soldiers = (band.soldiers - loss).coerceAtLeast(0)
            val morale = (band.morale - STAND_MORALE).coerceAtLeast(0)
            current = current.copy(
                bands = current.bands.map {
                    if (it.id == band.id) it.copy(soldiers = soldiers, morale = morale) else it
                },
            )
            current = current.say("$STAND $loss。")
        }
        val wiped = current.bands.filter { it.localQ != null && !it.supply && it.soldiers <= 0 }
        if (wiped.isEmpty()) return current
        return current.copy(bands = current.bands.filter { band -> wiped.none { it.id == band.id } })
    }

    private fun burnWalls(state: FieldState, map: LocalBattleMap): FieldState {
        val stock = state.stocks[map.site.id] ?: return state
        if (stock.walls.isEmpty()) return state
        val litSides = map.wallCells().mapNotNull { cell ->
            if (burning(state, cell.q, cell.r)) cell.wallSide else null
        }.toSet()
        if (litSides.isEmpty()) return state
        val walls = stock.walls.toMutableList()
        var current = state
        for (side in litSides) {
            if (side !in walls.indices || walls[side] <= 0) continue
            walls[side] = (walls[side] - WALL_BURN).coerceAtLeast(0)
            current = current.say("$WALL ${walls[side]}。")
        }
        return current.copy(stocks = current.stocks + (map.site.id to stock.copy(walls = walls)))
    }

    private fun spread(state: FieldState, map: LocalBattleMap, before: Map<Long, Int>): FieldState {
        var current = state
        val next = current.fires.toMutableMap()
        for ((key, _) in before) {
            val q = qOf(key)
            val r = rOf(key)
            val cell = map.at(q, r) ?: continue
            val chance = spreadChance(cell)
            for (near in map.neighbors(q, r)) {
                val target = map.at(near.q, near.r) ?: continue
                val (rolled, number) = FieldRules.nextRoll(current, ROLL)
                current = rolled
                if (number >= chance) continue
                if (!canBurn(map, current, target)) continue
                next[key(near.q, near.r)] = duration(target)
            }
        }
        return current.copy(fires = next)
    }

    private fun fade(state: FieldState, map: LocalBattleMap, before: Map<Long, Int>): FieldState {
        var current = state
        val next = LinkedHashMap<Long, Int>()
        var wentOut = false
        for ((key, left) in current.fires) {
            val q = qOf(key)
            val r = rOf(key)
            val cell = map.at(q, r)
            if (cell == null || wet(cell.terrain) || !canKeep(map, current, cell)) {
                wentOut = true
                continue
            }
            val aged = if (key in before && left == before[key]) left - 1 else left
            if (aged <= 0) {
                wentOut = true
                continue
            }
            val (rolled, number) = FieldRules.nextRoll(current, ROLL)
            current = rolled
            if (number < OUT_CHANCE) {
                wentOut = true
                continue
            }
            next[key] = aged
        }
        current = current.copy(fires = next)
        return if (wentOut) current.say(GONE) else current
    }

    private fun canKeep(map: LocalBattleMap, state: FieldState, cell: LocalCell): Boolean {
        if (wet(cell.terrain)) return false
        if (cell.mark == LocalMark.WALL) return true
        return canBurn(map, state, cell) || cell.mark != LocalMark.GROUND
    }

    private fun FieldState.say(line: String) = copy(log = (log + line).takeLast(FieldRules.LOG_KEEP))
}
