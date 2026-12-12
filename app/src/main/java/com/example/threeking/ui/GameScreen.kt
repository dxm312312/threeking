package com.example.threeking.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.threeking.domain.Command
import com.example.threeking.domain.Content
import com.example.threeking.domain.Field
import com.example.threeking.domain.FieldArmy
import com.example.threeking.domain.GameState
import com.example.threeking.domain.MapBoard
import com.example.threeking.domain.Phase
import com.example.threeking.domain.Plan
import com.example.threeking.domain.armyMoveRange
import com.example.threeking.domain.blockedFor
import com.example.threeking.domain.cell
import com.example.threeking.domain.cityState
import com.example.threeking.domain.cname
import com.example.threeking.domain.dateLabel
import com.example.threeking.domain.humanRelation
import com.example.threeking.domain.isAllied
import com.example.threeking.domain.isDeployed
import com.example.threeking.domain.officerState
import com.example.threeking.domain.relKey
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.threeking.domain.CityKind
@Composable
fun GameScreen(
    state: GameState,
    onCommand: (Command) -> Unit,
    onSave: (Int) -> Unit,
    onExit: () -> Unit,
) {
    val rulerId = state.rulers[state.humanId]
    val home = state.officers.find { it.id == rulerId }?.cityId
    var selectedId by remember(state.humanId) { mutableStateOf(home) }
    var showDiplomacy by remember { mutableStateOf(false) }
    var showSow by remember { mutableStateOf(false) }
    var showSave by remember { mutableStateOf(false) }
    var showEnd by remember { mutableStateOf(false) }
    var showExit by remember { mutableStateOf(false) }
    var detailId by remember { mutableStateOf<String?>(null) }
    val playing = state.phase == Phase.PLAY
    val mine = state.cities.filter { it.forceId == state.humanId }
    val rival = Content.force(state.humanId).rivalId?.let { Content.force(it).name }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(dateLabel(state.year, state.season), style = MaterialTheme.typography.titleMedium, color = Color(0xFFC6A15B))
                Text(
                    "${Content.force(state.humanId).name}军  城关${mine.size}/${state.cities.size}  行动 ${state.actionsLeft}/3" +
                        (rival?.let { "  宿敌$it" } ?: ""),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    "金 ${mine.sumOf { it.gold }}   粮 ${mine.sumOf { it.food }}   兵 ${mine.sumOf { it.troops }}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (state.flash.isNotBlank()) {
                    Text(
                        state.flash,
                        color = if (state.rejected) MaterialTheme.colorScheme.secondary else Color(0xFFE4D3B0),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            WorldMap(state, selectedId, onCommand) { selectedId = it }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ActButton("外交", playing) { showDiplomacy = true }
                ActButton("计略", playing) { showSow = true }
                ActButton("存档") { showSave = true }
                ActButton("结束本季", playing, emphasize = true) { showEnd = true }
                ActButton("主菜单") { showExit = true }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                if (state.phase == Phase.FIELD) FieldBar(state, onCommand)
                val current = selectedId
                if (current == null) {
                    Text("点选地图上的城池。己方城可内政，相邻敌城可出征。出征后在这张图上走位。")
                } else {
                    CityPanel(state, current, playing, onCommand, onDetail = { detailId = it })
                }
            }
        }
    }

    if (showDiplomacy) DiplomacyDialog(state, playing, onCommand) { showDiplomacy = false }
    if (showSow) SowDialog(state, playing, onCommand) { showSow = false }
    if (showSave) SlotDialog("存入哪一档？", onPick = { onSave(it); showSave = false }, onDismiss = { showSave = false })
    if (showEnd) {
        ConfirmDialog("结束本季？", "未使用的行动点不会保留。各方诸侯也会行动。", "结束") {
            showEnd = false
            if (it) onCommand(Command.EndSeason)
        }
    }
    if (showExit) {
        ConfirmDialog("返回主菜单？", "没有存档的进度会丢掉。", "离开") {
            showExit = false
            if (it) onExit()
        }
    }
    detailId?.let { id -> OfficerDialog(state, id) { detailId = null } }
    Overlay(state, onCommand, onExit)
}

@Composable
private fun Overlay(state: GameState, onCommand: (Command) -> Unit, onExit: () -> Unit) {
    val battle = state.battle
    if (state.phase == Phase.BATTLE && battle != null) {
        MessageDialog(battle.title, battle.lines.joinToString("\n"), "继续") { onCommand(Command.Ack) }
    }
    val event = state.pending.firstOrNull()
    if (state.phase == Phase.EVENT && event != null) {
        MessageDialog(event.title, event.body, "继续") { onCommand(Command.Ack) }
    }
    if (state.phase == Phase.REPORT) {
        val body = if (state.seasonLog.isEmpty()) "本季无大事。" else state.seasonLog.joinToString("\n")
        MessageDialog("季报", body, "进入下一季") { onCommand(Command.Ack) }
    }
    val ending = state.queuedEnding
    if (state.phase == Phase.END && ending != null) {
        MessageDialog(ending.title, ending.body, "返回主菜单", onExit)
    }
}

@Composable
private fun WorldMap(
    state: GameState,
    selectedId: String?,
    onCommand: (Command) -> Unit,
    onSelect: (String) -> Unit,
) {
    val labelPx = with(LocalDensity.current) { 11.sp.toPx() }
    val hit = with(LocalDensity.current) { 28.dp.toPx() }
    val humanArmy = if (state.phase == Phase.FIELD) state.armies.firstOrNull { it.forceId == state.humanId } else null
    val reachable = if (humanArmy != null && !humanArmy.moved && !humanArmy.attacked) {
        MapBoard.reachable(humanArmy.cell(), state.armyMoveRange(humanArmy), state.blockedFor(humanArmy))
    } else {
        emptySet()
    }
    val attackable = attackCells(state, humanArmy)
    var scale by remember { mutableFloatStateOf(1.15f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(360.dp)
            .padding(horizontal = 8.dp)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val next = (scale * zoom).coerceIn(0.85f, 3.2f)
                    val maxX = size.width * 0.45f * next
                    val maxY = size.height * 0.45f * next
                    scale = next
                    offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                    offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                }
            }
            .pointerInput(state.phase, state.armies, reachable, attackable, selectedId, scale, offsetX, offsetY) {
                detectTapGestures { offset ->
                    val width = size.width.toFloat()
                    val height = size.height.toFloat()
                    val world = screenToMap(offset, width, height, scale, offsetX, offsetY)
                    val cell = cellAt(world, width, height)
                    val center = cellCenter(cell, width, height)
                    val dx = center.x - world.x
                    val dy = center.y - world.y
                    val radius = hit / scale
                    val onCell = dx * dx + dy * dy <= radius * radius
                    val army = state.armies.firstOrNull { it.forceId == state.humanId }
                    if (state.phase == Phase.FIELD && army != null && onCell && cell in attackable) {
                        onCommand(Command.FieldAttack(army.id, cell.col, cell.row))
                        return@detectTapGestures
                    }
                    if (state.phase == Phase.FIELD && army != null && onCell && cell in reachable) {
                        onCommand(Command.FieldMove(army.id, cell.col, cell.row))
                        return@detectTapGestures
                    }
                    val cityId = if (onCell) MapBoard.cityAt(cell) else null
                    if (cityId != null) {
                        onSelect(cityId)
                        return@detectTapGestures
                    }
                    val found = Content.cities.minByOrNull { city ->
                        val cx = cellCenter(MapBoard.cellOf(city.id), width, height)
                        val ox = cx.x - world.x
                        val oy = cx.y - world.y
                        ox * ox + oy * oy
                    } ?: return@detectTapGestures
                    val mark = cellCenter(MapBoard.cellOf(found.id), width, height)
                    val ox = mark.x - world.x
                    val oy = mark.y - world.y
                    if (ox * ox + oy * oy <= radius * radius) onSelect(found.id)
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Color(0xFF1C140E))
            withTransform({
                translate(offsetX, offsetY)
                scale(scale, scale, pivot = Offset(size.width / 2f, size.height / 2f))
            }) {
                drawChinaOutline(size)
                val stepX = cellCenter(MapBoard.Cell(1, 0), size.width, size.height).x -
                    cellCenter(MapBoard.Cell(0, 0), size.width, size.height).x
                val stepY = cellCenter(MapBoard.Cell(0, 1), size.width, size.height).y -
                    cellCenter(MapBoard.Cell(0, 0), size.width, size.height).y
                val tile = Size(stepX * 0.86f, stepY * 0.86f)
                MapBoard.walkable.forEach { cell ->
                    val center = cellCenter(cell, size.width, size.height)
                    val tint = when {
                        cell in attackable -> Color(0x66A33B32)
                        cell in reachable -> Color(0x664C8A5A)
                        else -> Color(0x332A2118)
                    }
                    drawRect(tint, topLeft = Offset(center.x - tile.width / 2f, center.y - tile.height / 2f), size = tile)
                }
                Content.cities.forEach { def ->
                    val owned = state.cityState(def.id)
                    val center = cellCenter(MapBoard.cellOf(def.id), size.width, size.height)
                    val forceTint = forceColor(owned.forceId)
                    if (def.id == selectedId) {
                        if (def.kind == CityKind.PASS) drawPassMark(center, 26f, Color(0xFFC6A15B))
                        else drawCircle(Color(0xFFC6A15B), radius = 22f, center = center)
                    }
                    if (def.kind == CityKind.PASS) {
                        drawPassMark(center, if (def.tier == 1) 16f else 14f, forceTint)
                    } else {
                        val radius = when (def.tier) {
                            1 -> 17f
                            3 -> 12f
                            else -> 14f
                        }
                        drawCircle(forceTint, radius = radius, center = center)
                    }
                    val showLabel = scale >= 1.05f || def.tier == 1 || def.id == selectedId || def.isPass
                    if (showLabel) {
                        drawContext.canvas.nativeCanvas.drawText(
                            def.name,
                            center.x,
                            center.y + 22f,
                            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                this.color = android.graphics.Color.parseColor("#F3E6C8")
                                textAlign = Paint.Align.CENTER
                                textSize = if (def.isPass) labelPx * 0.92f else labelPx
                            },
                        )
                    }
                }
                state.armies.forEach { army ->
                    val center = cellCenter(army.cell(), size.width, size.height)
                    val onCity = MapBoard.cityAt(army.cell()) != null
                    val mark = if (onCity) center + Offset(10f, -12f) else center
                    drawCircle(Color(0xFF1C140E), radius = 11f, center = mark)
                    drawCircle(forceColor(army.forceId), radius = 8f, center = mark)
                    val who = if (army.officerIds.isEmpty()) "军" else Content.officer(army.officerIds.first()).name.take(1)
                    drawContext.canvas.nativeCanvas.drawText(
                        who,
                        mark.x,
                        mark.y + 16f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.parseColor("#F3E6C8")
                            textAlign = Paint.Align.CENTER
                            textSize = labelPx * 0.8f
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldBar(state: GameState, onCommand: (Command) -> Unit) {
    val army = state.armies.firstOrNull { it.forceId == state.humanId }
    Text("战旗走位：绿格可走，红格可攻。只有城内守军被打光才占城。", color = Color(0xFFE4D3B0))
    if (army == null) {
        Text("你的部队已经不在图上。")
        ActButton("结束走位") { onCommand(Command.FieldEnd) }
        return
    }
    val leaderId = army.officerIds.firstOrNull()
    val leader = if (leaderId == null) "守军" else Content.officer(leaderId).name
    val troop = if (leaderId == null) "枪兵" else Content.officer(leaderId).troop.cname()
    Text("$leader  $troop  兵力 ${army.troops}  方针${army.plan.cname()}  目标${Content.city(army.targetCityId).name}")
    val recent = state.battle?.lines.orEmpty().takeLast(4)
    if (recent.isNotEmpty()) {
        Text(recent.joinToString("\n"), style = MaterialTheme.typography.bodySmall)
    }
    val here = MapBoard.cityAt(army.cell())
    val canGarrison = here != null && state.cityState(here).forceId == army.forceId
    ScrollButtons {
        ActButton("结束回合", emphasize = true) { onCommand(Command.FieldEnd) }
        ActButton("撤退") { onCommand(Command.FieldWithdraw(army.id)) }
        ActButton("驻军", enabled = canGarrison) { onCommand(Command.FieldGarrison(army.id)) }
    }
}

private fun attackCells(state: GameState, army: FieldArmy?): Set<MapBoard.Cell> {
    if (army == null || army.attacked) return emptySet()
    val here = army.cell()
    val cells = mutableSetOf<MapBoard.Cell>()
    for (other in state.armies) {
        if (other.forceId != army.forceId && MapBoard.adjacent(here, other.cell())) cells += other.cell()
    }
    for (city in Content.cities) {
        val cell = MapBoard.cellOf(city.id)
        if (!MapBoard.adjacent(here, cell)) continue
        val owned = state.cityState(city.id)
        if (owned.forceId == army.forceId) continue
        if (owned.forceId != null && relKey(state.humanId, owned.forceId) in state.alliances) continue
        cells += cell
    }
    return cells
}

private fun cellCenter(cell: MapBoard.Cell, width: Float, height: Float): Offset =
    Offset(mapX(MapBoard.normX(cell.col), width), mapY(MapBoard.normY(cell.row), height))

private fun cellAt(world: Offset, width: Float, height: Float): MapBoard.Cell {
    val nx = ((world.x / width) - 0.08f) / 0.84f
    val ny = ((world.y / height) - 0.08f) / 0.84f
    val col = (nx * (MapBoard.COLS - 1)).roundToInt().coerceIn(0, MapBoard.COLS - 1)
    val row = (ny * (MapBoard.ROWS - 1)).roundToInt().coerceIn(0, MapBoard.ROWS - 1)
    return MapBoard.Cell(col, row)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawChinaOutline(size: Size) {
    val path = Path()
    val pts = chinaOutline
    if (pts.isEmpty()) return
    path.moveTo(mapX(pts[0].first, size.width), mapY(pts[0].second, size.height))
    for (i in 1 until pts.size) {
        path.lineTo(mapX(pts[i].first, size.width), mapY(pts[i].second, size.height))
    }
    path.close()
    drawPath(path, Color(0xFF2A2118))
    drawPath(path, Color(0xFF6A5638), style = Stroke(width = 2.4f))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPassMark(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius, center.y)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius, center.y)
        close()
    }
    drawPath(path, color)
}

private fun screenToMap(
    screen: Offset,
    width: Float,
    height: Float,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
): Offset {
    val cx = width / 2f
    val cy = height / 2f
    return Offset(
        (screen.x - offsetX - cx) / scale + cx,
        (screen.y - offsetY - cy) / scale + cy,
    )
}

/** 简化中国轮廓（归一化坐标，与城点同一套 padding）。 */
private val chinaOutline = listOf(
    0.10f to 0.22f, 0.18f to 0.08f, 0.32f to 0.04f, 0.48f to 0.02f, 0.62f to 0.06f,
    0.74f to 0.12f, 0.86f to 0.20f, 0.94f to 0.34f, 0.96f to 0.48f, 0.92f to 0.62f,
    0.88f to 0.74f, 0.82f to 0.84f, 0.70f to 0.92f, 0.56f to 0.98f, 0.42f to 0.96f,
    0.30f to 0.90f, 0.20f to 0.82f, 0.12f to 0.70f, 0.08f to 0.56f, 0.06f to 0.40f,
    0.08f to 0.30f,
)

@Composable
private fun CityPanel(
    state: GameState,
    cityId: String,
    enabled: Boolean,
    onCommand: (Command) -> Unit,
    onDetail: (String) -> Unit,
) {
    val city = state.cityState(cityId)
    val def = Content.city(cityId)
    val owner = city.forceId?.let { Content.force(it).name } ?: "无主"
    val governor = city.governorId?.let { Content.officer(it).name } ?: "无"
    val mine = city.forceId == state.humanId
    var march by remember(cityId) { mutableStateOf<Pair<String, String>?>(null) }
    var movingId by remember(cityId) { mutableStateOf<String?>(null) }

    val kindLabel = if (def.isPass) "关隘" else "城池"
    val postLabel = if (def.isPass) "关将" else "太守"
    Text("${def.name} · $kindLabel · $owner", style = MaterialTheme.typography.titleMedium)
    Text("$postLabel $governor    金 ${city.gold}  粮 ${city.food}  兵 ${city.troops}")
    Text(
        "农 ${city.agri}   商 ${city.commerce}   防 ${city.defense}" +
            if (def.isPass) "  关防+${def.passBonus}" else "",
    )
    val people = state.officers.filter { it.alive && it.cityId == cityId && !state.isDeployed(it.id) }
    if (people.isEmpty()) {
        Text("城中没有命名武将。", modifier = Modifier.padding(top = 6.dp))
    } else {
        people.forEach { officer ->
            val info = Content.officer(officer.id)
            val tint = forceColor(officer.forceId)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Portrait(info.id, info.name, tint, Modifier.size(42.dp))
                Column(Modifier.weight(1f).padding(start = 8.dp).clickable { onDetail(info.id) }) {
                    Text(info.name + if (info.courtesy.isBlank()) "" else "  ${info.courtesy}")
                    Text(
                        if (officer.forceId == null) "在野  ${info.troop.cname()}" else "忠诚 ${officer.loyalty}  ${info.troop.cname()}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }

    val setup = march
    if (setup != null) {
        MarchPanel(state, setup.first, setup.second, enabled, onCommand) { march = null }
        return
    }
    if (!mine) {
        val approaches = state.cities.filter {
            it.forceId == state.humanId && cityId in Content.city(it.id).links
        }
        if (city.forceId != null && state.isAllied(city.forceId)) {
            Text("盟城，不能进攻。", modifier = Modifier.padding(top = 8.dp))
        } else if (approaches.isEmpty()) {
            Text("与你的城池不相邻。", modifier = Modifier.padding(top = 8.dp))
        } else {
            Text("出征", modifier = Modifier.padding(top = 8.dp))
            ScrollButtons {
                approaches.forEach { from ->
                    ActButton("从${Content.city(from.id).name}", enabled) { march = from.id to cityId }
                }
            }
        }
        return
    }

    Text("城务", modifier = Modifier.padding(top = 8.dp))
    ScrollButtons {
        Field.entries.forEach { field ->
            ActButton(field.cname(), enabled) { onCommand(Command.Develop(cityId, field)) }
        }
        ActButton("征兵", enabled) { onCommand(Command.Conscript(cityId)) }
        val hidden = !def.isPass && state.officers.any {
            it.alive && it.forceId == null && it.cityId == cityId && it.id !in state.discovered
        }
        if (hidden) ActButton("搜寻", enabled) { onCommand(Command.Search(cityId)) }
    }
    val found = state.officers.filter { it.alive && it.forceId == null && it.cityId == cityId && it.id in state.discovered }
    if (found.isNotEmpty()) {
        ScrollButtons {
            found.forEach { officer ->
                ActButton("登用${Content.officer(officer.id).name}", enabled) { onCommand(Command.Employ(cityId, officer.id)) }
            }
        }
    }
    val locals = people.filter { it.forceId == state.humanId }
    if (locals.isNotEmpty()) {
        Text("委任与赏赐", modifier = Modifier.padding(top = 8.dp))
        locals.forEach { officer ->
            val name = Content.officer(officer.id).name
            ScrollButtons {
                ActButton(
                    if (city.governorId == officer.id) "$name 在任" else "委任${postLabel}$name",
                    enabled && city.governorId != officer.id,
                ) {
                    onCommand(Command.Appoint(cityId, officer.id))
                }
                ActButton("赏$name", enabled) { onCommand(Command.Reward(officer.id)) }
                ActButton("调$name", enabled) { movingId = officer.id }
            }
        }
    }
    val mover = movingId
    if (mover != null) {
        val destinations = Content.city(cityId).links.map { state.cityState(it) }.filter { it.forceId == state.humanId }
        ScrollButtons {
            destinations.forEach { destination ->
                ActButton("前往${Content.city(destination.id).name}", enabled) {
                    onCommand(Command.MoveOfficer(mover, destination.id))
                    movingId = null
                }
            }
            ActButton("取消") { movingId = null }
        }
    }
    val ownNeighbors = Content.city(cityId).links.map { state.cityState(it) }.filter { it.forceId == state.humanId }
    if (ownNeighbors.isNotEmpty()) {
        Text("运送与调兵", modifier = Modifier.padding(top = 8.dp))
        ScrollButtons {
            ownNeighbors.forEach { destination ->
                val name = Content.city(destination.id).name
                ActButton("运往$name", enabled) { onCommand(Command.Transport(cityId, destination.id)) }
                ActButton("出兵$name", enabled) { march = cityId to destination.id }
            }
        }
    }
    val attacks = Content.city(cityId).links.map { state.cityState(it) }.filter { other ->
        other.forceId != state.humanId && (other.forceId == null || !state.isAllied(other.forceId))
    }
    if (attacks.isNotEmpty()) {
        Text("出征", modifier = Modifier.padding(top = 8.dp))
        ScrollButtons {
            attacks.forEach { target ->
                ActButton(Content.city(target.id).name, enabled) { march = cityId to target.id }
            }
        }
    }
}

@Composable
private fun MarchPanel(
    state: GameState,
    fromId: String,
    toId: String,
    enabled: Boolean,
    onCommand: (Command) -> Unit,
    onClose: () -> Unit,
) {
    val from = state.cityState(fromId)
    val target = state.cityState(toId)
    val friendly = target.forceId == state.humanId
    val officers = state.officers.filter { it.alive && it.forceId == state.humanId && it.cityId == fromId && !state.isDeployed(it.id) }
    val targetName = Content.city(toId).name
    val choices = listOf(
        "半数" to from.troops / 2,
        "七成" to from.troops * 7 / 10,
        "全军" to from.troops,
    ).map { it.first to it.second.coerceAtLeast(100) }.filter { it.second in 100..from.troops }.distinctBy { it.second }
    var troops by remember(fromId, toId) { mutableStateOf(choices.getOrNull(1)?.second ?: choices.firstOrNull()?.second ?: 0) }
    var picked by remember(fromId, toId) {
        mutableStateOf(setOfNotNull(officers.maxByOrNull { Content.officer(it.id).war }?.id))
    }
    var plan by remember(fromId, toId) { mutableStateOf(Plan.ASSAULT) }
    val defenderNamed = state.officers.any { it.alive && it.cityId == toId && it.forceId == target.forceId && it.forceId != null }
    var duel by remember(fromId, toId) { mutableStateOf(defenderNamed) }

    Text(if (friendly) "调兵到$targetName" else "进攻$targetName", modifier = Modifier.padding(top = 8.dp))
    Text("守军 ${target.troops}，城防 ${target.defense}")
    if (from.troops < 100 || officers.isEmpty() || choices.isEmpty()) {
        Text(if (officers.isEmpty()) "城中没有可率领的武将。" else "兵力不足，至少需要 100 人。")
        ActButton("返回", onClick = onClose)
        return
    }
    ScrollButtons {
        choices.forEach { (label, count) ->
            ActButton(if (troops == count) "$label $count" else "$label", enabled) { troops = count }
        }
    }
    ScrollButtons {
        officers.forEach { officer ->
            val mark = if (officer.id in picked) "■" else "□"
            ActButton("$mark ${Content.officer(officer.id).name}", enabled) {
                picked = if (officer.id in picked) picked - officer.id else picked + officer.id
            }
        }
    }
    if (!friendly) {
        ScrollButtons {
            Plan.entries.forEach { item ->
                ActButton(if (plan == item) "●${item.cname()}" else item.cname(), enabled) { plan = item }
            }
            if (defenderNamed) {
                ActButton(if (duel) "单挑：开" else "单挑：关", enabled) { duel = !duel }
            }
        }
    }
    ScrollButtons {
        ActButton(if (friendly) "出兵" else "上图走位", enabled && picked.isNotEmpty()) {
            onCommand(Command.March(fromId, toId, picked.toList(), troops, plan, duel && !friendly))
            onClose()
        }
        ActButton("返回", onClick = onClose)
    }
}

@Composable
private fun DiplomacyDialog(state: GameState, enabled: Boolean, onCommand: (Command) -> Unit, onDismiss: () -> Unit) {
    val others = Content.forces.filter { force -> force.id != state.humanId && state.cities.any { it.forceId == force.id } }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
        title = { Text("外交") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text("赠金花费 120，交情加 15。交情满 50 可结盟。")
                others.forEach { force ->
                    val relation = state.humanRelation(force.id)
                    val allied = state.isAllied(force.id)
                    Text("${force.name}  交情 $relation" + if (allied) "  盟友" else "", modifier = Modifier.padding(top = 8.dp))
                    ScrollButtons {
                        if (!allied) ActButton("结盟", enabled) { onCommand(Command.Propose(force.id)) }
                        if (allied) ActButton("断交", enabled) { onCommand(Command.BreakAlliance(force.id)) }
                        ActButton("赠金", enabled) { onCommand(Command.Gift(force.id)) }
                    }
                }
            }
        },
    )
}

@Composable
private fun SowDialog(state: GameState, enabled: Boolean, onCommand: (Command) -> Unit, onDismiss: () -> Unit) {
    val adjacent = state.cities.filter { it.forceId == state.humanId }
        .flatMap { Content.city(it.id).links }
        .toSet()
    val targets = state.officers.filter { officer ->
        officer.alive && officer.forceId != null && officer.forceId != state.humanId && officer.cityId in adjacent
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
        title = { Text("离间") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text("对相邻敌城的武将用计，花费 60 金。成败看双方智力。")
                if (targets.isEmpty()) {
                    Text("眼下没有可离间的人。", modifier = Modifier.padding(top = 8.dp))
                }
                targets.forEach { officer ->
                    val info = Content.officer(officer.id)
                    val where = officer.cityId?.let { Content.city(it).name }.orEmpty()
                    Text("${info.name}  $where  忠诚 ${officer.loyalty}", modifier = Modifier.padding(top = 8.dp))
                    ActButton("离间${info.name}", enabled) { onCommand(Command.Sow(officer.id)) }
                }
            }
        },
    )
}

@Composable
private fun OfficerDialog(state: GameState, officerId: String, onDismiss: () -> Unit) {
    val info = Content.officer(officerId)
    val live = state.officers.find { it.id == officerId }
    val tint = forceColor(live?.forceId ?: info.forceId)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
        title = { Text(info.name + if (info.courtesy.isBlank()) "" else " · ${info.courtesy}") },
        text = {
            Column {
                Portrait(info.id, info.name, tint, Modifier.size(96.dp))
                Text(info.bio, modifier = Modifier.padding(top = 8.dp))
                Text("统率 ${info.lead}  武力 ${info.war}  智力 ${info.intellect}")
                Text("政治 ${info.politics}  魅力 ${info.charm}  ${info.troop.cname()}")
                val skills = Content.skillsOf(info.id)
                if (skills.isNotEmpty()) {
                    Text("技能 " + skills.joinToString(" · ") { "${it.name}（${it.blurb}）" })
                }
                if (live != null) {
                    val gear = listOfNotNull(
                        live.weaponId?.let { Content.equip(it) },
                        live.horseId?.let { Content.equip(it) },
                        live.treasureId?.let { Content.equip(it) },
                    )
                    if (gear.isNotEmpty()) {
                        Text("装备 " + gear.joinToString(" · ") { it.name })
                    }
                }
                if (live != null && live.alive && live.forceId != null) Text("忠诚 ${live.loyalty}")
                if (live?.alive == false) Text("已故")
            }
        },
    )
}

@Composable
private fun MessageDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        title = { Text(title) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Text(body)
            }
        },
    )
}

@Composable
private fun ConfirmDialog(title: String, body: String, confirm: String, onResult: (Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = { onResult(false) },
        confirmButton = { TextButton(onClick = { onResult(true) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = { onResult(false) }) { Text("取消") } },
        title = { Text(title) },
        text = { Text(body) },
    )
}

@Composable
internal fun SlotDialog(title: String, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
        title = { Text(title) },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..3).forEach { slot -> ActButton("第${slot}档") { onPick(slot) } }
            }
        },
    )
}

@Composable
private fun ScrollButtons(content: @Composable () -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = { content() },
    )
}

@Composable
private fun ActButton(
    text: String,
    enabled: Boolean = true,
    emphasize: Boolean = false,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        colors = if (emphasize) {
            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
        } else {
            ButtonDefaults.buttonColors()
        },
    ) { Text(text) }
}

private fun forceColor(forceId: String?): Color {
    if (forceId == null) return Color(0xFF8A8175)
    return Color(Content.force(forceId).color)
}

private fun mapX(value: Float, width: Float) = (0.08f + value.coerceIn(0f, 1f) * 0.84f) * width

private fun mapY(value: Float, height: Float) = (0.08f + value.coerceIn(0f, 1f) * 0.84f) * height
