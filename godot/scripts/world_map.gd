extends Node2D

const CELL_PX := 8
const MAP_PX := MapData.MASK_SIZE * CELL_PX
const PICK_RADIUS := 18.0

var data := MapData.new()
var sheet: Image
var map_texture: ImageTexture
var city_tex: ImageTexture
var pass_tex: ImageTexture
var port_tex: ImageTexture
var soldier_tex: Texture2D
var selected_id := ""
var hover_id := ""
var font: Font
var game: GameState


func _ready() -> void:
	texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST
	data.load_all()
	var tile_tex: Texture2D = load("res://assets/tiles/tiny_town.png")
	sheet = tile_tex.get_image()
	if sheet.is_compressed():
		sheet.decompress()
	city_tex = ImageTexture.create_from_image(PixelPaint.make_city_icon(sheet))
	pass_tex = ImageTexture.create_from_image(PixelPaint.make_pass_icon(sheet))
	port_tex = ImageTexture.create_from_image(PixelPaint.make_port_icon(sheet))
	soldier_tex = load("res://assets/units/soldier.png")
	if data.land.size() != MapData.MASK_SIZE or data.neighbor.size() != MapData.MASK_SIZE:
		push_error("地图轮廓没有读全")
		return
	map_texture = ImageTexture.create_from_image(_paint_map())
	font = _load_font()
	queue_redraw()


func map_size() -> Vector2:
	return Vector2(MAP_PX, MAP_PX)


func site_count() -> int:
	return data.sites.size()


func site_at_world(world: Vector2) -> Dictionary:
	var best: Dictionary = {}
	var best_d := PICK_RADIUS
	for site in data.sites:
		var pos := site_world(site)
		var dist := pos.distance_to(world)
		if dist <= best_d:
			best_d = dist
			best = site
	return best


func site_world(site: Dictionary) -> Vector2:
	return Vector2(float(site["x"]) * MAP_PX, float(site["y"]) * MAP_PX)


func select_site(site: Dictionary) -> void:
	selected_id = str(site.get("id", ""))
	queue_redraw()


func clear_selection() -> void:
	selected_id = ""
	queue_redraw()


func selected_site() -> Dictionary:
	if selected_id == "":
		return {}
	return data.sites_by_id.get(selected_id, {})


func describe(site: Dictionary) -> String:
	if site.is_empty():
		return ""
	if game != null and game.started:
		return game.describe_site(str(site.get("id", "")))
	var lines := PackedStringArray()
	lines.append(str(site.get("name", "")))
	lines.append("%s · %s" % [data.kind_name(str(site.get("kind", ""))), data.region_name(str(site.get("region", "")))])
	lines.append("所属  %s" % data.force_name(site.get("startForce", null)))
	var note := str(site.get("note", ""))
	if note != "":
		lines.append(note)
	return "\n".join(lines)


func _draw() -> void:
	if map_texture:
		draw_texture(map_texture, Vector2.ZERO)
	_draw_roads()
	for site in data.sites:
		_draw_site(site)
	_draw_armies()
	_draw_labels()


func _paint_map() -> Image:
	var image := Image.create(MAP_PX, MAP_PX, false, Image.FORMAT_RGBA8)
	for iy in MapData.MASK_SIZE:
		for ix in MapData.MASK_SIZE:
			var color := _cell_color(ix, iy)
			for py in CELL_PX:
				for px in CELL_PX:
					image.set_pixel(ix * CELL_PX + px, iy * CELL_PX + py, _dither(color, ix, iy, px, py))
	_stamp_trees(image)
	_paint_rivers(image)
	return image


func _cell_color(ix: int, iy: int) -> Color:
	var x := (float(ix) + 0.5) / float(MapData.MASK_SIZE)
	var y := (float(iy) + 0.5) / float(MapData.MASK_SIZE)
	if data.neighbor_at_cell(ix, iy):
		return Color(0.45, 0.46, 0.42)
	if not data.land_at_cell(ix, iy):
		return Color(0.18, 0.38, 0.58)
	if PixelPaint.in_lake(x, y) or PixelPaint.dist_to_chain(x, y, PixelPaint.YELLOW) < 0.012 or PixelPaint.dist_to_chain(x, y, PixelPaint.YANGTZE) < 0.014 or PixelPaint.dist_to_chain(x, y, PixelPaint.HAN) < 0.008:
		return Color(0.24, 0.46, 0.66)
	var peak := PixelPaint.peak_distance(x, y)
	if peak < 0.030:
		return Color(0.38, 0.36, 0.32)
	if peak < 0.052:
		return Color(0.52, 0.48, 0.34)
	if _forested(x, y):
		return Color(0.22, 0.42, 0.24)
	if _grassland(x, y):
		return Color(0.55, 0.62, 0.32)
	return Color(0.62, 0.58, 0.36)


func _dither(color: Color, ix: int, iy: int, px: int, py: int) -> Color:
	var n := ((ix * 13 + iy * 7 + px * 3 + py * 5) % 5) - 2
	var d := float(n) * 0.015
	return Color(clampf(color.r + d, 0, 1), clampf(color.g + d, 0, 1), clampf(color.b + d, 0, 1), 1)


func _forested(x: float, y: float) -> bool:
	var south := y > PixelPaint.chain_y(PixelPaint.YANGTZE, x) + 0.02 and _noise(x * 28.0, y * 28.0) > 0.42
	var shu := x < 0.38 and y > 0.52 and _noise(x * 22.0, y * 22.0) > 0.48
	return south or shu


func _grassland(x: float, y: float) -> bool:
	var west := x < 0.36 and y < 0.40
	var ordos := x >= 0.28 and x <= 0.50 and y < PixelPaint.chain_y(PixelPaint.YELLOW, x) - 0.012
	var frontier := y < 0.16 and x > 0.46
	if not west and not ordos and not frontier:
		return false
	return _noise(x * 10.0, y * 10.0) > 0.30


func _noise(x: float, y: float) -> float:
	return fposmod(sin(x * 12.9898 + y * 78.233) * 43758.5453, 1.0)


func _stamp_trees(image: Image) -> void:
	if sheet == null:
		return
	for iy in MapData.MASK_SIZE:
		for ix in MapData.MASK_SIZE:
			if not data.land_at_cell(ix, iy):
				continue
			var x := (float(ix) + 0.5) / float(MapData.MASK_SIZE)
			var y := (float(iy) + 0.5) / float(MapData.MASK_SIZE)
			if not _forested(x, y):
				continue
			if (ix + iy * 3) % 4 != 0:
				continue
			var tile := 16 if (ix + iy) % 2 == 0 else 28
			var dx := ix * CELL_PX - 4
			var dy := iy * CELL_PX - 8
			if dx < 0 or dy < 0 or dx + 16 > MAP_PX or dy + 16 > MAP_PX:
				continue
			image.blend_rect(sheet, PixelPaint.tile_rect(tile), Vector2i(dx, dy))


func _paint_rivers(image: Image) -> void:
	_stroke_chain(image, PixelPaint.YELLOW, Color(0.30, 0.52, 0.72), 5)
	_stroke_chain(image, PixelPaint.YANGTZE, Color(0.26, 0.48, 0.70), 6)
	_stroke_chain(image, PixelPaint.HAN, Color(0.28, 0.50, 0.70), 4)


func _stroke_chain(image: Image, chain: Array[Vector2], color: Color, width: int) -> void:
	for i in range(chain.size() - 1):
		var a := chain[i] * float(MAP_PX)
		var b := chain[i + 1] * float(MAP_PX)
		var steps := int(a.distance_to(b)) + 1
		for s in steps:
			var p := a.lerp(b, float(s) / float(steps))
			for oy in range(-width, width + 1):
				for ox in range(-width, width + 1):
					if ox * ox + oy * oy > width * width:
						continue
					var px := int(p.x) + ox
					var py := int(p.y) + oy
					if px < 0 or py < 0 or px >= MAP_PX or py >= MAP_PX:
						continue
					image.set_pixel(px, py, color)


func _draw_roads() -> void:
	var drawn := {}
	for site in data.sites:
		var from_id := str(site.get("id", ""))
		for link in site.get("links", []):
			var to_id := str(link)
			var key := from_id + ">" + to_id if from_id < to_id else to_id + ">" + from_id
			if drawn.has(key):
				continue
			drawn[key] = true
			var other: Dictionary = data.sites_by_id.get(to_id, {})
			if other.is_empty():
				continue
			draw_line(site_world(site), site_world(other), Color(0.42, 0.32, 0.20, 0.9), 2.0)


func _draw_site(site: Dictionary) -> void:
	var pos := site_world(site)
	var kind := str(site.get("kind", "CITY"))
	var tex := city_tex
	if kind == "PASS":
		tex = pass_tex
	elif kind == "PORT":
		tex = port_tex
	if tex == null:
		return
	var size := tex.get_size()
	var dest := Rect2(pos - size * 0.5, size)
	draw_texture_rect(tex, dest, false)
	var force_id = site.get("startForce", null)
	if game != null and game.started:
		force_id = game.force_of(str(site.get("id", "")))
	draw_rect(Rect2(pos + Vector2(size.x * 0.35, -size.y * 0.55), Vector2(6, 8)), _force_color(force_id))
	if str(site.get("id", "")) == selected_id:
		draw_rect(dest.grow(3), Color(0.95, 0.86, 0.35), false, 2.0)


func _draw_labels() -> void:
	if font == null:
		return
	var cam := get_viewport().get_camera_2d()
	var zoom := 1.0 if cam == null else cam.zoom.x
	for site in data.sites:
		var tier := int(site.get("tier", 2))
		if zoom < 0.85 and tier > 1:
			continue
		if zoom < 0.55 and tier > 1:
			continue
		var pos := site_world(site) + Vector2(10, 4)
		var name := str(site.get("name", ""))
		draw_string(font, pos + Vector2(1, 1), name, HORIZONTAL_ALIGNMENT_LEFT, -1, 14, Color(0.08, 0.07, 0.05, 0.85))
		draw_string(font, pos, name, HORIZONTAL_ALIGNMENT_LEFT, -1, 14, Color(0.96, 0.93, 0.82))


func _draw_armies() -> void:
	if game == null or not game.started or soldier_tex == null:
		return
	for army in game.armies:
		var pos := game.army_world(army, func(site_id: String) -> Vector2:
			var site: Dictionary = data.sites_by_id.get(site_id, {})
			return site_world(site) if not site.is_empty() else Vector2.ZERO
		)
		draw_texture(soldier_tex, pos - Vector2(8, 8))
		draw_rect(Rect2(pos + Vector2(6, -10), Vector2(6, 8)), _force_color(army.get("force", "")))


func _force_color(force_id: Variant) -> Color:
	match str(force_id):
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


func _load_font() -> Font:
	var file := FontFile.new()
	var err := file.load_dynamic_font("res://assets/fonts/LXGWWenKai-Subset.ttf")
	if err != OK:
		push_error("字体读不进来")
		return ThemeDB.fallback_font
	return file
