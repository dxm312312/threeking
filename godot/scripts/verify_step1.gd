extends SceneTree

## 后台核对第 1 步：地图能生成，60 处城关港都能按编号点中。不打开游戏窗口。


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
	if not world.has_method("site_count"):
		_fail("全国图脚本没有装上")
		return
	if world.site_count() != 60:
		_fail("城关港数量是 %d，应为 60" % world.site_count())
		return
	if world.map_texture == null or world.map_texture.get_width() != 1024:
		_fail("全国图像素底图没有生成")
		return
	var ids := ["xuchang", "ye", "hulao", "guandu", "chengdu", "wu"]
	for site_id in ids:
		var site: Dictionary = main.select_site_id(site_id)
		if site.is_empty():
			_fail("点不中 %s" % site_id)
			return
		if str(world.selected_site().get("id", "")) != site_id:
			_fail("选中的不是 %s" % site_id)
			return
		var text: String = world.describe(site)
		if str(site.get("name", "")) not in text:
			_fail("%s 的说明没有名字" % site_id)
			return
	var sea: Dictionary = world.site_at_world(Vector2(980, 80))
	if not sea.is_empty():
		_fail("海里不该点中城关")
		return
	_write("STEP1_OK sites=%d map=%d" % [world.site_count(), world.map_texture.get_width()])
	quit(0)


func _fail(message: String) -> void:
	push_error(message)
	_write("STEP1_FAIL %s" % message)
	quit(1)


func _write(text: String) -> void:
	print(text)
	var file := FileAccess.open("user://verify_step1.txt", FileAccess.WRITE)
	if file:
		file.store_string(text)

