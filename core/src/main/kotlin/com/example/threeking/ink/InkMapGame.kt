package com.example.threeking.ink

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.ScreenUtils
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 第 1 期：横屏水墨大地图。能缩放、拖动、开关格线、切换画风，点格子看地形，点城关看名字。
 * 世界坐标 y 向上，数据坐标 y 向南，两者用 [worldY] 对上。
 */
class InkMapGame(private val args: Array<String>) : ApplicationAdapter() {
    private val camera = OrthographicCamera()
    private val hudCamera = OrthographicCamera()
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer
    private val cursor = Vector3()
    private val layout = GlyphLayout()

    private lateinit var sites: List<Site>
    private lateinit var byId: Map<String, Site>
    private lateinit var grid: HexGrid
    private lateinit var font: BitmapFont
    private lateinit var titleFont: BitmapFont
    private val textures = HashMap<InkStyle, Texture>()

    private var style = InkStyle.WASH
    private var showHex = true
    private var selectedSite: Site? = null
    private var selectedTerrain = Terrain.PLAIN
    private var terrainPoint = ""
    private var hasPick = false

    private val buttons = ArrayList<HudButton>()
    private var pointerX = 0
    private var pointerY = 0
    private var downX = 0
    private var downY = 0
    private var dragging = false
    private var pinchStart = 0f
    private var pinchZoom = 1f

    private var shotDir: String? = null
    private var shotIndex = 0

    override fun create() {
        batch = SpriteBatch()
        shapes = ShapeRenderer()
        shotDir = shotDirectory(args)
        sites = SiteIO.parse(Gdx.files.internal("map/sites.json").readString("UTF-8"))
        byId = sites.associateBy { it.id }
        TerrainField.roads = roadsOf(sites)
        TerrainField.ports = sites.filter { it.kind == SiteKind.PORT }.map { it.x to it.y }
        grid = HexGrid()
        loadFont()
        Gdx.app.log("InkMap", "陆地格 ${grid.cells.size}")
        val started = System.currentTimeMillis()
        for (item in InkStyle.entries) textures[item] = InkBake.texture(item)
        Gdx.app.log("InkMap", "三张底图 ${(System.currentTimeMillis() - started) / 1000.0} 秒")
        Gdx.input.inputProcessor = Gestures()
        layoutButtons()
    }

    override fun resize(width: Int, height: Int) {
        val worldH = 1.08f
        val worldW = worldH * width / height.toFloat()
        camera.setToOrtho(false, worldW, worldH)
        camera.position.set(0.5f, 0.5f, 0f)
        camera.zoom = 1f
        camera.update()
        hudCamera.setToOrtho(false, width.toFloat(), height.toFloat())
        hudCamera.update()
        layoutButtons()
    }

    override fun render() {
        if (shotDir != null) {
            if (shotIndex >= SHOTS.size) {
                Gdx.app.exit()
                return
            }
            applyShot(SHOTS[shotIndex])
        }
        draw()
        if (shotDir != null) {
            saveShot(SHOTS[shotIndex].file)
            shotIndex++
        }
    }

    override fun dispose() {
        batch.dispose()
        shapes.dispose()
        font.dispose()
        titleFont.dispose()
        textures.values.forEach { it.dispose() }
    }

    private fun draw() {
        ScreenUtils.clear(0.93f, 0.90f, 0.82f, 1f)
        camera.update()
        batch.projectionMatrix = camera.combined
        batch.begin()
        batch.draw(textures.getValue(style), 0f, 0f, 1f, 1f)
        batch.end()

        shapes.projectionMatrix = camera.combined
        shapes.begin(ShapeRenderer.ShapeType.Line)
        shapes.color = Color(0.20f, 0.16f, 0.12f, 0.28f)
        for (site in sites) {
            val other = site.links.mapNotNull { byId[it] }.filter { it.id > site.id }
            for (next in other) {
                shapes.line(site.x, worldY(site.y), next.x, worldY(next.y))
            }
        }
        if (showHex) {
            val hexAlpha = if (camera.zoom > 0.75f) 0.11f else 0.28f
            shapes.color = Color(0.15f, 0.13f, 0.10f, if (style == InkStyle.SEAL) hexAlpha + 0.08f else hexAlpha)
            for (cell in grid.cells) hex(cell.x, worldY(cell.y), grid.size * 0.98f)
        }
        val picked = selectedSite
        if (picked != null) {
            val cell = grid.atWorld(picked.x, picked.y)
            if (cell != null) {
                shapes.color = Color(0.55f, 0.12f, 0.08f, 0.9f)
                hex(cell.x, worldY(cell.y), grid.size * 0.98f)
            }
        }
        shapes.end()

        val sw = Gdx.graphics.width.toFloat()
        val sh = Gdx.graphics.height.toFloat()
        hudCamera.setToOrtho(false, sw, sh)
        hudCamera.update()
        shapes.projectionMatrix = hudCamera.combined
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (site in sites) {
            val p = project(site.x, site.y)
            drawMarker(p.x, p.y, site)
        }
        if (hasPick) drawPanel()
        for (button in buttons) {
            val active = buttonActive(button)
            shapes.color = if (active) Color(0.33f, 0.22f, 0.14f, 0.92f) else Color(0.96f, 0.93f, 0.86f, 0.88f)
            shapes.rect(button.x, button.y, button.w, button.h)
        }
        shapes.end()
        shapes.begin(ShapeRenderer.ShapeType.Line)
        shapes.color = Color(0.22f, 0.16f, 0.12f, 0.85f)
        for (button in buttons) shapes.rect(button.x, button.y, button.w, button.h)
        if (hasPick) shapes.rect(16f, 48f, 250f, 132f)
        shapes.end()

        batch.projectionMatrix = hudCamera.combined
        batch.begin()
        drawLabels()
        if (hasPick) drawPanelText()
        font.color = Color(0.16f, 0.12f, 0.08f, 1f)
        titleFont.color = Color(0.16f, 0.12f, 0.08f, 1f)
        titleFont.draw(batch, "建安五年", 28f, sh - 28f)
        font.draw(batch, "官渡", 36f, sh - 64f)
        for (button in buttons) {
            font.color = if (buttonActive(button)) Color(0.97f, 0.94f, 0.88f, 1f) else Color(0.16f, 0.12f, 0.08f, 1f)
            layout.setText(font, button.label)
            font.draw(batch, button.label, button.x + (button.w - layout.width) / 2f, button.y + (button.h + layout.height) / 2f)
        }
        font.color = Color(0.20f, 0.16f, 0.12f, 0.85f)
        val hint = "拖动平移    滚轮缩放    点格子看地形，点城关看名字"
        layout.setText(font, hint)
        font.draw(batch, hint, (sw - layout.width) / 2f, 28f)
        batch.end()
    }

    private fun drawMarker(x: Float, y: Float, site: Site) {
        val selected = site.id == selectedSite?.id
        if (selected) {
            shapes.color = Color(0.62f, 0.16f, 0.10f, 0.95f)
            shapes.circle(x, y, 16f)
        }
        val flag = forceColor(site.startForce)
        when (site.kind) {
            SiteKind.CITY -> {
                val big = site.tier == 1
                val w = if (big) 16f else 12f
                val h = if (big) 11f else 8f
                shapes.color = Color(0.93f, 0.90f, 0.82f, 1f)
                shapes.rect(x - w / 2f, y - h / 2f, w, h)
                shapes.color = Color(0.18f, 0.14f, 0.10f, 1f)
                shapes.triangle(x - w / 2f - 2f, y + h / 2f, x + w / 2f + 2f, y + h / 2f, x, y + h / 2f + 7f)
                shapes.color = flag
                shapes.rect(x + w / 2f + 1f, y, 3f, 8f)
                if (style == InkStyle.SEAL && big) {
                    shapes.color = Color(0.65f, 0.12f, 0.10f, 0.9f)
                    shapes.circle(x, y - 14f, 4f)
                }
            }
            SiteKind.PASS -> {
                shapes.color = Color(0.20f, 0.16f, 0.12f, 1f)
                shapes.rect(x - 8f, y - 6f, 4f, 12f)
                shapes.rect(x + 4f, y - 6f, 4f, 12f)
                shapes.rect(x - 8f, y + 4f, 16f, 3f)
                shapes.color = flag
                shapes.rect(x + 9f, y + 2f, 3f, 7f)
            }
            SiteKind.PORT -> {
                shapes.color = Color(0.16f, 0.22f, 0.28f, 1f)
                shapes.triangle(x - 8f, y + 1f, x + 8f, y + 1f, x, y - 6f)
                shapes.rect(x - 1f, y + 1f, 2f, 8f)
            }
        }
    }

    private fun drawPanel() {
        shapes.color = Color(0.97f, 0.94f, 0.88f, 0.92f)
        shapes.rect(16f, 48f, 250f, 132f)
    }

    private fun drawPanelText() {
        val site = selectedSite
        font.color = Color(0.15f, 0.11f, 0.08f, 1f)
        titleFont.color = Color(0.15f, 0.11f, 0.08f, 1f)
        if (site != null) {
            titleFont.draw(batch, site.name, 32f, 164f)
            font.draw(batch, siteLine(site), 32f, 132f)
            val owner = Names.forceOf(site.startForce)
            font.draw(batch, owner, 32f, 108f)
            font.draw(batch, "地形  ${selectedTerrain.label}", 32f, 84f)
            if (site.note.isNotBlank()) font.draw(batch, site.note, 32f, 62f)
        } else {
            titleFont.draw(batch, selectedTerrain.label, 32f, 164f)
            font.draw(batch, terrainPoint, 32f, 128f)
            font.draw(batch, "点一座城、关或港", 32f, 100f)
        }
    }

    private fun drawLabels() {
        val placed = ArrayList<Pair<Float, Float>>()
        val ordered = sites.sortedBy { labelRank(it) }
        for (site in ordered) {
            val p = project(site.x, site.y)
            val tooClose = placed.any { hypot(it.first - p.x, it.second - (p.y - 18f)) < 72f }
            if (tooClose && site.id != selectedSite?.id) continue
            font.color = Color(0.12f, 0.09f, 0.07f, 1f)
            layout.setText(font, site.name)
            font.draw(batch, site.name, p.x - layout.width / 2f, p.y - 16f)
            placed += p.x to (p.y - 18f)
        }
    }

    private fun labelRank(site: Site): Int = when {
        site.tier == 1 && site.kind == SiteKind.CITY -> 0
        site.kind == SiteKind.PASS -> 1
        site.kind == SiteKind.PORT -> 2
        site.tier <= 2 -> 3
        else -> 4
    }

    private fun siteLine(site: Site): String {
        val kind = site.kind.label
        val region = Names.regionOf(site.region)
        val rank = when {
            site.kind != SiteKind.CITY -> ""
            site.tier == 1 -> " · 州府"
            site.tier == 3 -> " · 小城"
            else -> ""
        }
        return "$kind · $region$rank"
    }

    private fun hex(cx: Float, cy: Float, size: Float) {
        var prevX = 0f
        var prevY = 0f
        var firstX = 0f
        var firstY = 0f
        for (i in 0 until 6) {
            val angle = Math.toRadians((60 * i - 30).toDouble())
            val x = cx + size * cos(angle).toFloat()
            val y = cy + size * sin(angle).toFloat()
            if (i == 0) {
                firstX = x
                firstY = y
            } else {
                shapes.line(prevX, prevY, x, y)
            }
            prevX = x
            prevY = y
        }
        shapes.line(prevX, prevY, firstX, firstY)
    }

    private fun project(dataX: Float, dataY: Float): Vector3 {
        cursor.set(dataX, worldY(dataY), 0f)
        camera.project(cursor)
        return cursor
    }

    private fun worldY(dataY: Float) = 1f - dataY

    private fun onTap(screenX: Int, screenY: Int) {
        val yUp = Gdx.graphics.height - screenY
        for (button in buttons) {
            if (screenX.toFloat() in button.x..button.x + button.w && yUp.toFloat() in button.y..button.y + button.h) {
                press(button.id)
                return
            }
        }
        cursor.set(screenX.toFloat(), screenY.toFloat(), 0f)
        camera.unproject(cursor)
        val dataX = cursor.x
        val dataY = 1f - cursor.y
        val nearest = sites.minByOrNull { hypot(it.x - dataX, it.y - dataY) }
        val cell = grid.atWorld(dataX, dataY)
        if (nearest != null) {
            val p = project(nearest.x, nearest.y)
            val pixel = hypot(p.x - screenX, p.y - (Gdx.graphics.height - screenY))
            if (pixel < 28f) {
                selectedSite = nearest
                selectedTerrain = cell?.terrain ?: TerrainField.terrainAt(nearest.x, nearest.y)
                terrainPoint = ""
                hasPick = true
                return
            }
        }
        selectedSite = null
        selectedTerrain = cell?.terrain ?: TerrainField.terrainAt(dataX, dataY)
        terrainPoint = if (selectedTerrain == Terrain.SEA) "图外是海" else "这一格没有城关"
        hasPick = true
    }

    private fun press(id: String) {
        when (id) {
            "ink" -> style = InkStyle.INK
            "wash" -> style = InkStyle.WASH
            "seal" -> style = InkStyle.SEAL
            "hex" -> showHex = !showHex
            "reset" -> {
                camera.position.set(0.5f, 0.5f, 0f)
                camera.zoom = 1f
                selectedSite = null
                hasPick = false
            }
        }
    }

    private fun buttonActive(button: HudButton): Boolean = when (button.id) {
        "ink" -> style == InkStyle.INK
        "wash" -> style == InkStyle.WASH
        "seal" -> style == InkStyle.SEAL
        "hex" -> showHex
        else -> false
    }

    private fun layoutButtons() {
        buttons.clear()
        val items = listOf("ink" to "纯墨", "wash" to "淡彩", "seal" to "焦墨", "hex" to "格线", "reset" to "复位")
        val sh = Gdx.graphics.height.toFloat()
        var x = Gdx.graphics.width - 16f
        for ((id, label) in items.reversed()) {
            val w = 78f
            x -= w
            buttons += HudButton(id, label, x, sh - 52f, w, 36f)
            x -= 8f
        }
        buttons.reverse()
    }

    private fun pan(dx: Int, dy: Int) {
        val worldPerPxX = camera.viewportWidth * camera.zoom / Gdx.graphics.width
        val worldPerPxY = camera.viewportHeight * camera.zoom / Gdx.graphics.height
        camera.position.x -= dx * worldPerPxX
        camera.position.y += dy * worldPerPxY
        clampCamera()
    }

    private fun clampCamera() {
        val viewW = camera.viewportWidth * camera.zoom
        val viewH = camera.viewportHeight * camera.zoom
        val minX = viewW / 2f - 0.08f
        val maxX = 1.08f - viewW / 2f
        val minY = viewH / 2f - 0.08f
        val maxY = 1.08f - viewH / 2f
        camera.position.x = if (minX < maxX) camera.position.x.coerceIn(minX, maxX) else 0.5f
        camera.position.y = if (minY < maxY) camera.position.y.coerceIn(minY, maxY) else 0.5f
    }

    private fun loadFont() {
        val generator = FreeTypeFontGenerator(Gdx.files.internal("fonts/LXGWWenKai-Subset.ttf"))
        val characters = Gdx.files.internal("fonts/charset.txt").readString("UTF-8")
        font = generator.generateFont(fontParam(characters, 22))
        titleFont = generator.generateFont(fontParam(characters, 34))
        generator.dispose()
    }

    private fun fontParam(characters: String, size: Int): FreeTypeFontGenerator.FreeTypeFontParameter {
        val param = FreeTypeFontGenerator.FreeTypeFontParameter()
        param.size = size
        param.characters = characters
        param.color = Color(0.15f, 0.11f, 0.08f, 1f)
        param.borderWidth = 1f
        param.borderColor = Color(0.96f, 0.93f, 0.86f, 0.92f)
        param.minFilter = Texture.TextureFilter.Linear
        param.magFilter = Texture.TextureFilter.Linear
        return param
    }

    private fun forceColor(forceId: String?): Color = when (forceId) {
        "cao" -> Color(0.55f, 0.18f, 0.18f, 1f)
        "yuan" -> Color(0.17f, 0.29f, 0.48f, 1f)
        "liu" -> Color(0.18f, 0.42f, 0.31f, 1f)
        "sun" -> Color(0.72f, 0.43f, 0.16f, 1f)
        "biao" -> Color(0.42f, 0.35f, 0.56f, 1f)
        "zhang" -> Color(0.55f, 0.42f, 0.24f, 1f)
        "ma" -> Color(0.48f, 0.18f, 0.29f, 1f)
        "lu" -> Color(0.25f, 0.42f, 0.23f, 1f)
        else -> Color(0.45f, 0.40f, 0.34f, 1f)
    }

    private fun roadsOf(sites: List<Site>): List<TerrainField.Seg> {
        val by = sites.associateBy { it.id }
        val segs = ArrayList<TerrainField.Seg>()
        for (site in sites) {
            for (link in site.links) {
                if (site.id > link) continue
                val other = by[link] ?: continue
                segs += TerrainField.Seg(site.x, site.y, other.x, other.y)
            }
        }
        return segs
    }

    private fun applyShot(shot: Shot) {
        style = shot.style
        showHex = shot.hex
        camera.position.set(shot.cx, shot.cy, 0f)
        camera.zoom = shot.zoom
        clampCamera()
        camera.update()
        if (shot.siteId == null) {
            selectedSite = null
            hasPick = false
        } else {
            val site = byId.getValue(shot.siteId)
            selectedSite = site
            selectedTerrain = grid.atWorld(site.x, site.y)?.terrain ?: Terrain.PLAIN
            terrainPoint = ""
            hasPick = true
        }
        layoutButtons()
    }

    private fun saveShot(name: String) {
        val dir = shotDir ?: return
        val w = Gdx.graphics.backBufferWidth
        val h = Gdx.graphics.backBufferHeight
        val raw = ScreenUtils.getFrameBufferPixmap(0, 0, w, h)
        val flipped = Pixmap(w, h, raw.format)
        for (y in 0 until h) {
            for (x in 0 until w) flipped.drawPixel(x, y, raw.getPixel(x, h - 1 - y))
        }
        val file = Gdx.files.absolute("$dir/$name")
        file.parent().mkdirs()
        PixmapIO.writePNG(file, flipped)
        raw.dispose()
        flipped.dispose()
        Gdx.app.log("InkMap", "截图 ${file.path()}")
    }

    private inner class Gestures : InputAdapter() {
        override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
            if (pointer == 0) {
                downX = screenX
                downY = screenY
                pointerX = screenX
                pointerY = screenY
                dragging = true
            }
            if (Gdx.input.isTouched(0) && Gdx.input.isTouched(1)) {
                pinchStart = pointerDistance()
                pinchZoom = camera.zoom
            }
            return true
        }

        override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
            if (Gdx.input.isTouched(0) && Gdx.input.isTouched(1) && pinchStart > 1f) {
                val dist = pointerDistance()
                if (dist > 1f) {
                    camera.zoom = (pinchZoom * pinchStart / dist).coerceIn(0.28f, 1.35f)
                    clampCamera()
                }
                return true
            }
            if (pointer == 0 && dragging) {
                pan(screenX - pointerX, screenY - pointerY)
                pointerX = screenX
                pointerY = screenY
            }
            return true
        }

        override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
            if (pointer == 0 && hypot((screenX - downX).toFloat(), (screenY - downY).toFloat()) < 10f) onTap(screenX, screenY)
            dragging = false
            return true
        }

        override fun scrolled(amountX: Float, amountY: Float): Boolean {
            val beforeX = cursorX()
            val beforeY = cursorY()
            camera.zoom = (camera.zoom * (1f + amountY * 0.12f)).coerceIn(0.28f, 1.35f)
            camera.update()
            val afterX = cursorX()
            val afterY = cursorY()
            camera.position.add(beforeX - afterX, beforeY - afterY, 0f)
            clampCamera()
            return true
        }

        override fun keyDown(keycode: Int): Boolean {
            when (keycode) {
                Input.Keys.NUM_1 -> style = InkStyle.INK
                Input.Keys.NUM_2 -> style = InkStyle.WASH
                Input.Keys.NUM_3 -> style = InkStyle.SEAL
                Input.Keys.H -> showHex = !showHex
                Input.Keys.R -> press("reset")
            }
            return true
        }

        private fun pointerDistance(): Float {
            val dx = Gdx.input.getX(0) - Gdx.input.getX(1)
            val dy = Gdx.input.getY(0) - Gdx.input.getY(1)
            return hypot(dx.toFloat(), dy.toFloat())
        }

        private fun cursorX(): Float {
            cursor.set(Gdx.input.x.toFloat(), Gdx.input.y.toFloat(), 0f)
            camera.unproject(cursor)
            return cursor.x
        }

        private fun cursorY(): Float {
            cursor.set(Gdx.input.x.toFloat(), Gdx.input.y.toFloat(), 0f)
            camera.unproject(cursor)
            return cursor.y
        }
    }

    private data class HudButton(val id: String, val label: String, val x: Float, val y: Float, val w: Float, val h: Float)

    private data class Shot(
        val file: String,
        val style: InkStyle,
        val hex: Boolean,
        val zoom: Float,
        val cx: Float,
        val cy: Float,
        val siteId: String?,
    )

    companion object {
        private val SHOTS = listOf(
            Shot("map-overview.png", InkStyle.WASH, true, 1f, 0.5f, 0.5f, null),
            Shot("map-zoom.png", InkStyle.WASH, true, 0.42f, 0.52f, 0.40f, null),
            Shot("map-site.png", InkStyle.WASH, true, 0.42f, 0.50f, 0.38f, "xiangyang"),
            Shot("style-a.png", InkStyle.INK, true, 1f, 0.5f, 0.5f, null),
            Shot("style-b.png", InkStyle.WASH, false, 1f, 0.5f, 0.5f, null),
            Shot("style-c.png", InkStyle.SEAL, true, 1f, 0.5f, 0.5f, null),
        )

        fun shotDirectory(args: Array<String>): String? {
            val index = args.indexOf("--shots")
            if (index < 0 || index + 1 >= args.size) return null
            return args[index + 1]
        }
    }
}
