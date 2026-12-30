class_name MapData
extends RefCounted

const LAND_PATH := "res://data/land_mask.txt"
const NEIGHBOR_PATH := "res://data/neighbor_mask.txt"
const SITES_PATH := "res://data/sites.json"
const MASK_SIZE := 128

const REGION_NAMES := {
	"sili": "司隶",
	"yu": "豫州",
	"yan": "兖州",
	"xu": "徐州",
	"qing": "青州",
	"liang": "凉州",
	"bing": "并州",
	"ji": "冀州",
	"you": "幽州",
	"yang": "扬州",
	"jing": "荆州",
	"yi": "益州",
	"jiao": "交州",
}

const FORCE_NAMES := {
	"cao": "曹操",
	"yuan": "袁绍",
	"liu": "刘备",
	"sun": "孙权",
	"biao": "刘表",
	"zhang": "刘璋",
	"ma": "马腾",
	"lu": "张鲁",
}

const KIND_NAMES := {
	"CITY": "城池",
	"PASS": "关隘",
	"PORT": "港口",
}

var land: PackedStringArray = PackedStringArray()
var neighbor: PackedStringArray = PackedStringArray()
var sites: Array[Dictionary] = []
var sites_by_id: Dictionary = {}


func load_all() -> void:
	land = _read_mask(LAND_PATH)
	neighbor = _read_mask(NEIGHBOR_PATH)
	_read_sites()


func land_at_cell(ix: int, iy: int) -> bool:
	if ix < 0 or iy < 0 or ix >= MASK_SIZE or iy >= MASK_SIZE:
		return false
	return land[iy][ix] == "#" and neighbor[iy][ix] != "#"


func neighbor_at_cell(ix: int, iy: int) -> bool:
	if ix < 0 or iy < 0 or ix >= MASK_SIZE or iy >= MASK_SIZE:
		return false
	return neighbor[iy][ix] == "#" and not land_at_cell(ix, iy)


func region_name(id: String) -> String:
	return str(REGION_NAMES.get(id, id))


func force_name(id: Variant) -> String:
	if id == null or str(id) == "":
		return "无主"
	return str(FORCE_NAMES.get(str(id), str(id)))


func kind_name(id: String) -> String:
	return str(KIND_NAMES.get(id, id))


func _read_mask(path: String) -> PackedStringArray:
	var text := FileAccess.get_file_as_string(path)
	var rows := PackedStringArray()
	for raw in text.replace("\r", "").split("\n", false):
		var line := str(raw)
		if line.length() == MASK_SIZE:
			rows.append(line)
	if rows.size() != MASK_SIZE:
		push_error("地图轮廓行数不对：%s" % path)
	return rows


func _read_sites() -> void:
	sites.clear()
	sites_by_id.clear()
	var parsed: Variant = JSON.parse_string(FileAccess.get_file_as_string(SITES_PATH))
	if typeof(parsed) != TYPE_DICTIONARY:
		push_error("城关表读不进来")
		return
	for item in parsed.get("sites", []):
		var site: Dictionary = item
		sites.append(site)
		sites_by_id[str(site.get("id", ""))] = site
