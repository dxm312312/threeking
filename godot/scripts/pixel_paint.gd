class_name PixelPaint
extends RefCounted

const TILE := 16
const SHEET_COLUMNS := 12
const YELLOW: Array[Vector2] = [
	Vector2(0.24, 0.34), Vector2(0.27, 0.28), Vector2(0.30, 0.22), Vector2(0.34, 0.195),
	Vector2(0.40, 0.195), Vector2(0.45, 0.195), Vector2(0.48, 0.22), Vector2(0.47, 0.28),
	Vector2(0.46, 0.34), Vector2(0.492, 0.362), Vector2(0.542, 0.352), Vector2(0.578, 0.322),
	Vector2(0.62, 0.28), Vector2(0.66, 0.24),
]
const YANGTZE: Array[Vector2] = [
	Vector2(0.26, 0.64), Vector2(0.352, 0.612), Vector2(0.418, 0.598), Vector2(0.462, 0.588),
	Vector2(0.50, 0.575), Vector2(0.538, 0.572), Vector2(0.562, 0.562), Vector2(0.578, 0.582),
	Vector2(0.618, 0.588), Vector2(0.65, 0.57), Vector2(0.688, 0.542), Vector2(0.732, 0.512),
	Vector2(0.74, 0.518),
]
const HAN: Array[Vector2] = [
	Vector2(0.382, 0.490), Vector2(0.44, 0.52), Vector2(0.50, 0.53), Vector2(0.562, 0.562),
]
const PEAKS: Array[Vector3] = [
	Vector3(0.16, 0.22, 0.9), Vector3(0.22, 0.20, 0.8), Vector3(0.30, 0.16, 0.85),
	Vector3(0.38, 0.14, 0.8), Vector3(0.46, 0.13, 0.8), Vector3(0.34, 0.12, 0.8),
	Vector3(0.42, 0.11, 0.75), Vector3(0.26, 0.32, 0.9), Vector3(0.32, 0.30, 0.85),
	Vector3(0.34, 0.44, 1.0), Vector3(0.38, 0.44, 0.85), Vector3(0.44, 0.45, 0.8),
	Vector3(0.50, 0.44, 0.85), Vector3(0.52, 0.20, 0.9), Vector3(0.53, 0.26, 0.85),
	Vector3(0.52, 0.32, 0.8), Vector3(0.36, 0.52, 0.9), Vector3(0.42, 0.54, 0.9),
	Vector3(0.44, 0.60, 0.75), Vector3(0.48, 0.62, 0.75), Vector3(0.22, 0.62, 1.0),
	Vector3(0.20, 0.72, 1.05), Vector3(0.24, 0.80, 0.9), Vector3(0.46, 0.78, 0.8),
	Vector3(0.56, 0.80, 0.85), Vector3(0.66, 0.56, 0.7),
]


static func tile_rect(index: int) -> Rect2i:
	var x := (index % SHEET_COLUMNS) * TILE
	var y := int(index / SHEET_COLUMNS) * TILE
	return Rect2i(x, y, TILE, TILE)


static func blit_tile(dest: Image, sheet: Image, index: int, dx: int, dy: int) -> void:
	dest.blit_rect(sheet, tile_rect(index), Vector2i(dx, dy))


static func make_city_icon(sheet: Image) -> Image:
	var image := Image.create(48, 32, false, Image.FORMAT_RGBA8)
	image.fill(Color(0, 0, 0, 0))
	blit_tile(image, sheet, 52, 0, 0)
	blit_tile(image, sheet, 53, 16, 0)
	blit_tile(image, sheet, 54, 32, 0)
	blit_tile(image, sheet, 64, 0, 16)
	blit_tile(image, sheet, 65, 16, 16)
	blit_tile(image, sheet, 66, 32, 16)
	return image


static func make_pass_icon(sheet: Image) -> Image:
	var image := Image.create(48, 32, false, Image.FORMAT_RGBA8)
	image.fill(Color(0, 0, 0, 0))
	blit_tile(image, sheet, 96, 0, 0)
	blit_tile(image, sheet, 97, 16, 0)
	blit_tile(image, sheet, 98, 32, 0)
	blit_tile(image, sheet, 108, 0, 16)
	blit_tile(image, sheet, 109, 16, 16)
	blit_tile(image, sheet, 110, 32, 16)
	return image


static func make_port_icon(sheet: Image) -> Image:
	var image := Image.create(32, 32, false, Image.FORMAT_RGBA8)
	image.fill(Color(0, 0, 0, 0))
	for y in 32:
		for x in 32:
			var edge := x < 2 or y < 2 or x > 29 or y > 29
			var wave := ((x + y) % 4) == 0
			if edge or wave:
				image.set_pixel(x, y, Color(0.22, 0.42, 0.62, 1))
			else:
				image.set_pixel(x, y, Color(0.30, 0.52, 0.72, 1))
	blit_tile(image, sheet, 104, 8, 8)
	return image


static func dist_to_chain(x: float, y: float, chain: Array[Vector2]) -> float:
	var best := 9.0
	for i in range(chain.size() - 1):
		best = minf(best, dist_to_seg(x, y, chain[i], chain[i + 1]))
	return best


static func dist_to_seg(x: float, y: float, a: Vector2, b: Vector2) -> float:
	var dx := b.x - a.x
	var dy := b.y - a.y
	var len2 := dx * dx + dy * dy
	if len2 <= 0.00000001:
		return Vector2(x, y).distance_to(a)
	var t := clampf(((x - a.x) * dx + (y - a.y) * dy) / len2, 0.0, 1.0)
	return Vector2(x, y).distance_to(Vector2(a.x + dx * t, a.y + dy * t))


static func peak_distance(x: float, y: float) -> float:
	var best := 9.0
	for peak in PEAKS:
		best = minf(best, Vector2(x, y).distance_to(Vector2(peak.x, peak.y)) / peak.z)
	return best


static func chain_y(chain: Array[Vector2], x: float) -> float:
	for i in range(chain.size() - 1):
		var a := chain[i]
		var b := chain[i + 1]
		var left := minf(a.x, b.x)
		var right := maxf(a.x, b.x)
		if x < left or x > right:
			continue
		var span := b.x - a.x
		if absf(span) < 0.0001:
			return a.y
		var t := (x - a.x) / span
		return a.y + (b.y - a.y) * t
	return chain[0].y if x < chain[0].x else chain[chain.size() - 1].y


static func in_lake(x: float, y: float) -> bool:
	var lakes := [
		[0.52, 0.63, 0.028, 0.018],
		[0.64, 0.60, 0.022, 0.016],
	]
	for lake in lakes:
		var nx: float = (x - float(lake[0])) / float(lake[2])
		var ny: float = (y - float(lake[1])) / float(lake[3])
		if nx * nx + ny * ny <= 1.0:
			return true
	return false
