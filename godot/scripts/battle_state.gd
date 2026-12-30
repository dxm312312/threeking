class_name BattleState
extends RefCounted

const SIZE := 11
const MOVE := 3
const CENTER := Vector2i(5, 5)

var kind := "siege"
var site_id := ""
var army_id := ""
var origin_id := ""
var player_force := ""
var atk_force := ""
var def_force := ""
var atk_name := ""
var def_name := ""
var units: Array[Dictionary] = []
var side := "atk"
var moved := false
var attacked := false
var over := false
var captured := false
var retreated := false
var winner := ""
var log := ""


func setup_siege(p_site: String, p_army: String, p_origin: String, p_player: String, atk: Dictionary, defence: Dictionary) -> void:
	kind = "siege"
	site_id = p_site
	army_id = p_army
	origin_id = p_origin
	player_force = p_player
	atk_force = str(atk.get("force", ""))
	def_force = str(defence.get("force", ""))
	atk_name = str(atk.get("name", "步兵"))
	def_name = str(defence.get("name", "守将"))
	units = [
		_unit("atk", atk_force, atk_name, 1, 5, int(atk.get("troops", 0))),
		_unit("def", def_force, def_name, 5, 5, int(defence.get("troops", 0))),
	]
	_reset_turn("atk")
	log = "攻城开始。点步兵，再点格子或敌军。"


func setup_field(p_army: String, p_origin: String, p_player: String, atk: Dictionary, defence: Dictionary, p_site: String) -> void:
	kind = "field"
	site_id = p_site
	army_id = p_army
	origin_id = p_origin
	player_force = p_player
	atk_force = str(atk.get("force", ""))
	def_force = str(defence.get("force", ""))
	atk_name = str(atk.get("name", "步兵"))
	def_name = str(defence.get("name", "步兵"))
	units = [
		_unit("atk", atk_force, atk_name, 1, 5, int(atk.get("troops", 0))),
		_unit("def", def_force, def_name, 9, 5, int(defence.get("troops", 0))),
	]
	_reset_turn("atk")
	log = "路上相遇。点步兵，再点格子或敌军。"


func player_side() -> String:
	if player_force == atk_force:
		return "atk"
	if player_force == def_force:
		return "def"
	return ""


func unit_of(unit_id: String) -> Dictionary:
	for unit in units:
		if str(unit.get("id", "")) == unit_id:
			return unit
	return {}


func unit_at(cell: Vector2i) -> Dictionary:
	for unit in units:
		if int(unit.get("x", -1)) == cell.x and int(unit.get("y", -1)) == cell.y:
			return unit
	return {}


func is_city_cell(cell: Vector2i) -> bool:
	if kind != "siege":
		return false
	return cell.x >= 4 and cell.x <= 6 and cell.y >= 4 and cell.y <= 6


func reachable(unit_id: String) -> Array[Vector2i]:
	var unit := unit_of(unit_id)
	var cells: Array[Vector2i] = []
	if unit.is_empty() or over or moved:
		return cells
	var start := Vector2i(int(unit["x"]), int(unit["y"]))
	var seen := {start: 0}
	var queue: Array[Vector2i] = [start]
	while not queue.is_empty():
		var cur: Vector2i = queue.pop_front()
		var dist: int = seen[cur]
		if dist >= MOVE:
			continue
		for step in [Vector2i(1, 0), Vector2i(-1, 0), Vector2i(0, 1), Vector2i(0, -1)]:
			var nxt: Vector2i = cur + step
			if nxt.x < 0 or nxt.y < 0 or nxt.x >= SIZE or nxt.y >= SIZE:
				continue
			if seen.has(nxt):
				continue
			if not unit_at(nxt).is_empty():
				continue
			seen[nxt] = dist + 1
			queue.append(nxt)
			cells.append(nxt)
	return cells


func try_move(unit_id: String, cell: Vector2i) -> bool:
	if over or moved or str(unit_of(unit_id).get("id", "")) != side:
		return false
	if cell not in reachable(unit_id):
		return false
	var unit := unit_of(unit_id)
	unit["x"] = cell.x
	unit["y"] = cell.y
	moved = true
	log = "%s 走到格子。" % str(unit.get("name", "步兵"))
	_check_end()
	return true


func try_attack(unit_id: String, target_id: String) -> bool:
	if over or attacked:
		return false
	var attacker := unit_of(unit_id)
	var defender := unit_of(target_id)
	if attacker.is_empty() or defender.is_empty():
		return false
	if str(attacker.get("id", "")) != side:
		return false
	if str(attacker.get("force", "")) == str(defender.get("force", "")):
		return false
	var dist := absi(int(attacker["x"]) - int(defender["x"])) + absi(int(attacker["y"]) - int(defender["y"]))
	if dist != 1:
		return false
	var hit := maxi(40, int(int(attacker["troops"]) / 5))
	defender["troops"] = int(defender["troops"]) - hit
	var back := 0
	if int(defender["troops"]) > 0:
		back = maxi(20, int(hit / 2))
		attacker["troops"] = int(attacker["troops"]) - back
	attacked = true
	moved = true
	log = "交战，对方减兵 %d。" % hit
	if int(defender["troops"]) <= 0:
		_remove(target_id)
		log = "敌军被打光。"
	if int(attacker["troops"]) <= 0:
		_remove(unit_id)
		log = "己方这支步兵打光了。"
	_check_end()
	return true


func end_action() -> void:
	if over:
		return
	_reset_turn("def" if side == "atk" else "atk")
	if not over and side != player_side() and player_side() != "":
		ai_turn()


func retreat() -> bool:
	if over or kind == "":
		return false
	if player_force != atk_force:
		return false
	over = true
	retreated = true
	winner = def_force
	captured = false
	log = "撤回。城归属不变。"
	return true


func ai_turn() -> void:
	if over:
		return
	var guard := 0
	while not over and side != player_side() and guard < 8:
		_ai_act()
		if over:
			return
		_reset_turn("def" if side == "atk" else "atk")
		guard += 1


func auto_play() -> void:
	var guard := 0
	while not over and guard < 60:
		_ai_act()
		if over:
			return
		_reset_turn("def" if side == "atk" else "atk")
		guard += 1
	if not over:
		_force_finish()


func troops_of(unit_id: String) -> int:
	var unit := unit_of(unit_id)
	if unit.is_empty():
		return 0
	return maxi(0, int(unit.get("troops", 0)))


func to_dict() -> Dictionary:
	return {
		"kind": kind,
		"site_id": site_id,
		"army_id": army_id,
		"origin_id": origin_id,
		"player_force": player_force,
		"atk_force": atk_force,
		"def_force": def_force,
		"atk_name": atk_name,
		"def_name": def_name,
		"units": units.duplicate(true),
		"side": side,
		"moved": moved,
		"attacked": attacked,
		"over": over,
		"captured": captured,
		"retreated": retreated,
		"winner": winner,
		"log": log,
	}


func from_dict(data: Dictionary) -> void:
	kind = str(data.get("kind", "siege"))
	site_id = str(data.get("site_id", ""))
	army_id = str(data.get("army_id", ""))
	origin_id = str(data.get("origin_id", ""))
	player_force = str(data.get("player_force", ""))
	atk_force = str(data.get("atk_force", ""))
	def_force = str(data.get("def_force", ""))
	atk_name = str(data.get("atk_name", ""))
	def_name = str(data.get("def_name", ""))
	units.clear()
	for item in data.get("units", []):
		units.append(item)
	side = str(data.get("side", "atk"))
	moved = bool(data.get("moved", false))
	attacked = bool(data.get("attacked", false))
	over = bool(data.get("over", false))
	captured = bool(data.get("captured", false))
	retreated = bool(data.get("retreated", false))
	winner = str(data.get("winner", ""))
	log = str(data.get("log", ""))


func _unit(unit_id: String, force: String, unit_name: String, x: int, y: int, troops: int) -> Dictionary:
	return {"id": unit_id, "force": force, "name": unit_name, "x": x, "y": y, "troops": troops}


func _reset_turn(next_side: String) -> void:
	side = next_side
	moved = false
	attacked = false
	if unit_of(side).is_empty() and not over:
		_reset_turn("def" if side == "atk" else "atk")


func _remove(unit_id: String) -> void:
	for i in units.size():
		if str(units[i].get("id", "")) == unit_id:
			units.remove_at(i)
			return


func _check_end() -> void:
	var atk := unit_of("atk")
	var defence := unit_of("def")
	if atk.is_empty():
		over = true
		winner = def_force
		captured = false
		log = "攻方步兵打光了。"
		return
	if kind == "field" and defence.is_empty():
		over = true
		winner = atk_force
		log = "路上敌军被打光。"
		return
	if kind == "siege" and defence.is_empty() and int(atk["x"]) == CENTER.x and int(atk["y"]) == CENTER.y:
		over = true
		captured = true
		winner = atk_force
		log = "走进城中心，城易主。"


func _ai_act() -> void:
	var unit := unit_of(side)
	if unit.is_empty():
		return
	var foe := unit_of("def" if side == "atk" else "atk")
	if not foe.is_empty():
		var dist := absi(int(unit["x"]) - int(foe["x"])) + absi(int(unit["y"]) - int(foe["y"]))
		if dist == 1:
			try_attack(side, str(foe.get("id", "")))
			return
		_step_toward(unit, Vector2i(int(foe["x"]), int(foe["y"])))
		foe = unit_of("def" if side == "atk" else "atk")
		unit = unit_of(side)
		if not unit.is_empty() and not foe.is_empty():
			dist = absi(int(unit["x"]) - int(foe["x"])) + absi(int(unit["y"]) - int(foe["y"]))
			if dist == 1:
				try_attack(side, str(foe.get("id", "")))
		return
	if kind == "siege" and side == "atk":
		_step_toward(unit, CENTER)
		_check_end()


func _step_toward(unit: Dictionary, goal: Vector2i) -> void:
	var best := Vector2i(int(unit["x"]), int(unit["y"]))
	var best_d := absi(best.x - goal.x) + absi(best.y - goal.y)
	for cell in reachable(str(unit.get("id", ""))):
		var dist := absi(cell.x - goal.x) + absi(cell.y - goal.y)
		if dist < best_d:
			best_d = dist
			best = cell
	if best != Vector2i(int(unit["x"]), int(unit["y"])):
		try_move(str(unit.get("id", "")), best)


func _force_finish() -> void:
	var atk := troops_of("atk")
	var defence := troops_of("def")
	over = true
	if atk >= defence:
		winner = atk_force
		captured = kind == "siege"
		if kind == "siege":
			var unit := unit_of("atk")
			if not unit.is_empty():
				unit["x"] = CENTER.x
				unit["y"] = CENTER.y
			_remove("def")
	else:
		winner = def_force
		captured = false
		_remove("atk")
	log = "这场战斗按兵力收束。"
