extends Node2D

const CELL := 32
const ORIGIN := Vector2(624, 220)

var battle: BattleState
var selected := ""
var floor_tex: Texture2D
var wall_tex: Texture2D
var soldier_tex: Texture2D
var font: Font


func _ready() -> void:
	texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST
	floor_tex = load("res://assets/battle/floor.png")
	wall_tex = load("res://assets/battle/wall.png")
	soldier_tex = load("res://assets/units/soldier.png")
	visible = false


func open_battle(next: BattleState, next_font: Font) -> void:
	battle = next
	font = next_font
	selected = ""
	visible = true
	queue_redraw()


func close_battle() -> void:
	battle = null
	selected = ""
	visible = false


func cell_at(screen: Vector2) -> Vector2i:
	var local := screen - ORIGIN
	var cell := Vector2i(int(floor(local.x / CELL)), int(floor(local.y / CELL)))
	if cell.x < 0 or cell.y < 0 or cell.x >= BattleState.SIZE or cell.y >= BattleState.SIZE:
		return Vector2i(-1, -1)
	return cell


func click_screen(screen: Vector2) -> String:
	if battle == null or battle.over:
		return ""
	var cell := cell_at(screen)
	if cell.x < 0:
		return ""
	var hit := battle.unit_at(cell)
	if selected == "":
		if not hit.is_empty() and str(hit.get("id", "")) == battle.player_side():
			selected = str(hit.get("id", ""))
			queue_redraw()
			return "select"
		return ""
	if not hit.is_empty() and str(hit.get("id", "")) != selected:
		if battle.try_attack(selected, str(hit.get("id", ""))):
			selected = ""
			queue_redraw()
			return "strike"
		return ""
	if battle.try_move(selected, cell):
		queue_redraw()
		return "march"
	if not hit.is_empty() and str(hit.get("id", "")) == battle.player_side():
		selected = str(hit.get("id", ""))
		queue_redraw()
		return "select"
	return ""


func _draw() -> void:
	if battle == null:
		return
	for y in BattleState.SIZE:
		for x in BattleState.SIZE:
			var cell := Vector2i(x, y)
			var dest := Rect2(ORIGIN + Vector2(x * CELL, y * CELL), Vector2(CELL, CELL))
			var tex := floor_tex
			if battle.is_city_cell(cell) and wall_tex:
				tex = wall_tex
			if tex:
				draw_texture_rect(tex, dest, false)
			draw_rect(dest, Color(0.12, 0.10, 0.08, 0.35), false, 1.0)
			if battle.kind == "siege" and cell == BattleState.CENTER:
				draw_rect(dest.grow(-6), Color(0.95, 0.82, 0.28, 0.9), false, 2.0)
	if selected != "":
		for cell in battle.reachable(selected):
			var dest := Rect2(ORIGIN + Vector2(cell.x * CELL, cell.y * CELL), Vector2(CELL, CELL))
			draw_rect(dest, Color(0.95, 0.86, 0.35, 0.35), true)
	for unit in battle.units:
		var pos := ORIGIN + Vector2(int(unit["x"]) * CELL + 8, int(unit["y"]) * CELL + 8)
		if soldier_tex:
			draw_texture(soldier_tex, pos)
		draw_rect(Rect2(pos + Vector2(10, -2), Vector2(6, 8)), _force_color(str(unit.get("force", ""))))
		if font:
			draw_string(font, pos + Vector2(-4, 28), str(int(unit.get("troops", 0))), HORIZONTAL_ALIGNMENT_LEFT, -1, 12, Color(0.96, 0.93, 0.82))
		if str(unit.get("id", "")) == selected:
			draw_rect(Rect2(pos - Vector2(2, 2), Vector2(20, 20)), Color(0.95, 0.86, 0.35), false, 2.0)


func _force_color(force_id: String) -> Color:
	match force_id:
		"cao":
			return Color(0.55, 0.16, 0.14)
		"yuan":
			return Color(0.20, 0.32, 0.62)
		"liu":
			return Color(0.22, 0.48, 0.24)
		"sun":
			return Color(0.62, 0.38, 0.16)
		"biao":
			return Color(0.42, 0.24, 0.52)
		"zhang":
			return Color(0.42, 0.30, 0.18)
		"ma":
			return Color(0.62, 0.18, 0.28)
		"lu":
			return Color(0.16, 0.36, 0.28)
		_:
			return Color(0.55, 0.55, 0.52)
