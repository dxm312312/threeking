package com.example.threeking.domain

enum class Troop { CAVALRY, SPEAR, BOW }

enum class Field { AGRI, COMMERCE, DEFENSE }

enum class Plan { ASSAULT, SCHEME, SIEGE }

enum class AiStyle { STRIKE, HOLD, GROW }

enum class Phase { PLAY, BATTLE, EVENT, REPORT, END, FIELD }

fun Troop.cname(): String = when (this) {
    Troop.CAVALRY -> "骑兵"
    Troop.SPEAR -> "枪兵"
    Troop.BOW -> "弓兵"
}

fun Field.cname(): String = when (this) {
    Field.AGRI -> "农业"
    Field.COMMERCE -> "商业"
    Field.DEFENSE -> "城防"
}

fun Plan.cname(): String = when (this) {
    Plan.ASSAULT -> "强攻"
    Plan.SCHEME -> "计策"
    Plan.SIEGE -> "围城"
}

data class ForceDef(
    val id: String,
    val name: String,
    val rulerId: String,
    val color: Int,
    val style: AiStyle,
    val rivalId: String?,
    val blurb: String,
)

enum class CityKind { CITY, PASS }

data class CityDef(
    val id: String,
    val name: String,
    val x: Float,
    val y: Float,
    val startForce: String?,
    val gold: Int,
    val food: Int,
    val troops: Int,
    val agri: Int,
    val commerce: Int,
    val defense: Int,
    val kind: CityKind = CityKind.CITY,
    val tier: Int = 2,
    val regionId: String = "",
    val passBonus: Int = 0,
    val incomeScale: Float = 1f,
    val links: List<String> = emptyList(),
) {
    val isPass: Boolean get() = kind == CityKind.PASS
}

enum class SkillHook {
    BATTLE_POWER_PCT,
    BATTLE_VS_TROOP,
    DUEL_WAR_BONUS,
    DEVELOP_GAIN,
    CONSCRIPT_GAIN,
}

data class SkillDef(
    val id: String,
    val name: String,
    val hook: SkillHook,
    val pct: Double = 0.0,
    val flat: Int = 0,
    val troop: Troop? = null,
    val defendOnly: Boolean = false,
    val blurb: String,
)

enum class EquipSlot { WEAPON, HORSE, TREASURE }

data class EquipDef(
    val id: String,
    val name: String,
    val slot: EquipSlot,
    val lead: Int = 0,
    val war: Int = 0,
    val intellect: Int = 0,
    val politics: Int = 0,
    val charm: Int = 0,
    val uniqueOwnerId: String? = null,
    val blurb: String,
)

data class OfficerDef(
    val id: String,
    val name: String,
    val courtesy: String,
    val lead: Int,
    val war: Int,
    val intellect: Int,
    val politics: Int,
    val charm: Int,
    val troop: Troop,
    val forceId: String?,
    val cityId: String,
    val loyalty: Int,
    val bio: String,
    val skillIds: List<String> = emptyList(),
)

data class CityState(
    val id: String,
    val forceId: String?,
    val governorId: String?,
    val gold: Int,
    val food: Int,
    val troops: Int,
    val agri: Int,
    val commerce: Int,
    val defense: Int,
)

data class OfficerState(
    val id: String,
    val forceId: String?,
    val cityId: String?,
    val loyalty: Int,
    val alive: Boolean,
    val weaponId: String? = null,
    val horseId: String? = null,
    val treasureId: String? = null,
)

data class StoryBeat(val title: String, val body: String)

data class BattleView(
    val title: String,
    val lines: List<String>,
    val won: Boolean,
)

/** 城关图上的一支出征部队。城内兵力仍记在 CityState.troops，不跟这支部队混在一起。 */
data class FieldArmy(
    val id: String,
    val forceId: String,
    val officerIds: List<String>,
    val troops: Int,
    val plan: Plan,
    val duel: Boolean,
    val col: Int,
    val row: Int,
    val originCityId: String,
    val targetCityId: String,
    val moved: Boolean = false,
    val attacked: Boolean = false,
)

data class Ending(val victory: Boolean, val title: String, val body: String)

data class GameState(
    val humanId: String,
    val actingId: String,
    val year: Int,
    val season: Int,
    val turn: Int,
    val actionsLeft: Int,
    val phase: Phase,
    val rng: Int,
    val flash: String,
    val reportAfterEvents: Boolean,
    val rulers: Map<String, String>,
    val relations: Map<String, Int>,
    val alliances: Set<String>,
    val discovered: Set<String>,
    val fired: Set<String>,
    val cities: List<CityState>,
    val officers: List<OfficerState>,
    val pending: List<StoryBeat>,
    val seasonLog: List<String>,
    val battle: BattleView?,
    val queuedEnding: Ending?,
    val rejected: Boolean,
    val armies: List<FieldArmy> = emptyList(),
)

sealed class Command {
    data class Develop(val cityId: String, val field: Field) : Command()
    data class Conscript(val cityId: String) : Command()
    data class Transport(val fromId: String, val toId: String) : Command()
    data class Search(val cityId: String) : Command()
    data class Employ(val cityId: String, val officerId: String) : Command()
    data class Appoint(val cityId: String, val officerId: String) : Command()
    data class Reward(val officerId: String) : Command()
    data class MoveOfficer(val officerId: String, val toCityId: String) : Command()
    data class March(
        val fromId: String,
        val toId: String,
        val officerIds: List<String>,
        val troops: Int,
        val plan: Plan,
        val duel: Boolean,
    ) : Command()

    data class Propose(val otherId: String) : Command()
    data class BreakAlliance(val otherId: String) : Command()
    data class Gift(val otherId: String) : Command()
    data class Sow(val officerId: String) : Command()
    data object EndSeason : Command()
    data object Ack : Command()
    data class FieldMove(val armyId: String, val col: Int, val row: Int) : Command()
    data class FieldAttack(val armyId: String, val col: Int, val row: Int) : Command()
    data class FieldWithdraw(val armyId: String) : Command()
    data class FieldGarrison(val armyId: String) : Command()
    data object FieldEnd : Command()
}
