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
    val recruited: Boolean = false,
    val drilled: Boolean = false,
    val built: Boolean = false,
    val crafted: Boolean = false,
    val shipping: Boolean = false,
)

data class Shipment(val from: String, val to: String, val gold: Int, val food: Int, val soldiers: Int)

enum class Facility { FARM, MARKET, BARRACKS, WORKSHOP }

enum class RosterFilter { FORCE, CITY, WILD }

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

    fun openingStocks(holds: Map<String, Hold>): Map<String, CityStock> {
        return holds.mapValues { (_, hold) ->
            if (hold.forceId == null) CityStock()
            else CityStock(
                gold = 1500,
                food = 2500,
                soldiers = 800,
                morale = 70,
                farm = 1,
                market = 1,
                barracks = 1,
                population = 6000,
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
        )
        val name = state.holds.getValue(siteId).name
        return state.copy(stocks = state.stocks + (siteId to next)).note("${name}征兵 $men。")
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
            stock.spareWeapon == null -> stock.copy(spareWeapon = Kit(attack = 8)) to "武器"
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

    fun roster(state: FieldState, filter: RosterFilter, cityId: String?): List<Fighter> {
        return state.fighters.values.filter { fighter ->
            if (!fighter.alive) return@filter false
            when (filter) {
                RosterFilter.FORCE -> fighter.forceId == state.humanId
                RosterFilter.CITY -> cityId != null && fighter.city == cityId
                RosterFilter.WILD -> fighter.forceId == null && fighter.captiveOf == null
            }
        }.sortedBy { it.name }
    }

    fun card(fighter: Fighter): List<String> {
        val trait = traitName(fighter.trait)
        val brief = fighter.bio.take(42)
        return listOf(
            "${fighter.name} 统${fighter.lead} 武${fighter.war} 智${fighter.intellect} 政${fighter.politics} 魅${fighter.charm}",
            "经验 统${fighter.leadXp} 武${fighter.warXp} 智${fighter.intellectXp} 政${fighter.politicsXp} 魅${fighter.charmXp} 忠诚${fighter.loyaltyScore}",
            "特技$trait。$brief",
        )
    }

    fun settle(state: FieldState): FieldState {
        var current = deliver(state)
        current = income(current)
        current = waver(current)
        return reset(current).copy(season = state.season + 1)
    }

    fun save(state: FieldState, file: File = saveFile()): File {
        file.parentFile?.mkdirs()
        file.writeText(toJson(state).toString(), Charsets.UTF_8)
        return file
    }

    fun load(file: File = saveFile()): FieldState {
        if (!file.isFile) error("没有存档")
        return fromJson(JSONObject(file.readText(Charsets.UTF_8)))
    }

    fun rehearse(state: FieldState, sites: List<Site>, atlas: Atlas): FieldState {
        val before = state.fighters["cao_cao"] ?: error("没有曹操")
        var current = assign(state, "cao_cao", Practice.WAR)
        current = recruit(current, "xuchang")
        current = drill(current, "xuchang")
        current = build(current, "xuchang", Facility.FARM)
        current = transport(current, "xuchang", linksOf(sites))
        current = search(current)
        current = FieldRules.endTurn(current, atlas)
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
            val foodIn = grown / 4
            val goldIn = 150 * stock.market
            stocks = stocks + (id to stock.copy(population = grown, gold = stock.gold + goldIn, food = stock.food + foodIn))
            if (state.holds[id]?.forceId == state.humanId) {
                goldGain += goldIn
                foodGain += foodIn
            }
        }
        return state.copy(stocks = stocks).note("己方城池这一旬入金 $goldGain，入粮 $foodGain。")
    }

    private fun waver(state: FieldState): FieldState {
        var current = state
        for (fighter in state.fighters.values) {
            if (!fighter.alive || fighter.forceId == null || fighter.captiveOf != null) continue
            if (fighter.loyaltyScore >= 40) continue
            val (rolled, number) = current.draw(100)
            current = rolled
            val chance = (40 - fighter.loyaltyScore) * 2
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
            if (!stock.recruited && !stock.drilled && !stock.built && !stock.crafted && !stock.shipping) stock
            else stock.copy(recruited = false, drilled = false, built = false, crafted = false, shipping = false)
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
            .put("spareWeapon", kitJson(stock.spareWeapon)).put("spareHorse", kitJson(stock.spareHorse)).put("spareRelic", kitJson(stock.spareRelic))
            .put("recruited", stock.recruited).put("drilled", stock.drilled).put("built", stock.built)
            .put("crafted", stock.crafted).put("shipping", stock.shipping)
    }

    private fun stockFrom(item: JSONObject): CityStock {
        return CityStock(
            gold = item.getInt("gold"), food = item.getInt("food"), soldiers = item.getInt("soldiers"), morale = item.getInt("morale"),
            farm = item.getInt("farm"), market = item.getInt("market"), barracks = item.getInt("barracks"), workshop = item.getInt("workshop"),
            population = item.optInt("population"),
            spareWeapon = kitFrom(item.optJSONObject("spareWeapon")),
            spareHorse = kitFrom(item.optJSONObject("spareHorse")),
            spareRelic = kitFrom(item.optJSONObject("spareRelic")),
            recruited = item.optBoolean("recruited"), drilled = item.optBoolean("drilled"), built = item.optBoolean("built"),
            crafted = item.optBoolean("crafted"), shipping = item.optBoolean("shipping"),
        )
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
        )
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

    private fun FieldState.note(line: String) = copy(log = (log + line).takeLast(18))

    private fun FieldState.draw(mod: Int): Pair<FieldState, Int> {
        var x = rng
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        if (x == 0) x = 1
        return copy(rng = x) to ((x and Int.MAX_VALUE) % mod)
    }
}
