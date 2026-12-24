package com.example.threeking.ink

/** 行军动画。规则已经走到终点，这里只负责把记号沿格子送过去。 */
data class MarchAnim(
    val bandId: String,
    val path: List<Hex>,
    val startedAt: Float,
    val duration: Float,
) {
    fun progress(now: Float): Float {
        if (duration <= 0f) return 1f
        return ((now - startedAt) / duration).coerceIn(0f, 1f)
    }

    fun done(now: Float) = progress(now) >= 1f

    fun at(now: Float, point: (Hex) -> Pair<Float, Float>?): Pair<Float, Float>? {
        if (path.isEmpty()) return null
        if (path.size == 1) return point(path.first())
        val t = progress(now) * (path.size - 1)
        val index = t.toInt().coerceAtMost(path.size - 2)
        val local = t - index
        val from = point(path[index]) ?: return point(path.last())
        val to = point(path[index + 1]) ?: return from
        return (from.first + (to.first - from.first) * local) to (from.second + (to.second - from.second) * local)
    }
}

/** 交战或计策的短反馈。 */
data class StrikeFlash(
    val q: Int,
    val r: Int,
    val kind: FlashKind,
    val startedAt: Float,
    val duration: Float = 0.25f,
) {
    fun alive(now: Float) = now - startedAt < duration
    fun fade(now: Float) = (1f - (now - startedAt) / duration).coerceIn(0f, 1f)
}

enum class FlashKind { HIT, FIRE, FLOOD, NIGHT }

data class FloatNote(
    val q: Int,
    val r: Int,
    val text: String,
    val startedAt: Float,
    val duration: Float = 1f,
) {
    fun alive(now: Float) = now - startedAt < duration
    fun rise(now: Float) = ((now - startedAt) / duration).coerceIn(0f, 1f)
}

data class BattleNote(
    val text: String,
    val season: Int,
    val hex: Hex? = null,
)

object BattleLog {
    fun sync(old: List<BattleNote>, log: List<String>, season: Int, locate: (String) -> Hex?): List<BattleNote> {
        val before = old.map { it.text }
        if (log.size >= old.size && log.take(old.size) == before) {
            return old + log.drop(old.size).map { BattleNote(it, season, locate(it)) }
        }
        if (old.size >= log.size && before.takeLast(log.size) == log) {
            return old.takeLast(log.size)
        }
        return log.map { BattleNote(it, season, locate(it)) }
    }

    fun shown(notes: List<BattleNote>, season: Int?): List<BattleNote> {
        if (season == null) return notes
        return notes.filter { it.season == season }
    }

    fun nextSeason(current: Int?, seasons: List<Int>): Int? {
        val order = listOf<Int?>(null) + seasons.distinct().sorted()
        val index = order.indexOf(current).let { if (it < 0) 0 else it }
        return order[(index + 1) % order.size]
    }

    fun label(season: Int?): String = if (season == null) "全部" else "第${season}旬"

    fun locate(text: String, sites: List<Site>, atlas: Atlas): Hex? {
        val hit = sites.filter { it.name.isNotEmpty() && it.name in text }.maxByOrNull { it.name.length } ?: return null
        return atlas.hexOf(hit.id)
    }
}

object MarchPath {
    fun between(grid: HexGrid, from: Hex, to: Hex): List<Hex> {
        if (from == to) return listOf(from)
        val prev = HashMap<Hex, Hex>()
        val queue = ArrayDeque<Hex>()
        val seen = HashSet<Hex>()
        queue.add(from)
        seen.add(from)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur == to) break
            for (next in grid.around(cur.q, cur.r)) {
                val hex = Hex(next.q, next.r)
                if (!seen.add(hex)) continue
                prev[hex] = cur
                queue.add(hex)
            }
        }
        if (to != from && to !in prev) return listOf(from, to)
        val path = ArrayList<Hex>()
        var cursor: Hex? = to
        while (cursor != null) {
            path += cursor
            cursor = prev[cursor]
        }
        path.reverse()
        return if (path.firstOrNull() == from) path else listOf(from, to)
    }

    fun duration(steps: Int): Float {
        val raw = (steps.coerceAtLeast(1) * 0.22f)
        return raw.coerceAtMost(1.2f)
    }
}
