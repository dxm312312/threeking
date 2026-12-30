extends Node2D

const MIN_ZOOM := 0.45
const MAX_ZOOM := 2.4

@onready var world_map: Node = $WorldMap
@onready var battle_map: Node = $BattleMap
@onready var camera: Camera2D = $Camera2D
@onready var hud: CanvasLayer = $Hud
@onready var sfx: Node = $Sfx

var game := GameState.new()
var dragging := false
var drag_moved := false
var last_mouse := Vector2.ZERO
var year_label: Label
var hint_label: Label
var info_label: Label
var report_label: Label
var font: Font
var pick_force_box: Control
var help_box: Control
var city_box: Control
var battle_box: Control
var result_box: Control
var troop_label: Label
var march_troops := 300
var targeting_march := false
var help_closed := false
var status := ""
var saved_camera := Vector2.ZERO
var saved_zoom := 1.05
var battle_camera_on := false


func _ready() -> void:
	font = world_map.font
	game.setup(world_map.data)
	world_map.game = game
	_build_hud()
	camera.make_current()
	camera.position = world_map.map_size() * 0.5
	camera.zoom = Vector2(1.05, 1.05)
	_refresh()


func _unhandled_input(event: InputEvent) -> void:
	if event is InputEventMouseButton:
		_on_mouse_button(event)
	elif event is InputEventMouseMotion:
		_on_mouse_motion(event)
	elif event is InputEventKey and event.pressed and not event.echo:
		if event.keycode == KEY_R and not _in_battle():
			camera.position = world_map.map_size() * 0.5
			camera.zoom = Vector2(1.05, 1.05)
		elif event.keycode == KEY_ESCAPE:
			targeting_march = false
			world_map.clear_selection()
			_refresh()


func pick_at_screen(screen: Vector2) -> Dictionary:
	var world := get_canvas_transform().affine_inverse() * screen
	return world_map.site_at_world(world)


func select_site_id(site_id: String) -> Dictionary:
	var site: Dictionary = world_map.data.sites_by_id.get(site_id, {})
	if site.is_empty():
		world_map.clear_selection()
	else:
		world_map.select_site(site)
		if not _in_battle():
			camera.position = world_map.site_world(site)
	_refresh()
	return site


func choose_force(force_id: String) -> void:
	game.start(force_id)
	targeting_march = false
	help_closed = false
	var capital := str(GameState.CAPITAL.get(force_id, "xuchang"))
	select_site_id(capital)
	sfx.play("click")
	_refresh()


func recruit_here() -> String:
	var site: Dictionary = world_map.selected_site()
	var msg := game.recruit(str(site.get("id", "")))
	status = msg
	sfx.play("click")
	_refresh()
	return msg


func begin_march() -> void:
	targeting_march = true
	status = "点一座沿路能走到的城关港。"
	sfx.play("click")
	_refresh()


func march_to(dest_id: String) -> String:
	var site: Dictionary = world_map.selected_site()
	var msg := game.march(str(site.get("id", "")), march_troops, dest_id)
	status = msg
	targeting_march = false
	sfx.play("march")
	_refresh()
	return msg


func end_turn() -> void:
	if _in_battle() or not game.started or game.result != "":
		return
	sfx.play("turn")
	game.end_turn()
	_after_rules()


func save_game() -> String:
	var msg := game.save_to()
	status = msg
	sfx.play("click")
	_refresh()
	return msg


func load_game() -> String:
	var msg := game.load_from()
	status = msg
	sfx.play("click")
	if game.started:
		var capital := str(GameState.CAPITAL.get(game.player_force, "xuchang"))
		select_site_id(capital)
	_after_rules()
	return msg


func restart_game() -> void:
	game = GameState.new()
	game.setup(world_map.data)
	world_map.game = game
	battle_map.close_battle()
	world_map.visible = true
	targeting_march = false
	help_closed = false
	status = ""
	_refresh()


func auto_finish_battle() -> void:
	if game.pending == null:
		return
	game.pending.auto_play()
	game.finish_player_battle()
	_after_rules()


func _on_mouse_button(event: InputEventMouseButton) -> void:
	if _in_battle():
		if event.button_index == MOUSE_BUTTON_LEFT and event.pressed:
			var world := get_canvas_transform().affine_inverse() * event.position
			var action: String = battle_map.click_screen(world)
			if action == "strike":
				sfx.play("strike")
			elif action == "march":
				sfx.play("march")
			elif action == "select":
				sfx.play("click")
			if game.pending != null and game.pending.over:
				_close_battle()
			else:
				_refresh()
		return
	if event.button_index == MOUSE_BUTTON_WHEEL_UP and event.pressed:
		_zoom_at(event.position, 1.12)
	elif event.button_index == MOUSE_BUTTON_WHEEL_DOWN and event.pressed:
		_zoom_at(event.position, 1.0 / 1.12)
	elif event.button_index == MOUSE_BUTTON_LEFT:
		if event.pressed:
			dragging = true
			drag_moved = false
			last_mouse = event.position
		else:
			dragging = false
			if not drag_moved:
				_click(event.position)
	elif event.button_index == MOUSE_BUTTON_RIGHT and event.pressed:
		targeting_march = false
		world_map.clear_selection()
		_refresh()


func _on_mouse_motion(event: InputEventMouseMotion) -> void:
	if _in_battle():
		return
	if dragging:
		var delta := event.position - last_mouse
		if delta.length() > 3.0:
			drag_moved = true
		camera.position -= delta / camera.zoom.x
		last_mouse = event.position
		_clamp_camera()
	else:
		var site := pick_at_screen(event.position)
		world_map.hover_id = str(site.get("id", ""))


func _click(screen: Vector2) -> void:
	var site := pick_at_screen(screen)
	if targeting_march and not site.is_empty():
		march_to(str(site.get("id", "")))
		world_map.select_site(site)
		return
	if site.is_empty():
		world_map.clear_selection()
	else:
		world_map.select_site(site)
		var row: Dictionary = game.site(str(site.get("id", "")))
		if game.started and str(row.get("force", "")) == game.player_force:
			march_troops = mini(maxi(GameState.MARCH_MIN, int(row.get("troops", 0)) / 2), int(row.get("troops", 0)))
	_refresh()


func _zoom_at(screen: Vector2, factor: float) -> void:
	var before := get_canvas_transform().affine_inverse() * screen
	var next := clampf(camera.zoom.x * factor, MIN_ZOOM, MAX_ZOOM)
	camera.zoom = Vector2(next, next)
	var after := get_canvas_transform().affine_inverse() * screen
	camera.position += before - after
	_clamp_camera()
	world_map.queue_redraw()


func _clamp_camera() -> void:
	var size: Vector2 = world_map.map_size()
	camera.position.x = clampf(camera.position.x, 0.0, size.x)
	camera.position.y = clampf(camera.position.y, 0.0, size.y)


func _build_hud() -> void:
	year_label = _make_label(Vector2(24, 18), 28)
	year_label.text = "建安五年\n官渡"
	hint_label = _make_label(Vector2(24, 860), 18)
	info_label = _make_label(Vector2(24, 700), 20)
	report_label = _make_label(Vector2(24, 560), 16)
	pick_force_box = _make_panel(Vector2(520, 280), Vector2(560, 240))
	_add_label(pick_force_box, Vector2(24, 20), 26, "选一方势力")
	_add_button(pick_force_box, Vector2(40, 90), Vector2(200, 56), "曹操", func() -> void: choose_force("cao"))
	_add_button(pick_force_box, Vector2(300, 90), Vector2(200, 56), "袁绍", func() -> void: choose_force("yuan"))
	help_box = _make_panel(Vector2(360, 160), Vector2(880, 520))
	_add_label(help_box, Vector2(28, 20), 24, "操作说明")
	_add_label(help_box, Vector2(28, 70), 18, "拖动平移，滚轮缩放。先选曹操或袁绍。\n点自己的城，征兵或出征。出征后结束回合，部队沿路走。\n抵达敌城或路上相遇，进入战场。战场上点步兵，再点格子移动，点敌军攻击。\n守军打光并走进城中心，城易主。撤回后城归属不变。\n占全部城关港算胜，一座不剩算败。")
	_add_button(help_box, Vector2(340, 430), Vector2(200, 52), "关闭", func() -> void:
		help_closed = true
		sfx.play("click")
		_refresh()
	)
	city_box = _make_panel(Vector2(1180, 80), Vector2(390, 520))
	_add_label(city_box, Vector2(20, 16), 22, "城池")
	troop_label = _add_label(city_box, Vector2(20, 250), 18, "出兵 300")
	_add_button(city_box, Vector2(20, 290), Vector2(80, 44), "少", func() -> void:
		march_troops = maxi(GameState.MARCH_MIN, march_troops - 100)
		_refresh()
	)
	_add_button(city_box, Vector2(110, 290), Vector2(80, 44), "多", func() -> void:
		var site: Dictionary = world_map.selected_site()
		var have := int(game.site(str(site.get("id", ""))).get("troops", 0))
		march_troops = mini(have, march_troops + 100)
		_refresh()
	)
	_add_button(city_box, Vector2(20, 350), Vector2(160, 48), "征兵", func() -> void: recruit_here())
	_add_button(city_box, Vector2(200, 350), Vector2(160, 48), "出征", func() -> void: begin_march())
	_add_button(city_box, Vector2(20, 410), Vector2(160, 48), "存档", func() -> void: save_game())
	_add_button(city_box, Vector2(200, 410), Vector2(160, 48), "读档", func() -> void: load_game())
	_add_button(hud, Vector2(1380, 18), Vector2(180, 48), "结束回合", func() -> void: end_turn())
	battle_box = _make_panel(Vector2(1180, 80), Vector2(390, 360))
	_add_label(battle_box, Vector2(20, 16), 22, "战场")
	_add_button(battle_box, Vector2(20, 220), Vector2(160, 48), "结束行动", func() -> void:
		if game.pending != null:
			game.pending.end_action()
			sfx.play("click")
			if game.pending.over:
				_close_battle()
			else:
				battle_map.queue_redraw()
				_refresh()
	)
	_add_button(battle_box, Vector2(200, 220), Vector2(160, 48), "撤回", func() -> void:
		if game.pending != null and game.pending.retreat():
			sfx.play("click")
			_close_battle()
	)
	result_box = _make_panel(Vector2(520, 280), Vector2(560, 260))
	_add_label(result_box, Vector2(24, 24), 26, "本局结束")
	_add_button(result_box, Vector2(40, 140), Vector2(200, 56), "再开一局", func() -> void: restart_game())
	_add_button(result_box, Vector2(300, 140), Vector2(200, 56), "读档", func() -> void: load_game())


func _make_label(pos: Vector2, size: int) -> Label:
	return _add_label(hud, pos, size, "")


func _add_label(parent: Node, pos: Vector2, size: int, text: String) -> Label:
	var label := Label.new()
	label.position = pos
	label.text = text
	label.add_theme_font_override("font", font)
	label.add_theme_font_size_override("font_size", size)
	label.add_theme_color_override("font_color", Color(0.16, 0.12, 0.08))
	label.add_theme_color_override("font_outline_color", Color(0.93, 0.89, 0.78))
	label.add_theme_constant_override("outline_size", 6)
	parent.add_child(label)
	return label


func _make_panel(pos: Vector2, size: Vector2) -> Control:
	var panel := Panel.new()
	panel.position = pos
	panel.size = size
	var style := StyleBoxTexture.new()
	style.texture = load("res://assets/ui/panel.png")
	style.texture_margin_left = 8
	style.texture_margin_top = 8
	style.texture_margin_right = 8
	style.texture_margin_bottom = 8
	panel.add_theme_stylebox_override("panel", style)
	hud.add_child(panel)
	return panel


func _add_button(parent: Node, pos: Vector2, size: Vector2, text: String, cb: Callable) -> Button:
	var button := Button.new()
	button.position = pos
	button.size = size
	button.text = text
	button.add_theme_font_override("font", font)
	button.add_theme_font_size_override("font_size", 20)
	var normal := StyleBoxTexture.new()
	normal.texture = load("res://assets/ui/button.png")
	normal.texture_margin_left = 8
	normal.texture_margin_top = 8
	normal.texture_margin_right = 8
	normal.texture_margin_bottom = 8
	var pressed := StyleBoxTexture.new()
	pressed.texture = load("res://assets/ui/button_pressed.png")
	pressed.texture_margin_left = 8
	pressed.texture_margin_top = 8
	pressed.texture_margin_right = 8
	pressed.texture_margin_bottom = 8
	button.add_theme_stylebox_override("normal", normal)
	button.add_theme_stylebox_override("hover", normal)
	button.add_theme_stylebox_override("pressed", pressed)
	button.pressed.connect(cb)
	parent.add_child(button)
	return button


func _refresh() -> void:
	world_map.queue_redraw()
	var in_battle := _in_battle()
	world_map.visible = not in_battle
	pick_force_box.visible = not game.started
	help_box.visible = game.started and not help_closed and game.result == "" and not in_battle
	result_box.visible = game.result != ""
	city_box.visible = false
	battle_box.visible = in_battle
	if game.started:
		year_label.text = "建安五年\n第 %d 旬  %s" % [game.xun, world_map.data.force_name(game.player_force)]
	else:
		year_label.text = "建安五年\n官渡"
	if in_battle:
		hint_label.text = "点己方步兵，再点格子移动，点贴身敌军攻击。撤回后城归属不变。"
		info_label.text = game.pending.log if game.pending != null else ""
		battle_map.open_battle(game.pending, font)
		_focus_battle()
	else:
		_restore_camera()
		hint_label.text = "拖动平移，滚轮缩放，点城关港。右键或 Esc 取消选中，R 复位。"
		var site: Dictionary = world_map.selected_site()
		if site.is_empty():
			info_label.text = "点一座城、关或港。"
		else:
			info_label.text = world_map.describe(site)
		var row: Dictionary = game.site(str(site.get("id", "")))
		if game.started and not site.is_empty() and str(row.get("force", "")) == game.player_force and game.result == "":
			city_box.visible = help_closed
			troop_label.text = "出兵 %d    守将 %s" % [march_troops, str(row.get("commander", "无"))]
	if status != "":
		info_label.text = status + "\n" + info_label.text
	var lines := PackedStringArray()
	var start := maxi(0, game.reports.size() - 6)
	for i in range(start, game.reports.size()):
		lines.append(game.reports[i])
	report_label.text = "\n".join(lines)
	if game.result == "win":
		info_label.text = "你占有全部城关港，胜。"
	elif game.result == "lose":
		info_label.text = "你一座城都不剩，败。"


func _after_rules() -> void:
	if game.pending != null:
		sfx.play("march")
		_refresh()
		return
	_refresh()
	if game.result != "":
		sfx.play("capture")


func _close_battle() -> void:
	var captured := game.pending != null and game.pending.captured
	game.finish_player_battle()
	battle_map.close_battle()
	if captured:
		sfx.play("capture")
	_after_rules()


func _in_battle() -> bool:
	return game.pending != null and not game.pending.over


func _focus_battle() -> void:
	if battle_camera_on:
		return
	saved_camera = camera.position
	saved_zoom = camera.zoom.x
	camera.position = Vector2(800, 396)
	camera.zoom = Vector2(1.7, 1.7)
	battle_camera_on = true


func _restore_camera() -> void:
	if not battle_camera_on:
		return
	camera.position = saved_camera
	camera.zoom = Vector2(saved_zoom, saved_zoom)
	battle_camera_on = false
