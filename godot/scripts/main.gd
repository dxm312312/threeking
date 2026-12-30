extends Node2D

const MIN_ZOOM := 0.45
const MAX_ZOOM := 2.4

@onready var world_map: Node = $WorldMap
@onready var camera: Camera2D = $Camera2D
@onready var hud: CanvasLayer = $Hud

var dragging := false
var drag_moved := false
var last_mouse := Vector2.ZERO
var year_label: Label
var hint_label: Label
var info_label: Label
var font: Font


func _ready() -> void:
	font = world_map.font
	_build_hud()
	camera.make_current()
	camera.position = world_map.map_size() * 0.5
	camera.zoom = Vector2(1.05, 1.05)
	_refresh_info()


func _unhandled_input(event: InputEvent) -> void:
	if event is InputEventMouseButton:
		_on_mouse_button(event)
	elif event is InputEventMouseMotion:
		_on_mouse_motion(event)
	elif event is InputEventKey and event.pressed and not event.echo:
		if event.keycode == KEY_R:
			camera.position = world_map.map_size() * 0.5
			camera.zoom = Vector2(1.05, 1.05)
		elif event.keycode == KEY_ESCAPE:
			world_map.clear_selection()
			_refresh_info()


func pick_at_screen(screen: Vector2) -> Dictionary:
	var world := get_canvas_transform().affine_inverse() * screen
	return world_map.site_at_world(world)


func select_site_id(site_id: String) -> Dictionary:
	var site: Dictionary = world_map.data.sites_by_id.get(site_id, {})
	if site.is_empty():
		world_map.clear_selection()
	else:
		world_map.select_site(site)
		camera.position = world_map.site_world(site)
	_refresh_info()
	return site


func _on_mouse_button(event: InputEventMouseButton) -> void:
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
		world_map.clear_selection()
		_refresh_info()


func _on_mouse_motion(event: InputEventMouseMotion) -> void:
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
	if site.is_empty():
		world_map.clear_selection()
	else:
		world_map.select_site(site)
	_refresh_info()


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
	hint_label.text = "拖动平移，滚轮缩放，点城关港看名字。右键或 Esc 取消选中，R 复位。"
	info_label = _make_label(Vector2(24, 720), 20)
	info_label.text = "点一座城、关或港。"


func _make_label(pos: Vector2, size: int) -> Label:
	var label := Label.new()
	label.position = pos
	label.add_theme_font_override("font", font)
	label.add_theme_font_size_override("font_size", size)
	label.add_theme_color_override("font_color", Color(0.16, 0.12, 0.08))
	label.add_theme_color_override("font_outline_color", Color(0.93, 0.89, 0.78))
	label.add_theme_constant_override("outline_size", 6)
	hud.add_child(label)
	return label


func _refresh_info() -> void:
	var site: Dictionary = world_map.selected_site()
	if site.is_empty():
		info_label.text = "点一座城、关或港。"
	else:
		info_label.text = world_map.describe(site)
