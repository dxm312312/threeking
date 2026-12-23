package com.example.threeking.ink

/** 计策成功后挂在敌军身上的移动限制。减半留到下一次真正移动，降到 1 和不能移动只限下一旬。 */
enum class Drag { NONE, HALF, ONE, STOP }

enum class Scheme(val id: String, val label: String, val damagePercent: Int, val drag: Drag) {
    FIRE("scheme-fire", "火攻", 80, Drag.HALF),
    FLOOD("scheme-flood", "水攻", 70, Drag.ONE),
    AMBUSH("scheme-ambush", "埋伏", 120, Drag.NONE),
    NIGHT("scheme-night", "夜袭", 100, Drag.STOP),
}

data class SchemeGate(
    val scheme: Scheme,
    val allowed: Boolean,
    val matched: Boolean,
    val reason: String,
    val short: String,
)

/** 成功率的数字都在这里。基准 50，地形相符 +25，智力每差 1 点 ±1，智力修正最多 ±30，最后夹在 5 到 95。 */
object SchemeRules {
    const val BASE = 50
    const val TERRAIN = 25
    const val INTELLECT_POINT = 1
    const val INTELLECT_CAP = 30
    const val FLOOR = 5
    const val CEILING = 95
    const val OWN_UP = 10
    const val FOE_DOWN = 15
    const val OWN_DOWN = 15

    fun chance(matched: Boolean, ownIntellect: Int, foeIntellect: Int): Int {
        var rate = BASE
        if (matched) rate += TERRAIN
        val gap = (ownIntellect - foeIntellect).coerceIn(-INTELLECT_CAP, INTELLECT_CAP)
        rate += gap * INTELLECT_POINT
        return rate.coerceIn(FLOOR, CEILING)
    }

    fun gate(scheme: Scheme, terrain: Terrain, around: List<Terrain>, onPass: Boolean): SchemeGate {
        return when (scheme) {
            Scheme.FIRE -> fire(terrain, around)
            Scheme.FLOOD -> flood(terrain, around)
            Scheme.AMBUSH -> ambush(terrain, onPass)
            Scheme.NIGHT -> night(terrain)
        }
    }

    fun buttonLabel(scheme: Scheme, gate: SchemeGate): String {
        return if (gate.allowed) scheme.label else "${scheme.label}·${gate.short}"
    }

    private fun fire(terrain: Terrain, around: List<Terrain>): SchemeGate {
        val wet = terrain == Terrain.FORD || terrain == Terrain.SEA || terrain == Terrain.WATER ||
            around.any { it == Terrain.WATER || it == Terrain.SEA }
        if (wet) return SchemeGate(Scheme.FIRE, false, false, "邻河、渡口或海上不能火攻。", "邻水")
        return when (terrain) {
            Terrain.FOREST -> SchemeGate(Scheme.FIRE, true, true, "", "")
            Terrain.PLAIN, Terrain.GRASS, Terrain.HILL -> SchemeGate(Scheme.FIRE, true, false, "", "")
            else -> SchemeGate(Scheme.FIRE, false, false, "火攻要在林、丘、平原或草原。", "地形")
        }
    }

    private fun flood(terrain: Terrain, around: List<Terrain>): SchemeGate {
        val ok = terrain == Terrain.FORD || around.any { it == Terrain.WATER }
        return if (ok) SchemeGate(Scheme.FLOOD, true, true, "", "")
        else SchemeGate(Scheme.FLOOD, false, false, "水攻要贴着河或站在渡口。", "要贴河")
    }

    private fun ambush(terrain: Terrain, onPass: Boolean): SchemeGate {
        val ok = onPass || terrain == Terrain.FOREST || terrain == Terrain.HILL
        return if (ok) SchemeGate(Scheme.AMBUSH, true, true, "", "")
        else SchemeGate(Scheme.AMBUSH, false, false, "埋伏要在林、丘或关隘。", "要林丘")
    }

    private fun night(terrain: Terrain): SchemeGate {
        if (terrain == Terrain.WATER || terrain == Terrain.SEA) {
            return SchemeGate(Scheme.NIGHT, false, false, "夜袭不能在水上放。", "水上")
        }
        val matched = terrain == Terrain.FOREST || terrain == Terrain.HILL
        return SchemeGate(Scheme.NIGHT, true, matched, "", "")
    }
}
