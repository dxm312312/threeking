package com.example.threeking.data

import android.content.Context
import com.example.threeking.domain.BattleView
import com.example.threeking.domain.CityState
import com.example.threeking.domain.Content
import com.example.threeking.domain.Ending
import com.example.threeking.domain.EquipSlot
import com.example.threeking.domain.FieldArmy
import com.example.threeking.domain.GameState
import com.example.threeking.domain.OfficerState
import com.example.threeking.domain.Phase
import com.example.threeking.domain.Plan
import com.example.threeking.domain.StoryBeat
import com.example.threeking.domain.dateLabel
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object SaveStore {
    fun peek(context: Context, slot: Int): String? {
        val state = read(context, slot) ?: return null
        val name = Content.forces.find { it.id == state.humanId }?.name ?: state.humanId
        return "第${slot}档  $name  ${dateLabel(state.year, state.season)}"
    }

    fun read(context: Context, slot: Int): GameState? {
        val file = file(context, slot)
        if (!file.exists()) return null
        return runCatching { fromJson(JSONObject(file.readText())) }.getOrNull()
    }

    fun write(context: Context, slot: Int, state: GameState) {
        file(context, slot).writeText(toJson(state).toString(2))
    }

    private fun file(context: Context, slot: Int): File {
        require(slot in 1..3)
        return File(context.filesDir, "guandu_slot_$slot.json")
    }
}

private fun toJson(state: GameState): JSONObject = JSONObject().apply {
    put("version", 3)
    put("humanId", state.humanId)
    put("actingId", state.actingId)
    put("year", state.year)
    put("season", state.season)
    put("turn", state.turn)
    put("actionsLeft", state.actionsLeft)
    put("phase", state.phase.name)
    put("rng", state.rng)
    put("flash", state.flash)
    put("reportAfterEvents", state.reportAfterEvents)
    put("rulers", JSONObject(state.rulers))
    put("relations", JSONObject(state.relations))
    put("alliances", JSONArray(state.alliances.toList()))
    put("discovered", JSONArray(state.discovered.toList()))
    put("fired", JSONArray(state.fired.toList()))
    put("cities", JSONArray().apply { state.cities.forEach { put(cityJson(it)) } })
    put("officers", JSONArray().apply { state.officers.forEach { put(officerJson(it)) } })
    put("pending", JSONArray().apply { state.pending.forEach { put(JSONObject().put("title", it.title).put("body", it.body)) } })
    put("seasonLog", JSONArray(state.seasonLog))
    put("battle", state.battle?.let { battleJson(it) } ?: JSONObject.NULL)
    put("ending", state.queuedEnding?.let { endingJson(it) } ?: JSONObject.NULL)
    put("armies", JSONArray().apply { state.armies.forEach { put(armyJson(it)) } })
}

private fun cityJson(city: CityState) = JSONObject().apply {
    put("id", city.id)
    put("forceId", city.forceId ?: JSONObject.NULL)
    put("governorId", city.governorId ?: JSONObject.NULL)
    put("gold", city.gold)
    put("food", city.food)
    put("troops", city.troops)
    put("agri", city.agri)
    put("commerce", city.commerce)
    put("defense", city.defense)
}

private fun officerJson(officer: OfficerState) = JSONObject().apply {
    put("id", officer.id)
    put("forceId", officer.forceId ?: JSONObject.NULL)
    put("cityId", officer.cityId ?: JSONObject.NULL)
    put("loyalty", officer.loyalty)
    put("alive", officer.alive)
    put("weaponId", officer.weaponId ?: JSONObject.NULL)
    put("horseId", officer.horseId ?: JSONObject.NULL)
    put("treasureId", officer.treasureId ?: JSONObject.NULL)
}

private fun armyJson(army: FieldArmy) = JSONObject().apply {
    put("id", army.id)
    put("forceId", army.forceId)
    put("officerIds", JSONArray(army.officerIds))
    put("troops", army.troops)
    put("plan", army.plan.name)
    put("duel", army.duel)
    put("col", army.col)
    put("row", army.row)
    put("originCityId", army.originCityId)
    put("targetCityId", army.targetCityId)
    put("moved", army.moved)
    put("attacked", army.attacked)
}

private fun battleJson(battle: BattleView) = JSONObject().apply {
    put("title", battle.title)
    put("won", battle.won)
    put("lines", JSONArray(battle.lines))
}

private fun endingJson(ending: Ending) = JSONObject().apply {
    put("victory", ending.victory)
    put("title", ending.title)
    put("body", ending.body)
}

private fun fromJson(json: JSONObject): GameState {
    val version = json.getInt("version")
    require(version == 3) { "unsupported save version $version (map updated)" }
    val cities = json.getJSONArray("cities").objects().map { city ->
        CityState(
            id = city.getString("id"),
            forceId = city.optionalString("forceId"),
            governorId = city.optionalString("governorId"),
            gold = city.getInt("gold"),
            food = city.getInt("food"),
            troops = city.getInt("troops"),
            agri = city.getInt("agri"),
            commerce = city.getInt("commerce"),
            defense = city.getInt("defense"),
        )
    }
    require(cities.map { it.id }.toSet() == Content.cities.map { it.id }.toSet())
    val known = Content.officers.map { it.id }.toSet()
    val loaded = json.getJSONArray("officers").objects().map { officer ->
        val id = officer.getString("id")
        require(id in known)
        OfficerState(
            id = id,
            forceId = officer.optionalString("forceId"),
            cityId = officer.optionalString("cityId"),
            loyalty = officer.getInt("loyalty"),
            alive = officer.getBoolean("alive"),
            weaponId = officer.optionalString("weaponId"),
            horseId = officer.optionalString("horseId"),
            treasureId = officer.optionalString("treasureId"),
        )
    }
    val present = loaded.map { it.id }.toSet()
    val officers = loaded + Content.officers.filter { it.id !in present }.map { def ->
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
    return GameState(
        humanId = json.getString("humanId"),
        actingId = json.getString("actingId"),
        year = json.getInt("year"),
        season = json.getInt("season"),
        turn = json.getInt("turn"),
        actionsLeft = json.getInt("actionsLeft"),
        phase = Phase.valueOf(json.getString("phase")),
        rng = json.getInt("rng"),
        flash = json.optString("flash"),
        reportAfterEvents = json.optBoolean("reportAfterEvents"),
        rulers = json.getJSONObject("rulers").toStringMap(),
        relations = json.getJSONObject("relations").toIntMap(),
        alliances = json.getJSONArray("alliances").strings().toSet(),
        discovered = json.getJSONArray("discovered").strings().toSet(),
        fired = json.getJSONArray("fired").strings().toSet(),
        cities = cities,
        officers = officers,
        pending = json.getJSONArray("pending").objects().map { StoryBeat(it.getString("title"), it.getString("body")) },
        seasonLog = json.getJSONArray("seasonLog").strings(),
        battle = json.optionalObject("battle")?.let {
            BattleView(it.getString("title"), it.getJSONArray("lines").strings(), it.getBoolean("won"))
        },
        queuedEnding = json.optionalObject("ending")?.let {
            Ending(it.getBoolean("victory"), it.getString("title"), it.getString("body"))
        },
        rejected = false,
        armies = if (json.has("armies")) json.getJSONArray("armies").objects().map { armyFrom(it) } else emptyList(),
    )
}

private fun armyFrom(json: JSONObject) = FieldArmy(
    id = json.getString("id"),
    forceId = json.getString("forceId"),
    officerIds = json.getJSONArray("officerIds").strings(),
    troops = json.getInt("troops"),
    plan = Plan.valueOf(json.getString("plan")),
    duel = json.optBoolean("duel"),
    col = json.getInt("col"),
    row = json.getInt("row"),
    originCityId = json.getString("originCityId"),
    targetCityId = json.getString("targetCityId"),
    moved = json.optBoolean("moved"),
    attacked = json.optBoolean("attacked"),
)

private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

private fun JSONArray.strings(): List<String> = List(length()) { getString(it) }

private fun JSONObject.toStringMap(): Map<String, String> {
    val result = linkedMapOf<String, String>()
    keys().forEach { key -> result[key] = getString(key) }
    return result
}

private fun JSONObject.toIntMap(): Map<String, Int> {
    val result = linkedMapOf<String, Int>()
    keys().forEach { key -> result[key] = getInt(key) }
    return result
}

private fun JSONObject.optionalString(name: String): String? = if (!has(name) || isNull(name)) null else getString(name)

private fun JSONObject.optionalObject(name: String): JSONObject? = if (isNull(name)) null else getJSONObject(name)
