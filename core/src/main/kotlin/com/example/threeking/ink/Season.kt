package com.example.threeking.ink

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 装备或特技只改战斗的攻击、防御、士气。 */
data class Kit(val attack: Int = 0, val defense: Int = 0, val morale: Int = 0) {
    operator fun plus(other: Kit) = Kit(attack + other.attack, defense + other.defense, morale + other.morale)
}

data class CityStock(
    val gold: Int = 0,
    val food: Int = 0,
    val soldiers: Int = 0,
    val morale: Int = 60,
    val farm: Int = 0,
    val market: Int = 0,
    val barracks: Int = 0,
    val workshop: Int = 0,
    val spareWeapon: Kit? = null,
    val spareHorse: Kit? = null,
    val spareRelic: Kit? = null,
    val population: Int = 0,
    val wallMax: Int = 0,
    val walls: List<Int> = emptyList(),
    val siege: Int = 0,
    val siegeMax: Int = 0,
    val stocked: Boolean = false,
    val recruited: Boolean = false,
    val drilled: Boolean = false,
    val built: Boolean = false,
    val crafted: Boolean = false,
    val shipping: Boolean = false,
    val order: Int = Order.START,
    val calmed: Boolean = false,
)

data class Shipment(val from: String, val to: String, val gold: Int, val food: Int, val soldiers: Int)

enum class Facility { FARM, MARKET, BARRACKS, WORKSHOP }

enum class RosterFilter { FORCE, CITY, WILD, ALL }

data class RosterLook(
    val query: String = "",
    val cityId: String? = null,
    val clear: Boolean = false,
)

/** 一面墙画在哪一格的哪条边上。0 东、1 南、2 西、3 北是外沿；4 是南北向的关墙，5 是东西向的关墙。 */
data class WallFace(val side: Int, val q: Int, val r: Int, val edge: Int)

/** 城占地、四面城墙、守城物资。州府是中心加四邻。普通城、小城、关、港尽量占到 3 格。斜向不算。 */
object CityWorks {
    const val WALL_HIT = 10
    const val REPAIR = 10
    const val PREP_GOLD = 200
    const val PREP_FOOD = 200

    val NEIGHBORS = HexGrid.NEIGHBORS
    private val AXES = listOf((1 to 0) to (-1 to 0), (0 to 1) to (0 to -1))
    private val NAMES = listOf("东墙", "南墙", "西墙", "北墙")

    fun span(kind: SiteKind, tier: Int): Int = when (kind) {
        SiteKind.CITY -> if (tier <= 1) 5 else 3
        SiteKind.PASS, SiteKind.PORT -> 3
    }

    fun wallCount(kind: SiteKind): Int = when (kind) {
        SiteKind.CITY -> 4
        SiteKind.PASS -> 1
        SiteKind.PORT -> 0
    }

    fun wallMax(kind: SiteKind, tier: Int): Int = when (kind) {
        SiteKind.PASS -> 80
        SiteKind.PORT -> 0
        SiteKind.CITY -> when {
            tier <= 1 -> 160
            tier == 2 -> 100
            else -> 60
        }
    }

    fun siegeMax(kind: SiteKind, tier: Int): Int = when (kind) {
        SiteKind.PORT -> 0
        SiteKind.PASS -> 2
        SiteKind.CITY -> when {
            tier <= 1 -> 4
            tier == 2 -> 3
            else -> 2
        }
    }

    fun hexes(kind: SiteKind, tier: Int, center: Hex, open: (Int, Int) -> Boolean): List<Hex> {
        val out = ArrayList<Hex>()
        out += center
        val want = span(kind, tier)
        if (want <= 1) return out
        if (want >= 5) {
            for ((dq, dr) in NEIGHBORS) {
                val q = center.q + dq
                val r = center.r + dr
                if (open(q, r)) out += Hex(q, r)
            }
            return out
        }
        for ((a, b) in AXES) {
            val aq = center.q + a.first
            val ar = center.r + a.second
            val bq = center.q + b.first
            val br = center.r + b.second
            if (open(aq, ar) && open(bq, br)) return listOf(center, Hex(aq, ar), Hex(bq, br))
        }
        for ((dq, dr) in NEIGHBORS) {
            if (out.size >= 3) break
            val q = center.q + dq
            val r = center.r + dr
            if (open(q, r)) out += Hex(q, r)
        }
        return out
    }

    /** 方格的东南西北。关隘只有一面，不走这里。斜向按离哪边更近归一面。 */
    fun sideOf(center: Hex, from: Hex): Int {
        val dq = from.q - center.q
        val dr = from.r - center.r
        return when {
            kotlin.math.abs(dq) >= kotlin.math.abs(dr) && dq > 0 -> 0
            kotlin.math.abs(dq) >= kotlin.math.abs(dr) && dq < 0 -> 2
            dr > 0 -> 1
            else -> 3
        }
    }

    fun wallName(count: Int, side: Int): String = if (count == 1) "关墙" else NAMES[side]

    /**
     * 城画出四面外墙，边朝向和 sideOf 一致：0 东、1 南、2 西、3 北。
     * 关只有一道墙。edge 4 是南北向的墙，挡住东西向的路；edge 5 是东西向的墙，挡住南北向的路。
     * 港没有墙。
     */
    fun faces(cells: Collection<Hex>, walls: Int): List<WallFace> {
        if (walls <= 0 || cells.isEmpty()) return emptyList()
        if (walls == 1) {
            val wide = cells.maxOf { it.q } - cells.minOf { it.q }
            val tall = cells.maxOf { it.r } - cells.minOf { it.r }
            val meanQ = cells.sumOf { it.q } / cells.size
            val meanR = cells.sumOf { it.r } / cells.size
            val center = cells.minBy { kotlin.math.abs(it.q - meanQ) + kotlin.math.abs(it.r - meanR) }
            val edge = if (tall > wide) 5 else 4
            return listOf(WallFace(0, center.q, center.r, edge))
        }
        val owned = cells.toSet()
        val out = ArrayList<WallFace>()
        val dirs = arrayOf(1 to 0, 0 to 1, -1 to 0, 0 to -1)
        for (cell in cells) {
            for (side in dirs.indices) {
                val next = Hex(cell.q + dirs[side].first, cell.r + dirs[side].second)
                if (next in owned) continue
                out += WallFace(side, cell.q, cell.r, side)
            }
        }
        return out
    }

    /** 关隘的墙横在主路上。路偏东西，墙就南北向；路偏南北，墙就东西向。 */
    fun passEdge(roadDx: Float, roadDy: Float): Int =
        if (kotlin.math.abs(roadDx) >= kotlin.math.abs(roadDy)) 4 else 5

    /** 墙还在：守军打出的伤害 ×1.5，攻城部队受到的伤害再减半。 */
    fun covered(loss: Int, standing: Boolean): Int = if (standing) loss * 3 / 2 / 2 else loss
}

/**
 * 一旬是一回合。武将一旬只做一件事，城池在同一旬结算。
 */
object Season {
    const val RECRUIT_GOLD = 2
    const val BUILD_COST = 400
    const val CRAFT_COST = 300
    const val DRILL_FOOD = 80
    const val SEND_GOLD = 300
    const val SEND_FOOD = 400
    const val SEND_SOLDIERS = 100

    fun openingStocks(holds: Map<String, Hold>, sites: List<Site> = emptyList()): Map<String, CityStock> {
        val byId = sites.associateBy { it.id }
        return holds.mapValues { (id, hold) ->
            val base = if (hold.forceId == null) CityStock()
            else CityStock(
                gold = 1500,
                food = 2500,
                soldiers = 800,
                morale = 70,
                farm = 1,
                market = 1,
                barracks = 1,
                population = 6000,
                order = Order.START,
            )
            val site = byId[id] ?: return@mapValues base
            val max = CityWorks.wallMax(site.kind, site.tier)
            base.copy(
                wallMax = max,
                walls = List(CityWorks.wallCount(site.kind)) { max },
                siegeMax = CityWorks.siegeMax(site.kind, site.tier),
            )
        }
    }

    fun linksOf(sites: List<Site>): Map<String, List<String>> = sites.associate { it.id to it.links }

    fun loyaltyPenalty(loyalty: String): Int = when (loyalty) {
        "义重" -> 40
        "忠直" -> 30
        "反复" -> -30
        "野心" -> -10
        else -> 0
    }

    fun loyaltyScoreOf(loyalty: String): Int = when (loyalty) {
        "义重" -> 90
        "忠直" -> 85
        "反复" -> 30
        "野心" -> 25
        else -> 60
    }

    fun assign(state: FieldState, fighterId: String, practice: Practice): FieldState {
        val fighter = state.fighters[fighterId] ?: return state.note("没有这个人。")
        if (fighter.forceId != state.humanId || !fighter.alive || fighter.captiveOf != null) return state.note("只能安排自己的人。")
        if (fighter.acted) return state.note("${fighter.name}这旬已经有事。")
        val next = when (practice) {
            Practice.WAR -> FieldRules.train(state, fighterId)
            Practice.POLITICS -> FieldRules.govern(state, fighterId)
            Practice.INTELLECT -> FieldRules.explore(state, fighterId)
            Practice.CHARM -> FieldRules.envoy(state, fighterId)
            Practice.LEAD -> FieldRules.grantTask(state, fighterId, Practice.LEAD)
        }
        val grown = next.fighters[fighterId] ?: return next
        if (statOf(grown, practice) == statOf(fighter, practice) && xpOf(grown, practice) == xpOf(fighter, practice)) {
            return state.note("${fighter.name}这项已经到顶。")
        }
        val marked = next.copy(fighters = next.fighters + (fighterId to grown.copy(acted = true)))
        val verb = when (practice) {
            Practice.WAR -> "训练，武力经验加十"
            Practice.POLITICS -> "内政，政治经验加十"
            Practice.INTELLECT -> "探索，智力经验加十"
            Practice.CHARM -> "外交，魅力经验加十"
            Practice.LEAD -> "出征，统率经验加十"
        }
        return marked.note("${fighter.name}$verb。")
    }

    fun recruit(state: FieldState, siteId: String): FieldState {
        val stock = owned(state, siteId) ?: return state.note("这不是自己的城。")
        if (stock.barracks < 1) return state.note("兵营还没建。")
        if (stock.recruited) return state.note("这座城这旬已经征过兵。")
        val men = stock.barracks * 100
        val goldCost = men * RECRUIT_GOLD
        if (stock.gold < goldCost || stock.food < men) return state.note("金钱或粮草不够。")
        val next = stock.copy(
            gold = stock.gold - goldCost,
            food = stock.food - men,
            soldiers = stock.soldiers + men,
            recruited = true,
            order = Order.afterRecruit(stock.order),
        )
        val name = state.holds.getValue(siteId).name
        return state.copy(stocks = state.stocks + (siteId to next)).note("${name}征兵 $men，治安降到 ${next.order}。")
    }

    fun calm(state: FieldState, siteId: String, officerId: String): FieldState {
        val stock = owned(state, siteId) ?: return state.note("这不是自己的城。")
        if (stock.calmed) return state.note("这座城这旬已经安过民。")
        if (stock.order >= Order.MAX) return state.note("治安已经到顶。")
        val officer = state.fighters[officerId] ?: return state.note("没有这个人。")
        if (officer.forceId != state.humanId || !officer.alive || officer.captiveOf != null) {
            return state.note("只能安排自己的人。")
        }
        if (officer.acted) return state.note("${officer.name}这旬已经有事。")
        if (CityOrder.present(state, siteId, state.humanId).none { it.id == officerId }) {
            return state.note("先点一名在城武将。")
        }
        val grown = FieldRules.train(state, officerId)
        val trained = grown.fighters[officerId] ?: officer
        val nextOrder = Order.afterCalm(stock.order)
        val next = stock.copy(order = nextOrder, calmed = true)
        val name = state.holds.getValue(siteId).name
        return grown.copy(
            fighters = grown.fighters + (officerId to trained.copy(acted = true)),
            stocks = grown.stocks + (siteId to next),
        ).note("${officer.name}安民，${name}治安升到 $nextOrder。")
    }

    fun drill(state: FieldState, siteId: String): FieldState {
        val stock = owned(state, siteId) ?: return state.note("这不是自己的城。")
        if (stock.drilled) return state.note("这座城这旬已经练过兵。")
        if (stock.food < DRILL_FOOD) return state.note("粮草不够。")
        val mood = (stock.morale + 12).coerceAtMost(100)
        val next = stock.copy(food = stock.food - DRILL_FOOD, morale = mood, drilled = true)
        val bands = state.bands.map { band ->
            if (band.inside && band.siteId == siteId) band.copy(morale = (band.morale + 12).coerceAtMost(100)) else band
        }
        val name = state.holds.getValue(siteId).name
        return state.copy(stocks = state.stocks + (siteId to next), bands = bands).note("${name}练兵，士气升到 $mood。")
    }

    fun build(state: FieldState, siteId: String, facility: Facility): FieldState {
        val stock = owned(state, siteId) ?: return state.note("这不是自己的城。")
        if (stock.built) return state.note("这座城这旬已经建过。")
        if (stock.gold < BUILD_COST) return state.note("金钱不够。")
        val level = levelOf(stock, facility)
        if (level >= 3) return state.note("${labelOf(facility)}已经建到顶。")
        val raised = raise(stock, facility, level + 1).copy(gold = stock.gold - BUILD_COST, built = true)
        val name = state.holds.getValue(siteId).name
        return state.copy(stocks = state.stocks + (siteId to raised)).note("${name}${labelOf(facility)}升到 ${level + 1}。")
    }

    fun craft(state: FieldState, siteId: String): FieldState {
        val stock = owned(state, siteId) ?: return state.note("这不是自己的城。")
        if (stock.workshop < 1) return state.note("工坊还没建。")
        if (stock.crafted) return state.note("这座城这旬已经造过。")
        if (stock.gold < CRAFT_COST) return state.note("金钱不够。")
        val (next, made) = when {
            stock.spareWeapon == null -> stock.copy(spareWeapon = Kit(attack = Tech.weaponAttack(state, state.humanId))) to "武器"
            stock.spareHorse == null -> stock.copy(spareHorse = Kit(morale = 6)) to "马"
            stock.spareRelic == null -> stock.copy(spareRelic = Kit(defense = 6)) to "宝物"
            else -> return state.note("工坊三格都满了。")
        }
        val name = state.holds.getValue(siteId).name
        return state.copy(stocks = state.stocks + (siteId to next.copy(gold = stock.gold - CRAFT_COST, crafted = true)))
            .note("${name}造成$made。")
    }

    fun equip(state: FieldState, siteId: String, fighterId: String): FieldState {
        val stock = owned(state, siteId) ?: return state.note("这不是自己的城。")
        val fighter = state.fighters[fighterId] ?: return state.note("没有这个人。")
        if (fighter.forceId != state.humanId || !fighter.alive) return state.note("只能安排自己的人。")
        val (worn, left, made) = when {
            stock.spareWeapon != null && fighter.weapon == Kit() -> Triple(fighter.copy(weapon = stock.spareWeapon), stock.copy(spareWeapon = null), "武器")
            stock.spareHorse != null && fighter.horse == Kit() -> Triple(fighter.copy(horse = stock.spareHorse), stock.copy(spareHorse = null), "马")
            stock.spareRelic != null && fighter.relic == Kit() -> Triple(fighter.copy(relic = stock.spareRelic), stock.copy(spareRelic = null), "宝物")
            stock.spareWeapon == null && stock.spareHorse == null && stock.spareRelic == null -> return state.note("没有可装备的。")
            else -> return state.note("${fighter.name}这三格已经装备了。")
        }
        return state.copy(
            fighters = state.fighters + (fighterId to worn),
            stocks = state.stocks + (siteId to left),
        ).note("${fighter.name}装备$made。")
    }

    fun transport(state: FieldState, from: String, links: Map<String, List<String>>): FieldState {
        val stock = owned(state, from) ?: return state.note("这不是自己的城。")
        if (stock.shipping) return state.note("这座城这旬已经运过。")
        val owner = state.holds[from]?.forceId
        val dest = links[from].orEmpty().firstOrNull { id -> id != from && state.holds[id]?.forceId == owner }
            ?: return state.note("没有相邻的己方城。")
        if (stock.gold < SEND_GOLD || stock.food < SEND_FOOD || stock.soldiers < SEND_SOLDIERS) {
            return state.note("金钱、粮草或士兵不够。")
        }
        val left = stock.copy(
            gold = stock.gold - SEND_GOLD,
            food = stock.food - SEND_FOOD,
            soldiers = stock.soldiers - SEND_SOLDIERS,
            shipping = true,
        )
        val ship = Shipment(from, dest, SEND_GOLD, SEND_FOOD, SEND_SOLDIERS)
        val fromName = state.holds.getValue(from).name
        val toName = state.holds.getValue(dest).name
        return state.copy(stocks = state.stocks + (from to left), shipments = state.shipments + ship)
            .note("${fromName}运往$toName，下一旬送到。")
    }

    fun prepareSiege(state: FieldState, siteId: String): FieldState {
        val stock = owned(state, siteId) ?: return state.note("这不是自己的城。")
        if (stock.siegeMax <= 0) return state.note("这里不能准备守城物资。")
        if (stock.stocked) return state.note("这座城这旬已经准备过。")
        if (stock.siege >= stock.siegeMax) return state.note("守城物资已经满了。")
        if (stock.gold < CityWorks.PREP_GOLD || stock.food < CityWorks.PREP_FOOD) return state.note("金钱或粮草不够。")
        val next = stock.copy(
            gold = stock.gold - CityWorks.PREP_GOLD,
            food = stock.food - CityWorks.PREP_FOOD,
            siege = stock.siege + 1,
            stocked = true,
        )
        val name = state.holds.getValue(siteId).name
        return state.copy(stocks = state.stocks + (siteId to next)).note("${name}准备守城物资，现在有 ${next.siege}。")
    }

    fun search(state: FieldState): FieldState {
        val found = wildInOwnCities(state)
        if (found.isEmpty()) return state.note("己方城里没有在野武将。")
        return state.note("搜到" + found.joinToString("、") { it.name } + "。")
    }

    fun employ(state: FieldState, targetId: String, recruiterId: String): FieldState {
        val target = state.fighters[targetId] ?: return state.note("没有这个人。")
        if (!target.alive || target.forceId != null || target.captiveOf != null) return state.note("${target.name}不是在野。")
        val city = target.city
        if (city == null || state.holds[city]?.forceId != state.humanId) return state.note("${target.name}不在己方城。")
        val recruiter = state.fighters[recruiterId] ?: return state.note("没有这个人。")
        if (recruiter.forceId != state.humanId || !recruiter.alive || recruiter.captiveOf != null) return state.note("只能安排自己的人。")
        if (recruiter.acted) return state.note("${recruiter.name}这旬已经有事。")
        val penalty = loyaltyPenalty(target.loyalty)
        val chance = recruiter.charm * 100 / (recruiter.charm + 90 + penalty).coerceAtLeast(1)
        val (rolled, number) = state.draw(100)
        val busy = recruiter.copy(acted = true)
        val marked = rolled.copy(fighters = rolled.fighters + (recruiter.id to busy))
        if (number >= chance) return marked.note("登用${target.name}，他不愿来。")
        val joined = target.copy(forceId = state.humanId, loyaltyScore = target.loyaltyScore.coerceAtLeast(55))
        return marked.copy(fighters = marked.fighters + (target.id to joined)).note("登用${target.name}，他应召。")
    }

    fun roster(
        state: FieldState,
        filter: RosterFilter,
        cityId: String?,
        query: String = "",
        forceId: String? = null,
    ): List<Fighter> {
        val needle = query.trim()
        return state.fighters.values.filter { fighter ->
            if (!fighter.alive) return@filter false
            val inScope = when (filter) {
                RosterFilter.FORCE -> fighter.forceId == (forceId ?: state.humanId)
                RosterFilter.CITY -> cityId != null && fighter.city == cityId
                RosterFilter.WILD -> fighter.forceId == null && fighter.captiveOf == null
                RosterFilter.ALL -> forceId == null || fighter.forceId == forceId
            }
            if (!inScope) return@filter false
            if (filter != RosterFilter.CITY && cityId != null && fighter.city != cityId) return@filter false
            needle.isEmpty() || needle in fighter.name
        }.sortedBy { it.name }
    }

    fun lookup(text: String, cities: Map<String, String>): RosterLook {
        val needle = text.trim()
        if (needle.isEmpty()) return RosterLook(clear = true)
        val cityId = cities[needle]
        if (cityId != null) return RosterLook(cityId = cityId)
        return RosterLook(query = needle)
    }

    fun card(fighter: Fighter): List<String> {
        val trait = traitName(fighter.trait)
        val brief = fighter.bio.take(42)
        return listOf(
            "${fighter.name}  统${fighter.lead}  武${fighter.war}  智${fighter.intellect}",
            "政${fighter.politics}  魅${fighter.charm}  忠诚${fighter.loyaltyScore}",
            "经验 统${fighter.leadXp} 武${fighter.warXp} 智${fighter.intellectXp} 政${fighter.politicsXp} 魅${fighter.charmXp}",
            "特技 $trait。$brief",
        )
    }

    fun settle(state: FieldState): FieldState {
        var current = deliver(state)
        current = income(current)
        current = repairWalls(current)
        current = waver(current)
        return Diplomacy.expire(reset(current).copy(season = state.season + 1))
    }

    const val OLD_SAVE = "旧档接不上，请重新开局。"

    fun save(state: FieldState, file: File = saveFile()): File {
        file.parentFile?.mkdirs()
        file.writeText(toJson(state).toString(), Charsets.UTF_8)
        return file
    }

    fun load(file: File = saveFile(), sites: List<Site> = emptyList()): FieldState {
        if (!file.isFile) error("没有存档")
        val loaded = fromJson(JSONObject(file.readText(Charsets.UTF_8)))
        return if (sites.isEmpty()) loaded else resume(loaded, sites)
    }

    fun resume(state: FieldState, sites: List<Site>): FieldState {
        var current = state
        if (LocalFight.fighting(current) && current.localSiteId == null && current.localRoadFrom == null) {
            val map = LocalFight.restoreMap(current, sites)
            if (map != null) {
                current = if (map.field) {
                    current.copy(localRoadFrom = map.roadFrom, localRoadTo = map.roadTo)
                } else {
                    current.copy(localSiteId = map.site.id)
                }
            }
        }
        val stranded = current.bands.filter { band ->
            !band.inside && !band.supply && band.soldiers > 0 && band.localQ == null &&
                !RoadMarch.marching(band) && band.siteId == null
        }
        if (stranded.isEmpty()) return current
        var stuck = false
        for (band in stranded) {
            val fromId = current.holds.values.firstOrNull { it.forceId == band.forceId }?.siteId
            val goal = fromId?.let { origin ->
                current.holds.values
                    .filter { Diplomacy.canFight(current, band.forceId, it.forceId) }
                    .mapNotNull { hold ->
                        val hops = RoadMarch.hops(sites, origin, hold.siteId)
                        if (hops <= 0) null else hold.siteId to hops
                    }
                    .minByOrNull { it.second }
                    ?.first
            }
            if (fromId == null || goal == null) {
                stuck = true
                continue
            }
            current = RoadMarch.begin(current, band.id, fromId, goal, sites)
            if (!RoadMarch.marching(current.bands.first { it.id == band.id })) stuck = true
        }
        return if (stuck) current.note(OLD_SAVE) else current
    }

    fun rehearse(state: FieldState, sites: List<Site>, atlas: Atlas): FieldState {
        val before = state.fighters["cao_cao"] ?: error("没有曹操")
        var current = assign(state, "cao_cao", Practice.WAR)
        current = recruit(current, "xuchang")
        current = drill(current, "xuchang")
        current = build(current, "xuchang", Facility.FARM)
        current = transport(current, "xuchang", linksOf(sites))
        current = search(current)
        current = FieldRules.endTurn(current, atlas, linksOf(sites))
        val after = current.fighters.getValue("cao_cao")
        if (after.warXp <= before.warXp && after.war <= before.war) error("训练没有写入武力经验")
        if (current.season != state.season + 1) error("旬没有往前走")
        if (current.log.none { "旬结束" in it }) error("旬末没有写进战报")
        val arrivedCity = linksOf(sites)["xuchang"].orEmpty().firstOrNull { state.holds[it]?.forceId == "cao" }
            ?: error("许昌旁边没有己方城")
        val arrived = current.stocks[arrivedCity]?.soldiers ?: 0
        val origin = state.stocks[arrivedCity]?.soldiers ?: 0
        if (arrived < origin + SEND_SOLDIERS) error("运输没有在下一旬送到")
        return current
    }

    fun toJson(state: FieldState): JSONObject {
        val root = JSONObject()
        root.put("season", state.season)
        root.put("humanId", state.humanId)
        root.put("rng", state.rng)
        root.put("log", JSONArray(state.log))
        root.put("holds", JSONArray().apply {
            for (hold in state.holds.values) put(JSONObject().put("siteId", hold.siteId).put("name", hold.name).put("forceId", hold.forceId))
        })
        root.put("stocks", JSONObject().apply { for ((id, stock) in state.stocks) put(id, stockJson(stock)) })
        root.put("shipments", JSONArray().apply {
            for (ship in state.shipments) {
                put(JSONObject().put("from", ship.from).put("to", ship.to).put("gold", ship.gold).put("food", ship.food).put("soldiers", ship.soldiers))
            }
        })
        root.put("bands", JSONArray().apply { for (band in state.bands) put(bandJson(band)) })
        root.put("fighters", JSONArray().apply { for (fighter in state.fighters.values) put(fighterJson(fighter)) })
        root.put("pacts", JSONArray().apply {
            for (pact in state.pacts) {
                put(JSONObject().put("a", pact.a).put("b", pact.b).put("kind", pact.kind.name).put("until", pact.until))
            }
        })
        root.put("techs", JSONObject().apply {
            for ((forceId, ids) in state.techs) put(forceId, JSONArray(ids.sorted()))
        })
        root.put("fires", JSONArray().apply {
            for ((key, left) in state.fires) {
                put(JSONObject().put("q", LocalFire.qOf(key)).put("r", LocalFire.rOf(key)).put("left", left))
            }
        })
        root.put("quietMeet", JSONArray(state.quietMeet.sorted()))
        root.put("localSiteId", state.localSiteId)
        root.put("localRoadFrom", state.localRoadFrom)
        root.put("localRoadTo", state.localRoadTo)
        return root
    }

    fun fromJson(root: JSONObject): FieldState {
        val holds = HashMap<String, Hold>()
        val holdArray = root.getJSONArray("holds")
        for (i in 0 until holdArray.length()) {
            val item = holdArray.getJSONObject(i)
            val hold = Hold(item.getString("siteId"), item.getString("name"), item.nullable("forceId"))
            holds[hold.siteId] = hold
        }
        val stocks = HashMap<String, CityStock>()
        val stockObject = root.getJSONObject("stocks")
        for (key in stockObject.keys()) stocks[key] = stockFrom(stockObject.getJSONObject(key))
        val ships = ArrayList<Shipment>()
        val shipArray = root.getJSONArray("shipments")
        for (i in 0 until shipArray.length()) {
            val item = shipArray.getJSONObject(i)
            ships += Shipment(item.getString("from"), item.getString("to"), item.getInt("gold"), item.getInt("food"), item.getInt("soldiers"))
        }
        val bands = ArrayList<Band>()
        val bandArray = root.getJSONArray("bands")
        for (i in 0 until bandArray.length()) bands += bandFrom(bandArray.getJSONObject(i))
        val fighters = HashMap<String, Fighter>()
        val fighterArray = root.getJSONArray("fighters")
        for (i in 0 until fighterArray.length()) {
            val fighter = fighterFrom(fighterArray.getJSONObject(i))
            fighters[fighter.id] = fighter
        }
        val log = ArrayList<String>()
        val logArray = root.getJSONArray("log")
        for (i in 0 until logArray.length()) log += logArray.getString(i)
        val pacts = ArrayList<Pact>()
        val pactArray = root.optJSONArray("pacts")
        if (pactArray != null) {
            for (i in 0 until pactArray.length()) {
                val item = pactArray.getJSONObject(i)
                val kind = PactKind.entries.firstOrNull { it.name == item.optString("kind") } ?: continue
                pacts += Pact(item.getString("a"), item.getString("b"), kind, item.optInt("until"))
            }
        }
        val techs = HashMap<String, Set<String>>()
        val techObject = root.optJSONObject("techs")
        if (techObject != null) {
            for (key in techObject.keys()) {
                val ids = LinkedHashSet<String>()
                val array = techObject.optJSONArray(key) ?: continue
                for (i in 0 until array.length()) {
                    val id = array.getString(i)
                    if (TechKind.entries.any { it.id == id }) ids += id
                }
                if (ids.isNotEmpty()) techs[key] = ids
            }
        }
        val fires = HashMap<Long, Int>()
        val fireArray = root.optJSONArray("fires")
        if (fireArray != null) {
            for (i in 0 until fireArray.length()) {
                val item = fireArray.getJSONObject(i)
                fires[LocalFire.key(item.getInt("q"), item.getInt("r"))] = item.getInt("left")
            }
        }
        val quiet = LinkedHashSet<String>()
        val quietArray = root.optJSONArray("quietMeet")
        if (quietArray != null) {
            for (i in 0 until quietArray.length()) quiet += quietArray.getString(i)
        }
        return FieldState(
            bands = bands,
            holds = holds,
            fighters = fighters,
            log = log,
            humanId = root.getString("humanId"),
            rng = root.getInt("rng"),
            season = root.getInt("season"),
            stocks = stocks,
            shipments = ships,
            pacts = pacts,
            techs = techs,
            fires = fires,
            quietMeet = quiet,
            localSiteId = root.nullable("localSiteId"),
            localRoadFrom = root.nullable("localRoadFrom"),
            localRoadTo = root.nullable("localRoadTo"),
        )
    }

    private fun deliver(state: FieldState): FieldState {
        if (state.shipments.isEmpty()) return state
        var stocks = state.stocks
        var current = state
        for (ship in state.shipments) {
            val dest = stocks[ship.to] ?: CityStock()
            stocks = stocks + (ship.to to dest.copy(
                gold = dest.gold + ship.gold,
                food = dest.food + ship.food,
                soldiers = dest.soldiers + ship.soldiers,
            ))
            if (state.holds[ship.to]?.forceId == state.humanId) {
                val fromName = state.holds[ship.from]?.name ?: ship.from
                val toName = state.holds[ship.to]?.name ?: ship.to
                current = current.note("${fromName}的运输送到$toName。")
            }
        }
        return current.copy(stocks = stocks, shipments = emptyList())
    }

    private fun income(state: FieldState): FieldState {
        if (state.stocks.isEmpty()) return state
        var stocks = state.stocks
        var goldGain = 0
        var foodGain = 0
        for ((id, stock) in state.stocks) {
            val grown = stock.population + 300 * stock.farm
            val foodIn = Order.income(grown / Tech.foodDivisor(state, state.holds[id]?.forceId), stock.order)
            val goldIn = Order.income(150 * stock.market, stock.order)
            stocks = stocks + (id to stock.copy(population = grown, gold = stock.gold + goldIn, food = stock.food + foodIn))
            if (state.holds[id]?.forceId == state.humanId) {
                goldGain += goldIn
                foodGain += foodIn
            }
        }
        return state.copy(stocks = stocks).note("己方城池这一旬入金 $goldGain，入粮 $foodGain。")
    }

    private fun repairWalls(state: FieldState): FieldState {
        var stocks = state.stocks
        var repaired = false
        for ((id, stock) in state.stocks) {
            if (stock.wallMax <= 0 || stock.walls.isEmpty()) continue
            if (state.holds[id]?.forceId == null) continue
            val next = stock.walls.map { (it + CityWorks.REPAIR).coerceAtMost(stock.wallMax) }
            if (next == stock.walls) continue
            stocks = stocks + (id to stock.copy(walls = next))
            if (state.holds[id]?.forceId == state.humanId) repaired = true
        }
        val current = state.copy(stocks = stocks)
        return if (repaired) current.note("己方城墙这一旬各修 10。") else current
    }

    private fun waver(state: FieldState): FieldState {
        var current = state
        for (fighter in state.fighters.values) {
            if (!fighter.alive || fighter.forceId == null || fighter.captiveOf != null) continue
            if (fighter.loyaltyScore >= 40) continue
            val (rolled, number) = current.draw(100)
            current = rolled
            val cityOrder = fighter.city?.let { state.stocks[it]?.order } ?: Order.START
            val chance = Order.leaveChance(fighter.loyaltyScore, cityOrder)
            if (number >= chance) continue
            val left = fighter.copy(forceId = null, acted = false)
            current = current.copy(fighters = current.fighters + (fighter.id to left))
            if (fighter.forceId == state.humanId) current = current.note("${fighter.name}忠诚动摇，离开了。")
        }
        return current
    }

    private fun reset(state: FieldState): FieldState {
        val fighters = state.fighters.mapValues { (_, fighter) -> if (fighter.acted) fighter.copy(acted = false) else fighter }
        val stocks = state.stocks.mapValues { (_, stock) ->
            if (!stock.recruited && !stock.drilled && !stock.built && !stock.crafted && !stock.shipping && !stock.stocked && !stock.calmed) stock
            else stock.copy(
                recruited = false,
                drilled = false,
                built = false,
                crafted = false,
                shipping = false,
                stocked = false,
                calmed = false,
            )
        }
        return state.copy(fighters = fighters, stocks = stocks)
    }

    private fun owned(state: FieldState, siteId: String): CityStock? {
        val hold = state.holds[siteId] ?: return null
        if (hold.forceId != state.humanId) return null
        return state.stocks[siteId]
    }

    private fun wildInOwnCities(state: FieldState): List<Fighter> {
        return state.fighters.values.filter { fighter ->
            fighter.alive && fighter.forceId == null && fighter.captiveOf == null &&
                fighter.city != null && state.holds[fighter.city]?.forceId == state.humanId
        }.sortedBy { it.name }
    }

    private fun statOf(fighter: Fighter, practice: Practice): Int = when (practice) {
        Practice.LEAD -> fighter.lead
        Practice.WAR -> fighter.war
        Practice.INTELLECT -> fighter.intellect
        Practice.POLITICS -> fighter.politics
        Practice.CHARM -> fighter.charm
    }

    private fun xpOf(fighter: Fighter, practice: Practice): Int = when (practice) {
        Practice.LEAD -> fighter.leadXp
        Practice.WAR -> fighter.warXp
        Practice.INTELLECT -> fighter.intellectXp
        Practice.POLITICS -> fighter.politicsXp
        Practice.CHARM -> fighter.charmXp
    }

    private fun levelOf(stock: CityStock, facility: Facility): Int = when (facility) {
        Facility.FARM -> stock.farm
        Facility.MARKET -> stock.market
        Facility.BARRACKS -> stock.barracks
        Facility.WORKSHOP -> stock.workshop
    }

    private fun raise(stock: CityStock, facility: Facility, level: Int): CityStock = when (facility) {
        Facility.FARM -> stock.copy(farm = level)
        Facility.MARKET -> stock.copy(market = level)
        Facility.BARRACKS -> stock.copy(barracks = level)
        Facility.WORKSHOP -> stock.copy(workshop = level)
    }

    private fun labelOf(facility: Facility): String = when (facility) {
        Facility.FARM -> "农田"
        Facility.MARKET -> "市场"
        Facility.BARRACKS -> "兵营"
        Facility.WORKSHOP -> "工坊"
    }

    private fun traitName(trait: String?): String = when (trait) {
        null, "" -> "无"
        "qing_mei" -> "倾国"
        "wu_sheng" -> "武圣"
        "tie_bi" -> "铁壁"
        else -> trait
    }

    private fun saveFile(): File {
        val direct = File("saves/xun.json")
        if (direct.parentFile?.exists() == true || direct.parentFile?.mkdirs() == true) return direct
        val parent = File("../saves/xun.json")
        parent.parentFile?.mkdirs()
        return parent
    }

    private fun stockJson(stock: CityStock): JSONObject {
        return JSONObject()
            .put("gold", stock.gold).put("food", stock.food).put("soldiers", stock.soldiers).put("morale", stock.morale)
            .put("farm", stock.farm).put("market", stock.market).put("barracks", stock.barracks).put("workshop", stock.workshop)
            .put("population", stock.population)
            .put("wallMax", stock.wallMax).put("walls", JSONArray(stock.walls))
            .put("siege", stock.siege).put("siegeMax", stock.siegeMax).put("stocked", stock.stocked)
            .put("spareWeapon", kitJson(stock.spareWeapon)).put("spareHorse", kitJson(stock.spareHorse)).put("spareRelic", kitJson(stock.spareRelic))
            .put("recruited", stock.recruited).put("drilled", stock.drilled).put("built", stock.built)
            .put("crafted", stock.crafted).put("shipping", stock.shipping)
            .put("order", stock.order).put("calmed", stock.calmed)
    }

    private fun stockFrom(item: JSONObject): CityStock {
        return CityStock(
            gold = item.getInt("gold"), food = item.getInt("food"), soldiers = item.getInt("soldiers"), morale = item.getInt("morale"),
            farm = item.getInt("farm"), market = item.getInt("market"), barracks = item.getInt("barracks"), workshop = item.getInt("workshop"),
            population = item.optInt("population"),
            wallMax = item.optInt("wallMax"),
            walls = wallList(item),
            siege = item.optInt("siege"),
            siegeMax = item.optInt("siegeMax"),
            stocked = item.optBoolean("stocked"),
            spareWeapon = kitFrom(item.optJSONObject("spareWeapon")),
            spareHorse = kitFrom(item.optJSONObject("spareHorse")),
            spareRelic = kitFrom(item.optJSONObject("spareRelic")),
            recruited = item.optBoolean("recruited"), drilled = item.optBoolean("drilled"), built = item.optBoolean("built"),
            crafted = item.optBoolean("crafted"), shipping = item.optBoolean("shipping"),
            order = item.optInt("order", Order.START),
            calmed = item.optBoolean("calmed"),
        )
    }

    private fun wallList(item: JSONObject): List<Int> {
        if (!item.has("walls")) return emptyList()
        val array = item.optJSONArray("walls") ?: return emptyList()
        return List(array.length()) { array.getInt(it) }
    }

    private fun kitJson(kit: Kit?): JSONObject? {
        if (kit == null) return null
        return JSONObject().put("attack", kit.attack).put("defense", kit.defense).put("morale", kit.morale)
    }

    private fun kitFrom(item: JSONObject?): Kit? {
        if (item == null) return null
        return Kit(item.optInt("attack"), item.optInt("defense"), item.optInt("morale"))
    }

    private fun bandJson(band: Band): JSONObject {
        return JSONObject()
            .put("id", band.id).put("forceId", band.forceId).put("q", band.q).put("r", band.r)
            .put("leaderId", band.leaderId).put("deputyIds", JSONArray(band.deputyIds))
            .put("kind", band.kind.name).put("soldiers", band.soldiers).put("morale", band.morale).put("food", band.food)
            .put("siteId", band.siteId).put("inside", band.inside).put("moved", band.moved).put("acted", band.acted)
            .put("supply", band.supply).put("dry", band.dry).put("starving", band.starving)
            .put("laborers", band.laborers).put("escorts", band.escorts).put("drag", band.drag.name)
            .put("marchFrom", band.marchFrom).put("marchTo", band.marchTo)
            .put("marchLeft", band.marchLeft).put("marchTotal", band.marchTotal)
            .put("localQ", band.localQ).put("localR", band.localR)
    }

    private fun bandFrom(item: JSONObject): Band {
        val deputies = item.getJSONArray("deputyIds")
        return Band(
            id = item.getString("id"),
            forceId = item.getString("forceId"),
            q = item.getInt("q"),
            r = item.getInt("r"),
            leaderId = item.nullable("leaderId"),
            deputyIds = List(deputies.length()) { deputies.getString(it) },
            kind = TroopKind.valueOf(item.getString("kind")),
            soldiers = item.getInt("soldiers"),
            morale = item.getInt("morale"),
            food = item.getInt("food"),
            siteId = item.nullable("siteId"),
            inside = item.getBoolean("inside"),
            moved = item.optBoolean("moved"),
            acted = item.optBoolean("acted"),
            supply = item.optBoolean("supply"),
            dry = item.optInt("dry"),
            starving = item.optBoolean("starving"),
            laborers = item.optInt("laborers"),
            escorts = item.optInt("escorts"),
            drag = dragOf(item.optString("drag")),
            marchFrom = item.nullable("marchFrom"),
            marchTo = item.nullable("marchTo"),
            marchLeft = item.optInt("marchLeft"),
            marchTotal = item.optInt("marchTotal"),
            localQ = item.optIntOrNull("localQ"),
            localR = item.optIntOrNull("localR"),
        )
    }

    private fun JSONObject.optIntOrNull(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return optInt(key)
    }

    private fun dragOf(name: String): Drag {
        return Drag.entries.firstOrNull { it.name == name } ?: Drag.NONE
    }

    private fun fighterJson(fighter: Fighter): JSONObject {
        return JSONObject()
            .put("id", fighter.id).put("name", fighter.name)
            .put("lead", fighter.lead).put("war", fighter.war).put("intellect", fighter.intellect)
            .put("politics", fighter.politics).put("charm", fighter.charm)
            .put("spear", fighter.spear).put("halberd", fighter.halberd).put("bow", fighter.bow).put("cavalry", fighter.cavalry)
            .put("loyalty", fighter.loyalty).put("affinity", fighter.affinity)
            .put("born", fighter.born).put("died", fighter.died).put("alive", fighter.alive)
            .put("forceId", fighter.forceId).put("city", fighter.city).put("captiveOf", fighter.captiveOf)
            .put("leadXp", fighter.leadXp).put("warXp", fighter.warXp).put("intellectXp", fighter.intellectXp)
            .put("politicsXp", fighter.politicsXp).put("charmXp", fighter.charmXp)
            .put("bio", fighter.bio).put("trait", fighter.trait).put("loyaltyScore", fighter.loyaltyScore).put("acted", fighter.acted)
            .put("weapon", kitJson(fighter.weapon)).put("horse", kitJson(fighter.horse)).put("relic", kitJson(fighter.relic))
    }

    private fun fighterFrom(item: JSONObject): Fighter {
        return Fighter(
            id = item.getString("id"),
            name = item.getString("name"),
            lead = item.getInt("lead"),
            war = item.getInt("war"),
            intellect = item.getInt("intellect"),
            politics = item.getInt("politics"),
            charm = item.getInt("charm"),
            spear = item.getString("spear"),
            halberd = item.getString("halberd"),
            bow = item.getString("bow"),
            cavalry = item.getString("cavalry"),
            loyalty = item.getString("loyalty"),
            affinity = item.getInt("affinity"),
            born = item.optInt("born"),
            died = item.optInt("died", 300),
            alive = item.optBoolean("alive", true),
            forceId = item.nullable("forceId"),
            city = item.nullable("city"),
            captiveOf = item.nullable("captiveOf"),
            leadXp = item.optInt("leadXp"),
            warXp = item.optInt("warXp"),
            intellectXp = item.optInt("intellectXp"),
            politicsXp = item.optInt("politicsXp"),
            charmXp = item.optInt("charmXp"),
            bio = item.optString("bio"),
            trait = item.nullable("trait"),
            loyaltyScore = item.optInt("loyaltyScore", 60),
            acted = item.optBoolean("acted"),
            weapon = kitFrom(item.optJSONObject("weapon")) ?: Kit(),
            horse = kitFrom(item.optJSONObject("horse")) ?: Kit(),
            relic = kitFrom(item.optJSONObject("relic")) ?: Kit(),
        )
    }

    private fun JSONObject.nullable(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val text = optString(key)
        return text.ifEmpty { null }
    }

    private fun FieldState.note(line: String) = copy(log = (log + line).takeLast(FieldRules.LOG_KEEP))

    private fun FieldState.draw(mod: Int): Pair<FieldState, Int> {
        var x = rng
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        if (x == 0) x = 1
        return copy(rng = x) to ((x and Int.MAX_VALUE) % mod)
    }
}
