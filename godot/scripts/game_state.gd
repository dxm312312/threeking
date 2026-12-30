class_name GameState
extends RefCounted

const PLAYABLE := ["cao", "yuan"]
const CAPITAL := {"cao": "xuchang", "yuan": "ye"}
const START_GOLD := 800
const START_FOOD := 1200
const START_TROOPS := 600
const WILD_TROOPS := 180
const RECRUIT_GAIN := 100
const RECRUIT_GOLD := 200
const RECRUIT_FOOD := 100
const INCOME_GOLD := 80
const INCOME_FOOD := 120
const MARCH_MIN := 100
const SAVE_PATH := "user://pixel_slice.json"
const COMMANDERS_PATH := "res://data/commanders.json"

var data: MapData
var commanders: Dictionary = {}
var player_force := ""
var xun := 1
var sites: Dictionary = {}
var armies: Array[Dictionary] = []
var next_army := 1
var reports: PackedStringArray = PackedStringArray()
var pending: BattleState
var battle_queue: Array[Dictionary] = []
var result := ""
var started := false


func setup(map_data: MapData) -> void:
	data = map_data
	_load_commanders()


func start(force_id: String) -> void:
	player_force = force_id
	xun = 1
	next_army = 1
	armies.clear()
	battle_queue.clear()
	pending = null
	result = ""
	started = true
	reports = PackedStringArray()
	sites.clear()
	for site in data.sites:
		var site_id := str(site.get("id", ""))
		var force := _force_key(site.get("startForce", null))
		var owned := force != ""
		sites[site_id] = {
			"id": site_id,
			"force": force,
			"gold": START_GOLD if owned else 0,
			"food": START_FOOD if owned else 0,
			"troops": START_TROOPS if owned else WILD_TROOPS,
			"commander": str(commanders.get(site_id, "守将")),
			"recruited": false,
			"marched": false,
		}
	_report("第 1 旬。你指挥%s。" % data.force_name(player_force))


func site(site_id: String) -> Dictionary:
	return sites.get(site_id, {})


func force_of(site_id: String) -> String:
	return str(site(site_id).get("force", ""))


func owned_count(force_id: String) -> int:
	var n := 0
	for site_id in sites:
		if str(sites[site_id].get("force", "")) == force_id:
			n += 1
	return n


func army_by_id(army_id: String) -> Dictionary:
	for army in armies:
		if str(army.get("id", "")) == army_id:
			return army
	return {}


func army_at_world(world: Vector2, world_of_site: Callable) -> Dictionary:
	var best: Dictionary = {}
	var best_d := 16.0
	for army in armies:
		var pos := army_world(army, world_of_site)
		var dist := pos.distance_to(world)
		if dist <= best_d:
			best_d = dist
			best = army
	return best


func army_world(army: Dictionary, world_of_site: Callable) -> Vector2:
	var path: Array = army.get("path", [])
	var hop := int(army.get("hop", 0))
	if path.is_empty():
		return Vector2.ZERO
	if bool(army.get("waiting", false)) and hop < path.size() - 1:
		var a: Vector2 = world_of_site.call(str(path[hop]))
		var b: Vector2 = world_of_site.call(str(path[hop + 1]))
		return a.lerp(b, 0.35)
	if hop <= 0:
		return world_of_site.call(str(path[0]))
	if hop >= path.size() - 1:
		return world_of_site.call(str(path[path.size() - 1]))
	return world_of_site.call(str(path[hop]))


func recruit(site_id: String) -> String:
	var row := site(site_id)
	if row.is_empty():
		return "没有这座城。"
	if str(row.get("force", "")) != player_force:
		return "只能在自己城里征兵。"
	if bool(row.get("recruited", false)):
		return "这座城这一旬已经征过兵。"
	if int(row.get("gold", 0)) < RECRUIT_GOLD or int(row.get("food", 0)) < RECRUIT_FOOD:
		return "金钱或粮草不够。"
	row["gold"] = int(row["gold"]) - RECRUIT_GOLD
	row["food"] = int(row["food"]) - RECRUIT_FOOD
	row["troops"] = int(row["troops"]) + RECRUIT_GAIN
	row["recruited"] = true
	var msg := "%s 征兵 %d。" % [_site_name(site_id), RECRUIT_GAIN]
	_report(msg)
	return msg


func march(site_id: String, troops: int, dest_id: String) -> String:
	var row := site(site_id)
	if row.is_empty() or site(dest_id).is_empty():
		return "城关对不上。"
	if str(row.get("force", "")) != player_force:
		return "只能从自己的城出征。"
	if bool(row.get("marched", false)):
		return "这座城这一旬已经出征。"
	if dest_id == site_id:
		return "不能出征到同一处。"
	var commander := str(row.get("commander", ""))
	if commander == "":
		return "这座城没有守将。"
	if troops < MARCH_MIN:
		return "出征至少 100 兵。"
	if troops > int(row.get("troops", 0)):
		return "城里没有这么多兵。"
	var path := shortest_path(site_id, dest_id)
	if path.size() < 2:
		return "沿路走不到那里。"
	row["troops"] = int(row["troops"]) - troops
	row["marched"] = true
	if int(row["troops"]) <= 0:
		row["commander"] = ""
	var army := {
		"id": "a%d" % next_army,
		"force": player_force,
		"commander": commander,
		"troops": troops,
		"origin": site_id,
		"path": path,
		"hop": 0,
		"waiting": true,
	}
	next_army += 1
	armies.append(army)
	var msg := "%s 从 %s 出征，去 %s。" % [commander, _site_name(site_id), _site_name(dest_id)]
	_report(msg)
	return msg


func end_turn() -> void:
	if not started or result != "" or pending != null:
		return
	_advance_armies()
	_collect_contacts()
	_resolve_queue()
	if pending != null:
		return
	_finish_turn()


func finish_player_battle() -> void:
	if pending == null or not pending.over:
		return
	_apply_battle(pending)
	pending = null
	_resolve_queue()
	if pending != null:
		return
	_finish_turn()


func save_to(path: String = SAVE_PATH) -> String:
	var payload := {
		"version": 1,
		"player_force": player_force,
		"xun": xun,
		"next_army": next_army,
		"sites": sites,
		"armies": armies,
		"reports": Array(reports),
		"result": result,
		"started": started,
		"battle_queue": battle_queue,
		"pending": pending.to_dict() if pending != null else {},
	}
	var file := FileAccess.open(path, FileAccess.WRITE)
	if file == null:
		return "存档写不进去。"
	file.store_string(JSON.stringify(payload))
	_report("已经存档。")
	return "已经存档。"


func load_from(path: String = SAVE_PATH) -> String:
	if not FileAccess.file_exists(path):
		return "没有存档。"
	var parsed: Variant = JSON.parse_string(FileAccess.get_file_as_string(path))
	if typeof(parsed) != TYPE_DICTIONARY:
		return "存档读不进来。"
	var payload: Dictionary = parsed
	if int(payload.get("version", 0)) != 1:
		return "存档版本不对。"
	player_force = str(payload.get("player_force", ""))
	xun = int(payload.get("xun", 1))
	next_army = int(payload.get("next_army", 1))
	sites = payload.get("sites", {})
	armies.clear()
	for item in payload.get("armies", []):
		armies.append(item)
	reports = PackedStringArray()
	for line in payload.get("reports", []):
		reports.append(str(line))
	result = str(payload.get("result", ""))
	started = bool(payload.get("started", true))
	battle_queue.clear()
	for item in payload.get("battle_queue", []):
		battle_queue.append(item)
	var pending_data: Dictionary = payload.get("pending", {})
	if pending_data.is_empty():
		pending = null
	else:
		pending = BattleState.new()
		pending.from_dict(pending_data)
	_report("已经读档。")
	return "已经读档。"


func shortest_path(from_id: String, to_id: String) -> Array[String]:
	var empty: Array[String] = []
	if from_id == to_id:
		return empty
	var prev := {from_id: ""}
	var queue: Array[String] = [from_id]
	while not queue.is_empty():
		var cur: String = queue.pop_front()
		var site_row: Dictionary = data.sites_by_id.get(cur, {})
		for link in site_row.get("links", []):
			var nxt := str(link)
			if prev.has(nxt):
				continue
			prev[nxt] = cur
			if nxt == to_id:
				var path: Array[String] = [to_id]
				var walk := to_id
				while walk != from_id:
					walk = str(prev[walk])
					path.push_front(walk)
				return path
			queue.append(nxt)
	return empty


func describe_site(site_id: String) -> String:
	var info: Dictionary = data.sites_by_id.get(site_id, {})
	var row := site(site_id)
	if info.is_empty():
		return ""
	var lines := PackedStringArray()
	lines.append(str(info.get("name", "")))
	lines.append("%s · %s" % [data.kind_name(str(info.get("kind", ""))), data.region_name(str(info.get("region", "")))])
	if row.is_empty():
		lines.append("所属  %s" % data.force_name(info.get("startForce", null)))
		return "\n".join(lines)
	lines.append("所属  %s" % data.force_name(row.get("force", "")))
	lines.append("金钱  %d" % int(row.get("gold", 0)))
	lines.append("粮草  %d" % int(row.get("food", 0)))
	lines.append("兵力  %d" % int(row.get("troops", 0)))
	var commander := str(row.get("commander", ""))
	lines.append("守将  %s" % (commander if commander != "" else "无"))
	return "\n".join(lines)


func _finish_turn() -> void:
	_income()
	_computer_orders()
	_check_result()
	if result != "":
		return
	for site_id in sites:
		sites[site_id]["recruited"] = false
		sites[site_id]["marched"] = false
	xun += 1
	_report("第 %d 旬。" % xun)


func _advance_armies() -> void:
	for army in armies:
		army["waiting"] = false
		var path: Array = army.get("path", [])
		var hop := int(army.get("hop", 0))
		if hop < path.size() - 1:
			army["hop"] = hop + 1
			army["moved_from"] = str(path[hop])
			army["moved_to"] = str(path[hop + 1])
		else:
			army["moved_from"] = str(path[path.size() - 1])
			army["moved_to"] = str(path[path.size() - 1])


func _collect_contacts() -> void:
	battle_queue.clear()
	var seen_pair := {}
	for i in armies.size():
		for j in range(i + 1, armies.size()):
			var a: Dictionary = armies[i]
			var b: Dictionary = armies[j]
			if str(a.get("force", "")) == str(b.get("force", "")):
				continue
			if _same_road(a, b) or _same_site(a, b):
				var key := str(a.get("id", "")) + ">" + str(b.get("id", ""))
				if seen_pair.has(key):
					continue
				seen_pair[key] = true
				battle_queue.append({"kind": "field", "a": str(a.get("id", "")), "b": str(b.get("id", ""))})
	var arrived: Array[String] = []
	for army in armies:
		var path: Array = army.get("path", [])
		if int(army.get("hop", 0)) >= path.size() - 1:
			arrived.append(str(army.get("id", "")))
	for army_id in arrived:
		var army := army_by_id(army_id)
		if army.is_empty():
			continue
		if _army_in_queue(army_id):
			continue
		var dest := str(army.get("path", [])[-1])
		var owner := force_of(dest)
		if owner == str(army.get("force", "")):
			battle_queue.append({"kind": "enter", "a": army_id, "site": dest})
		elif int(site(dest).get("troops", 0)) <= 0:
			battle_queue.append({"kind": "occupy", "a": army_id, "site": dest})
		else:
			battle_queue.append({"kind": "siege", "a": army_id, "site": dest})


func _resolve_queue() -> void:
	while not battle_queue.is_empty():
		var item: Dictionary = battle_queue.pop_front()
		var kind := str(item.get("kind", ""))
		if kind == "enter":
			_enter_city(str(item.get("a", "")), str(item.get("site", "")))
		elif kind == "occupy":
			_occupy(str(item.get("a", "")), str(item.get("site", "")))
		elif kind == "siege":
			if _open_siege(str(item.get("a", "")), str(item.get("site", ""))):
				return
		elif kind == "field":
			if _open_field(str(item.get("a", "")), str(item.get("b", ""))):
				return


func _open_siege(army_id: String, site_id: String) -> bool:
	var army := army_by_id(army_id)
	var row := site(site_id)
	if army.is_empty() or row.is_empty():
		return false
	if force_of(site_id) == str(army.get("force", "")):
		_enter_city(army_id, site_id)
		return false
	if int(row.get("troops", 0)) <= 0:
		_occupy(army_id, site_id)
		return false
	var battle := BattleState.new()
	battle.setup_siege(
		site_id,
		army_id,
		str(army.get("origin", "")),
		player_force,
		{"force": army.get("force", ""), "name": army.get("commander", "步兵"), "troops": army.get("troops", 0)},
		{"force": row.get("force", ""), "name": row.get("commander", "守将"), "troops": row.get("troops", 0)},
	)
	if battle.player_side() != "":
		pending = battle
		if pending.player_side() != pending.side:
			pending.ai_turn()
		_report("抵达 %s，进入战场。" % _site_name(site_id))
		return true
	battle.auto_play()
	_apply_battle(battle)
	return false


func _open_field(a_id: String, b_id: String) -> bool:
	var a := army_by_id(a_id)
	var b := army_by_id(b_id)
	if a.is_empty() or b.is_empty():
		return false
	var battle := BattleState.new()
	var site_id := str(a.get("path", [""])[mini(int(a.get("hop", 0)), a.get("path", []).size() - 1)])
	battle.setup_field(
		a_id,
		str(a.get("origin", "")),
		player_force,
		{"force": a.get("force", ""), "name": a.get("commander", "步兵"), "troops": a.get("troops", 0)},
		{"force": b.get("force", ""), "name": b.get("commander", "步兵"), "troops": b.get("troops", 0)},
		site_id,
	)
	battle.set_meta("other_army", b_id)
	if battle.player_side() != "":
		pending = battle
		pending.set_meta("other_army", b_id)
		if pending.player_side() != pending.side:
			pending.ai_turn()
		_report("两军在路上相遇。")
		return true
	battle.auto_play()
	battle.set_meta("other_army", b_id)
	_apply_battle(battle)
	return false


func _apply_battle(battle: BattleState) -> void:
	if battle.kind == "siege":
		_apply_siege(battle)
	else:
		_apply_field(battle)
	_check_result()


func _apply_siege(battle: BattleState) -> void:
	var army := army_by_id(battle.army_id)
	var row := site(battle.site_id)
	if row.is_empty():
		return
	row["troops"] = battle.troops_of("def")
	if battle.retreated:
		if not army.is_empty():
			army["troops"] = battle.troops_of("atk")
			_send_home(army)
		_report("%s 撤回，城归属不变。" % _site_name(battle.site_id))
		return
	if battle.captured:
		if not army.is_empty():
			army["troops"] = battle.troops_of("atk")
		_occupy(battle.army_id, battle.site_id)
		return
	if battle.troops_of("atk") <= 0:
		_remove_army(battle.army_id)
		_report("%s 攻城失败。" % _site_name(battle.site_id))
		return
	if not army.is_empty():
		army["troops"] = battle.troops_of("atk")
		_send_home(army)


func _apply_field(battle: BattleState) -> void:
	var a := army_by_id(battle.army_id)
	var other_id := str(battle.get_meta("other_army", ""))
	var b := army_by_id(other_id)
	if not a.is_empty():
		a["troops"] = battle.troops_of("atk")
	if not b.is_empty():
		b["troops"] = battle.troops_of("def")
	if battle.retreated:
		if not a.is_empty():
			_send_home(a)
		_report("路上撤回。")
		return
	if battle.troops_of("atk") <= 0:
		_remove_army(battle.army_id)
	if battle.troops_of("def") <= 0 and other_id != "":
		_remove_army(other_id)
	_report("路上交战结束。")


func _enter_city(army_id: String, site_id: String) -> void:
	var army := army_by_id(army_id)
	var row := site(site_id)
	if army.is_empty() or row.is_empty():
		return
	row["troops"] = int(row.get("troops", 0)) + int(army.get("troops", 0))
	if str(row.get("commander", "")) == "":
		row["commander"] = str(army.get("commander", "守将"))
	_remove_army(army_id)


func _occupy(army_id: String, site_id: String) -> void:
	var army := army_by_id(army_id)
	var row := site(site_id)
	if army.is_empty() or row.is_empty():
		return
	row["force"] = str(army.get("force", ""))
	row["troops"] = int(army.get("troops", 0))
	row["commander"] = str(army.get("commander", "守将"))
	row["gold"] = maxi(int(row.get("gold", 0)), 200)
	row["food"] = maxi(int(row.get("food", 0)), 300)
	_remove_army(army_id)
	_report("%s 被 %s 占领。" % [_site_name(site_id), data.force_name(row.get("force", ""))])


func _send_home(army: Dictionary) -> void:
	var origin := str(army.get("origin", ""))
	if force_of(origin) == str(army.get("force", "")):
		army["path"] = [origin]
		army["hop"] = 0
		army["waiting"] = false
		_enter_city(str(army.get("id", "")), origin)
	else:
		_remove_army(str(army.get("id", "")))


func _income() -> void:
	for site_id in sites:
		var row: Dictionary = sites[site_id]
		if str(row.get("force", "")) == "":
			continue
		row["gold"] = int(row.get("gold", 0)) + INCOME_GOLD
		row["food"] = int(row.get("food", 0)) + INCOME_FOOD


func _computer_orders() -> void:
	var forces: Array[String] = []
	for site_id in sites:
		var force := str(sites[site_id].get("force", ""))
		if force != "" and force != player_force and force not in forces:
			forces.append(force)
	for force in forces:
		for site_id in sites:
			var row: Dictionary = sites[site_id]
			if str(row.get("force", "")) != force:
				continue
			if int(row.get("gold", 0)) >= RECRUIT_GOLD and int(row.get("food", 0)) >= RECRUIT_FOOD and not bool(row.get("recruited", false)):
				row["gold"] = int(row["gold"]) - RECRUIT_GOLD
				row["food"] = int(row["food"]) - RECRUIT_FOOD
				row["troops"] = int(row["troops"]) + RECRUIT_GAIN
				row["recruited"] = true
			if bool(row.get("marched", false)):
				continue
			if int(row.get("troops", 0)) < 250 or str(row.get("commander", "")) == "":
				continue
			var dest := _nearest_enemy(site_id, force)
			if dest == "":
				continue
			var send := mini(int(row["troops"]) - 100, int(row["troops"]) / 2)
			if send < MARCH_MIN:
				continue
			var path := shortest_path(site_id, dest)
			if path.size() < 2:
				continue
			row["troops"] = int(row["troops"]) - send
			row["marched"] = true
			armies.append({
				"id": "a%d" % next_army,
				"force": force,
				"commander": str(row.get("commander", "守将")),
				"troops": send,
				"origin": site_id,
				"path": path,
				"hop": 0,
				"waiting": true,
			})
			next_army += 1
			if int(row["troops"]) <= 0:
				row["commander"] = ""


func _nearest_enemy(from_id: String, force: String) -> String:
	var best := ""
	var best_n := 999
	for site_id in sites:
		if str(sites[site_id].get("force", "")) == force:
			continue
		var path := shortest_path(from_id, site_id)
		if path.size() >= 2 and path.size() < best_n:
			best_n = path.size()
			best = site_id
	return best


func _check_result() -> void:
	if not started or result != "":
		return
	if owned_count(player_force) >= data.sites.size():
		result = "win"
		_report("你占有全部城关港，胜。")
	elif owned_count(player_force) <= 0:
		result = "lose"
		_report("你一座城都不剩，败。")


func _same_road(a: Dictionary, b: Dictionary) -> bool:
	var af := str(a.get("moved_from", ""))
	var at := str(a.get("moved_to", ""))
	var bf := str(b.get("moved_from", ""))
	var bt := str(b.get("moved_to", ""))
	if af == "" or bf == "":
		return false
	return (af == bf and at == bt) or (af == bt and at == bf)


func _same_site(a: Dictionary, b: Dictionary) -> bool:
	var ap: Array = a.get("path", [])
	var bp: Array = b.get("path", [])
	if ap.is_empty() or bp.is_empty():
		return false
	if int(a.get("hop", 0)) < ap.size() - 1 or int(b.get("hop", 0)) < bp.size() - 1:
		return false
	return str(ap[-1]) == str(bp[-1])


func _army_in_queue(army_id: String) -> bool:
	for item in battle_queue:
		if str(item.get("a", "")) == army_id or str(item.get("b", "")) == army_id:
			return true
	return false


func _remove_army(army_id: String) -> void:
	for i in armies.size():
		if str(armies[i].get("id", "")) == army_id:
			armies.remove_at(i)
			return


func _site_name(site_id: String) -> String:
	return str(data.sites_by_id.get(site_id, {}).get("name", site_id))


func _force_key(value: Variant) -> String:
	if value == null:
		return ""
	return str(value)


func _load_commanders() -> void:
	commanders.clear()
	var parsed: Variant = JSON.parse_string(FileAccess.get_file_as_string(COMMANDERS_PATH))
	if typeof(parsed) == TYPE_DICTIONARY:
		commanders = parsed


func _report(text: String) -> void:
	reports.append(text)
	if reports.size() > 12:
		reports.remove_at(0)
