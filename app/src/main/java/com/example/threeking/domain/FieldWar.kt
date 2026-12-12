package com.example.threeking.domain

import kotlin.random.Random

internal fun GameState.isDeployed(officerId: String): Boolean = armies.any { officerId in it.officerIds }

internal fun FieldArmy.cell(): MapBoard.Cell = MapBoard.Cell(col, row)

internal fun GameState.blockedFor(army: FieldArmy): Set<MapBoard.Cell> {
    val blocked = mutableSetOf<MapBoard.Cell>()
    for (other in armies) {
        if (other.id == army.id) continue
        blocked += other.cell()
    }
    for (city in cities) {
        if (city.forceId == army.forceId) continue
        blocked += MapBoard.cellOf(city.id)
    }
    return blocked
}

internal fun openField(state: GameState, command: Command.March, from: CityState, ids: List<String>): GameState {
    val cell = MapBoard.cellOf(from.id)
    val army = FieldArmy(
        id = "f${state.rng + 1}-${from.id}-${command.toId}",
        forceId = state.actingId,
        officerIds = ids,
        troops = command.troops,
        plan = command.plan,
        duel = command.duel,
        col = cell.col,
        row = cell.row,
        originCityId = from.id,
        targetCityId = command.toId,
    )
    val leader = Content.officer(state.bestWar(ids)).name
    val targetName = Content.city(command.toId).name
    var current = state.spend().copy(armies = state.armies + army, battle = null, rng = state.rng + 1)
    current = current.withCity(from.copy(troops = from.troops - command.troops)).refresh(from.id)
    current = current.copy(
        flash = "$leader 部 ${command.troops} 开上前往$targetName 的道路。点相邻格移动或交战，打光城内守军才占城。",
    )
    return if (state.actingId == state.humanId) {
        current.copy(phase = Phase.FIELD)
    } else {
        autoFight(current, army.id)
    }
}

internal fun fieldMove(state: GameState, command: Command.FieldMove): GameState {
    val army = state.armies.find { it.id == command.armyId } ?: return state.fail("没有这支部队")
    if (army.forceId != state.humanId) return state.fail("只能指挥自己的部队")
    if (army.moved || army.attacked) return state.fail("这支部队本回合已经动过")
    val dest = MapBoard.Cell(command.col, command.row)
    if (dest == army.cell()) return state.fail("已在该格")
    if (dest !in MapBoard.walkable) return state.fail("这一格走不了")
    val reach = MapBoard.reachable(army.cell(), state.armyMoveRange(army), state.blockedFor(army))
    if (dest !in reach) return state.fail("走不到这一格")
    val name = state.armySide(army).name
    return state.putArmy(army.copy(col = dest.col, row = dest.row, moved = true))
        .copy(flash = "$name 已移动。")
}

internal fun fieldAttack(state: GameState, command: Command.FieldAttack): GameState {
    val army = state.armies.find { it.id == command.armyId } ?: return state.fail("没有这支部队")
    if (army.forceId != state.humanId) return state.fail("只能指挥自己的部队")
    if (army.attacked) return state.fail("这支部队本回合已经交过手")
    val dest = MapBoard.Cell(command.col, command.row)
    if (!MapBoard.adjacent(army.cell(), dest)) return state.fail("只能攻击相邻敌格")
    val struck = strikeAt(state, army, dest, counter = true)
    return if (struck.rejected) struck else struck.closeFieldIfIdle()
}

internal fun fieldWithdraw(state: GameState, command: Command.FieldWithdraw): GameState {
    val army = state.armies.find { it.id == command.armyId } ?: return state.fail("没有这支部队")
    if (army.forceId != state.humanId) return state.fail("只能指挥自己的部队")
    val name = state.armySide(army).name
    return state.recallArmy(army.id)
        .copy(flash = "$name 撤回，城关没有因此易主。")
        .closeFieldIfIdle()
}

internal fun fieldGarrison(state: GameState, command: Command.FieldGarrison): GameState {
    val army = state.armies.find { it.id == command.armyId } ?: return state.fail("没有这支部队")
    if (army.forceId != state.humanId) return state.fail("只能指挥自己的部队")
    val cityId = MapBoard.cityAt(army.cell()) ?: return state.fail("要站在己方城关上才能驻军")
    val city = state.cityState(cityId)
    if (city.forceId != army.forceId) return state.fail("这座城关还不是己方的")
    return state.station(army, city).closeFieldIfIdle()
}

internal fun fieldEnd(state: GameState): GameState {
    if (state.armies.none { it.forceId == state.humanId }) return state.closeFieldIfIdle()
    return enemyFieldTurn(state).closeFieldIfIdle()
}

private fun autoFight(state: GameState, armyId: String): GameState {
    var current = state
    val attackerForce = current.armies.find { it.id == armyId }?.forceId ?: return state.copy(phase = Phase.PLAY)
    var rounds = 0
    while (rounds < 8) {
        rounds++
        val army = current.armies.find { it.id == armyId } ?: break
        if (current.cityState(army.targetCityId).forceId == army.forceId) break
        current = current.actArmy(armyId, army.targetCityId)
        if (current.phase == Phase.END) return current
        val still = current.armies.find { it.id == armyId } ?: break
        if (current.cityState(still.targetCityId).forceId == still.forceId) break
        current = current.sally(still)
        for (id in current.armies.filter { it.forceId != attackerForce }.map { it.id }) {
            if (current.armies.none { it.id == id }) continue
            current = current.actArmy(id, null)
            if (current.armies.none { it.id == armyId }) break
        }
    }
    val army = current.armies.find { it.id == armyId }
    if (army != null) {
        val target = current.cityState(army.targetCityId)
        current = if (target.forceId == army.forceId) current.enterCity(army) else current.recallArmy(army.id)
    }
    current = current.recallStrangers(attackerForce)
    val targetId = state.armies.find { it.id == armyId }?.targetCityId
    val targetName = targetId?.let { Content.city(it).name } ?: "目标"
    val owned = targetId != null && current.cities.first { it.id == targetId }.forceId == attackerForce
    val summary = if (owned) "沿道路攻至$targetName，城内守军被打光。" else "沿道路进攻$targetName，没能打光城内守军，部队退回。"
    return current.copy(phase = Phase.PLAY, flash = summary)
}

private fun enemyFieldTurn(state: GameState): GameState {
    var current = state
    for (hunter in current.armies.filter { it.forceId == current.humanId }) {
        current = current.sally(hunter)
    }
    val foes = current.armies.filter { it.forceId != current.humanId }.map { it.id }
    for (id in foes) {
        if (current.armies.none { it.id == id }) continue
        current = current.actArmy(id, null)
    }
    return current.copy(armies = current.armies.map { army ->
        if (army.forceId == current.humanId) army.copy(moved = false, attacked = false) else army
    })
}

private fun GameState.sally(prey: FieldArmy): GameState {
    val city = cities.find { it.id == prey.targetCityId } ?: return this
    val defender = city.forceId ?: return this
    if (defender == prey.forceId) return this
    if (armies.any { it.forceId == defender }) return this
    if (city.troops < 200) return this
    val sallyTroops = city.troops / 2
    if (sallyTroops < 100 || city.troops - sallyTroops < 1) return this
    val occupied = armies.map { it.cell() }.toSet()
    val spot = MapBoard.sallySpot(MapBoard.cellOf(city.id), prey.cell(), occupied) ?: return this
    val army = FieldArmy(
        id = "s${rng + 1}-${city.id}",
        forceId = defender,
        officerIds = emptyList(),
        troops = sallyTroops,
        plan = Plan.ASSAULT,
        duel = false,
        col = spot.col,
        row = spot.row,
        originCityId = city.id,
        targetCityId = prey.originCityId,
    )
    return withCity(city.copy(troops = city.troops - sallyTroops)).copy(
        armies = armies + army,
        rng = rng + 1,
        flash = "${Content.city(city.id).name}分出 $sallyTroops 兵在城外迎战，城内仍留着守军。",
    )
}

private fun GameState.actArmy(armyId: String, siegeCity: String?): GameState {
    val army = armies.find { it.id == armyId } ?: return this
    val cityCell = siegeCity?.let { MapBoard.cellOf(it) }
    if (cityCell != null && MapBoard.adjacent(army.cell(), cityCell) && canStrikeCity(army, siegeCity)) {
        return strikeAt(this, army, cityCell, counter = true)
    }
    val prey = armies.firstOrNull { it.forceId != army.forceId && MapBoard.adjacent(army.cell(), it.cell()) }
    if (prey != null) return strikeAt(this, army, prey.cell(), counter = true)
    val goal = cityCell ?: armies.filter { it.forceId != army.forceId }
        .minByOrNull { MapBoard.manhattan(army.cell(), it.cell()) }
        ?.cell()
        ?: return this
    val dest = MapBoard.approach(army.cell(), goal, armyMoveRange(army), blockedFor(army)) ?: return this
    val movedState = putArmy(army.copy(col = dest.col, row = dest.row, moved = true))
    val now = movedState.armies.find { it.id == armyId } ?: return movedState
    if (cityCell != null && MapBoard.adjacent(now.cell(), cityCell) && movedState.canStrikeCity(now, siegeCity)) {
        return strikeAt(movedState, now, cityCell, counter = true)
    }
    val nextPrey = movedState.armies.firstOrNull { it.forceId != now.forceId && MapBoard.adjacent(now.cell(), it.cell()) }
    if (nextPrey != null) return strikeAt(movedState, now, nextPrey.cell(), counter = true)
    return movedState
}

private fun GameState.canStrikeCity(army: FieldArmy, cityId: String): Boolean {
    val city = cityState(cityId)
    if (city.forceId == army.forceId) return false
    return !isAllyOf(army.forceId, city.forceId)
}

private fun strikeAt(state: GameState, army: FieldArmy, dest: MapBoard.Cell, counter: Boolean): GameState {
    val foe = state.armies.find { it.id != army.id && it.cell() == dest && it.forceId != army.forceId }
    if (foe != null) return state.strikeArmy(army, foe, counter)
    val cityId = MapBoard.cityAt(dest) ?: return state.fail("这一格没有敌军")
    return state.strikeCity(army, cityId, counter)
}

private fun GameState.strikeArmy(army: FieldArmy, foe: FieldArmy, counter: Boolean): GameState {
    val attacker = armySide(army)
    val defender = armySide(foe)
    val hit = exchange(attacker, defender, army.troops, foe.troops, 0, army.plan, army.duel, Random(rng))
    var current = copy(rng = rng + 1).markAttacked(army.id)
    val lines = strikeLines(attacker, defender, army.plan, 0, city = false, hit)
    lines += "城外对杀，不因此占城。"
    current = current.writeArmyTroops(army.id, hit.atkLeft).writeArmyTroops(foe.id, hit.defLeft)
    if (counter && hit.defLeft > 0 && hit.atkLeft > 0) {
        val back = exchange(defender, attacker, hit.defLeft, hit.atkLeft, 0, Plan.ASSAULT, false, Random(current.rng))
        current = current.copy(rng = current.rng + 1).writeArmyTroops(army.id, back.defLeft)
        lines += "${defender.name}反击，${attacker.name}余 ${back.defLeft}。"
    }
    current = current.removeIfEmpty(army.id, lines)
    current = current.removeIfEmpty(foe.id, lines)
    return current.report(Content.city(army.targetCityId).name, lines, won = false)
}

private fun GameState.strikeCity(army: FieldArmy, cityId: String, counter: Boolean): GameState {
    val city = cityState(cityId)
    if (city.forceId == army.forceId) return fail("这是己方城关")
    if (isAllyOf(army.forceId, city.forceId)) return fail("已是盟友，不能进攻")
    val def = Content.city(cityId)
    if (city.troops <= 0) {
        val lines = mutableListOf("${def.name}城内已经没有守军，城关易主。城外部队还在。")
        return flipCity(cityId, army.forceId).markAttacked(army.id).report(def.name, lines, won = true)
    }
    val defense = city.defense + def.passBonus
    val attacker = armySide(army)
    val defender = cityDefender(cityId)
    val hit = exchange(attacker, defender, army.troops, city.troops, defense, army.plan, army.duel, Random(rng))
    var current = copy(rng = rng + 1).markAttacked(army.id)
    val lines = strikeLines(attacker, defender, army.plan, defense, city = true, hit)
    current = current.writeArmyTroops(army.id, hit.atkLeft)
    current = current.withCity(current.cityState(cityId).copy(troops = hit.defLeft))
    if (hit.defLeft <= 0) {
        current = current.flipCity(cityId, army.forceId)
        lines += "${def.name}守军被打光，城关易主。城外若还在打，不会因此停。"
    } else if (counter && hit.atkLeft > 0) {
        val back = exchange(defender, attacker, hit.defLeft, hit.atkLeft, 0, Plan.ASSAULT, false, Random(current.rng))
        current = current.copy(rng = current.rng + 1).writeArmyTroops(army.id, back.defLeft)
        lines += "${defender.name}自城头反击，${attacker.name}余 ${back.defLeft}。"
    }
    current = current.removeIfEmpty(army.id, lines)
    val won = current.cities.first { it.id == cityId }.forceId == army.forceId
    return current.report(def.name, lines, won)
}

private fun GameState.flipCity(cityId: String, newForce: String): GameState {
    val city = cityState(cityId)
    val old = city.forceId
    if (old == newForce) return this
    var current = withCity(city.copy(forceId = newForce, troops = 0, governorId = null))
    val refuge = if (old == null) null else current.cities.firstOrNull { it.id != cityId && it.forceId == old }?.id
    if (old != null && refuge != null) {
        for (officer in officers) {
            if (!officer.alive || officer.forceId != old || officer.cityId != cityId) continue
            if (officer.id in current.armies.flatMap { it.officerIds }) continue
            current = current.withOfficer(officer.copy(cityId = refuge))
        }
        current = current.refresh(refuge)
    }
    return current.refresh(cityId)
}

private fun GameState.enterCity(army: FieldArmy): GameState {
    val dest = MapBoard.cellOf(army.targetCityId)
    val placed = if (army.cell() == dest) this else putArmy(army.copy(col = dest.col, row = dest.row))
    val now = placed.armies.find { it.id == army.id } ?: return placed
    return placed.station(now, placed.cityState(now.targetCityId))
}

private fun GameState.station(army: FieldArmy, city: CityState): GameState {
    var current = withCity(city.copy(troops = city.troops + army.troops))
    for (id in army.officerIds) {
        val officer = current.officers.first { it.id == id }
        current = current.withOfficer(officer.copy(cityId = city.id, alive = true, forceId = army.forceId))
    }
    current = current.copy(armies = current.armies.filter { it.id != army.id })
    val stayed = current.cityState(city.id).troops
    return current.refresh(city.id).copy(flash = "部队驻入${Content.city(city.id).name}，城内兵力 $stayed。")
}

private fun GameState.recallArmy(armyId: String): GameState {
    val army = armies.find { it.id == armyId } ?: return this
    val home = cities.firstOrNull { it.id == army.originCityId && it.forceId == army.forceId }
        ?: cities.firstOrNull { it.forceId == army.forceId }
    var current = copy(armies = armies.filter { it.id != armyId })
    if (home == null) return current
    current = current.withCity(home.copy(troops = home.troops + army.troops.coerceAtLeast(0)))
    for (id in army.officerIds) {
        val officer = current.officers.first { it.id == id }
        current = current.withOfficer(officer.copy(cityId = home.id, alive = officer.alive, forceId = officer.forceId ?: army.forceId))
    }
    return current.refresh(home.id)
}

private fun GameState.recallStrangers(keep: String?): GameState {
    var current = this
    for (army in armies.toList()) {
        if (army.forceId == keep) continue
        current = current.recallArmy(army.id)
    }
    return current
}

private fun GameState.removeIfEmpty(armyId: String, lines: MutableList<String>): GameState {
    val army = armies.find { it.id == armyId } ?: return this
    if (army.troops > 0) return this
    lines += "${armySide(army).name}兵力耗尽。将领未战死，也没有改投。 "
    return recallArmy(armyId)
}

private fun GameState.closeFieldIfIdle(): GameState {
    if (phase != Phase.FIELD) return this
    if (armies.any { it.forceId == humanId && it.troops > 0 }) return this
    var current = this
    for (army in armies.toList()) current = current.recallArmy(army.id)
    return current.copy(phase = if (current.battle != null) Phase.BATTLE else Phase.PLAY, armies = emptyList())
}

private fun GameState.report(title: String, lines: List<String>, won: Boolean): GameState {
    val merged = ((battle?.lines).orEmpty() + lines).takeLast(24)
    return copy(battle = BattleView(title, merged, won), flash = lines.lastOrNull() ?: flash)
}

private fun strikeLines(
    attacker: Side,
    defender: Side,
    plan: Plan,
    defense: Int,
    city: Boolean,
    hit: Exchange,
): MutableList<String> {
    val lines = mutableListOf<String>()
    val where = if (city) "城内" else "城外"
    lines += "${attacker.name}在$where 与${defender.name}交火，方针${plan.cname()}。"
    if (city) lines += "城防 $defense。"
    if (beats(attacker.troop, defender.troop)) lines += "${attacker.name}的${attacker.troop.cname()}克制${defender.troop.cname()}。"
    else if (beats(defender.troop, attacker.troop)) lines += "${defender.name}的${defender.troop.cname()}克制${attacker.troop.cname()}。"
    for (side in listOf(attacker, defender)) {
        val id = side.officerId ?: continue
        val names = Content.skillsOf(id).map { it.name }
        if (names.isNotEmpty()) lines += "${side.name}触发${names.joinToString("、")}。"
    }
    if (hit.duelLine != null) lines += hit.duelLine
    lines += "交火后 ${attacker.name}余 ${hit.atkLeft}，${defender.name}余 ${hit.defLeft}。"
    return lines
}

private fun GameState.isAllyOf(left: String, right: String?): Boolean {
    if (right == null || left == right) return false
    return relKey(left, right) in alliances
}

private fun GameState.putArmy(army: FieldArmy): GameState =
    copy(armies = armies.map { if (it.id == army.id) army else it })

private fun GameState.markAttacked(armyId: String): GameState = copy(armies = armies.map {
    if (it.id == armyId) it.copy(attacked = true, moved = true) else it
})

private fun GameState.writeArmyTroops(armyId: String, troops: Int): GameState = copy(armies = armies.map {
    if (it.id == armyId) it.copy(troops = troops) else it
})
