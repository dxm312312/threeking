package com.example.threeking.domain

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 全国城关图上的方格。
 * 20×12 在许昌、宛、新野一带会把城点挤进同一格，邻接道路无路可绕，所以用 22×14。
 * 只走四向，城与关各占一格，道路是连通它们、且不借道第三座城关的格子。
 */
object MapBoard {
    const val COLS = 22
    const val ROWS = 14

    data class Cell(val col: Int, val row: Int)

    val cityCell: Map<String, Cell>
    val walkable: Set<Cell>

    private val cityByCell: Map<Cell, String>

    init {
        val used = mutableSetOf<Cell>()
        val assigned = linkedMapOf<String, Cell>()
        for (city in Content.cities.sortedBy { it.id }) {
            val prefer = preferred(city.x, city.y)
            val cell = if (prefer !in used) prefer else nearestFree(prefer, used)
            used += cell
            assigned[city.id] = cell
        }
        cityCell = assigned
        cityByCell = assigned.entries.associate { (id, cell) -> cell to id }
        val roads = mutableSetOf<Cell>()
        roads += assigned.values
        for (city in Content.cities) {
            for (link in city.links) {
                if (city.id >= link) continue
                val path = corridor(assigned.getValue(city.id), assigned.getValue(link))
                require(path.isNotEmpty()) { "道路不通 ${city.id}-$link" }
                roads += path
            }
        }
        walkable = roads
    }

    fun cellOf(cityId: String): Cell = cityCell.getValue(cityId)

    fun cityAt(cell: Cell): String? = cityByCell[cell]

    fun normX(col: Int): Float = col.toFloat() / (COLS - 1)

    fun normY(row: Int): Float = row.toFloat() / (ROWS - 1)

    fun moveRange(troop: Troop): Int = when (troop) {
        Troop.CAVALRY -> 5
        Troop.SPEAR -> 3
        Troop.BOW -> 3
    }

    fun adjacent(a: Cell, b: Cell): Boolean = abs(a.col - b.col) + abs(a.row - b.row) == 1

    fun manhattan(a: Cell, b: Cell): Int = abs(a.col - b.col) + abs(a.row - b.row)

    fun neighbors(cell: Cell): List<Cell> {
        val found = ArrayList<Cell>(4)
        val steps = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        for ((dc, dr) in steps) {
            val next = Cell(cell.col + dc, cell.row + dr)
            if (next.col !in 0 until COLS || next.row !in 0 until ROWS) continue
            if (next !in walkable) continue
            found += next
        }
        return found
    }

    /** 不进入 blocked，不含起点。 */
    fun reachable(from: Cell, range: Int, blocked: Set<Cell>): Set<Cell> {
        if (range <= 0) return emptySet()
        val result = mutableSetOf<Cell>()
        val dist = HashMap<Cell, Int>()
        dist[from] = 0
        val queue = ArrayDeque<Cell>()
        queue.add(from)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val soFar = dist.getValue(current)
            if (soFar == range) continue
            for (next in neighbors(current)) {
                if (next in blocked || next in dist) continue
                dist[next] = soFar + 1
                result += next
                queue.add(next)
            }
        }
        return result
    }

    /**
     * 朝 target 走出最多 range 格。目标格若被挡住（敌城、敌部队），就停在能走到的最近一格。
     * 已经在最佳格上时返回 null。
     */
    fun approach(from: Cell, target: Cell, range: Int, blocked: Set<Cell>): Cell? {
        if (range <= 0) return null
        val parent = HashMap<Cell, Cell?>()
        val dist = HashMap<Cell, Int>()
        parent[from] = null
        dist[from] = 0
        val queue = ArrayDeque<Cell>()
        queue.add(from)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for (next in neighbors(current)) {
                if (next in blocked || next in dist) continue
                dist[next] = dist.getValue(current) + 1
                parent[next] = current
                queue.add(next)
            }
        }
        val best = dist.keys.minWithOrNull(compareBy<Cell> { manhattan(it, target) }.thenBy { dist.getValue(it) })
            ?: return null
        if (best == from) return null
        val steps = dist.getValue(best).coerceAtMost(range)
        val path = ArrayList<Cell>()
        var cursor: Cell? = best
        while (cursor != null) {
            path += cursor
            cursor = parent[cursor]
        }
        path.reverse()
        return path[steps]
    }

    fun sallySpot(city: Cell, prey: Cell, occupied: Set<Cell>): Cell? {
        val cities = cityByCell.keys
        return neighbors(city)
            .filter { it !in cities && it !in occupied }
            .minByOrNull { manhattan(it, prey) }
    }

    /** 两座城之间是否有一条不进入第三座城关的道路。 */
    fun roadClear(fromId: String, toId: String): Boolean {
        val start = cellOf(fromId)
        val goal = cellOf(toId)
        val blocked = cityByCell.keys - start - goal
        val seen = HashSet<Cell>()
        val queue = ArrayDeque<Cell>()
        queue.add(start)
        seen += start
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (current == goal) return true
            for (next in neighbors(current)) {
                if (next in blocked || next in seen) continue
                seen += next
                queue.add(next)
            }
        }
        return false
    }

    private fun preferred(x: Float, y: Float): Cell {
        val col = (x * (COLS - 1)).roundToInt().coerceIn(0, COLS - 1)
        val row = (y * (ROWS - 1)).roundToInt().coerceIn(0, ROWS - 1)
        return Cell(col, row)
    }

    private fun nearestFree(origin: Cell, used: Set<Cell>): Cell {
        val seen = HashSet<Cell>()
        val queue = ArrayDeque<Cell>()
        queue.add(origin)
        seen += origin
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (current !in used) return current
            val steps = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
            for ((dc, dr) in steps) {
                val next = Cell(current.col + dc, current.row + dr)
                if (next.col !in 0 until COLS || next.row !in 0 until ROWS) continue
                if (next in seen) continue
                seen += next
                queue.add(next)
            }
        }
        error("没有空格可放城关")
    }

    private fun corridor(start: Cell, goal: Cell): List<Cell> {
        val blocked = cityByCell.keys - start - goal
        val parent = HashMap<Cell, Cell?>()
        parent[start] = null
        val queue = ArrayDeque<Cell>()
        queue.add(start)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (current == goal) {
                val path = ArrayList<Cell>()
                var cursor: Cell? = current
                while (cursor != null) {
                    path += cursor
                    cursor = parent[cursor]
                }
                return path
            }
            val steps = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
            for ((dc, dr) in steps) {
                val next = Cell(current.col + dc, current.row + dr)
                if (next.col !in 0 until COLS || next.row !in 0 until ROWS) continue
                if (next in parent || next in blocked) continue
                parent[next] = current
                queue.add(next)
            }
        }
        return emptyList()
    }
}
