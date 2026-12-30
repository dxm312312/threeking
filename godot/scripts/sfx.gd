class_name Sfx
extends Node

var enabled := true
var players: Dictionary = {}


func _ready() -> void:
	for key in ["click", "march", "strike", "capture", "turn"]:
		var player := AudioStreamPlayer.new()
		var path := "res://assets/sfx/%s.ogg" % key
		if ResourceLoader.exists(path):
			player.stream = load(path)
		add_child(player)
		players[key] = player


func play(key: String) -> void:
	if not enabled:
		return
	var player: AudioStreamPlayer = players.get(key)
	if player == null or player.stream == null:
		return
	player.play()
