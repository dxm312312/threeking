package com.example.threeking.ink

import com.badlogic.gdx.Gdx
import org.json.JSONObject
import java.io.File

data class Front(val state: FieldState, val atlas: Atlas)

data class Frame(
    val file: String,
    val state: FieldState,
    val path: List<Hex>,
    val ghost: Hex?,
    val reach: Set<Hex>,
    val caption: String,
    val focus: Hex,
)

class HexAtlas(grid: HexGrid, sites: List<Site>) : Atlas {
    private val terrain = HashMap<Long, Terrain>()
    private val neighbors = HashMap<Long, List<Hex>>()
    private val siteByHex = HashMap<Long, String>()
    private val hexBySite = HashMap<String, Hex>()
    private val footBySite = HashMap<String, List<Hex>>()

    init {
        for (cell in grid.cells) {
            val id = key(cell.q, cell.r)
            terrain[id] = cell.terrain
            neighbors[id] = grid.around(cell.q, cell.r).map { Hex(it.q, it.r) }
        }
        for (site in sites) {
            val cell = grid.atWorld(site.x, site.y) ?: continue
            val hex = Hex(cell.q, cell.r)
            val id = key(hex.q, hex.r)
            if (siteByHex.containsKey(id)) continue
            siteByHex[id] = site.id
            hexBySite[site.id] = hex
        }
        val capitals = sites.filter { it.kind == SiteKind.CITY && it.tier <= 1 }
        val later = sites.filter { it.kind != SiteKind.CITY || it.tier > 1 }
        for (site in capitals + later) {
            val center = hexBySite[site.id] ?: continue
            val owned = CityWorks.hexes(site.kind, site.tier, center) { q, r ->
                val id = key(q, r)
                val holder = siteByHex[id]
                terrain.containsKey(id) && (holder == null || holder == site.id)
            }
            val kept = ArrayList<Hex>()
            for (hex in owned) {
                val id = key(hex.q, hex.r)
                val holder = siteByHex[id]
                if (holder != null && holder != site.id) continue
                siteByHex[id] = site.id
                kept += hex
            }
            footBySite[site.id] = kept
        }
    }

    override fun terrain(q: Int, r: Int): Terrain? = terrain[key(q, r)]

    override fun neighbors(q: Int, r: Int): List<Hex> = neighbors[key(q, r)].orEmpty()

    override fun siteAt(q: Int, r: Int): String? = siteByHex[key(q, r)]

    override fun hexOf(siteId: String): Hex? = hexBySite[siteId]

    override fun footprint(siteId: String): List<Hex> = footBySite[siteId] ?: listOfNotNull(hexBySite[siteId])

    private fun key(q: Int, r: Int): Long = q.toLong() shl 32 or (r.toLong() and 0xffffffffL)
}

data class OpeningSeat(val forceId: String, val lordId: String, val siteId: String, val city: String)

/** 建安五年开局能选的八方，以及主公当时所在的城。 */
object Opening {
    val seats: List<OpeningSeat> = listOf(
        OpeningSeat("yuan", "yuan_shao", "ye", "邺"),
        OpeningSeat("cao", "cao_cao", "xuchang", "许昌"),
        OpeningSeat("liu", "liu_bei", "xiaopei", "小沛"),
        OpeningSeat("biao", "liu_biao", "xiangyang", "襄阳"),
        OpeningSeat("sun", "sun_quan", "wu", "吴郡"),
        OpeningSeat("zhang", "liu_zhang", "chengdu", "成都"),
        OpeningSeat("ma", "ma_teng", "tianshui", "天水"),
        OpeningSeat("lu", "zhang_lu", "hanzhong", "汉中"),
    )

    fun seat(forceId: String): OpeningSeat? = seats.find { it.forceId == forceId }
}

object FieldPlay {
    const val GLYPHS =
        "点自己的部队，再点格子移动或点敌军交战。城内兵被清光才占城，城外接着打。" +
            "走不到这一格。这支部队本回合已经动过。这支部队本回合已经交过手。只能指挥自己的部队。" +
            "城里的部队要先出征。打不到这一格。气力不足。点名的人不在这支部队里。这一格没有敌军。" +
            "先拆墙。这支部队不在小地图上。这面墙已经破了。这一格没有城墙。撤回全国图。再点要去的格子。再点部队或城墙。官道遭遇。" +
            "放火再点要烧的格子。这一格有火。河海渡口不能烧。这一格不能烧。放火未成。站在火上城墙着火火灭了。" +
            "点名减兵两面夹击冲锋战死未死兵力耗尽被俘城外对杀不占城守军被打光城关易主仍在打" +
            "反击余这边出征城内没有留兵留下城里没有部队这不是自己的城城外没有空格先点一座自己的城下一击用" +
            "劝降他不从归入不能没有这个人回合结束仗还在沿格移动" +
            "枪兵戟兵弩兵骑兵剑兵兵气粮结束冲锋夹击" +
            "曹操部沿六角格移动点名颜良城外交战平原守军被清光占城之后还没有选中部队" +
            "统率武力智力政治魅力经验升到逃兵哗变阵亡败退人还在" +
            "训练内政探索外交征兵练兵设施工坊运输存档读档名册查找下一位搜索登用装备" +
            "这旬已经有事只能安排自己的人这项已经到顶经验加十金钱粮草不够兵营还没建" +
            "征过兵练过兵士气升到已经建过已经建到顶农田市场造成三格都满了已经造过" +
            "运往没有相邻的己方城已经运过下一旬送到的运输送到入金入粮" +
            "先在名册里点一名自己的人先选城再点人城里也要有在野武将这一栏没有人" +
            "名册本势力这座城各方共人存档了读档回到没有存档旧档接不上请重新开局" +
            "查找名字没有叫这个名字的人" +
            "忠诚动摇离开了可装备这三格已经旬结束没有存档读档回到第" +
            "你是人在选一方势力选完会对准主公所在的城" +
            "后勤拨粮装粮断粮被截断士气跌到溃逃剩靠不上砍半溃兵车上的粮没了不能交战城里没有粮带着补给充足离在城里拨出被围" +
            "计策火攻水攻埋伏夜袭邻河渡口贴着站在林丘关隘平原不能放水上没有主将不攻城不能当目标不能放计策未成成功减兵敌军移动力减半降到下一旬不能移动不能反击这旬不能移动士气下降" +
            "围攻不打后勤旁边没有能一起打的部队下一击用协同未成兵力耗尽" +
            "先点一名在城武将再点执行这座城里没有能安排的人" +
            "城墙耐久修理东南西北破了守城物资准备守备现在有已经满了不能各修关墙还在别的格子上从用了" +
            "其他势力这一旬也在城里征兵运粮" +
            "统一败亡你占有全部城关港一座都不剩再开一局" +
            "结好停战进贡往来还剩拒绝对方已经没有城池不能和自己往来先点一方势力再点结好停战或进贡送到到期" +
            "技术农桑铁器舟船学成先点一项入粮按三分之一武器攻击加到渡河花费减到" +
            "安民治安升到降到这座城这旬已经安过民已经到顶"

    fun open(sites: List<Site>, grid: HexGrid): Front {
        val officers = parseOfficers(readRepo("internal/officers/officers.json"))
        val posts = parsePosts(readRepo("internal/officers/placement-200.json"))
        val atlas = HexAtlas(grid, sites)
        return Front(scenario(officers, posts, sites, atlas), atlas)
    }

    fun scenario(officers: List<Fighter>, posts: List<Post>, sites: List<Site>, atlas: Atlas, year: Int = 200): FieldState {
        val byId = officers.associateBy { it.id }
        val siteByName = sites.associateBy { it.name }
        val fighters = HashMap<String, Fighter>()
        for (card in officers) fighters[card.id] = card
        val grouped = HashMap<String, MutableList<Fighter>>()
        for (post in posts) {
            if (post.status != "在职" || post.forceId == null) continue
            val card = byId[post.id] ?: continue
            if (card.born > year || card.died < year) continue
            val site = siteByName[post.city] ?: continue
            val placed = card.copy(forceId = post.forceId, city = site.id, alive = true)
            fighters[card.id] = placed
            grouped.getOrPut(site.id) { ArrayList() }.add(placed)
        }
        val bands = ArrayList<Band>()
        val holds = HashMap<String, Hold>()
        for (site in sites) {
            val people = grouped[site.id].orEmpty().sortedWith(compareByDescending<Fighter> { it.lead }.thenByDescending { it.war })
            val owner = people.firstOrNull()?.forceId ?: site.startForce
            holds[site.id] = Hold(site.id, site.name, owner)
            if (people.isEmpty() || owner == null) continue
            val hex = atlas.hexOf(site.id) ?: continue
            val leader = people.first()
            val deputies = people.drop(1).take(2)
            val soldiers = (leader.lead * 100).coerceAtLeast(1)
            bands += Band(
                id = "g-${site.id}",
                forceId = owner,
                q = hex.q,
                r = hex.r,
                leaderId = leader.id,
                deputyIds = deputies.map { it.id },
                kind = bestKind(leader),
                soldiers = soldiers,
                morale = 100,
                food = 0,
                siteId = site.id,
                inside = true,
            )
        }
        return FieldState(
            bands = bands,
            holds = holds,
            fighters = fighters,
            log = listOf("点自己的部队，再点格子移动或点敌军交战。城内兵被清光才占城，城外接着打。"),
            humanId = "cao",
            rng = 1,
            stocks = Season.openingStocks(holds, sites),
        )
    }

    fun reel(base: FieldState, atlas: Atlas): List<Frame> {
        val city = atlas.hexOf("pingyuan") ?: error("平原不在格子上")
        val layout = layoutFront(atlas, city) ?: error("平原旁边没有能交战的空格")
        for (seed in 1..400) {
            val frames = play(base.copy(rng = seed * 17 + 3), atlas, city, layout) ?: continue
            if (storyHolds(frames)) return frames
        }
        error("没有一局能在占城后继续打城外")
    }

    private fun storyHolds(frames: List<Frame>): Boolean {
        if (frames.size != 4) return false
        val afterCity = frames[2].state
        val last = frames[3].state
        val cityTaken = afterCity.holds.getValue("pingyuan").forceId == "cao" && last.holds.getValue("pingyuan").forceId == "cao"
        val yan = last.bands.any { !it.inside && it.leaderId == "yan_liang" && it.soldiers > 0 }
        val cao = last.bands.any { !it.inside && it.leaderId == "cao_cao" && it.soldiers > 0 }
        val named = frames[1].state.log.any { "减兵" in it }
        val still = last.log.any { "城外仍在打" in it } && last.log.any { "不占城" in it }
        return cityTaken && yan && cao && named && still && frames[0].path.size >= 2
    }

    private fun play(base: FieldState, atlas: Atlas, city: Hex, layout: Triple<Hex, Hex, Hex>): List<Frame>? {
        val (origin, dest, foeHex) = layout
        var state = pull(base, "cao_cao", origin, 8000)
        state = pull(state, "yan_liang", foeHex, 3200)
        val caoBand = state.bands.find { it.leaderId == "cao_cao" && !it.inside } ?: return null
        val reach = FieldRules.reachable(state, caoBand, atlas)
        if (dest !in reach) return null
        val moved = FieldRules.move(state, caoBand.id, dest.q, dest.r, atlas)
        val caoThere = moved.bands.find { it.leaderId == "cao_cao" && !it.inside } ?: return null
        if (caoThere.q != dest.q || caoThere.r != dest.r) return null
        val moveFrame = Frame(
            "battle-move.png",
            moved,
            listOf(origin, dest),
            origin,
            reach.keys,
            "曹操部沿六角格移动",
            dest,
        )
        val yan = moved.bands.find { it.leaderId == "yan_liang" && !it.inside } ?: return null
        val fight = FieldRules.strike(moved, caoThere.id, yan.q, yan.r, "yan_liang", atlas)
        if (fight.fighters["yan_liang"]?.alive != true) return null
        if (fight.bands.none { it.leaderId == "cao_cao" && !it.inside && it.soldiers > 0 }) return null
        val fightFrame = Frame(
            "battle-fight.png",
            fight,
            listOf(dest, foeHex),
            null,
            emptySet(),
            "减兵，城外交战",
            dest,
        )
        var siege = fight.copy(
            bands = fight.bands.map { band ->
                if (band.inside && band.siteId == "pingyuan" && band.soldiers > 1800) band.copy(soldiers = 1800) else band
            },
        )
        var guard = 0
        while (guard++ < 40 && siege.holds.getValue("pingyuan").forceId != "cao") {
            val attacker = siege.bands.find { it.leaderId == "cao_cao" && !it.inside && it.soldiers > 200 } ?: return null
            siege = beside(ready(siege, attacker.id), attacker.id, city, atlas)
            val standing = siege.bands.find { it.id == attacker.id } ?: return null
            if (FieldRules.hexDist(standing.q, standing.r, city.q, city.r) > 1) return null
            val garrison = siege.bands.find { it.inside && it.siteId == "pingyuan" && it.soldiers > 0 }
            if (garrison == null) {
                siege = FieldRules.strike(siege, attacker.id, city.q, city.r, attacker.leaderId ?: return null, atlas)
                break
            }
            val named = garrison.members().firstOrNull() ?: ""
            siege = FieldRules.strike(siege, attacker.id, city.q, city.r, named, atlas)
        }
        if (siege.holds.getValue("pingyuan").forceId != "cao") return null
        if (siege.fighters["yan_liang"]?.alive != true) return null
        if (siege.bands.none { it.leaderId == "yan_liang" && !it.inside && it.soldiers > 0 }) return null
        val cityFrame = Frame(
            "battle-city.png",
            siege,
            listOf(dest, city),
            null,
            emptySet(),
            "平原守军被清光，城关易主",
            dest,
        )
        val attacker = siege.bands.find { it.leaderId == "cao_cao" && !it.inside && it.soldiers > 0 } ?: return null
        val yanNow = siege.bands.find { it.leaderId == "yan_liang" && !it.inside } ?: return null
        val closed = beside(ready(siege, attacker.id), attacker.id, Hex(yanNow.q, yanNow.r), atlas)
        val again = FieldRules.strike(closed, attacker.id, yanNow.q, yanNow.r, "yan_liang", atlas)
        if (again.holds.getValue("pingyuan").forceId != "cao") return null
        if (again.fighters["yan_liang"]?.alive != true) return null
        if (again.bands.none { it.leaderId == "yan_liang" && !it.inside && it.soldiers > 0 }) return null
        if (again.bands.none { it.leaderId == "cao_cao" && !it.inside && it.soldiers > 0 }) return null
        val fieldFrame = Frame(
            "battle-field.png",
            again,
            listOf(dest, foeHex),
            null,
            emptySet(),
            "占城之后城外仍在打",
            dest,
        )
        return listOf(moveFrame, fightFrame, cityFrame, fieldFrame)
    }

    private fun ready(state: FieldState, bandId: String): FieldState {
        return state.copy(bands = state.bands.map { if (it.id == bandId) it.copy(moved = false, acted = false) else it })
    }

    private fun beside(state: FieldState, bandId: String, target: Hex, atlas: Atlas): FieldState {
        var current = state
        repeat(8) {
            val band = current.bands.find { it.id == bandId } ?: return current
            if (FieldRules.hexDist(band.q, band.r, target.q, target.r) <= 1) return current
            val step = FieldRules.reachable(current, band, atlas).keys
                .minByOrNull { FieldRules.hexDist(it.q, it.r, target.q, target.r) }
                ?: return current
            if (FieldRules.hexDist(step.q, step.r, target.q, target.r) >= FieldRules.hexDist(band.q, band.r, target.q, target.r)) return current
            current = ready(FieldRules.move(current, bandId, step.q, step.r, atlas), bandId)
        }
        return current
    }

    private fun layoutFront(atlas: Atlas, city: Hex): Triple<Hex, Hex, Hex>? {
        val ring = atlas.neighbors(city.q, city.r).filter { open(atlas, it) }
        for (dest in ring) {
            val origins = atlas.neighbors(dest.q, dest.r).filter { it != city && open(atlas, it) }
            for (origin in origins) {
                val foes = atlas.neighbors(dest.q, dest.r).filter { it != city && it != origin && open(atlas, it) }
                if (foes.isNotEmpty()) return Triple(origin, dest, foes.first())
            }
        }
        return null
    }

    private fun open(atlas: Atlas, hex: Hex): Boolean {
        if (atlas.siteAt(hex.q, hex.r) != null) return false
        val terrain = atlas.terrain(hex.q, hex.r) ?: return false
        return FieldRules.stepCost(terrain, TroopKind.SPEAR) != null
    }

    fun pull(state: FieldState, fighterId: String, hex: Hex, soldiers: Int): FieldState {
        val fighter = state.fighters[fighterId] ?: error("没有 $fighterId")
        val host = state.bands.find { fighterId in it.members() }
        val bands = if (host == null) {
            state.bands
        } else {
            val left = host.without(fighterId)
            val remain = (host.soldiers - soldiers / 2).coerceAtLeast(300)
            if (left.leaderId == null) state.bands.filter { it.id != host.id }
            else state.bands.map { if (it.id == host.id) left.copy(soldiers = remain) else it }
        }
        val band = Band(
            id = "field-$fighterId",
            forceId = fighter.forceId ?: error("$fighterId 没有势力"),
            q = hex.q,
            r = hex.r,
            leaderId = fighterId,
            deputyIds = emptyList(),
            kind = bestKind(fighter),
            soldiers = soldiers,
            morale = 100,
            food = 0,
            siteId = null,
            inside = false,
        )
        return state.copy(bands = bands + band)
    }

    fun bestKind(fighter: Fighter): TroopKind {
        val ranked = listOf(
            TroopKind.SPEAR to rank(fighter.spear),
            TroopKind.HALBERD to rank(fighter.halberd),
            TroopKind.CAVALRY to rank(fighter.cavalry),
            TroopKind.BOW to rank(fighter.bow),
        )
        val best = ranked.maxBy { it.second }
        return if (best.second <= rank("C")) TroopKind.SWORD else best.first
    }

    private fun rank(letter: String): Int = when (letter) {
        "S" -> 4
        "A" -> 3
        "B" -> 2
        else -> 1
    }

    fun readRepo(path: String): String {
        val direct = File(path)
        if (direct.isFile) return direct.readText(Charsets.UTF_8)
        val parent = File("..", path)
        if (parent.isFile) return parent.readText(Charsets.UTF_8)
        val bundled = readBundled(path.substringAfterLast('/'))
        if (bundled != null) return bundled
        error("找不到 $path")
    }

    private fun readBundled(name: String): String? {
        if (Gdx.app == null) return null
        val candidates = listOf(name, "officers/$name")
        for (candidate in candidates) {
            val file = Gdx.files.internal(candidate)
            if (file.exists()) return file.readString("UTF-8")
        }
        return null
    }

    fun parseOfficers(text: String): List<Fighter> {
        val array = JSONObject(text).getJSONArray("officers")
        val list = ArrayList<Fighter>(array.length())
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val stats = item.getJSONObject("stats")
            val apt = item.getJSONObject("aptitude")
            list += Fighter(
                id = item.getString("id"),
                name = item.getString("name"),
                lead = stats.getInt("lead"),
                war = stats.getInt("war"),
                intellect = stats.getInt("intellect"),
                politics = stats.getInt("politics"),
                charm = stats.getInt("charm"),
                spear = apt.getString("spear"),
                halberd = apt.getString("halberd"),
                bow = apt.getString("bow"),
                cavalry = apt.getString("cavalry"),
                loyalty = item.optString("loyaltyType", "稳健"),
                affinity = item.optInt("affinity", 0),
                born = item.optInt("born", 0),
                died = item.optInt("died", 300),
                alive = true,
                bio = item.optString("bio"),
                trait = if (item.isNull("trait")) null else item.optString("trait").ifEmpty { null },
                loyaltyScore = Season.loyaltyScoreOf(item.optString("loyaltyType", "稳健")),
                gender = item.optString("gender", "男").ifEmpty { "男" },
                portrait = item.optString("portrait"),
            )
        }
        return list
    }

    fun parsePosts(text: String): List<Post> {
        val array = JSONObject(text).getJSONArray("officers")
        val list = ArrayList<Post>(array.length())
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            list += Post(
                id = item.getString("id"),
                status = item.getString("status"),
                forceId = if (item.isNull("forceId")) null else item.getString("forceId"),
                city = item.optString("city", ""),
            )
        }
        return list
    }
}

data class Post(val id: String, val status: String, val forceId: String?, val city: String)
