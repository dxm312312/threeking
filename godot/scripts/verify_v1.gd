extends SceneTree

## 后台核对第一版：选势力、征兵、出征、占城、电脑回合、存档、胜负。不打开游戏窗口。


func _initialize() -> void:
	call_deferred("_run")


func _run() -> void:
	var packed := load("res://scenes/main.tscn")
	if packed == null:
		_fail("主场景读不进来")
		return
	var main: Node = packed.instantiate()
	root.add_child(main)
	await process_frame
	await process_frame
	var world: Node = main.get_node("WorldMap")
	if not world.has_method("site_count") or world.site_count() != 60:
		_fail("城关港数量不对")
		return
	var game: GameState = main.game
	main.choose_force("cao")
	if str(game.player_force) != "cao":
		_fail("没有选中曹操")
		return
	if game.force_of("xuchang") != "cao":
		_fail("许昌开局不属于曹操")
		return
	if str(game.site("xuchang").get("commander", "")) != "曹操":
		_fail("许昌守将不是曹操")
		return
	var gold_before := int(game.site("xuchang").get("gold", 0))
	var troops_before := int(game.site("xuchang").get("troops", 0))
	var recruit_msg: String = game.recruit("xuchang")
	if int(game.site("xuchang").get("troops", 0)) != troops_before + 100:
		_fail("征兵没有加上 100 兵：%s" % recruit_msg)
		return
	if int(game.site("xuchang").get("gold", 0)) != gold_before - 200:
		_fail("征兵没有扣金钱")
		return
	main.select_site_id("xuchang")
	main.march_troops = 300
	var retreat_msg: String = game.march("xuchang", 200, "guandu")
	if game.armies.size() != 1:
		_fail("撤回核对前出征失败：%s" % retreat_msg)
		return
	game.end_turn()
	if game.pending == null:
		_fail("撤回核对时没有进入战场")
		return
	if not game.pending.retreat():
		_fail("攻方不能撤回")
		return
	game.finish_player_battle()
	if game.force_of("guandu") == "cao":
		_fail("撤回后官渡不该易主")
		return
	game.sites["xuchang"]["marched"] = false
	var march_msg: String = game.march("xuchang", 300, "guandu")
	if "出征" not in march_msg:
		_fail("出征没有派出部队：%s" % march_msg)
		return
	var cao_armies := 0
	for army in game.armies:
		if str(army.get("force", "")) == "cao":
			cao_armies += 1
	if cao_armies != 1:
		_fail("许昌出征后己方部队数是 %d" % cao_armies)
		return
	game.end_turn()
	if game.pending == null:
		_fail("抵达官渡后没有进入战场")
		return
	if str(game.pending.kind) != "siege":
		_fail("官渡战场不是攻城")
		return
	var guard := 0
	while game.pending != null and guard < 8:
		main.auto_finish_battle()
		game = main.game
		guard += 1
	if game.force_of("guandu") != "cao":
		_fail("打下官渡后城没有易主")
		return
	if game.xun < 2:
		_fail("打下官渡后没有进入下一旬")
		return
	var save_msg: String = game.save_to("user://pixel_slice_test.json")
	if save_msg != "已经存档。":
		_fail(save_msg)
		return
	var owned_after := int(game.owned_count("cao"))
	game.start("yuan")
	var load_msg: String = game.load_from("user://pixel_slice_test.json")
	if load_msg != "已经读档。":
		_fail(load_msg)
		return
	if game.player_force != "cao" or game.force_of("guandu") != "cao":
		_fail("读档没有回到打下官渡之后")
		return
	if game.owned_count("cao") != owned_after:
		_fail("读档后城数对不上")
		return
	var yuan_armies := 0
	for army in game.armies:
		if str(army.get("force", "")) != "cao":
			yuan_armies += 1
	game.end_turn()
	guard = 0
	while game.pending != null and guard < 8:
		main.auto_finish_battle()
		game = main.game
		guard += 1
	var later_armies := 0
	for army in game.armies:
		if str(army.get("force", "")) != "cao":
			later_armies += 1
	if later_armies < 1 and yuan_armies < 1:
		var marched := false
		for site_id in game.sites:
			if str(game.sites[site_id].get("force", "")) != "cao" and bool(game.sites[site_id].get("marched", false)):
				marched = true
		if not marched and later_armies < 1:
			_fail("电脑回合没有出征")
			return
	for site_id in game.sites:
		game.sites[site_id]["force"] = "cao"
	game._check_result()
	if game.result != "win":
		_fail("占完全部城关港没有判胜")
		return
	game.result = ""
	for site_id in game.sites:
		game.sites[site_id]["force"] = "yuan"
	game._check_result()
	if game.result != "lose":
		_fail("一座城不剩没有判败")
		return
	_write("V1_OK sites=60 xun=%d owned=%d" % [game.xun, owned_after])
	quit(0)


func _fail(message: String) -> void:
	push_error(message)
	_write("V1_FAIL %s" % message)
	quit(1)


func _write(text: String) -> void:
	print(text)
	var file := FileAccess.open("user://verify_v1.txt", FileAccess.WRITE)
	if file:
		file.store_string(text)

