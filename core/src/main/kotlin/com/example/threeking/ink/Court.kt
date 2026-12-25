package com.example.threeking.ink

/**
 * 电脑势力走和玩家同一套城池、出征、移动、交战、占城指令。
 * 先在城里征兵、运粮、守城，再视粮草和兵力出征，然后截后勤、攻附近敌城、打城外部队。
 */
object Court {
    const val THREAT = 5
    const val SORTIE_MIN = 500
    const val KEEP_FOOD = 800
    const val CART_GAP = 3
    const val LABOR = 1000

    fun act(
        state: FieldState,
        atlas: Atlas,
        links: Map<String, List<String>> = emptyMap(),
        sites: List<Site> = emptyList(),
    ): FieldState {
        var current = state
        var housed = false
        val roads = if (sites.isNotEmpty()) sites else emptyList()
        for (forceId in forces(current)) {
            if (forceId == current.humanId) continue
            val before = current
            current = manage(current, forceId, atlas, links)
            if (current.stocks != before.stocks || current.shipments != before.shipments) housed = true
            if (roads.isNotEmpty()) {
                current = sortieRoad(current, forceId, atlas, roads)
                current = marchRoad(current, forceId, roads)
            } else {
                current = sortie(current, forceId, atlas)
                current = escort(current, forceId, atlas)
                current = march(current, forceId, atlas)
            }
            current = guard(current, forceId, atlas)
        }
        return if (housed) current.copy(log = (current.log + "其他势力这一旬也在城里征兵运粮。").takeLast(FieldRules.LOG_KEEP)) else current
    }

    private fun forces(state: FieldState): List<String> {
        val ids = LinkedHashSet<String>()
        for (seat in Opening.seats) ids += seat.forceId
        for (hold in state.holds.values) hold.forceId?.let { ids += it }
        for (band in state.bands) ids += band.forceId
        return ids.toList()
    }

    private fun manage(
        state: FieldState,
        forceId: String,
        atlas: Atlas,
        links: Map<String, List<String>>,
    ): FieldState {
        var current = state
        val cities = current.holds.values.filter { it.forceId == forceId }.map { it.siteId }.sorted()
        for (siteId in cities) {
            current = quietly(current, forceId) { Season.recruit(it, siteId) }
            current = calmCity(current, forceId, siteId)
            if (threatened(current, siteId, forceId, atlas)) {
                current = quietly(current, forceId) { Season.prepareSiege(it, siteId) }
                current = holdWall(current, forceId, siteId, atlas)
            }
            current = haul(current, forceId, siteId, links)
        }
        return learnTech(current, forceId)
    }

    private fun calmCity(state: FieldState, forceId: String, siteId: String): FieldState {
        val order = state.stocks[siteId]?.order ?: return state
        if (order >= Order.START) return state
        val officer = CityOrder.present(state, siteId, forceId).firstOrNull { !it.acted } ?: return state
        return quietly(state, forceId) { Season.calm(it, siteId, officer.id) }
    }

    private fun learnTech(state: FieldState, forceId: String): FieldState {
        val next = TechKind.entries.firstOrNull { !Tech.has(state, forceId, it) } ?: return state
        val siteId = state.holds.values.filter { it.forceId == forceId }.map { it.siteId }.sorted()
            .firstOrNull { (state.stocks[it]?.gold ?: 0) >= Tech.LEARN_GOLD } ?: return state
        return quietly(state, forceId) { Tech.learn(it, siteId, next.id) }
    }

    private fun haul(
        state: FieldState,
        forceId: String,
        siteId: String,
        links: Map<String, List<String>>,
    ): FieldState {
        val stock = state.stocks[siteId] ?: return state
        if (stock.food < Season.SEND_FOOD + KEEP_FOOD) return state
        val dest = links[siteId].orEmpty().firstOrNull { id ->
            id != siteId && state.holds[id]?.forceId == forceId
        } ?: return state
        val there = state.stocks[dest] ?: return state
        if (there.food + Season.SEND_FOOD >= stock.food) return state
        return quietly(state, forceId) { Season.transport(it, siteId, links) }
    }

    private fun holdWall(state: FieldState, forceId: String, siteId: String, atlas: Atlas): FieldState {
        val before = state.stocks[siteId]?.siege ?: return state
        val next = asForce(state, forceId, keepLog = true) { FieldRules.dropSiege(it, siteId, atlas) }
        val left = next.stocks[siteId]?.siege ?: before
        return if (left < before) next else next.copy(log = state.log)
    }

    private fun sortie(state: FieldState, forceId: String, atlas: Atlas): FieldState {
        val goal = goalHex(state, forceId, atlas, from = null) ?: return state
        val city = state.holds.values
            .filter { it.forceId == forceId }
            .mapNotNull { hold ->
                val hex = atlas.hexOf(hold.siteId) ?: return@mapNotNull null
                hold.siteId to hex
            }
            .filter { (siteId, _) -> canSortie(state, siteId, forceId, atlas) }
            .minByOrNull { (_, hex) -> FieldRules.hexDist(hex.q, hex.r, goal.q, goal.r) }
            ?: return state
        val before = state.bands.map { it.id }.toSet()
        var next = asForce(state, forceId, keepLog = true) { FieldRules.deploy(it, city.first, atlas) }
        if (next.bands.none { it.id !in before && !it.inside && !it.supply }) {
            return state
        }
        next = cartOut(next, forceId, city.first, atlas)
        return next
    }

    private fun sortieRoad(state: FieldState, forceId: String, atlas: Atlas, sites: List<Site>): FieldState {
        val pick = state.holds.values
            .filter { it.forceId == forceId && canSortie(state, it.siteId, forceId, atlas) }
            .flatMap { city ->
                state.holds.values.mapNotNull { goal ->
                    if (!Diplomacy.canFight(state, forceId, goal.forceId)) return@mapNotNull null
                    val hops = RoadMarch.hops(sites, city.siteId, goal.siteId)
                    if (hops <= 0) null else Triple(city.siteId, goal.siteId, hops)
                }
            }
            .minByOrNull { it.third }
            ?: return state
        val before = state.bands.map { it.id }.toSet()
        val next = asForce(state, forceId, keepLog = true) { RoadMarch.depart(it, pick.first, pick.second, sites, atlas) }
        if (next.bands.none { it.id !in before && !it.inside && !it.supply }) {
            return state
        }
        return next
    }

    private fun marchRoad(state: FieldState, forceId: String, sites: List<Site>): FieldState {
        var current = state
        val ids = current.bands.filter { !it.inside && !it.supply && it.forceId == forceId && it.soldiers > 0 }.map { it.id }
        for (id in ids) {
            val band = current.bands.find { it.id == id } ?: continue
            if (RoadMarch.marching(band) || band.acted) continue
            if (band.siteId != null && RoadMarch.opensLocal(current, forceId, band.siteId)) continue
            val fromId = band.siteId ?: band.marchFrom
                ?: current.holds.values.firstOrNull { it.forceId == forceId }?.siteId
                ?: continue
            val goal = nearestEnemy(current, forceId, sites, fromId) ?: continue
            if (fromId == goal) continue
            current = RoadMarch.begin(current, id, fromId, goal, sites)
        }
        return current
    }

    private fun nearestEnemy(state: FieldState, forceId: String, sites: List<Site>, fromId: String? = null): String? {
        val origin = fromId ?: state.holds.values.firstOrNull { it.forceId == forceId }?.siteId ?: return null
        return state.holds.values
            .filter { Diplomacy.canFight(state, forceId, it.forceId) }
            .mapNotNull { hold ->
                val hops = RoadMarch.hops(sites, origin, hold.siteId)
                if (hops <= 0) null else hold.siteId to hops
            }
            .minByOrNull { it.second }
            ?.first
    }

    private fun canSortie(state: FieldState, siteId: String, forceId: String, atlas: Atlas): Boolean {
        if (threatened(state, siteId, forceId, atlas)) return false
        val home = state.bands.find { it.inside && it.siteId == siteId && it.forceId == forceId && it.soldiers > 0 }
            ?: return false
        if (home.deputyIds.isEmpty() || home.soldiers < SORTIE_MIN) return false
        val food = state.stocks[siteId]?.food ?: 0
        return food > 0
    }

    private fun cartOut(state: FieldState, forceId: String, siteId: String, atlas: Atlas): FieldState {
        val stock = state.stocks[siteId] ?: return state
        if (stock.food <= 0 || stock.population <= 0) return state
        val army = state.bands.find { !it.inside && !it.supply && it.forceId == forceId && it.soldiers > 0 }
            ?: return state
        val near = state.bands.any { cart ->
            cart.supply && cart.forceId == forceId && cart.laborers > 0 &&
                FieldRules.hexDist(cart.q, cart.r, army.q, army.r) <= FieldRules.SUPPLY_RANGE
        }
        if (near) return state
        val laborers = LABOR.coerceAtMost(stock.population)
        val before = state.bands.count { it.supply && it.forceId == forceId }
        val next = asForce(state, forceId, keepLog = true) {
            FieldRules.dispatchSupply(it, siteId, atlas, laborers, null, 0)
        }
        return if (next.bands.count { it.supply && it.forceId == forceId } > before) next else state
    }

    private fun escort(state: FieldState, forceId: String, atlas: Atlas): FieldState {
        var current = state
        val carts = current.bands.filter { it.supply && it.forceId == forceId }.map { it.id }
        for (id in carts) {
            val cart = current.bands.find { it.id == id } ?: continue
            if (cart.moved || cart.acted) continue
            val army = current.bands
                .filter { !it.inside && !it.supply && it.forceId == forceId && it.soldiers > 0 }
                .minByOrNull { FieldRules.hexDist(cart.q, cart.r, it.q, it.r) }
                ?: continue
            if (FieldRules.hexDist(cart.q, cart.r, army.q, army.r) <= CART_GAP) continue
            current = stepToward(current, cart, Hex(army.q, army.r), atlas)
        }
        return current
    }

    private fun march(state: FieldState, forceId: String, atlas: Atlas): FieldState {
        var current = state
        val ids = current.bands.filter { !it.inside && !it.supply && it.forceId == forceId && it.soldiers > 0 }.map { it.id }
        for (id in ids) {
            current = actArmy(current, id, atlas)
        }
        return current
    }

    private fun actArmy(state: FieldState, bandId: String, atlas: Atlas): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state
        if (band.acted || band.soldiers <= 0) return state
        strikeNow(state, band, atlas)?.let { return it }
        val goal = goalHex(state, band.forceId, atlas, band) ?: return state
        var moved = stepToward(state, band, goal, atlas)
        val now = moved.bands.find { it.id == bandId } ?: return moved
        strikeNow(moved, now, atlas)?.let { return it }
        return moved
    }

    private fun strikeNow(state: FieldState, band: Band, atlas: Atlas): FieldState? {
        if (band.acted) return null
        val range = FieldRules.reachOf(band.kind)
        val cart = state.bands.firstOrNull { other ->
            other.supply && Diplomacy.wars(state, band.forceId, other.forceId) &&
                FieldRules.hexDist(band.q, band.r, other.q, other.r) <= range
        }
        if (cart != null) return FieldRules.strike(state, band.id, cart.q, cart.r, "", atlas, byAi = true)
        val city = cityTarget(state, band, atlas)
        if (city != null) {
            val garrison = state.bands.find { it.inside && it.siteId == city.first && it.soldiers > 0 }
            val named = garrison?.leaderId ?: garrison?.deputyIds?.firstOrNull() ?: ""
            return FieldRules.strike(state, band.id, city.second.q, city.second.r, named, atlas, byAi = true)
        }
        val prey = state.bands.firstOrNull { other ->
            !other.inside && !other.supply && Diplomacy.wars(state, band.forceId, other.forceId) && other.soldiers > 0 &&
                FieldRules.hexDist(band.q, band.r, other.q, other.r) <= range
        } ?: return null
        val named = prey.leaderId ?: prey.deputyIds.firstOrNull() ?: return null
        return FieldRules.strike(state, band.id, prey.q, prey.r, named, atlas, byAi = true)
    }

    private fun cityTarget(state: FieldState, band: Band, atlas: Atlas): Pair<String, Hex>? {
        val range = FieldRules.reachOf(band.kind)
        for (hold in state.holds.values) {
            val owner = hold.forceId
            if (!Diplomacy.canFight(state, band.forceId, owner)) continue
            val foot = atlas.footprint(hold.siteId).ifEmpty { listOfNotNull(atlas.hexOf(hold.siteId)) }
            val hit = foot.firstOrNull { FieldRules.hexDist(band.q, band.r, it.q, it.r) <= range } ?: continue
            return hold.siteId to hit
        }
        return null
    }

    private fun goalHex(state: FieldState, forceId: String, atlas: Atlas, from: Band?): Hex? {
        val origin = from?.let { Hex(it.q, it.r) }
            ?: state.holds.values.firstOrNull { it.forceId == forceId }?.let { atlas.hexOf(it.siteId) }
        fun dist(hex: Hex): Int = if (origin == null) 0 else FieldRules.hexDist(origin.q, origin.r, hex.q, hex.r)
        val carts = state.bands.filter { it.supply && Diplomacy.wars(state, forceId, it.forceId) }
        val nearestCart = carts.minByOrNull { dist(Hex(it.q, it.r)) }
        if (nearestCart != null && dist(Hex(nearestCart.q, nearestCart.r)) <= 8) {
            return Hex(nearestCart.q, nearestCart.r)
        }
        val cities = state.holds.values.mapNotNull { hold ->
            if (!Diplomacy.canFight(state, forceId, hold.forceId)) return@mapNotNull null
            atlas.hexOf(hold.siteId)
        }
        val nearestCity = cities.minByOrNull { dist(it) }
        if (nearestCity != null) return nearestCity
        val armies = state.bands.filter { !it.inside && !it.supply && Diplomacy.wars(state, forceId, it.forceId) && it.soldiers > 0 }
        return armies.minByOrNull { dist(Hex(it.q, it.r)) }?.let { Hex(it.q, it.r) }
    }

    private fun stepToward(state: FieldState, band: Band, goal: Hex, atlas: Atlas): FieldState {
        val reach = FieldRules.reachable(state, band, atlas)
        if (reach.isEmpty()) return state
        val dest = reach.keys.minByOrNull { FieldRules.hexDist(it.q, it.r, goal.q, goal.r) } ?: return state
        return FieldRules.move(state, band.id, dest.q, dest.r, atlas, byAi = true)
    }

    private fun guard(state: FieldState, forceId: String, atlas: Atlas): FieldState {
        var current = state
        val ids = current.bands.filter { it.inside && it.forceId == forceId }.map { it.id }
        for (id in ids) current = guardStrike(current, id, atlas)
        return current
    }

    private fun guardStrike(state: FieldState, bandId: String, atlas: Atlas): FieldState {
        val band = state.bands.find { it.id == bandId } ?: return state
        if (band.acted || band.siteId == null) return state
        val home = Hex(band.q, band.r)
        val foot = atlas.footprint(band.siteId).ifEmpty { listOf(home) }
        val footSet = foot.toSet()
        val prey = state.bands.firstOrNull { other ->
            !other.inside && Diplomacy.wars(state, band.forceId, other.forceId) && other.soldiers > 0 &&
                Hex(other.q, other.r) !in footSet &&
                foot.any { FieldRules.hexDist(it.q, it.r, other.q, other.r) == 1 }
        } ?: return state
        val named = prey.leaderId ?: return state
        val contact = foot.minBy { FieldRules.hexDist(it.q, it.r, prey.q, prey.r) }
        val fake = band.copy(inside = false, q = contact.q, r = contact.r, acted = false)
        val staged = state.copy(bands = state.bands.map { if (it.id == fake.id) fake else it })
        val struck = FieldRules.strike(staged, band.id, prey.q, prey.r, named, atlas, byAi = true)
        val kept = struck.bands.find { it.id == band.id } ?: return struck
        return struck.copy(
            bands = struck.bands.map {
                if (it.id == kept.id) kept.copy(inside = true, siteId = band.siteId, q = home.q, r = home.r, acted = true) else it
            },
        )
    }

    private fun threatened(state: FieldState, siteId: String, forceId: String, atlas: Atlas): Boolean {
        val foot = atlas.footprint(siteId).ifEmpty { listOfNotNull(atlas.hexOf(siteId)) }
        if (foot.isEmpty()) return false
        return state.bands.any { band ->
            !band.inside && Diplomacy.wars(state, forceId, band.forceId) && (band.soldiers > 0 || band.supply) &&
                foot.any { FieldRules.hexDist(it.q, it.r, band.q, band.r) <= THREAT }
        }
    }

    private fun quietly(state: FieldState, forceId: String, block: (FieldState) -> FieldState): FieldState {
        return asForce(state, forceId, keepLog = false, block)
    }

    private fun asForce(
        state: FieldState,
        forceId: String,
        keepLog: Boolean,
        block: (FieldState) -> FieldState,
    ): FieldState {
        val next = block(state.copy(humanId = forceId))
        return next.copy(humanId = state.humanId, log = if (keepLog) next.log else state.log)
    }
}
