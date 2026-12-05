package com.example.threeking.domain

import kotlin.math.max
import kotlin.random.Random

private const val EMPLOY_COST = 50
private const val REWARD_COST = 60
private const val CONSCRIPT_GOLD = 80
private const val CONSCRIPT_FOOD = 60
private const val GIFT_COST = 120
private const val GIFT_GAIN = 15
private const val SOW_COST = 60
private const val ALLY_AT = 50

private const val INTRO = "建安五年春，袁绍起兵南下，曹操据守中原。刘备在小沛，孙权在江东，荆州、益州、西凉、汉中各自观望。\n\n你每季可行动三次：开发城池、征召士兵、招揽武将，或出征相邻城关。关隘产粮弱而城防强，破关方能入州。占满地图上全部城关，方算统一；灭掉宿敌亦可先成一局。六年为限。"

fun newGame(humanId: String): GameState {
    require(Content.forces.any { it.id == humanId })
    val officerStates = Content.officers.map { def ->
        var weapon: String? = null
        var horse: String? = null
        var treasure: String? = null
        for (equip in Content.uniqueEquipsFor(def.id)) {
            when (equip.slot) {
                EquipSlot.WEAPON -> if (weapon == null) weapon = equip.id
                EquipSlot.HORSE -> if (horse == null) horse = equip.id
                EquipSlot.TREASURE -> if (treasure == null) treasure = equip.id
            }
        }
        OfficerState(def.id, def.forceId, def.cityId, def.loyalty, alive = true, weapon, horse, treasure)
    }
    val cityStates = Content.cities.map { def ->
        CityState(def.id, def.startForce, null, def.gold, def.food, def.troops, def.agri, def.commerce, def.defense)
    }
    val ids = Content.forces.map { it.id }
    val relations = linkedMapOf<String, Int>()
    for (i in ids.indices) {
        for (j in i + 1 until ids.size) {
            relations[relKey(ids[i], ids[j])] = 30
        }
    }
    relations[relKey("cao", "yuan")] = 15
    relations[relKey("cao", "liu")] = 28
    relations[relKey("cao", "sun")] = 40
    relations[relKey("cao", "biao")] = 36
    relations[relKey("yuan", "liu")] = 34
    relations[relKey("sun", "biao")] = 42
    relations[relKey("zhang", "lu")] = 22
    relations[relKey("ma", "cao")] = 32
    var state = GameState(
        humanId = humanId,
        actingId = humanId,
        year = 200,
        season = 0,
        turn = 0,
        actionsLeft = 3,
        phase = Phase.EVENT,
        rng = 7,
        flash = "",
        reportAfterEvents = false,
        rulers = Content.forces.associate { it.id to it.rulerId },
        relations = relations,
        alliances = emptySet(),
        discovered = emptySet(),
        fired = setOf("intro"),
        cities = cityStates,
        officers = officerStates,
        pending = listOf(StoryBeat("官渡对峙", INTRO)),
        seasonLog = emptyList(),
        battle = null,
        queuedEnding = null,
        rejected = false,
    )
    for (city in Content.cities) state = state.refresh(city.id)
    return state
}

fun reduce(state: GameState, command: Command): GameState {
    val next = when (command) {
        Command.Ack -> acknowledge(state)
        Command.EndSeason -> endSeason(state)
        else -> applyCommand(state, command)
    }
    return if (next.rejected) next else next.copy(rejected = false)
}

fun relKey(a: String, b: String): String = if (a < b) "$a|$b" else "$b|$a"

fun dateLabel(year: Int, season: Int): String {
    val names = listOf("一", "二", "三", "四", "五", "六", "七", "八", "九", "十", "十一", "十二", "十三", "十四", "十五")
    val seasons = listOf("春", "夏", "秋", "冬")
    val n = names.getOrElse(year - 196) { year.toString() }
    return "建安${n}年 · ${seasons[season]}"
}

fun GameState.humanRelation(otherId: String): Int = relations[relKey(humanId, otherId)] ?: 30

fun GameState.isAllied(otherId: String): Boolean = relKey(humanId, otherId) in alliances

fun GameState.cityState(id: String): CityState = cities.first { it.id == id }

fun GameState.officerState(id: String): OfficerState = officers.first { it.id == id }

private fun GameState.fail(message: String): GameState = copy(flash = message, rejected = true)

private fun GameState.withCity(city: CityState): GameState =
    copy(cities = cities.map { if (it.id == city.id) city else it })

private fun GameState.withOfficer(officer: OfficerState): GameState =
    copy(officers = officers.map { if (it.id == officer.id) officer else it })

private fun GameState.spend(): GameState =
    if (actingId == humanId) copy(actionsLeft = actionsLeft - 1) else this

private fun GameState.refresh(cityId: String): GameState {
    val city = cities.first { it.id == cityId }
    if (city.forceId == null) return withCity(city.copy(governorId = null))
    val present = officers.filter { it.alive && it.cityId == cityId && it.forceId == city.forceId }
    if (present.any { it.id == city.governorId }) return this
    val ruler = rulers[city.forceId]
    val next = when {
        present.any { it.id == ruler } -> ruler
        else -> present.maxByOrNull { Content.officer(it.id).politics }?.id
    }
    return withCity(city.copy(governorId = next))
}

private fun GameState.owned(cityId: String): CityState? {
    val city = cities.find { it.id == cityId } ?: return null
    return if (city.forceId == actingId) city else null
}

private fun GameState.governorStat(city: CityState, pick: (OfficerDef) -> Int): Pair<Int, String?> {
    val present = officers.filter { it.alive && it.cityId == city.id && it.forceId == city.forceId }
    val chosen = present.find { it.id == city.governorId } ?: present.maxByOrNull { pick(Content.officer(it.id)) }
    return if (chosen == null) 35 to null else pick(Content.officer(chosen.id)) to chosen.id
}

private fun GameState.equipBonus(officerId: String, pick: (EquipDef) -> Int): Int {
    val live = officerState(officerId)
    return listOfNotNull(live.weaponId, live.horseId, live.treasureId)
        .sumOf { pick(Content.equip(it)) }
}

private fun skillFlat(officerId: String?, hook: SkillHook): Int {
    if (officerId == null) return 0
    return Content.skillsOf(officerId).filter { it.hook == hook }.sumOf { it.flat }
}

private fun battleSkillPct(officerId: String?, foe: Troop, defending: Boolean): Double {
    if (officerId == null) return 0.0
    var total = 0.0
    for (skill in Content.skillsOf(officerId)) {
        when (skill.hook) {
            SkillHook.BATTLE_POWER_PCT -> {
                if (skill.defendOnly && !defending) continue
                total += skill.pct
            }
            SkillHook.BATTLE_VS_TROOP -> if (skill.troop == foe) total += skill.pct
            else -> Unit
        }
    }
    return total.coerceAtMost(0.15)
}

private fun developCost(value: Int) = 40 + value

private fun developGain(politics: Int) = 4 + politics / 25

private fun GameState.relationOf(otherId: String): Int = relations[relKey(actingId, otherId)] ?: 30

private fun GameState.alliedWith(otherId: String): Boolean = relKey(actingId, otherId) in alliances

private fun GameState.afterAction(): GameState {
    val ending = computeEnding() ?: return copy(rejected = false)
    return when (phase) {
        Phase.BATTLE -> copy(queuedEnding = ending, rejected = false)
        else -> copy(phase = Phase.END, queuedEnding = ending, rejected = false)
    }
}

private fun GameState.computeEnding(): Ending? {
    if (!humanAlive()) {
        return Ending(false, "君主战死", "主公身死，部众星散。这一局霸业停在这里。")
    }
    val total = cities.size
    val mine = cities.count { it.forceId == humanId }
    if (mine >= total) {
        return Ending(true, "天下一统", "你已占满全部 $total 座城关，官渡乱世归于一统。")
    }
    val rival = Content.force(humanId).rivalId
    if (rival != null && cities.none { it.forceId == rival }) {
        return Ending(true, "宿敌溃灭", "${Content.force(rival).name}的旗帜已经从地图上消失。一统尚远，这一局宿敌先灭。")
    }
    return null
}

private fun GameState.humanAlive(): Boolean {
    val id = rulers[humanId] ?: return false
    return officers.any { it.id == id && it.alive }
}

private fun GameState.succession(forceId: String): GameState {
    val alive = officers.filter { it.alive && it.forceId == forceId && it.cityId != null }
    val still = cities.any { it.forceId == forceId }
    if (!still || alive.isEmpty()) {
        val keys = alliances.filterNot { key -> forceId in key.split("|") }.toSet()
        return copy(
            cities = cities.map { if (it.forceId == forceId) it.copy(forceId = null, governorId = null) else it },
            alliances = keys,
            rulers = rulers - forceId,
        )
    }
    val next = alive.maxBy { Content.officer(it.id).lead }
    return copy(rulers = rulers + (forceId to next.id))
}

private fun acknowledge(state: GameState): GameState = when (state.phase) {
    Phase.BATTLE -> if (state.queuedEnding != null) {
        state.copy(phase = Phase.END, battle = null)
    } else {
        state.copy(phase = Phase.PLAY, battle = null)
    }
    Phase.EVENT -> {
        val rest = state.pending.drop(1)
        if (rest.isNotEmpty()) {
            state.copy(pending = rest)
        } else {
            state.copy(
                pending = emptyList(),
                phase = if (state.reportAfterEvents) Phase.REPORT else Phase.PLAY,
            )
        }
    }
    Phase.REPORT -> state.copy(phase = Phase.PLAY)
    Phase.PLAY, Phase.END -> state
}

private fun endSeason(state: GameState): GameState {
    if (state.phase != Phase.PLAY || state.actingId != state.humanId) {
        return state.fail("先把眼前的事了结")
    }
    val human = state.humanId
    var current = state.copy(seasonLog = emptyList(), flash = "", rejected = false)
    for (force in Content.forces) {
        if (force.id == human) continue
        if (current.cities.none { it.forceId == force.id }) continue
        for (action in 1..3) {
            if (current.phase == Phase.END) break
            val thinking = current.copy(actingId = force.id, rejected = false)
            val command = chooseAi(thinking) ?: break
            val next = applyCommand(thinking, command)
            if (next.rejected) break
            val line = if (command is Command.March) "${force.name}：${next.flash}" else null
            current = next.copy(
                actingId = human,
                seasonLog = if (line != null) current.seasonLog + line else current.seasonLog,
                rejected = false,
            )
        }
        if (current.phase == Phase.END) {
            val ending = current.queuedEnding
            val extra = current.seasonLog.joinToString("\n")
            val merged = if (ending == null || extra.isBlank()) ending else ending.copy(body = ending.body + "\n" + extra)
            return current.copy(actingId = human, queuedEnding = merged)
        }
    }
    current = economy(current)
    current = desert(current)
    val nextTurn = current.turn + 1
    val dated = current.copy(
        turn = nextTurn,
        year = 200 + nextTurn / 4,
        season = nextTurn % 4,
        actionsLeft = 3,
        flash = "",
        actingId = human,
    )
    if (nextTurn >= 24) {
        val ending = dated.computeEnding() ?: timeScore(dated)
        return dated.copy(phase = Phase.END, queuedEnding = ending, actionsLeft = 0)
    }
    val fired = fire(dated, nextTurn)
    val hasEvent = fired.pending.isNotEmpty()
    return fired.copy(
        phase = if (hasEvent) Phase.EVENT else Phase.REPORT,
        reportAfterEvents = hasEvent,
        actingId = human,
    )
}

private fun timeScore(state: GameState): Ending {
    val total = state.cities.size
    val mine = state.cities.count { it.forceId == state.humanId }
    val bestOther = Content.forces.filter { it.id != state.humanId }.maxOf { force ->
        state.cities.count { it.forceId == force.id }
    }
    return if (mine == total) {
        Ending(true, "天下一统", "建安十年冬已过。你占满全部 $total 座城关，乱世收束。")
    } else if (mine > bestOther) {
        Ending(true, "六年之约", "建安十年冬已过。你拥有 $mine / $total 城关，多于任何一家，却未尽收山河。")
    } else {
        Ending(false, "时限已到", "建安十年冬已过。你拥有 $mine / $total 城关，未能压过群雄。")
    }
}

private fun economy(state: GameState): GameState {
    var goldIn = 0
    var foodIn = 0
    val notes = mutableListOf<String>()
    val cities = state.cities.map { city ->
        if (city.forceId == null) {
            city
        } else {
            val scale = Content.city(city.id).incomeScale
            val addGold = ((20 + city.commerce * 2) * scale).toInt()
            val addFood = ((30 + city.agri * 4) * scale).toInt()
            if (city.forceId == state.humanId) {
                goldIn += addGold
                foodIn += addFood
            }
            var food = city.food + addFood
            var troops = city.troops
            val upkeep = troops / 20
            if (food >= upkeep) {
                food -= upkeep
            } else {
                val lost = (upkeep - food) * 10
                troops = (troops - lost).coerceAtLeast(0)
                food = 0
                if (city.forceId == state.humanId && lost > 0) {
                    notes += "${Content.city(city.id).name}缺粮，逃散 $lost 人"
                }
            }
            city.copy(gold = city.gold + addGold, food = food, troops = troops)
        }
    }
    val summary = "你的领地本季入金 $goldIn、入粮 $foodIn。"
    return state.copy(cities = cities, seasonLog = listOf(summary) + state.seasonLog + notes)
}

private fun desert(state: GameState): GameState {
    var current = state
    val notes = mutableListOf<String>()
    for (officer in state.officers) {
        if (!officer.alive || officer.forceId == null || officer.cityId == null) continue
        if (current.rulers[officer.forceId] == officer.id) continue
        val city = current.cities.first { it.id == officer.cityId }
        if (city.food > 0) continue
        if (officer.loyalty <= 10) {
            current = current.withOfficer(officer.copy(forceId = null, loyalty = 30))
            current = current.copy(discovered = current.discovered + officer.id)
            if (officer.forceId == current.humanId) {
                notes += "${Content.officer(officer.id).name}因断粮离去"
            }
        } else {
            current = current.withOfficer(officer.copy(loyalty = officer.loyalty - 10))
        }
    }
    for (city in Content.cities) current = current.refresh(city.id)
    return current.copy(seasonLog = current.seasonLog + notes)
}

private data class StoryEvent(
    val id: String,
    val turn: Int,
    val title: String,
    val run: (GameState) -> Pair<GameState, String>,
)

private fun fire(state: GameState, turn: Int): GameState {
    var current = state
    val beats = mutableListOf<StoryBeat>()
    for (event in storyEvents) {
        if (event.turn != turn || event.id in current.fired) continue
        val (next, body) = event.run(current)
        current = next.copy(fired = next.fired + event.id)
        beats += StoryBeat(event.title, body)
    }
    return current.copy(pending = beats)
}

private val storyEvents = listOf(
    StoryEvent("liu_path", 1, "小沛风声") { state ->
        val alive = state.officers.any { it.id == "liu_bei" && it.alive }
        val cities = state.cities.filter { it.forceId == "liu" }
        val text = when {
            !alive || cities.isEmpty() -> "刘备势穷，中原的故事换了一条路走。"
            state.humanId == "liu" -> "你在小沛安顿流民。北面是袁绍，西面是曹操，可先拣一座兵少的邻城。"
            else -> "刘备驻在${Content.city(cities.first().id).name}，声势尚弱，却常有人来投。"
        }
        state to text
    },
    StoryEvent("guan_yu", 2, "关羽") { state ->
        val guan = state.officers.first { it.id == "guan_yu" }
        val text = when {
            !guan.alive -> "关羽已不在人世，桃园旧约少了一人。"
            guan.forceId == "liu" -> "关羽仍随刘备，只说日后同赴中原。"
            guan.forceId == "cao" -> "关羽身在曹营，每日向南眺望，口中仍是旧主。"
            else -> "关羽流落${guan.cityId?.let { Content.city(it).name } ?: "途中"}，去向未定。"
        }
        state to text
    },
    StoryEvent("wuchao", 3, "乌巢") { state ->
        val yuanCities = state.cities.filter { it.forceId == "yuan" }
        val allied = relKey("cao", "yuan") in state.alliances
        when {
            allied -> state to "曹操与袁绍既已结盟，乌巢没有火可放。"
            yuanCities.isEmpty() -> state to "袁氏已散，乌巢只剩别人的旧事。"
            else -> {
                val target = yuanCities.maxBy { it.food }
                val hit = target.copy(food = target.food / 2, troops = target.troops * 9 / 10)
                var next = state.withCity(hit)
                val xu = next.officers.first { it.id == "xu_you" }
                val defected = xu.alive && xu.forceId == "yuan"
                if (defected) {
                    next = next.withOfficer(xu.copy(forceId = null, cityId = "xuchang", loyalty = 36))
                    next = next.copy(discovered = next.discovered + "xu_you")
                    val chunyu = next.officers.first { it.id == "chunyu_qiong" }
                    if (chunyu.alive && chunyu.forceId == "yuan") {
                        next = next.withOfficer(chunyu.copy(loyalty = (chunyu.loyalty - 10).coerceAtLeast(1)))
                    }
                }
                val text = when {
                    state.humanId == "yuan" && defected ->
                        "夜半火起，${Content.city(target.id).name}粮屯被烧去一半。帐中都说是许攸投曹后献的计。"
                    state.humanId == "yuan" ->
                        "夜半火起，${Content.city(target.id).name}的粮屯被烧去一半。军中都说是曹军所为。"
                    defected && state.humanId == "cao" ->
                        "许攸夜奔许昌，指出乌巢虚实。${Content.city(target.id).name}粮屯起火，袁军底气去了一截。此人已可登用。"
                    defected ->
                        "许攸叛袁奔许昌，${Content.city(target.id).name}粮屯夜焚。河北军心已乱。"
                    else ->
                        "${Content.city(target.id).name}粮屯夜焚，袁绍大军的底气去了一截。"
                }
                next to text
            }
        }
    },
    StoryEvent("yuan_death", 8, "袁绍病重") { state ->
        val yuan = state.officers.first { it.id == "yuan_shao" }
        val hasCities = state.cities.any { it.forceId == "yuan" }
        when {
            state.humanId == "yuan" && yuan.alive -> {
                val dropped = state.officers.map { officer ->
                    if (officer.alive && officer.forceId == "yuan" && officer.id != "yuan_shao") {
                        officer.copy(loyalty = (officer.loyalty - 10).coerceAtLeast(1))
                    } else {
                        officer
                    }
                }
                state.copy(officers = dropped) to "你大病一场，还是撑了过来。河北诸将人心浮动。"
            }
            !yuan.alive || !hasCities -> state to "袁绍早就不在了，河北按另一套规矩过日子。"
            else -> {
                var next = state.withOfficer(yuan.copy(alive = false, forceId = null, cityId = null))
                next = next.copy(officers = next.officers.map { officer ->
                    if (officer.alive && officer.forceId == "yuan") {
                        officer.copy(loyalty = (officer.loyalty - 12).coerceAtLeast(1))
                    } else {
                        officer
                    }
                })
                next = next.succession("yuan")
                val heir = next.rulers["yuan"]?.let { Content.officer(it).name }
                val text = if (heir == null) {
                    "袁绍病逝，河北再无袁氏旗帜。"
                } else {
                    "袁绍病逝。诸子不和，$heir 暂摄军务，河北人心已乱。"
                }
                next to text
            }
        }
    },
    StoryEvent("yecheng", 16, "邺城") { state ->
        val ye = state.cities.first { it.id == "ye" }
        val caoAlive = state.cities.any { it.forceId == "cao" }
        when (ye.forceId) {
            "yuan" -> {
                val text = if (caoAlive) "曹操的兵锋压到邺城，城中粮草吃紧。" else "邺城仍在袁氏手中，只是守军比从前更疲。"
                val hit = if (caoAlive) ye.copy(troops = ye.troops * 9 / 10, food = ye.food * 4 / 5) else ye
                state.withCity(hit) to text
            }
            state.humanId -> state to "邺城在你手中，河北的门户已经打开。"
            null -> state to "邺城此刻无主，谁先进入，谁就握住河北。"
            else -> state to "${Content.force(ye.forceId).name}占着邺城，河北的旧账还没算完。"
        }
    },
    StoryEvent("jingzhou", 20, "荆州风声") { state ->
        val text = when (state.humanId) {
            "cao" -> "河北的尘埃将定。南边荆州不稳，江东水师已在操练。那是后话。"
            "sun" -> "江北有人打量荆州。你的水师若再练一季，便能听见更大的风声。"
            "biao" -> "荆州城头能望见北方的烟。江东使人往来更勤，你得想好靠向谁。"
            else -> "荆州方向不稳，江东水师已在操练。官渡这一篇将尽，赤壁还在后面。"
        }
        state to text
    },
    StoryEvent("jia_xu_word", 4, "毒士风声") { state ->
        val officer = state.officers.first { it.id == "jia_xu" }
        val text = when {
            !officer.alive -> "贾诩的计策再无人可问，襄阳一带只剩传闻。"
            officer.forceId == null -> "襄阳城外有人说起贾诩。此人善计，却还在观望。"
            officer.forceId == state.humanId -> "贾诩已入你帐下。帐中人都说，往后出征的计策更阴狠几分。"
            else -> "贾诩投向了${Content.force(officer.forceId).name}。荆襄一带都在传他的毒计。"
        }
        state to text
    },
    StoryEvent("yang_song_bribe", 5, "汉中索贿") { state ->
        val song = state.officers.first { it.id == "yang_song" }
        val hanzhong = state.cities.first { it.id == "hanzhong" }
        when {
            !song.alive || song.forceId != "lu" -> state to "杨松已不在张鲁帐下，汉中少了一桩贪墨的闲话。"
            else -> {
                val drained = hanzhong.copy(gold = (hanzhong.gold - 80).coerceAtLeast(40))
                val next = state
                    .withCity(drained)
                    .withOfficer(song.copy(loyalty = (song.loyalty - 12).coerceAtLeast(20)))
                val text = if (state.humanId == "lu") {
                    "杨松借军需之名索贿，汉中府库少了一截。军中对他的怨言更重了。"
                } else {
                    "汉中传出杨松索贿的消息。张鲁帐下此人忠诚更松，或许可谋。"
                }
                next to text
            }
        }
    },
    StoryEvent("pang_tong_word", 6, "凤雏消息") { state ->
        val officer = state.officers.first { it.id == "pang_tong" }
        val text = when {
            !officer.alive -> "庞统已不在人世，凤雏之名只剩江陵的旧话。"
            officer.forceId == null -> "江陵一带有人提起庞统。卧龙凤雏得一可安天下的话，又被嚼了一回。"
            officer.forceId == state.humanId -> "庞统已归你所用。帐中智囊又多一人，出谋划策时声音更杂、也更稳。"
            else -> "庞统去了${Content.force(officer.forceId).name}。荆南的隐士行情，这一季变了。"
        }
        state to text
    },
    StoryEvent("wolong_word", 7, "卧龙消息") { state ->
        val officer = state.officers.first { it.id == "zhuge_liang" }
        val text = when {
            !officer.alive -> "卧龙已逝，襄阳一带再无人讲《梁父吟》。"
            officer.forceId == null -> "襄阳城外隆中有人隐居，人称卧龙。得此人者，可安一方。"
            officer.forceId == state.humanId -> "诸葛亮已出山相助。帐中诸将都说，往后行军布阵，要听军师的。"
            else -> "诸葛亮去了${Content.force(officer.forceId).name}。荆襄名士的去向，这一季已定。"
        }
        state to text
    },
    StoryEvent("lu_bu_word", 8, "吕布踪迹") { state ->
        val officer = state.officers.first { it.id == "lu_bu" }
        val text = when {
            !officer.alive -> "吕布已不在人世，人中吕布的传闻只剩战场旧话。"
            officer.forceId == null -> "濮阳一带又起风声：吕布尚在游荡，谁先招到，谁就要防他反噬。"
            officer.forceId == state.humanId -> "吕布已在你帐下。帐中有人贺喜，也有人夜不能寐。"
            else -> "吕布投了${Content.force(officer.forceId).name}。中原诸军都要重新掂量此人。"
        }
        state to text
    },
    StoryEvent("zhang_song_offer", 10, "张松献图") { state ->
        val song = state.officers.first { it.id == "zhang_song" }
        when {
            !song.alive -> state to "张松已不在人世，西川的地图再无人暗中递出。"
            song.forceId != "zhang" -> {
                val text = if (song.forceId == state.humanId) {
                    "张松已在你帐下。益州虚实，他比谁都嘴碎。"
                } else if (song.forceId == null) {
                    "张松流落在外，仍念叨西川可图。"
                } else {
                    "张松去了${Content.force(song.forceId).name}，益州的闲话少了一半。"
                }
                state to text
            }
            else -> {
                val next = state.withOfficer(song.copy(loyalty = (song.loyalty - 10).coerceAtLeast(20)))
                val text = if (state.humanId == "zhang") {
                    "张松私下怨你不能用他。左右都说此人外通，不可不防。"
                } else {
                    "成都有人传张松欲献西川地理。刘璋帐下此人忠诚更松，或可招揽。"
                }
                next to text
            }
        }
    },
    StoryEvent("wei_yan_word", 11, "魏延动静") { state ->
        val officer = state.officers.first { it.id == "wei_yan" }
        val text = when {
            !officer.alive -> "魏延已不在人世，长沙一带少了一员傲将。"
            officer.forceId == null -> "长沙城外有人提起魏延。此人勇而傲，谁用谁先掂量军法。"
            officer.forceId == state.humanId -> "魏延已入你帐下。帐中有人喜其勇，也有人嫌其傲。"
            else -> "魏延投了${Content.force(officer.forceId).name}。荆南的武勇行情又变了一截。"
        }
        state to text
    },
)

private fun applyCommand(state: GameState, command: Command): GameState {
    if (command is Command.Ack || command is Command.EndSeason) return state
    if (state.phase != Phase.PLAY) return state.fail("此刻无法下令")
    if (state.actingId == state.humanId && state.actionsLeft <= 0) return state.fail("行动点已用尽")
    return when (command) {
        is Command.Develop -> develop(state, command)
        is Command.Conscript -> conscript(state, command)
        is Command.Transport -> transport(state, command)
        is Command.Search -> search(state, command)
        is Command.Employ -> employ(state, command)
        is Command.Appoint -> appoint(state, command)
        is Command.Reward -> reward(state, command)
        is Command.MoveOfficer -> moveOfficer(state, command)
        is Command.March -> march(state, command)
        is Command.Propose -> propose(state, command)
        is Command.BreakAlliance -> breakAlliance(state, command)
        is Command.Gift -> gift(state, command)
        is Command.Sow -> sow(state, command)
        Command.Ack, Command.EndSeason -> state
    }
}

private fun developCap(def: CityDef, field: Field): Int = when {
    !def.isPass -> 100
    field == Field.DEFENSE -> 100
    else -> 50
}

private fun develop(state: GameState, command: Command.Develop): GameState {
    val city = state.owned(command.cityId) ?: return state.fail("只能经营己方城池")
    val def = Content.city(city.id)
    val current = when (command.field) {
        Field.AGRI -> city.agri
        Field.COMMERCE -> city.commerce
        Field.DEFENSE -> city.defense
    }
    val cap = developCap(def, command.field)
    if (current >= cap) return state.fail("${def.name}${command.field.cname()}已达上限")
    val cost = developCost(current)
    if (city.gold < cost) return state.fail("金钱不足，需要 $cost")
    val (politics, governorId) = state.governorStat(city, OfficerDef::politics)
    val politicsBoost = politics + if (governorId != null) state.equipBonus(governorId, EquipDef::politics) else 0
    var gain = developGain(politicsBoost) + skillFlat(governorId, SkillHook.DEVELOP_GAIN)
    if (def.isPass && command.field != Field.DEFENSE) gain = (gain + 1) / 2
    val updated = (current + gain).coerceAtMost(cap)
    val next = when (command.field) {
        Field.AGRI -> city.copy(gold = city.gold - cost, agri = updated)
        Field.COMMERCE -> city.copy(gold = city.gold - cost, commerce = updated)
        Field.DEFENSE -> city.copy(gold = city.gold - cost, defense = updated)
    }
    return state.spend().withCity(next)
        .copy(flash = "${def.name}${command.field.cname()}升至 $updated")
        .afterAction()
}

private fun conscript(state: GameState, command: Command.Conscript): GameState {
    val city = state.owned(command.cityId) ?: return state.fail("只能在己方城征兵")
    if (city.gold < CONSCRIPT_GOLD || city.food < CONSCRIPT_FOOD) return state.fail("征兵需要金 $CONSCRIPT_GOLD、粮 $CONSCRIPT_FOOD")
    val (leadBase, governorId) = state.governorStat(city, OfficerDef::lead)
    val lead = leadBase + if (governorId != null) state.equipBonus(governorId, EquipDef::lead) else 0
    val gained = 200 + lead * 3 + skillFlat(governorId, SkillHook.CONSCRIPT_GAIN)
    val troops = city.troops + gained
    return state.spend().withCity(city.copy(gold = city.gold - CONSCRIPT_GOLD, food = city.food - CONSCRIPT_FOOD, troops = troops))
        .copy(flash = "${Content.city(city.id).name}征得 $gained 人，现有 $troops")
        .afterAction()
}

private fun transport(state: GameState, command: Command.Transport): GameState {
    val from = state.owned(command.fromId) ?: return state.fail("只能从己方城运送")
    val to = state.owned(command.toId) ?: return state.fail("目的地不是己方城")
    if (command.toId !in Content.city(from.id).links) return state.fail("道路不通")
    val gold = from.gold / 2
    val food = from.food / 2
    if (gold == 0 && food == 0) return state.fail("没有可运送的物资")
    val moved = state.spend()
        .withCity(from.copy(gold = from.gold - gold, food = from.food - food))
        .withCity(to.copy(gold = to.gold + gold, food = to.food + food))
    return moved.copy(flash = "已向${Content.city(to.id).name}运送金 $gold、粮 $food").afterAction()
}

private fun search(state: GameState, command: Command.Search): GameState {
    val city = state.owned(command.cityId) ?: return state.fail("只能在己方城搜寻")
    if (Content.city(city.id).isPass) return state.fail("关隘不宜搜寻人才")
    val hidden = state.officers.filter {
        it.alive && it.forceId == null && it.cityId == city.id && it.id !in state.discovered
    }
    val pick = hidden.maxByOrNull { Content.officer(it.id).intellect } ?: return state.fail("没有访到人才")
    val name = Content.officer(pick.id).name
    return state.spend().copy(discovered = state.discovered + pick.id, flash = "访得在野武将$name").afterAction()
}

private fun employ(state: GameState, command: Command.Employ): GameState {
    val city = state.owned(command.cityId) ?: return state.fail("只能在己方城登用")
    val officer = state.officers.find { it.id == command.officerId } ?: return state.fail("没有此人")
    if (!officer.alive || officer.forceId != null || officer.cityId != city.id || officer.id !in state.discovered) {
        return state.fail("此人不能登用")
    }
    if (city.gold < EMPLOY_COST) return state.fail("登用需要 $EMPLOY_COST 金")
    val hired = officer.copy(forceId = state.actingId, loyalty = 64)
    return state.spend()
        .withCity(city.copy(gold = city.gold - EMPLOY_COST))
        .withOfficer(hired)
        .refresh(city.id)
        .copy(flash = "${Content.officer(officer.id).name}投入帐下")
        .afterAction()
}

private fun appoint(state: GameState, command: Command.Appoint): GameState {
    val officer = state.officers.find { it.id == command.officerId } ?: return state.fail("没有此人")
    val city = state.owned(command.cityId) ?: return state.fail("只能委任己方城")
    if (!officer.alive || officer.forceId != state.actingId || officer.cityId != city.id) return state.fail("武将不在此城")
    val post = if (Content.city(city.id).isPass) "关将" else "太守"
    if (city.governorId == officer.id) return state.fail("已是$post")
    return state.spend()
        .withCity(city.copy(governorId = officer.id))
        .copy(flash = "${Content.officer(officer.id).name}出任${Content.city(city.id).name}$post")
        .afterAction()
}

private fun reward(state: GameState, command: Command.Reward): GameState {
    val officer = state.officers.find { it.id == command.officerId } ?: return state.fail("没有此人")
    if (!officer.alive || officer.forceId != state.actingId || officer.cityId == null) return state.fail("无法赏赐")
    val city = state.owned(officer.cityId) ?: return state.fail("武将不在己方城")
    if (officer.loyalty >= 100) return state.fail("忠诚已满")
    if (city.gold < REWARD_COST) return state.fail("赏赐需要 $REWARD_COST 金")
    val loyalty = (officer.loyalty + 12).coerceAtMost(100)
    return state.spend()
        .withCity(city.copy(gold = city.gold - REWARD_COST))
        .withOfficer(officer.copy(loyalty = loyalty))
        .copy(flash = "${Content.officer(officer.id).name}忠诚升至 $loyalty")
        .afterAction()
}

private fun moveOfficer(state: GameState, command: Command.MoveOfficer): GameState {
    val officer = state.officers.find { it.id == command.officerId } ?: return state.fail("没有此人")
    if (!officer.alive || officer.forceId != state.actingId || officer.cityId == null) return state.fail("无法调动")
    if (!state.owned(officer.cityId).let { it != null }) return state.fail("武将不在己方城")
    val destination = state.owned(command.toCityId) ?: return state.fail("目的地不是己方城")
    if (officer.cityId == destination.id) return state.fail("已在此城")
    if (destination.id !in Content.city(officer.cityId).links) return state.fail("道路不通")
    val fromId = officer.cityId
    return state.spend()
        .withOfficer(officer.copy(cityId = destination.id))
        .refresh(fromId)
        .refresh(destination.id)
        .copy(flash = "${Content.officer(officer.id).name}已前往${Content.city(destination.id).name}")
        .afterAction()
}

private data class Side(
    val name: String,
    val lead: Int,
    val war: Int,
    val intellect: Int,
    val troop: Troop,
    val named: Boolean,
    val officerId: String? = null,
)

private fun GameState.combatSide(officerId: String): Side {
    val def = Content.officer(officerId)
    return Side(
        name = def.name,
        lead = def.lead + equipBonus(officerId, EquipDef::lead),
        war = def.war + equipBonus(officerId, EquipDef::war),
        intellect = def.intellect + equipBonus(officerId, EquipDef::intellect),
        troop = def.troop,
        named = true,
        officerId = officerId,
    )
}

private fun march(state: GameState, command: Command.March): GameState {
    val from = state.owned(command.fromId) ?: return state.fail("只能从己方城出兵")
    if (command.toId !in Content.city(from.id).links) return state.fail("道路不通")
    val target = state.cities.find { it.id == command.toId } ?: return state.fail("没有这座城")
    val ids = command.officerIds.distinct()
    if (ids.isEmpty()) return state.fail("需要主将")
    val valid = ids.all { id ->
        state.officers.any { it.id == id && it.alive && it.forceId == state.actingId && it.cityId == from.id }
    }
    if (!valid) return state.fail("主将不在出发城")
    if (command.troops < 100 || command.troops > from.troops) return state.fail("出征兵力不足")
    if (target.forceId == state.actingId) {
        val moved = state.spend()
            .withCity(from.copy(troops = from.troops - command.troops))
            .withCity(target.copy(troops = target.troops + command.troops))
        var shifted = moved
        for (id in ids) {
            val officer = shifted.officers.first { it.id == id }
            shifted = shifted.withOfficer(officer.copy(cityId = target.id))
        }
        return shifted.refresh(from.id).refresh(target.id)
            .copy(flash = "${command.troops} 兵已调往${Content.city(target.id).name}")
            .afterAction()
    }
    if (target.forceId != null && state.alliedWith(target.forceId)) return state.fail("已是盟友，不能进攻")
    val atkId = ids.maxBy { Content.officer(it).war + state.equipBonus(it, EquipDef::war) }
    val defenders = state.officers.filter { it.alive && it.cityId == target.id && it.forceId == target.forceId }
    val defOfficer = defenders.maxByOrNull { Content.officer(it.id).war + state.equipBonus(it.id, EquipDef::war) }
    val targetDef = Content.city(target.id)
    val defender = defOfficer?.let { state.combatSide(it.id) }
        ?: if (targetDef.isPass) Side("关卒", 58, 58, 42, Troop.SPEAR, named = false)
        else Side("守军", 45, 45, 40, Troop.SPEAR, named = false)
    val attacker = state.combatSide(atkId)
    val effectiveDefense = target.defense + targetDef.passBonus
    val clash = resolveClash(
        attacker = attacker,
        defender = defender,
        atkTroops = command.troops,
        defTroops = target.troops,
        defense = effectiveDefense,
        plan = command.plan,
        duel = command.duel && defender.named,
        random = Random(state.rng),
    )
    val interactive = state.actingId == state.humanId
    var current = state.spend().copy(rng = state.rng + 1)
    val fromLeft = from.troops - command.troops
    val targetName = targetDef.name
    val lines = mutableListOf(
        "${Content.city(from.id).name}出兵 ${command.troops}，方针${command.plan.cname()}。",
        "守军 ${target.troops}，城防 $effectiveDefense" +
            if (targetDef.isPass) "（关防+${targetDef.passBonus}）。" else "。",
    )
    if (beats(attacker.troop, defender.troop)) lines += "我军${attacker.troop.cname()}克制对方${defender.troop.cname()}。"
    else if (beats(defender.troop, attacker.troop)) lines += "对方${defender.troop.cname()}克制我军${attacker.troop.cname()}。"
    val atkSkills = Content.skillsOf(atkId).map { it.name }
    if (atkSkills.isNotEmpty()) lines += "${attacker.name}触发${atkSkills.joinToString("、")}。"
    val defId = defender.officerId
    if (defId != null) {
        val defSkills = Content.skillsOf(defId).map { it.name }
        if (defSkills.isNotEmpty()) lines += "${defender.name}触发${defSkills.joinToString("、")}。"
    }
    if (clash.duelLine != null) lines += clash.duelLine
    lines += "交战结束，我军余 ${clash.atkLeft}，守军余 ${if (clash.taken) 0 else clash.defLeft}。"
    if (!clash.taken) {
        current = current.withCity(from.copy(troops = fromLeft + clash.atkLeft))
        current = current.withCity(target.copy(troops = clash.defLeft))
        lines += "没能攻下$targetName。"
        val flash = "进攻${targetName}失利，损兵 ${command.troops - clash.atkLeft}"
        val view = if (interactive) BattleView(targetName, lines, won = false) else null
        return current.copy(flash = flash, battle = view, phase = if (interactive) Phase.BATTLE else current.phase).afterAction()
    }
    current = current.withCity(from.copy(troops = fromLeft))
    current = current.withCity(target.copy(forceId = state.actingId, troops = clash.atkLeft, governorId = null))
    for (id in ids) {
        val officer = current.officers.first { it.id == id }
        current = current.withOfficer(officer.copy(cityId = target.id))
    }
    val oldForce = target.forceId
    var died = false
    if (oldForce != null) {
        val rulerId = state.rulers[oldForce]
        for (defenderOfficer in defenders) {
            if (defenderOfficer.id == rulerId) {
                current = current.withOfficer(defenderOfficer.copy(alive = false, forceId = null, cityId = null))
                died = true
                lines += "${Content.officer(defenderOfficer.id).name}战死。"
            } else {
                current = current.withOfficer(defenderOfficer.copy(forceId = state.actingId, loyalty = 42))
                lines += "${Content.officer(defenderOfficer.id).name}归降。"
            }
        }
    }
    current = current.refresh(from.id).refresh(target.id)
    if (died && oldForce != null && oldForce != state.humanId) {
        val before = current.rulers[oldForce]
        current = current.succession(oldForce)
        val heir = current.rulers[oldForce]
        if (heir != null && heir != before) lines += "${Content.officer(heir).name}继领${Content.force(oldForce).name}残部。"
        if (heir == null) lines += "${Content.force(oldForce).name}覆灭。"
    }
    lines += "$targetName 已落入我军之手。"
    val flash = "攻克$targetName，损兵 ${command.troops - clash.atkLeft}"
    val view = if (interactive) BattleView(targetName, lines, won = true) else null
    return current.copy(
        flash = flash,
        battle = view,
        phase = if (interactive) Phase.BATTLE else current.phase,
    ).afterAction()
}

private data class Clash(val atkLeft: Int, val defLeft: Int, val taken: Boolean, val duelLine: String?)

private fun beats(a: Troop, b: Troop): Boolean =
    (a == Troop.CAVALRY && b == Troop.BOW) ||
        (a == Troop.BOW && b == Troop.SPEAR) ||
        (a == Troop.SPEAR && b == Troop.CAVALRY)

private fun sidePower(troops: Int, side: Side, defense: Int, defending: Boolean, plan: Plan, attacking: Boolean, foe: Troop, swing: Double): Double {
    var power = troops * (0.55 + side.lead / 220.0 + side.war / 320.0) * swing
    if (defending) power *= 1.0 + defense / 180.0
    if (beats(side.troop, foe)) power *= 1.22
    if (attacking) {
        power *= when (plan) {
            Plan.ASSAULT -> 1.18
            Plan.SCHEME -> if (side.intellect >= 75) 1.28 else 0.9
            Plan.SIEGE -> 1.0 + defense / 220.0
        }
    }
    power *= 1.0 + battleSkillPct(side.officerId, foe, defending)
    return power.coerceAtLeast(1.0)
}

private fun resolveClash(
    attacker: Side,
    defender: Side,
    atkTroops: Int,
    defTroops: Int,
    defense: Int,
    plan: Plan,
    duel: Boolean,
    random: Random,
): Clash {
    var duelLine: String? = null
    var duelAtk: Boolean? = null
    if (duel) {
        var atkWins = 0
        var defWins = 0
        val atkBonus = skillFlat(attacker.officerId, SkillHook.DUEL_WAR_BONUS)
        val defBonus = skillFlat(defender.officerId, SkillHook.DUEL_WAR_BONUS)
        repeat(3) {
            val left = attacker.war + atkBonus + random.nextInt(16)
            val right = defender.war + defBonus + random.nextInt(16)
            if (left >= right) atkWins++ else defWins++
        }
        duelAtk = atkWins >= defWins
        duelLine = if (duelAtk) "单挑三合，${attacker.name}胜过${defender.name}。" else "单挑三合，${attacker.name}不敌${defender.name}。"
    }
    val atkSwing = (if (duelAtk == true) 1.08 else if (duelAtk == false) 0.92 else 1.0) * (0.92 + random.nextDouble() * 0.16)
    val defSwing = (if (duelAtk == true) 0.92 else if (duelAtk == false) 1.08 else 1.0) * (0.92 + random.nextDouble() * 0.16)
    val atkPower = sidePower(atkTroops, attacker, defense, defending = false, plan = plan, attacking = true, foe = defender.troop, swing = atkSwing)
    val defPower = sidePower(defTroops, defender, defense, defending = true, plan = plan, attacking = false, foe = attacker.troop, swing = defSwing)
    val ratio = atkPower / defPower
    val atkRate = (0.33 / ratio).coerceIn(0.06, 0.72)
    val defRate = (0.36 * ratio).coerceIn(0.06, 0.9)
    var atkLeft = (atkTroops * (1 - atkRate)).toInt().coerceAtLeast(0)
    val defLeft = (defTroops * (1 - defRate)).toInt().coerceAtLeast(0)
    val taken = defLeft <= 0 || (ratio >= 1.2 && defRate >= 0.45)
    if (taken) atkLeft = atkLeft.coerceAtLeast(1)
    return Clash(atkLeft, if (taken) 0 else defLeft, taken, duelLine)
}

private fun propose(state: GameState, command: Command.Propose): GameState {
    if (command.otherId == state.actingId) return state.fail("不能与自己结盟")
    if (state.cities.none { it.forceId == command.otherId }) return state.fail("对方已无城池")
    if (state.alliedWith(command.otherId)) return state.fail("已是盟友")
    val relation = state.relationOf(command.otherId)
    if (relation < ALLY_AT) return state.fail("交情不足，现在是 $relation，满 $ALLY_AT 才能结盟")
    val key = relKey(state.actingId, command.otherId)
    return state.spend().copy(alliances = state.alliances + key, flash = "与${Content.force(command.otherId).name}结为盟友").afterAction()
}

private fun breakAlliance(state: GameState, command: Command.BreakAlliance): GameState {
    if (!state.alliedWith(command.otherId)) return state.fail("双方没有盟约")
    val key = relKey(state.actingId, command.otherId)
    val relation = (state.relationOf(command.otherId) - 30).coerceAtLeast(0)
    return state.spend().copy(
        alliances = state.alliances - key,
        relations = state.relations + (key to relation),
        flash = "已与${Content.force(command.otherId).name}断交",
    ).afterAction()
}

private fun gift(state: GameState, command: Command.Gift): GameState {
    if (command.otherId == state.actingId) return state.fail("不能赠给自己")
    if (state.cities.none { it.forceId == command.otherId }) return state.fail("对方已无城池")
    val purse = state.cities.filter { it.forceId == state.actingId }.maxByOrNull { it.gold } ?: return state.fail("没有城池")
    if (purse.gold < GIFT_COST) return state.fail("赠金需要 $GIFT_COST")
    val key = relKey(state.actingId, command.otherId)
    val relation = (state.relationOf(command.otherId) + GIFT_GAIN).coerceAtMost(100)
    return state.spend()
        .withCity(purse.copy(gold = purse.gold - GIFT_COST))
        .copy(relations = state.relations + (key to relation), flash = "${Content.force(command.otherId).name}交情升至 $relation")
        .afterAction()
}

private fun sow(state: GameState, command: Command.Sow): GameState {
    val target = state.officers.find { it.id == command.officerId } ?: return state.fail("没有此人")
    if (!target.alive || target.forceId == null || target.forceId == state.actingId || target.cityId == null) {
        return state.fail("无法离间")
    }
    val options = state.cities.mapNotNull { city ->
        if (city.forceId != state.actingId || city.gold < SOW_COST) return@mapNotNull null
        if (target.cityId !in Content.city(city.id).links) return@mapNotNull null
        val agent = state.officers
            .filter { it.alive && it.forceId == state.actingId && it.cityId == city.id }
            .maxByOrNull { Content.officer(it.id).intellect } ?: return@mapNotNull null
        city to agent
    }
    val (base, agent) = options.maxByOrNull { Content.officer(it.second.id).intellect } ?: return state.fail("需要相邻城池、${SOW_COST}金和一名谋士")
    val intel = Content.officer(agent.id).intellect
    val resist = Content.officer(target.id).intellect
    val chance = (40 + (intel - resist) / 2).coerceIn(20, 80)
    val roll = Random(state.rng).nextInt(100)
    var current = state.spend().copy(rng = state.rng + 1).withCity(base.copy(gold = base.gold - SOW_COST))
    val name = Content.officer(target.id).name
    if (roll >= chance) {
        return current.copy(flash = "离间${name}失败").afterAction()
    }
    val loyalty = (target.loyalty - 18).coerceAtLeast(0)
    if (loyalty == 0 && current.rulers[target.forceId] != target.id) {
        current = current.withOfficer(target.copy(forceId = null, loyalty = 30))
        current = current.copy(discovered = current.discovered + target.id, flash = "离间成功，$name 出走在野")
        current = current.refresh(target.cityId)
    } else {
        current = current.withOfficer(target.copy(loyalty = loyalty.coerceAtLeast(1)))
        current = current.copy(flash = "离间成功，$name 忠诚降至 ${current.officers.first { it.id == target.id }.loyalty}")
    }
    return current.afterAction()
}

private fun chooseAi(state: GameState): Command? {
    val forceId = state.actingId
    val mine = state.cities.filter { it.forceId == forceId }
    if (mine.isEmpty()) return null
    val attack = bestAttack(state, forceId, mine)
    if (attack != null) return attack
    val reinforce = reinforce(state, forceId, mine)
    if (reinforce != null) return reinforce
    val poorest = mine.filter { it.agri < 80 && it.gold >= developCost(it.agri) }.minByOrNull { it.agri }
    if (poorest != null) return Command.Develop(poorest.id, Field.AGRI)
    val thin = mine.filter { it.troops < 2200 && it.gold >= CONSCRIPT_GOLD && it.food >= CONSCRIPT_FOOD }.minByOrNull { it.troops }
    if (thin != null) return Command.Conscript(thin.id)
    val market = mine.filter { it.commerce < 80 && it.gold >= developCost(it.commerce) }.minByOrNull { it.commerce }
    if (market != null) return Command.Develop(market.id, Field.COMMERCE)
    val weakWall = mine.filter { it.defense < 70 && it.gold >= developCost(it.defense) }.minByOrNull { it.defense }
    if (weakWall != null) return Command.Develop(weakWall.id, Field.DEFENSE)
    return null
}

private fun bestAttack(state: GameState, forceId: String, mine: List<CityState>): Command.March? {
    val bar = when (Content.force(forceId).style) {
        AiStyle.STRIKE -> 1.55
        AiStyle.HOLD -> 1.9
        AiStyle.GROW -> 2.2
    }
    var best: Command.March? = null
    var bestScore = Int.MIN_VALUE
    for (from in mine) {
        val sent = from.troops * 55 / 100
        if (sent < 100) continue
        val officers = state.officers.filter { it.alive && it.forceId == forceId && it.cityId == from.id }
        if (officers.isEmpty()) continue
        for (neighbor in Content.city(from.id).links) {
            val target = state.cities.first { it.id == neighbor }
            if (target.forceId == forceId) continue
            if (target.forceId != null && state.alliedWith(target.forceId)) continue
            val targetDef = Content.city(target.id)
            val passEase = if (targetDef.isPass) 0.85 else 1.0
            val required = max(100, (target.troops * bar * passEase).toInt())
            if (sent < required) continue
            val score = sent - target.troops + if (targetDef.isPass) 400 else 0
            if (score > bestScore) {
                val ruler = state.rulers[forceId]
                val picked = officers.filter { it.id != ruler }.ifEmpty { officers }
                    .sortedByDescending { Content.officer(it.id).war }
                    .take(2)
                val leader = Content.officer(picked.first().id)
                val plan = when {
                    target.defense >= 55 -> Plan.SIEGE
                    leader.intellect >= leader.war + 10 -> Plan.SCHEME
                    else -> Plan.ASSAULT
                }
                bestScore = score
                best = Command.March(from.id, target.id, picked.map { it.id }, sent, plan, duel = false)
            }
        }
    }
    return best
}

private fun reinforce(state: GameState, forceId: String, mine: List<CityState>): Command.March? {
    val border = mine.filter { city ->
        Content.city(city.id).links.any { link -> state.cities.first { it.id == link }.forceId != forceId }
    }
    if (border.isEmpty()) return null
    val stock = mine.filter { city -> city !in border && city.troops >= 400 }
    val from = stock.maxByOrNull { it.troops } ?: return null
    val to = border.filter { it.id in Content.city(from.id).links }.minByOrNull { it.troops } ?: return null
    if (from.troops <= to.troops + 800) return null
    val officers = state.officers.filter { it.alive && it.forceId == forceId && it.cityId == from.id }
    if (officers.isEmpty()) return null
    val ruler = state.rulers[forceId]
    val leader = officers.firstOrNull { it.id != ruler } ?: officers.first()
    val troops = (from.troops / 2).coerceAtLeast(100)
    if (troops > from.troops) return null
    return Command.March(from.id, to.id, listOf(leader.id), troops, Plan.ASSAULT, duel = false)
}
