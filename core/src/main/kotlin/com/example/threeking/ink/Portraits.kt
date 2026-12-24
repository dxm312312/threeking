package com.example.threeking.ink

/**
 * 名册和将领牌上的头像。有独像用独像，没有就按性别、年纪和文武落到通用像。
 * 地图上的部队仍用原来的兵种记号。
 */
object Portraits {
    const val DIR = "portraits"
    const val YEAR = 200

    val generic = listOf(
        "generic-civil",
        "generic-war",
        "generic-old",
        "generic-youth",
        "generic-woman",
        "generic-woman-war",
    )

    fun fileName(fighter: Fighter): String {
        val named = fighter.portrait.trim()
        if (named.isNotEmpty()) return named
        return "${fallback(fighter)}.jpg"
    }

    fun path(fighter: Fighter) = "$DIR/${fileName(fighter)}"

    fun fallback(fighter: Fighter): String {
        val age = if (fighter.born > 0) YEAR - fighter.born else 30
        if (fighter.gender == "女") {
            return if (fighter.war >= 70) "generic-woman-war" else "generic-woman"
        }
        if (age >= 55) return "generic-old"
        if (age in 1..22) return "generic-youth"
        if (fighter.war >= fighter.politics + 8) return "generic-war"
        return "generic-civil"
    }
}
