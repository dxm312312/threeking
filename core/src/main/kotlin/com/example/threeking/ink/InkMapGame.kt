package com.example.threeking.ink

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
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
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.ScreenUtils
import kotlin.math.hypot

/**
 * 横屏水墨大地图。第 2 期在这张图上移动部队、交战、占城。
 * 城内兵被清光才易主，城外的仗不因此结束。世界坐标 y 向上，数据坐标 y 向南。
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
    private var grid: HexGrid? = null
    private var localMap: LocalBattleMap? = null
    private var localAttack = false
    private var localMove = false
    private var localFire = false
    private var localSchemeOpen = false
    private var keepCamX = 0.5f
    private var keepCamY = 0.5f
    private var keepCamZoom = 1f
    private lateinit var font: BitmapFont
    private lateinit var titleFont: BitmapFont
    private var mapTexture: Texture? = null
    private lateinit var mountainTextures: Array<Texture>
    private lateinit var cityTexture: Texture
    private lateinit var passTexture: Texture
    private lateinit var fireTexture: Texture
    private val portraitTextures = HashMap<String, Texture>()
    private var portraitOfficer: String? = null

    private var showRealm = true
    private var realm: CityRealm? = null
    private var selectedSite: Site? = null
    private var menuSiteId: String? = null
    private var cityMenu: String? = null
    private var wagonPick = WagonPick.NONE
    private var wagonLabor = 0
    private var wagonLeader: String? = null
    private var inspected = false
    private var commandOpen = false
    private var selectedTerrain = Terrain.PLAIN
    private var terrainPoint = ""
    private var hasPick = false

    private var scene: HudScene = HudScene.EMPTY
    private var pointerX = 0
    private var pointerY = 0
    private var downX = 0
    private var downY = 0
    private var dragging = false
    private var heldButton: String? = null
    private var hoverButton: String? = null
    private val pressPulse = HashMap<String, Float>()
    private var pinchStart = 0f
    private var pinchZoom = 1f

    private var shotDir: String? = null
    private var shotIndex = 0
    private var battleDir: String? = null
    private var playBattle = false
    private var campaign: FieldState? = null
    private var atlas: Atlas? = null
    private var selectedBandId: String? = null
    private var nextTactic = Tactic.NORMAL
    private var nextScheme: Scheme? = null
    private var nextSiege = false
    private var reach: Set<Hex> = emptySet()
    private var path: List<Hex> = emptyList()
    private var preview: List<Hex> = emptyList()
    private var previewCost: Int? = null
    private var previewLeft: Int? = null
    private var ghost: Hex? = null
    private var caption = ""
    private var reel: List<Frame> = emptyList()
    private var rosterFilter = 0
    private var rosterId: String? = null
    private var rosterOpen = false
    private var rosterQuery = ""
    private var rosterCity: String? = null
    private var facilityPick = 0
    private var pendingCity: String? = null
    private var pendingMarchFrom: String? = null
    private var cityPick: String? = null
    private var pactOfficer: String? = null
    private var pactForce: String? = null
    private var techPick = false
    private var viewedOfficer: String? = null
    private var logScroll = 0
    private var logSeen = -1
    private var logDrag = false
    private var logDragDy = 0f
    private var logSeason: Int? = null
    private var battleNotes: List<BattleNote> = emptyList()
    private var logHits: List<Pair<HudRect, BattleNote>> = emptyList()
    private var fxClock = 0f
    private val marches = HashMap<String, MarchAnim>()
    private val flashes = ArrayList<StrikeFlash>()
    private val notes = ArrayList<FloatNote>()
    private var xunDir: String? = null
    private var xunDrawn = false
    private var running = true
    private var awaitingForce = false
    private var briefing = false
    private var briefingSeen = false
    private var awaitingMap = false
    private var bakeFailed = false
    private var sfx: SfxPlayer? = null
    private var framed = false
    private var pendingForce: String? = null
    private val minZoom = 0.08f
    private val maxZoom = 1.35f
    private val cityZoom = 0.10f

    override fun create() {
        batch = SpriteBatch()
        shapes = ShapeRenderer()
        mountainTextures = Array(MOUNTAIN_STAMPS) { index ->
            Texture(Gdx.files.internal("map/mountain-${index + 1}.png")).also {
                it.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            }
        }
        cityTexture = Texture(Gdx.files.internal("map/city.png")).also {
            it.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
        passTexture = Texture(Gdx.files.internal("map/pass.png")).also {
            it.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
        fireTexture = Texture(Gdx.files.internal(LocalFire.TEXTURE)).also {
            it.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
        shotDir = shotDirectory(args)
        sites = SiteIO.parse(Gdx.files.internal("map/sites.json").readString("UTF-8"))
        byId = sites.associateBy { it.id }
        TerrainField.bindSites(sites)
        realm = CityRealm(sites)
        loadFont()
        Gdx.app.log("InkMap", NationalOverview.startupLog())
        battleDir = battleShotDirectory(args)
        xunDir = xunDirectory(args)
        if (battleDir != null || xunDir != null) shotDir = null
        playBattle = battleDir != null || xunDir != null || shotDir == null
        val capture = shotDir != null || battleDir != null || xunDir != null
        if (capture) {
            bakeSync()
            if (playBattle) openCampaign()
        } else {
            awaitingMap = true
            bakeAsync()
        }
        awaitingForce = playBattle && battleDir == null && xunDir == null && shotDir == null && !awaitingMap
        if (!skipFx()) sfx = SfxPlayer().also { it.load() }
        Gdx.input.inputProcessor = Gestures()
        layoutButtons()
        Gdx.app.log("InkMap", "首帧可以画了")
    }

    override fun resize(width: Int, height: Int) {
        val keepX = camera.position.x
        val keepY = camera.position.y
        val keepZoom = camera.zoom
        val worldH = 1.08f
        val worldW = worldH * width / height.toFloat()
        camera.setToOrtho(false, worldW, worldH)
        if (localMap != null) {
            camera.position.set(0.5f, 0.5f, 0f)
            camera.zoom = 1f
        } else if (framed) {
            camera.position.set(keepX, keepY, 0f)
            camera.zoom = keepZoom
        } else {
            camera.position.set(0.5f, 0.5f, 0f)
            camera.zoom = 1f
        }
        camera.update()
        hudCamera.setToOrtho(false, width.toFloat(), height.toFloat())
        hudCamera.update()
        layoutButtons()
    }

    override fun render() {
        if (xunDir != null) {
            renderXun()
            return
        }
        if (battleDir != null) {
            renderBattleFrame()
            return
        }
        if (shotDir != null) {
            if (shotIndex >= SHOTS.size) {
                Gdx.app.exit()
                return
            }
            applyShot(SHOTS[shotIndex])
        }
        if (!skipFx()) advanceFx(Gdx.graphics.deltaTime)
        else if (awaitingMap) fxClock += Gdx.graphics.deltaTime
        draw()
        if (shotDir != null) {
            saveShot(SHOTS[shotIndex].file)
            shotIndex++
        }
    }

    override fun dispose() {
        running = false
        batch.dispose()
        shapes.dispose()
        font.dispose()
        titleFont.dispose()
        mapTexture?.dispose()
        mountainTextures.forEach { it.dispose() }
        cityTexture.dispose()
        passTexture.dispose()
        fireTexture.dispose()
        portraitTextures.values.forEach { it.dispose() }
        portraitTextures.clear()
        sfx?.dispose()
        sfx = null
    }

    private fun bakeSync() {
        val started = System.currentTimeMillis()
        val pixmap = pixmapForMap()
        mapTexture = textureOf(pixmap)
        Gdx.app.log("InkMap", "底图 ${(System.currentTimeMillis() - started) / 1000.0} 秒")
    }

    private fun bakeAsync() {
        val started = System.currentTimeMillis()
        Thread {
            try {
                val pixmap = pixmapForMap()
                Gdx.app.postRunnable {
                    upload(pixmap)
                    awaitingMap = false
                    Gdx.app.log("InkMap", "底图 ${(System.currentTimeMillis() - started) / 1000.0} 秒")
                    if (playBattle) openCampaign()
                    if (playBattle && battleDir == null && xunDir == null && shotDir == null) awaitingForce = true
                    layoutButtons()
                }
            } catch (error: Throwable) {
                Gdx.app.error("InkMap", "底图烘焙失败", error)
                Gdx.app.postRunnable {
                    awaitingMap = false
                    bakeFailed = true
                    awaitingForce = false
                    layoutButtons()
                }
            }
        }.apply {
            name = "ink-bake"
            isDaemon = true
        }.start()
    }

    private fun pixmapForMap(): Pixmap {
        val dir = MapCache.folder()
        val stamp = MapCache.stamp(sites)
        val cached = MapCache.read(dir, stamp)
        if (cached != null) {
            Gdx.app.log("InkMap", "底图从本地读取")
            return cached
        }
        val baked = InkBake.pixmap(InkStyle.WASH, sites)
        try {
            MapCache.write(dir, stamp, baked)
        } catch (error: Throwable) {
            Gdx.app.error("InkMap", "底图没有写成", error)
        }
        return baked
    }

    private fun textureOf(pixmap: Pixmap): Texture {
        val texture = Texture(pixmap)
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        pixmap.dispose()
        return texture
    }

    private fun upload(pixmap: Pixmap) {
        if (!running || mapTexture != null) {
            pixmap.dispose()
            return
        }
        mapTexture = textureOf(pixmap)
        Gdx.app.log("InkMap", "底图已贴上")
    }

    private fun ensureCombatGrid(): HexGrid {
        val existing = grid
        if (existing != null) return existing
        val created = HexGrid()
        grid = created
        if (atlas == null) atlas = HexAtlas(created, sites)
        return created
    }

    private fun tiles(): HexGrid = grid ?: ensureCombatGrid()

    private fun openCampaign() {
        if (campaign != null) return
        try {
            val ground = ensureCombatGrid()
            val front = FieldPlay.open(sites, ground)
            val picked = pendingForce
            campaign = if (picked == null) front.state else front.state.copy(humanId = picked)
            atlas = front.atlas
            layoutButtons()
            Gdx.app.log("InkMap", "武将 ${front.state.fighters.size}，城内部队 ${front.state.bands.size}")
        } catch (error: Throwable) {
            Gdx.app.error("InkMap", "开局失败", error)
        }
    }

    private fun draw() {
        decayPress()
        layoutButtons()
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        ScreenUtils.clear(0.93f, 0.90f, 0.82f, 1f)
        camera.update()
        val local = localMap
        if (local != null) {
            drawLocal(local)
            drawHud()
            return
        }
        batch.projectionMatrix = camera.combined
        val map = mapTexture
        batch.begin()
        if (map != null) batch.draw(map, 0f, 0f, 1f, 1f)
        batch.end()

        shapes.projectionMatrix = camera.combined
        val inPlay = playBattle && !awaitingForce && mapReady()
        if (!mapReady()) {
            drawHud()
            return
        }
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        if (showRealm) paintRealm()
        if (inPlay && reach.isNotEmpty()) {
            val ground = tiles()
            shapes.color = Color(0.22f, 0.38f, 0.24f, 0.42f)
            for (hex in reach) {
                val cell = ground.at(hex.q, hex.r) ?: continue
                fillSquare(cell.x, worldY(cell.y), ground.size * 0.46f)
            }
        }
        shapes.end()
        batch.projectionMatrix = camera.combined
        batch.begin()
        paintMountains()
        paintPasses()
        paintCityMarks()
        batch.end()
        shapes.projectionMatrix = camera.combined
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        paintSites()
        if (inPlay) paintArmies()
        if (inPlay) paintFieldBands()
        paintCityBanners()
        if (inPlay) paintSupplyFlags()
        if (inPlay) paintFlashes()
        shapes.end()
        shapes.begin(ShapeRenderer.ShapeType.Line)
        Gdx.gl.glLineWidth(1f)
        val picked = selectedSite
        if (picked != null) {
            Gdx.gl.glLineWidth(2.8f)
            shapes.color = Color(0.55f, 0.12f, 0.08f, 0.95f)
            val mark = NationalOverview.MARK
            square(picked.x, worldY(picked.y), mark * 1.15f)
        }
        if (inPlay) outlineArmy()
        Gdx.gl.glLineWidth(1f)
        if (inPlay && preview.size >= 2) {
            val ground = tiles()
            shapes.color = Color(0.18f, 0.38f, 0.52f, 0.92f)
            for (i in 0 until preview.size - 1) {
                val from = ground.at(preview[i].q, preview[i].r) ?: continue
                val to = ground.at(preview[i + 1].q, preview[i + 1].r) ?: continue
                shapes.line(from.x, worldY(from.y), to.x, worldY(to.y))
            }
        }
        if (inPlay && path.size >= 2) {
            val ground = tiles()
            shapes.color = Color(0.55f, 0.12f, 0.08f, 0.95f)
            for (i in 0 until path.size - 1) {
                val from = ground.at(path[i].q, path[i].r) ?: continue
                val to = ground.at(path[i + 1].q, path[i + 1].r) ?: continue
                shapes.line(from.x, worldY(from.y), to.x, worldY(to.y))
            }
        }
        val ghostHex = ghost
        if (inPlay && ghostHex != null) {
            val cell = tiles().at(ghostHex.q, ghostHex.r)
            if (cell != null) {
                shapes.color = Color(0.45f, 0.16f, 0.12f, 0.9f)
                square(cell.x, worldY(cell.y), tiles().size * 0.42f)
            }
        }
        shapes.end()

        val sw = Gdx.graphics.width.toFloat()
        val sh = Gdx.graphics.height.toFloat()
        hudCamera.setToOrtho(false, sw, sh)
        hudCamera.update()
        batch.projectionMatrix = hudCamera.combined
        batch.begin()
        font.data.setScale(1f)
        drawLabels()
        drawWallLabels()
        if (inPlay) drawTroopTags()
        if (inPlay) drawFloatNotes()
        batch.end()

        drawHud()
    }

    private fun mapReady() = mapTexture != null && !awaitingMap && !bakeFailed

    private fun holdingInput() = awaitingForce || awaitingMap || bakeFailed || !mapReady() || finished() || briefing

    private fun finished(): Boolean {
        val state = campaign ?: return false
        return playBattle && !awaitingForce && Verdict.of(state) != Outcome.OPEN
    }

    private fun drawHud() {
        val sh = Gdx.graphics.height.toFloat()
        hudCamera.setToOrtho(false, Gdx.graphics.width.toFloat(), sh)
        hudCamera.update()
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.projectionMatrix = hudCamera.combined
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawHudChrome()
        drawMiniMapPaper()
        shapes.end()

        batch.projectionMatrix = hudCamera.combined
        batch.begin()
        drawPortrait()
        drawMiniMapThumb()
        if (!scene.inPlay && !holdingInput() && hasPick) drawPanelText()
        font.color = Color(0.16f, 0.12f, 0.08f, 1f)
        titleFont.color = Color(0.16f, 0.12f, 0.08f, 1f)
        val year = Hud.yearHud(sh, showScenario = !holdingInput())
        titleFont.data.setScale(scene.scale)
        titleFont.draw(batch, year.year.text, year.year.x, year.year.y)
        titleFont.data.setScale(1f)
        if (year.scenario != null) {
            font.data.setScale(scene.scale)
            font.draw(batch, year.scenario.text, year.scenario.x, year.scenario.y)
            font.data.setScale(1f)
        }
        val local = localMap
        if (local != null) {
            font.data.setScale(scene.scale)
            font.draw(batch, local.site.name, year.year.x, year.plate.y - 8f * scene.scale)
            font.data.setScale(1f)
        }
        if (scene.inPlay) drawBattleText()
        font.data.setScale(scene.scale)
        drawHudWords()
        drawMiniMapLabel()
        font.data.setScale(1f)
        batch.end()

        shapes.projectionMatrix = hudCamera.combined
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawMiniMapCities()
        shapes.end()
        shapes.begin(ShapeRenderer.ShapeType.Line)
        drawMiniMapView()
        shapes.end()
    }

    private fun drawHudWords() {
        val ink = Color(0.16f, 0.12f, 0.08f, 1f)
        val paper = Color(0.97f, 0.94f, 0.88f, 1f)
        for (button in scene.buttons) {
            font.color = when (tokenKind(button)) {
                TokenKind.MUTED -> Color(0.45f, 0.42f, 0.38f, 1f)
                TokenKind.LACQUER, TokenKind.INK -> paper
                TokenKind.WOOD -> if (primaryToken(button)) Color(0.32f, 0.14f, 0.08f, 1f) else ink
            }
            val sink = tokenSink(button)
            val lip = buttonLip(button)
            val faceBottom = button.y + lip - sink
            val faceTop = button.y + button.h - 1.5f * scene.scale
            layout.setText(font, button.label)
            font.draw(
                batch,
                button.label,
                button.x + (button.w - layout.width) / 2f,
                (faceBottom + faceTop + layout.height) / 2f,
            )
        }
        font.color = ink
        val title = scene.cityTitle
        if (title != null) drawWrapped(title)
        for (line in scene.lines) drawWrapped(line)
        val turn = scene.turnLine
        if (turn != null) drawWrapped(turn)
        val hint = scene.hint
        if (hint != null) drawWrapped(hint)
    }

    private fun drawWrapped(text: HudText) {
        layout.setText(font, text.text, font.color, text.wrapWidth, Align.left, true)
        font.draw(batch, layout, text.x, text.y)
    }

    /** 放大后才贴山峰。全图靠底图山影，避免被山钉满。 */
    private fun paintMountains() {
        if (!MountainView.stampsVisible(camera.zoom)) return
        batch.color = Color(0.40f, 0.36f, 0.28f, 0.86f)
        for ((index, peak) in Geo.peaks.withIndex()) {
            val texture = mountainTextures[index % mountainTextures.size]
            val width = MOUNTAIN_WIDTH * peak.scale
            val height = width * texture.height / texture.width.toFloat()
            batch.draw(
                texture,
                peak.x - width / 2f,
                worldY(peak.y) - height * 0.42f,
                width,
                height,
            )
        }
        batch.color = Color.WHITE
    }

    /** 关隘铺原来的山口城门图，按原图比例落在格子上。 */
    private fun passWidth(): Float = NationalOverview.MARK * 1.36f

    private fun siteDrawAt(site: Site): Pair<Float, Float> {
        val ground = atlas
        val board = grid
        if (ground != null && board != null) {
            val center = ground.hexOf(site.id)
            val cell = center?.let { board.at(it.q, it.r) }
            if (cell != null) return cell.x to cell.y
        }
        return site.x to site.y
    }

    private fun paintPasses() {
        val aspect = passTexture.height / passTexture.width.toFloat()
        for (site in sites) {
            if (site.kind != SiteKind.PASS) continue
            val at = siteDrawAt(site)
            val width = passWidth()
            val height = width * aspect
            val stock = campaign?.stocks?.get(site.id)
            val max = (stock?.wallMax ?: CityWorks.wallMax(site.kind, site.tier)).coerceAtLeast(1)
            val hp = stock?.walls?.firstOrNull() ?: max
            val drawW = if (hp > 0) width else width * 0.72f
            val drawH = if (hp > 0) height else height * 0.72f
            batch.draw(passTexture, at.first - drawW / 2f, worldY(at.second) - drawH / 2f, drawW, drawH)
        }
        batch.color = Color.WHITE
    }

    private fun drawWallLabels() {
        val site = selectedSite ?: return
        val ground = atlas ?: return
        val count = CityWorks.wallCount(site.kind)
        if (count == 0) return
        val marks = CityWorks.faces(ground.footprint(site.id), count)
        if (marks.isEmpty()) return
        val stock = campaign?.stocks?.get(site.id)
        font.color = Color(0.16f, 0.12f, 0.08f, 1f)
        font.data.setScale(0.85f)
        for (side in marks.map { it.side }.distinct()) {
            val group = marks.filter { it.side == side }
            var sx = 0f
            var sy = 0f
            var n = 0
            for (face in group) {
                val cell = tiles().at(face.q, face.r) ?: continue
                val half = tiles().size * 0.5f
                val point = when (face.edge) {
                    0 -> cell.x + half to cell.y
                    1 -> cell.x to cell.y + half
                    2 -> cell.x - half to cell.y
                    3 -> cell.x to cell.y - half
                    else -> cell.x to cell.y
                }
                val screen = project(point.first, point.second)
                sx += screen.x
                sy += screen.y
                n++
            }
            if (n == 0) continue
            val name = CityWorks.wallName(count, side)
            val hp = stock?.walls?.getOrNull(side)
            val text = if (hp != null && camera.zoom < 0.8f) "$name$hp" else name
            layout.setText(font, text)
            val x = sx / n
            val y = sy / n
            val left = when (side) {
                0 -> x + 16f
                2 -> x - layout.width - 16f
                else -> x - layout.width / 2f
            }
            val base = when {
                count == 1 -> y + layout.height + 14f
                side == 3 -> y + layout.height + 12f
                side == 1 -> y - 12f
                else -> y + layout.height / 2f
            }
            font.draw(batch, text, left, base)
        }
        font.data.setScale(1f)
    }

    private fun paintSites() {
        for (site in sites) {
            val tint = forceColor(campaign?.holds?.get(site.id)?.forceId ?: site.startForce)
            if (site.kind == SiteKind.CITY || site.kind == SiteKind.PASS) continue
            val at = siteDrawAt(site)
            drawSiteIcon(site.kind, at.first, worldY(at.second), NationalOverview.MARK, tint)
        }
    }

    private fun paintArmies() {
        val state = campaign ?: return
        for (band in state.bands) {
            if (!band.inside || !bandVisible(band)) continue
            val cell = tiles().at(band.q, band.r) ?: continue
            val tint = forceColor(band.forceId)
            MapMarks.garrison(shapes, cell.x, worldY(cell.y), tiles().size * 0.42f, tint)
        }
    }

    private fun outlineArmy() {
        val state = campaign ?: return
        val band = state.bands.find { it.id == selectedBandId } ?: return
        if (!bandVisible(band)) return
        val at = bandDrawAt(band) ?: return
        shapes.color = Color(0.97f, 0.93f, 0.78f, 0.98f)
        square(at.first, at.second, tiles().size * 0.48f)
    }

    /** 出征是一队俯视兵牌，后勤是一队俯视粮车。个数都按兵力每满 1000 一个，同格排开。 */
    private fun paintFieldBands() {
        val state = campaign ?: return
        val slot = tiles().size * 0.16f
        val pitch = tiles().size * 0.175f
        for (band in state.bands) {
            if (band.inside || !bandVisible(band)) continue
            val supply = band.supply
            if (!supply && band.soldiers <= 0) continue
            val at = bandDrawAt(band) ?: continue
            val spots = TroopMark.slots(TroopMark.marks(band))
            val minCol = spots.minOf { it.first }
            val maxCol = spots.maxOf { it.first }
            val maxRow = spots.maxOf { it.second }
            val totalW = (maxCol - minCol) * pitch + slot
            val totalH = maxRow * pitch + slot
            val left = at.first - totalW / 2f
            val top = at.second + tiles().size * 0.08f + totalH / 2f
            val tint = forceColor(band.forceId)
            for ((col, row) in spots) {
                val x = left + (col - minCol) * pitch + slot / 2f
                val y = top - row * pitch - slot / 2f
                if (supply) MapMarks.cart(shapes, x, y, slot) else MapMarks.troop(shapes, x, y, slot, tint, band.kind)
            }
        }
    }

    private fun soldiersAt(state: FieldState, attackerForce: String, q: Int, r: Int): Int {
        val field = state.bands.find { it.q == q && it.r == r && Diplomacy.wars(state, attackerForce, it.forceId) && !it.inside }
        if (field != null) return field.soldiers
        val siteId = atlas?.siteAt(q, r) ?: return 0
        return state.bands.filter { it.inside && it.siteId == siteId && Diplomacy.wars(state, attackerForce, it.forceId) }.sumOf { it.soldiers }
    }

    private fun skipFx() = battleDir != null || shotDir != null || xunDir != null

    private fun advanceFx(delta: Float) {
        fxClock += delta
        if (marches.entries.removeIf { it.value.done(fxClock) }) hear(Cue.MARCH)
        flashes.removeAll { !it.alive(fxClock) }
        notes.removeAll { !it.alive(fxClock) }
    }

    private fun finishFx() {
        if (marches.isNotEmpty()) hear(Cue.MARCH)
        marches.clear()
        flashes.clear()
        notes.clear()
    }

    private fun hear(cue: Cue) {
        sfx?.play(cue)
    }

    private fun hearBattle(before: List<String>) {
        val after = campaign?.log ?: return
        for (cue in Hear.cues(Hear.fresh(before, after))) hear(cue)
    }

    private fun startMarch(bandId: String, walked: List<Hex>) {
        if (skipFx() || walked.size < 2) return
        marches[bandId] = MarchAnim(bandId, walked, fxClock, MarchPath.duration(walked.size - 1))
    }

    private fun startEnemyMarches(before: Map<String, Hex>) {
        val state = campaign ?: return
        for (band in state.bands) {
            val from = before[band.id] ?: continue
            val to = Hex(band.q, band.r)
            if (from == to || band.inside) continue
            startMarch(band.id, MarchPath.between(tiles(), from, to))
        }
    }

    private fun flash(q: Int, r: Int, kind: FlashKind, note: String?) {
        if (skipFx()) return
        flashes += StrikeFlash(q, r, kind, fxClock)
        if (!note.isNullOrBlank()) notes += FloatNote(q, r, note, fxClock)
    }

    private fun paintFlashes() {
        for (flash in flashes) {
            val cell = tiles().at(flash.q, flash.r) ?: continue
            val fade = flash.fade(fxClock)
            shapes.color = when (flash.kind) {
                FlashKind.HIT -> Color(0.55f, 0.16f, 0.12f, 0.55f * fade)
                FlashKind.FIRE -> Color(0.72f, 0.38f, 0.16f, 0.55f * fade)
                FlashKind.FLOOD -> Color(0.22f, 0.42f, 0.62f, 0.55f * fade)
                FlashKind.NIGHT -> Color(0.10f, 0.10f, 0.14f, 0.55f * fade)
            }
            fillSquare(cell.x, worldY(cell.y), tiles().size * 0.46f)
        }
    }

    private fun drawFloatNotes() {
        font.data.setScale(0.9f)
        for (note in notes) {
            val cell = tiles().at(note.q, note.r) ?: continue
            val rise = note.rise(fxClock)
            val screen = projectWorld(cell.x, worldY(cell.y) + tiles().size * (0.2f + rise * 0.35f))
            font.color = Color(0.42f, 0.12f, 0.10f, 1f - rise * 0.35f)
            layout.setText(font, note.text)
            font.draw(batch, note.text, screen.x - layout.width / 2f, screen.y)
        }
        font.data.setScale(1f)
        font.color = Color(0.16f, 0.12f, 0.08f, 1f)
    }

    private fun bandDrawAt(band: Band): Pair<Float, Float>? {
        val march = marches[band.id]
        if (!skipFx() && march != null && !march.done(fxClock)) {
            return march.at(fxClock) { hex ->
                val cell = tiles().at(hex.q, hex.r) ?: return@at null
                cell.x to worldY(cell.y)
            }
        }
        if (RoadMarch.marching(band) || (!band.inside && (band.marchFrom != null || band.siteId != null))) {
            val at = RoadMarch.drawAt(state = campaign ?: return null, sites = sites, band = band)
            if (at != null) return at.first to worldY(at.second)
        }
        val cell = tiles().at(band.q, band.r) ?: return null
        return cell.x to worldY(cell.y)
    }

    /** 运粮车本身不着势力色，格左下角竖一面小旗，和出征的着色小人分开。 */
    private fun paintSupplyFlags() {
        val state = campaign ?: return
        val flagW = tiles().size * 0.10f
        val flagH = tiles().size * 0.16f
        for (band in state.bands) {
            if (!band.supply || band.inside || !bandVisible(band)) continue
            val at = bandDrawAt(band) ?: continue
            shapes.color = forceColor(band.forceId)
            shapes.rect(at.first - tiles().size * 0.42f, at.second - tiles().size * 0.42f, flagW, flagH)
        }
    }

    private fun drawSiteIcon(kind: SiteKind, cx: Float, cy: Float, s: Float, tint: Color) {
        when (kind) {
            SiteKind.PORT -> {
                MapMarks.port(shapes, cx, cy, s)
                shapes.color = tint
                shapes.rect(cx + s * 0.28f, cy + s * 0.18f, s * 0.12f, s * 0.10f)
            }
            SiteKind.CITY, SiteKind.PASS -> Unit
        }
    }

    /** 大城铺开占地，普通城同一座城图，只是更小。城墙画在图里，不再在外面另贴。 */
    private fun cityWidth(site: Site): Float = NationalOverview.MARK * if (site.tier <= 1) 2.55f else 1.7f

    private fun paintCityMarks() {
        val aspect = cityTexture.height / cityTexture.width.toFloat()
        for (site in sites) {
            if (site.kind != SiteKind.CITY) continue
            val at = siteDrawAt(site)
            val width = cityWidth(site)
            val height = width * aspect
            val wear = cityWear(site)
            batch.color = Color(1f, 1f - 0.22f * wear, 1f - 0.30f * wear, 1f)
            batch.draw(cityTexture, at.first - width / 2f, worldY(at.second) - height / 2f, width, height)
        }
        batch.color = Color.WHITE
    }

    private fun cityWear(site: Site): Float {
        val stock = campaign?.stocks?.get(site.id) ?: return 0f
        if (stock.walls.isEmpty() || stock.wallMax <= 0) return 0f
        val left = stock.walls.sum().toFloat() / stock.walls.size
        return (1f - left / stock.wallMax).coerceIn(0f, 1f)
    }

    private fun paintCityBanners() {
        for (site in sites) {
            if (site.kind != SiteKind.CITY && site.kind != SiteKind.PASS) continue
            val at = siteDrawAt(site)
            val cellX = at.first
            val cellY = at.second
            val width = if (site.kind == SiteKind.CITY) cityWidth(site) else passWidth()
            val height = width * if (site.kind == SiteKind.CITY) {
                cityTexture.height / cityTexture.width.toFloat()
            } else {
                passTexture.height / passTexture.width.toFloat()
            }
            val cx = cellX
            val cy = worldY(cellY)
            shapes.color = forceColor(campaign?.holds?.get(site.id)?.forceId ?: site.startForce)
            val bw = width * 0.045f
            val bh = height * 0.16f
            shapes.rect(cx - width * 0.30f, cy + height * 0.16f, bw, bh)
            if (site.kind == SiteKind.CITY) {
                shapes.rect(cx + width * 0.20f, cy + height * 0.20f, bw, bh)
            }
        }
    }

    private fun bandVisible(band: Band): Boolean {
        return !band.inside || battleDir != null || camera.zoom < 0.72f || band.siteId == selectedSite?.id
    }

    private fun fillSquare(cx: Float, cy: Float, half: Float) {
        shapes.rect(cx - half, cy - half, half * 2f, half * 2f)
    }

    private fun ownerOf(siteId: String): String? {
        val state = campaign
        if (state != null) return state.holds[siteId]?.forceId
        return byId[siteId]?.startForce
    }

    /** 地面铺一层很淡的势力色。按城关附近整块着色，无主近处不铺。 */
    private fun paintRealm() {
        val wash = realm ?: return
        val tiles = NationalOverview.WASH_TILES
        val step = 1f / tiles
        val half = step * 0.50f
        for (iy in 0 until tiles) {
            val y = (iy + 0.5f) * step
            for (ix in 0 until tiles) {
                val x = (ix + 0.5f) * step
                if (!Geo.landAt(x, y) || Geo.neighborAt(x, y)) continue
                val forceId = wash.forceAt(x, y, ::ownerOf) ?: continue
                val tint = forceColor(forceId)
                shapes.color = Color(tint.r, tint.g, tint.b, CityRealm.ALPHA)
                fillSquare(x, worldY(y), half)
            }
        }
    }

    private fun drawPanel() {
        drawPaper(HudRect(16f, 48f, 250f, 132f), scene.scale)
    }

    private fun drawHudChrome() {
        if (!scene.inPlay && !holdingInput() && hasPick) drawPanel()
        for (panel in scene.panels) drawPaper(panel, scene.scale)
        drawLoadBar()
        drawYearPlate()
        drawTurnPlate()
        for (button in scene.buttons) drawToken(button)
        drawCaptionBacking()
    }

    private fun drawYearPlate() {
        val year = Hud.yearHud(Gdx.graphics.height.toFloat(), showScenario = !holdingInput())
        drawPaper(year.plate, scene.scale)
    }

    private fun drawTurnPlate() {
        val turn = scene.turnLine ?: return
        val scale = scene.scale
        val width = (turn.text.length * 22f * scale + 28f).coerceAtMost(turn.wrapWidth + 16f * scale)
        drawPaper(HudRect(turn.x - 10f * scale, turn.y - 12f * scale, width, 36f * scale), scale)
    }

    private fun drawLoadBar() {
        if (!awaitingMap || bakeFailed) return
        val panel = scene.panels.firstOrNull() ?: return
        val track = Hud.loadTrack(panel, scene.scale)
        shapes.color = Color(0.78f, 0.70f, 0.58f, 1f)
        shapes.rect(track.x, track.y, track.w, track.h)
        shapes.color = Color(0.55f, 0.22f, 0.16f, 1f)
        shapes.rect(track.x, track.y, track.w * Hud.loadFill(fxClock), track.h)
    }

    private fun drawPaper(panel: HudRect, scale: Float) {
        if (panel.w < 8f || panel.h < 8f) return
        val x = panel.x
        val y = panel.y
        val w = panel.w
        val h = panel.h
        val dock = h < 80f * scale
        if (x > 2f || y > 2f) {
            shapes.color = Color(0.14f, 0.09f, 0.05f, 0.22f)
            shapes.rect(x + 5f * scale, y - 6f * scale, w, h)
        }
        shapes.color = Color(0.965f, 0.932f, 0.868f, Hud.PANEL_ALPHA)
        shapes.rect(x, y, w, h)
        shapes.color = Color(0.90f, 0.84f, 0.74f, 0.38f)
        shapes.rect(x, y, w, h * 0.18f)
        if (!dock && h > 90f * scale && w > 70f * scale) {
            shapes.color = Color(0.62f, 0.18f, 0.14f, 0.88f)
            shapes.rect(x, y, (5f * scale).coerceAtLeast(3f), h)
        }
        val rim = (2.2f * scale).coerceAtLeast(1.6f)
        val inset = if (dock) 4f * scale else 7f * scale
        frame(x, y, w, h, rim, Color(0.22f, 0.14f, 0.09f, 1f))
        if (w > inset * 3f && h > inset * 3f) {
            frame(x + inset, y + inset, w - inset * 2f, h - inset * 2f, 1.4f, Color(0.72f, 0.55f, 0.28f, 0.78f))
        }
        cornerMarks(x + 3f * scale, y + 3f * scale, w - 6f * scale, h - 6f * scale, scale, Color(0.55f, 0.16f, 0.12f, 0.92f))
    }

    private fun drawToken(button: HudButton) {
        val scale = scene.scale
        val kind = tokenKind(button)
        val primary = primaryToken(button)
        val lip = buttonLip(button)
        val sink = tokenSink(button)
        val held = button.enabled && button.id == heldButton && pointerOn(button)
        val hover = button.enabled && button.id == hoverButton && !held
        val pulse = pressPulse[button.id] ?: 0f
        val x = button.x
        val y = button.y
        val w = button.w
        val h = button.h
        if (kind != TokenKind.MUTED) {
            val drop = (4.5f * scale - sink * 0.4f).coerceAtLeast(1.2f)
            shapes.color = Color(0.12f, 0.08f, 0.05f, if (held) 0.14f else 0.30f)
            shapes.rect(x + 2f * scale, y - drop, w, h)
        }
        shapes.color = when (kind) {
            TokenKind.MUTED -> Color(0.58f, 0.54f, 0.48f, 1f)
            TokenKind.LACQUER -> Color(0.38f, 0.10f, 0.08f, 1f)
            TokenKind.INK -> Color(0.16f, 0.12f, 0.09f, 1f)
            TokenKind.WOOD -> if (primary) Color(0.42f, 0.22f, 0.10f, 1f) else Color(0.34f, 0.22f, 0.12f, 1f)
        }
        shapes.rect(x, y, w, h)
        val faceY = y + lip - sink
        val faceH = (h - lip).coerceAtLeast(8f)
        shapes.color = when (kind) {
            TokenKind.MUTED -> Color(0.78f, 0.75f, 0.70f, 1f)
            TokenKind.LACQUER -> if (held) Color(0.42f, 0.12f, 0.10f, 1f) else Color(0.58f, 0.18f, 0.14f, 1f)
            TokenKind.INK -> if (held) Color(0.22f, 0.16f, 0.12f, 1f) else Color(0.28f, 0.20f, 0.14f, 1f)
            TokenKind.WOOD -> when {
                held -> Color(0.78f, 0.66f, 0.46f, 1f)
                hover -> Color(1f, 0.97f, 0.90f, 1f)
                primary -> Color(0.96f, 0.88f, 0.68f, 1f)
                else -> Color(0.96f, 0.91f, 0.80f, 1f)
            }
        }
        shapes.rect(x + 1.5f * scale, faceY, w - 3f * scale, faceH - 1.5f * scale)
        if (kind != TokenKind.MUTED && !held) {
            shapes.color = when (kind) {
                TokenKind.LACQUER -> Color(0.82f, 0.38f, 0.30f, 0.55f)
                TokenKind.INK -> Color(0.55f, 0.42f, 0.28f, 0.45f)
                else -> Color(1f, 0.98f, 0.93f, 0.72f)
            }
            val sheenH = (4f * scale).coerceAtLeast(2f)
            shapes.rect(x + 4f * scale, faceY + faceH - sheenH - 3f * scale, w - 8f * scale, sheenH)
        }
        if (pulse > 0f && kind != TokenKind.MUTED) {
            val alpha = (pulse / Hud.PRESS_SECONDS).coerceIn(0f, 1f) * 0.42f
            shapes.color = Color(1f, 0.90f, 0.55f, alpha)
            shapes.rect(x + 3f * scale, faceY + 2f * scale, w - 6f * scale, faceH - 4f * scale)
        }
        val rim = when {
            kind == TokenKind.MUTED -> Color(0.42f, 0.38f, 0.34f, 1f)
            kind == TokenKind.LACQUER || primary || hover -> Color(0.84f, 0.68f, 0.32f, 1f)
            else -> Color(0.28f, 0.18f, 0.10f, 1f)
        }
        frame(x, y, w, h, (2f * scale).coerceAtLeast(1.4f), rim)
        if (w > 18f && h > 18f) {
            frame(
                x + 4f * scale,
                faceY + 3f * scale,
                w - 8f * scale,
                faceH - 7f * scale,
                1.2f,
                if (kind == TokenKind.WOOD) Color(0.70f, 0.52f, 0.26f, if (hover) 0.95f else 0.62f)
                else Color(0.86f, 0.72f, 0.38f, 0.80f),
            )
        }
        if (kind != TokenKind.MUTED) {
            cornerMarks(
                x + 5f * scale,
                faceY + 4f * scale,
                w - 10f * scale,
                faceH - 9f * scale,
                scale * 0.72f,
                Color(0.62f, 0.18f, 0.12f, 0.85f),
            )
        }
    }

    private fun frame(x: Float, y: Float, w: Float, h: Float, thick: Float, color: Color) {
        if (w <= thick * 2f || h <= thick * 2f) return
        shapes.color = color
        shapes.rect(x, y, w, thick)
        shapes.rect(x, y + h - thick, w, thick)
        shapes.rect(x, y, thick, h)
        shapes.rect(x + w - thick, y, thick, h)
    }

    private fun cornerMarks(x: Float, y: Float, w: Float, h: Float, scale: Float, color: Color) {
        val len = (11f * scale).coerceAtMost(w * 0.22f).coerceAtMost(h * 0.22f)
        val thick = (2.1f * scale).coerceAtLeast(1.3f)
        if (len < thick * 2f || w < len * 2f || h < len * 2f) return
        shapes.color = color
        shapes.rect(x, y, len, thick)
        shapes.rect(x, y, thick, len)
        shapes.rect(x + w - len, y, len, thick)
        shapes.rect(x + w - thick, y, thick, len)
        shapes.rect(x, y + h - thick, len, thick)
        shapes.rect(x, y + h - len, thick, len)
        shapes.rect(x + w - len, y + h - thick, len, thick)
        shapes.rect(x + w - thick, y + h - len, thick, len)
    }

    private enum class TokenKind { WOOD, LACQUER, INK, MUTED }

    private fun tokenKind(button: HudButton): TokenKind {
        if (!button.enabled) return TokenKind.MUTED
        if (button.id == "ink" || button.id == "wash" || button.id == "seal") {
            if (buttonActive(button)) return TokenKind.INK
        }
        if (buttonActive(button)) return TokenKind.LACQUER
        return TokenKind.WOOD
    }

    private fun primaryToken(button: HudButton) = button.id == "turn" || button.id == "city-go"

    private fun buttonLip(button: HudButton): Float =
        (button.h * 0.18f).coerceIn(5f * scene.scale, 11f * scene.scale)

    private fun tokenSink(button: HudButton): Float {
        if (!button.enabled) return 0f
        val pressing = button.id == heldButton && pointerOn(button)
        val hovering = button.id == hoverButton && !pressing
        return Hud.buttonSink(buttonLip(button), scene.scale, pressing, hovering, pressPulse[button.id] ?: 0f)
    }

    private fun pointerOn(button: HudButton): Boolean {
        val yUp = (Gdx.graphics.height - Gdx.input.y).toFloat()
        val x = Gdx.input.x.toFloat()
        return x >= button.x && x <= button.x + button.w && yUp >= button.y && yUp <= button.y + button.h
    }

    private fun buttonAt(screenX: Int, screenY: Int): HudButton? {
        val yUp = (Gdx.graphics.height - screenY).toFloat()
        val x = screenX.toFloat()
        return scene.buttons.firstOrNull { button ->
            x >= button.x && x <= button.x + button.w && yUp >= button.y && yUp <= button.y + button.h
        }
    }

    private fun decayPress() {
        if (pressPulse.isEmpty()) return
        val dt = Gdx.graphics.deltaTime.coerceAtMost(0.05f)
        val entries = pressPulse.entries.iterator()
        while (entries.hasNext()) {
            val entry = entries.next()
            val left = entry.value - dt
            if (left <= 0f) entries.remove() else entry.setValue(left)
        }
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

    private fun drawCaptionBacking() {
        if (caption.isEmpty()) return
        font.data.setScale(1f)
        layout.setText(font, caption)
        val w = layout.width + 36f
        val x = (Gdx.graphics.width - w) / 2f
        val y = Gdx.graphics.height - 118f
        drawPaper(HudRect(x, y - 8f, w, 40f), scene.scale)
    }

    private fun drawBattleText() {
        val state = campaign ?: return
        val slot = scene.logSlot ?: return
        font.data.setScale(scene.scale)
        font.color = Color(0.15f, 0.11f, 0.08f, 1f)
        battleNotes = BattleLog.sync(battleNotes, state.log, state.season) { text -> BattleLog.locate(text, sites, atlas ?: return@sync null) }
        if (logSeen != state.log.size) {
            if (logSeen >= 0 && state.log.size > logSeen) logScroll = 0
            logSeen = state.log.size
        }
        val lines = ArrayList<BattleNote>()
        lines += BattleLog.shown(battleNotes, logSeason)
        logHits = emptyList()
        if (lines.isEmpty()) return
        val filter = scene.buttons.find { it.id == "log-season" }
        val hintBottom = (filter?.y ?: (slot.y + slot.h)) - 6f * scene.scale
        val bottom = slot.y + 6f * scene.scale
        if (hintBottom <= bottom) return
        val newest = (lines.size - 1 - logScroll).coerceIn(0, lines.lastIndex)
        val shown = ArrayList<Triple<BattleNote, Float, Float>>()
        var used = 0f
        var index = newest
        while (index >= 0) {
            layout.setText(font, lines[index].text, font.color, slot.w - 24f * scene.scale, Align.left, true)
            val height = layout.height + 4f * scene.scale
            if (used + height > hintBottom - bottom) break
            shown += Triple(lines[index], height, 0f)
            used += height
            index--
        }
        var y = bottom + used
        val hits = ArrayList<Pair<HudRect, BattleNote>>()
        for (triple in shown.asReversed()) {
            layout.setText(font, triple.first.text, font.color, slot.w - 24f * scene.scale, Align.left, true)
            font.draw(batch, layout, slot.x + 12f * scene.scale, y)
            hits += HudRect(slot.x, y - layout.height, slot.w, triple.second) to triple.first
            y -= triple.second
        }
        logHits = hits
        if (caption.isNotEmpty()) {
            font.data.setScale(1f)
            layout.setText(font, caption)
            val x = (Gdx.graphics.width - layout.width) / 2f
            font.draw(batch, caption, x, Gdx.graphics.height - 92f)
            font.data.setScale(scene.scale)
        }
    }

    private fun cityFacts(state: FieldState, site: Site): List<String> {
        val owner = Names.forceOf(state.holds[site.id]?.forceId)
        val stock = state.stocks[site.id]
        val lines = ArrayList<String>()
        lines += "所属 $owner"
        lines += "人口 ${stock?.population ?: 0}    粮草 ${stock?.food ?: 0}"
        lines += "金钱 ${stock?.gold ?: 0}    士兵 ${stock?.soldiers ?: 0}"
        lines += "治安 ${stock?.order ?: 0}"
        if (stock == null || stock.walls.isEmpty()) {
            lines += "城墙 无"
        } else if (stock.walls.size == 1) {
            lines += "城墙 关墙${stock.walls[0]}"
        } else {
            lines += "城墙 东${stock.walls[0]} 南${stock.walls[1]}"
            lines += "城墙 西${stock.walls[2]} 北${stock.walls[3]}"
        }
        lines += "设施 农田${stock?.farm ?: 0} 市场${stock?.market ?: 0}"
        lines += "设施 兵营${stock?.barracks ?: 0} 工坊${stock?.workshop ?: 0}"
        val guard = state.bands.filter { it.inside && it.siteId == site.id && it.soldiers > 0 }
        if (guard.isEmpty()) lines += "守将 无"
        else {
            val chief = guard.maxBy { it.soldiers }
            val name = chief.leaderId?.let { state.fighters[it]?.name } ?: "守军"
            lines += "守将$name、兵力${guard.sumOf { it.soldiers }}"
        }
        if (state.holds[site.id]?.forceId == state.humanId) {
            lines += Diplomacy.notes(state, state.humanId)
            lines += Tech.notes(state, state.humanId)
        }
        return lines
    }

    private fun officerFacts(state: FieldState, site: Site): List<String> {
        val people = CityOrder.present(state, site.id, state.humanId)
        if (people.isEmpty()) return listOf("在城武将 无")
        val shown = viewedOfficer?.let { id -> people.find { it.id == id } }
        if (shown != null) return Season.card(shown)
        val lines = ArrayList<String>()
        lines += "点一名将领看属性"
        for (fighter in people) {
            lines += "${fighter.name} 统${fighter.lead} 武${fighter.war} 智${fighter.intellect}"
            lines += "政${fighter.politics} 魅${fighter.charm} 忠诚${fighter.loyaltyScore}"
        }
        return lines
    }

    private fun unitFacts(state: FieldState, band: Band): List<String> {
        val place = when {
            RoadMarch.marching(band) -> {
                val dest = band.marchTo?.let { byId[it]?.name } ?: band.marchTo
                "路上，去$dest，还剩${band.marchLeft}旬"
            }
            band.siteId != null -> byId[band.siteId]?.name?.let { name -> if (band.inside) "在$name" else name }
                ?: "${band.q},${band.r}"
            else -> "${band.q},${band.r}"
        }
        if (band.supply) {
            val who = band.leaderId?.let { state.fighters[it]?.name } ?: "无"
            return listOf(
                "民夫 ${band.laborers}",
                "兵马 ${band.escorts}",
                "粮草 ${band.food}",
                "将领 $who",
                "位置 $place",
            )
        }
        val fighter = band.leaderId?.let { state.fighters[it] }
        return listOf(
            "兵力 ${band.soldiers}",
            "士气 ${band.morale}",
            "统率 ${fighter?.lead ?: 0}",
            "位置 $place",
        )
    }

    private fun officerName(state: FieldState, band: Band): String =
        band.leaderId?.let { state.fighters[it]?.name } ?: "守军"

    private fun drawTroopTags() {
        val state = campaign ?: return
        val cellPx = tiles().size * Gdx.graphics.width / (camera.viewportWidth * camera.zoom.coerceAtLeast(0.01f))
        font.data.setScale((cellPx / 160f).coerceIn(0.45f, 0.8f))
        font.color = Color(0.12f, 0.09f, 0.07f, 1f)
        for (token in state.bands) {
            if (token.inside) continue
            if (!token.supply && token.soldiers <= 0) continue
            val at = bandDrawAt(token) ?: continue
            val label = if (token.supply) "后勤" else officerName(state, token)
            layout.setText(font, label)
            val screen = projectWorld(at.first + tiles().size * 0.44f, at.second + tiles().size * 0.44f)
            val x = screen.x
            val y = screen.y
            font.draw(batch, label, x - layout.width, y + layout.height)
        }
        font.data.setScale(1f)
    }

    private fun renderBattleFrame() {
        if (reel.isEmpty()) reel = FieldPlay.reel(campaign ?: return, atlas ?: return)
        if (shotIndex >= reel.size) {
            Gdx.app.exit()
            return
        }
        val frame = reel[shotIndex]
        campaign = frame.state
        path = frame.path
        ghost = frame.ghost
        reach = frame.reach
        caption = frame.caption
        val cell = tiles().at(frame.focus.q, frame.focus.r)
        if (cell != null) {
            camera.position.set(cell.x, worldY(cell.y), 0f)
            camera.zoom = 0.28f
            clampCamera()
            camera.update()
        }
        layoutButtons()
        draw()
        saveShot(frame.file, battleDir)
        shotIndex++
    }

    private fun refreshReach() {
        reach = emptySet()
    }

    private fun clearPreview() {
        preview = emptyList()
        previewCost = null
        previewLeft = null
    }

    private fun hoverMarch(screenX: Int, screenY: Int) {
        clearPreview()
        if (!playBattle || holdingInput()) return
        val state = campaign ?: return
        val map = atlas ?: return
        val band = state.bands.find { it.id == selectedBandId && it.forceId == state.humanId } ?: return
        if (!NationalOverview.SHOW_GRID) return
        cursor.set(screenX.toFloat(), screenY.toFloat(), 0f)
        camera.unproject(cursor)
        val cell = tiles().atWorld(cursor.x, 1f - cursor.y) ?: return
        val dest = Hex(cell.q, cell.r)
        if (dest !in reach) return
        val route = FieldRules.route(state, band, dest, map) ?: return
        preview = route.path
        previewCost = route.cost
        previewLeft = (FieldRules.moveBudget(band) - route.cost).coerceAtLeast(0)
    }

    private fun stampLast(hex: Hex) {
        val state = campaign ?: return
        val map = atlas
        battleNotes = BattleLog.sync(battleNotes, state.log, state.season) { text ->
            if (map == null) null else BattleLog.locate(text, sites, map)
        }
        if (battleNotes.isEmpty()) return
        battleNotes = battleNotes.dropLast(1) + battleNotes.last().copy(hex = hex)
    }

    private fun lookAtHex(hex: Hex) {
        val cell = tiles().at(hex.q, hex.r) ?: return
        camera.position.set(cell.x, worldY(cell.y), 0f)
        camera.zoom = cityZoom
        clampCamera()
        camera.update()
    }

    private fun bandAt(screenX: Int, screenY: Int): Band? {
        val state = campaign ?: return null
        val yUp = Gdx.graphics.height - screenY
        var best: Band? = null
        var bestD = Float.MAX_VALUE
        for (band in state.bands) {
            if (band.inside) continue
            if (!band.supply && band.soldiers <= 0) continue
            val at = bandDrawAt(band) ?: continue
            val dataY = 1f - at.second
            val (cx, cy) = screenOf(at.first, dataY)
            val (rx, _) = screenOf(at.first + NationalOverview.MARK * 0.5f, dataY)
            val (_, uy) = screenOf(at.first, dataY - NationalOverview.MARK * 0.5f)
            val halfX = kotlin.math.abs(rx - cx)
            val halfY = kotlin.math.abs(uy - cy)
            val dx = screenX - cx
            val dy = yUp - cy
            if (kotlin.math.abs(dx) > halfX || kotlin.math.abs(dy) > halfY) continue
            val distance = hypot(dx, dy)
            if (distance < bestD) {
                best = band
                bestD = distance
            }
        }
        return best
    }

    private fun screenOf(dataX: Float, dataY: Float): Pair<Float, Float> {
        cursor.set(dataX, worldY(dataY), 0f)
        camera.project(cursor)
        return cursor.x to cursor.y
    }

    private fun selectBand(band: Band) {
        val state = campaign ?: return
        selectedBandId = band.id
        selectedSite = null
        menuSiteId = null
        cityMenu = null
        closeCityOrder()
        inspected = true
        commandOpen = band.forceId == state.humanId && !band.leaderId.isNullOrBlank()
        hasPick = true
        terrainPoint = ""
        refreshReach()
        clearPreview()
    }

    private fun moveBand(cell: HexCell): Boolean {
        val state = campaign ?: return false
        val map = atlas ?: return false
        val selected = state.bands.find { it.id == selectedBandId && it.forceId == state.humanId } ?: return false
        if (Hex(cell.q, cell.r) !in reach) return false
        val from = Hex(selected.q, selected.r)
        val beforeLog = state.log
        campaign = FieldRules.move(state, selected.id, cell.q, cell.r, map)
        hearBattle(beforeLog)
        val walked = MarchPath.between(tiles(), from, Hex(cell.q, cell.r))
        path = walked
        ghost = from
        startMarch(selected.id, walked)
        cityMenu = null
        commandOpen = false
        refreshReach()
        clearPreview()
        stampLast(Hex(cell.q, cell.r))
        return true
    }

    private fun attack(band: Band, q: Int, r: Int, members: List<String>) {
        val state = campaign ?: return
        val map = atlas ?: return
        if (RoadMarch.refuseNationalWall(map, q, r) && state.bands.none { !it.inside && it.q == q && it.r == r && Diplomacy.wars(state, band.forceId, it.forceId) }) {
            campaign = state.note(RoadMarch.NATIONAL_WALL)
            return
        }
        val named = members.firstOrNull() ?: ""
        val tactic = nextTactic
        val siege = nextSiege
        nextTactic = Tactic.NORMAL
        nextSiege = false
        val before = soldiersAt(state, band.forceId, q, r)
        val beforeLog = state.log
        campaign = FieldRules.strike(state, band.id, q, r, named, map, tactic, siege = siege)
        hearBattle(beforeLog)
        path = listOf(Hex(band.q, band.r), Hex(q, r))
        ghost = null
        val after = campaign?.let { soldiersAt(it, band.forceId, q, r) } ?: 0
        val lost = (before - after).coerceAtLeast(0)
        flash(q, r, FlashKind.HIT, if (lost > 0) "减兵 $lost" else null)
        refreshReach()
        stampLast(Hex(q, r))
    }

    private fun castScheme(band: Band, q: Int, r: Int) {
        val state = campaign ?: return
        val map = atlas ?: return
        val scheme = nextScheme ?: return
        val beforeLog = state.log
        val acted = FieldRules.scheme(state, band.id, q, r, scheme, map, onPass(band))
        val spent = acted.bands.find { it.id == band.id }?.acted == true
        if (spent) nextScheme = null
        campaign = acted
        hearBattle(beforeLog)
        path = listOf(Hex(band.q, band.r), Hex(q, r))
        ghost = null
        val kind = when (scheme) {
            Scheme.FIRE -> FlashKind.FIRE
            Scheme.FLOOD -> FlashKind.FLOOD
            Scheme.NIGHT -> FlashKind.NIGHT
            Scheme.AMBUSH -> FlashKind.HIT
        }
        flash(q, r, kind, null)
        refreshReach()
        stampLast(Hex(q, r))
    }

    private fun onPass(band: Band): Boolean {
        val id = atlas?.siteAt(band.q, band.r) ?: return false
        return byId[id]?.kind == SiteKind.PASS
    }

    private fun attackRange(band: Band): Int = if (band.kind == TroopKind.BOW) 2 else 1

    private fun renderXun() {
        if (!xunDrawn) {
            val state = campaign
            val map = atlas
            if (state != null && map != null) campaign = Season.rehearse(state, sites, map)
            xunDrawn = true
        }
        draw()
        saveShot("xun.png", xunDir)
        Gdx.app.exit()
    }

    private fun focusOfficer(): String? {
        rosterId?.let { return it }
        val state = campaign ?: return null
        val band = state.bands.find { it.id == selectedBandId && it.forceId == state.humanId }
        return band?.leaderId
    }

    private fun pressSeason(id: String) {
        val state = campaign ?: return
        val site = selectedSite?.id ?: state.holds.values.firstOrNull { it.forceId == state.humanId }?.siteId
        campaign = when (id) {
            "train" -> assign(state, Practice.WAR)
            "govern" -> assign(state, Practice.POLITICS)
            "explore" -> assign(state, Practice.INTELLECT)
            "envoy" -> state.note("先点一名在城武将，再点执行。")
            "recruit" -> cityAct(state, site) { Season.recruit(state, it) }
            "calm" -> state.note("先点一名在城武将，再点执行。")
            "drill" -> cityAct(state, site) { Season.drill(state, it) }
            "build" -> cityAct(state, site) {
                val kind = Facility.entries[facilityPick % Facility.entries.size]
                facilityPick++
                Season.build(state, it, kind)
            }
            "craft" -> cityAct(state, site) { Season.craft(state, it) }
            "tech" -> {
                techPick = true
                state.note("先点一项。")
            }
            "haul" -> cityAct(state, site) { Season.transport(state, it, Season.linksOf(sites)) }
            "stock" -> cityAct(state, site) { Season.prepareSiege(state, it) }
            "equip" -> {
                val who = focusOfficer()
                if (site == null || who == null) state.copy(log = (state.log + "先选城，再在名册里点人。").takeLast(FieldRules.LOG_KEEP))
                else Season.equip(state, site, who)
            }
            "search" -> Season.search(state)
            "employ" -> {
                val who = focusOfficer()
                val wild = Season.roster(state, RosterFilter.WILD, null).firstOrNull { it.city != null && state.holds[it.city]?.forceId == state.humanId }
                if (who == null || wild == null) state.copy(log = (state.log + "先点一名自己的人，城里也要有在野武将。").takeLast(FieldRules.LOG_KEEP))
                else Season.employ(state, wild.id, who)
            }
            "save" -> {
                Season.save(state)
                state.copy(log = (state.log + "第 ${state.season} 旬存档了。").takeLast(FieldRules.LOG_KEEP))
            }
            "load" -> {
                try {
                    val loaded = Season.load(sites = sites)
                    restoreLocal(loaded)
                    loaded.copy(log = (loaded.log + "读档回到第 ${loaded.season} 旬。").takeLast(FieldRules.LOG_KEEP))
                } catch (_: Exception) {
                    state.copy(log = (state.log + "没有存档。").takeLast(FieldRules.LOG_KEEP))
                }
            }
            "roster" -> openRoster(state)
            "find" -> findRoster(state)
            "next" -> pageRoster(state)
            else -> state
        }
    }

    private fun assign(state: FieldState, practice: Practice): FieldState {
        val site = selectedSite?.id
        if (site != null && state.holds[site]?.forceId != state.humanId) {
            return state.copy(log = (state.log + "这不是自己的城。").takeLast(FieldRules.LOG_KEEP))
        }
        val focused = focusOfficer()?.takeIf { state.fighters[it]?.forceId == state.humanId }
        val who = focused ?: officerInCity(state, practice)
            ?: return state.copy(log = (state.log + "这座城里没有能安排的人。").takeLast(FieldRules.LOG_KEEP))
        return Season.assign(state, who, practice)
    }

    private fun officerInCity(state: FieldState, practice: Practice): String? {
        val site = selectedSite?.id ?: return null
        if (state.holds[site]?.forceId != state.humanId) return null
        return state.fighters.values
            .filter { it.alive && it.forceId == state.humanId && it.city == site && it.captiveOf == null && !it.acted }
            .maxByOrNull {
                when (practice) {
                    Practice.WAR -> it.war
                    Practice.POLITICS -> it.politics
                    Practice.INTELLECT -> it.intellect
                    Practice.CHARM -> it.charm
                    Practice.LEAD -> it.lead
                }
            }
            ?.id
    }

    private fun cityAct(state: FieldState, site: String?, action: (String) -> FieldState): FieldState {
        if (site == null) return state.copy(log = (state.log + "先点一座自己的城。").takeLast(FieldRules.LOG_KEEP))
        return action(site)
    }

    private fun rosterScopeCount() = 4 + Opening.seats.size

    private fun rosterTitle(): String = when (rosterFilter) {
        0 -> "本势力"
        1 -> "这座城"
        2 -> "在野"
        3 -> "各方"
        else -> Names.forceOf(Opening.seats[rosterFilter - 4].forceId)
    }

    private fun rosterPeople(state: FieldState): List<Fighter> {
        val city = rosterCity ?: if (rosterFilter == 1) selectedSite?.id else null
        val force = when {
            rosterFilter == 0 -> state.humanId
            rosterFilter >= 4 -> Opening.seats[rosterFilter - 4].forceId
            else -> null
        }
        val filter = when (rosterFilter) {
            1 -> RosterFilter.CITY
            2 -> RosterFilter.WILD
            3 -> RosterFilter.ALL
            else -> RosterFilter.FORCE
        }
        return Season.roster(state, filter, city, rosterQuery, force)
    }

    private fun rosterHead(list: List<Fighter>): String {
        val city = rosterCity?.let { byId[it]?.name }
        val bits = ArrayList<String>()
        bits += rosterTitle()
        if (city != null) bits += city
        if (rosterQuery.isNotEmpty()) bits += "查找$rosterQuery"
        return "名册：${bits.joinToString("，")}，共 ${list.size} 人。"
    }

    private fun openRoster(state: FieldState): FieldState {
        rosterOpen = true
        rosterFilter = (rosterFilter + 1) % rosterScopeCount()
        rosterCity = null
        val list = rosterPeople(state)
        rosterId = list.firstOrNull()?.id ?: rosterId
        if (list.isEmpty()) return state.copy(log = (state.log + "这一栏没有人。").takeLast(FieldRules.LOG_KEEP))
        return showCard(state, rosterHead(list))
    }

    private fun findRoster(state: FieldState): FieldState {
        rosterOpen = true
        Gdx.input.getTextInput(object : Input.TextInputListener {
            override fun input(text: String?) {
                Gdx.app.postRunnable { applyRosterLook(text.orEmpty()) }
            }

            override fun canceled() {}
        }, "查找", rosterQuery, "名字、城或势力")
        return state
    }

    private fun applyRosterLook(text: String) {
        val state = campaign ?: return
        val cities = sites.associate { it.name to it.id }
        val force = Names.force.entries.find { it.value == text.trim() }?.key
        val look = Season.lookup(text, cities)
        when {
            look.clear -> {
                rosterQuery = ""
                rosterCity = null
            }
            look.cityId != null -> {
                rosterQuery = ""
                rosterCity = look.cityId
            }
            force != null -> {
                rosterQuery = ""
                rosterCity = null
                rosterFilter = 4 + Opening.seats.indexOfFirst { it.forceId == force }.coerceAtLeast(0)
            }
            else -> rosterQuery = look.query
        }
        val list = rosterPeople(state)
        rosterId = list.firstOrNull()?.id
        campaign = when {
            list.isEmpty() && rosterQuery.isNotEmpty() -> state.copy(log = (state.log + "没有叫这个名字的人。").takeLast(FieldRules.LOG_KEEP))
            list.isEmpty() -> state.copy(log = (state.log + "这一栏没有人。").takeLast(FieldRules.LOG_KEEP))
            else -> showCard(state, rosterHead(list))
        }
        layoutButtons()
    }

    private fun pageRoster(state: FieldState): FieldState {
        rosterOpen = true
        val list = rosterPeople(state)
        if (list.isEmpty()) return state.copy(log = (state.log + "这一栏没有人。").takeLast(FieldRules.LOG_KEEP))
        val index = list.indexOfFirst { it.id == rosterId }
        rosterId = list[(index + 1).mod(list.size)].id
        return showCard(state, "名册 ${index + 2}/${list.size}。")
    }

    private fun showCard(state: FieldState, head: String): FieldState {
        val fighter = rosterId?.let { state.fighters[it] }
        val lines = listOf(head) + (fighter?.let { Season.card(it) } ?: emptyList())
        return lines.fold(state) { acc, line -> acc.copy(log = (acc.log + line).takeLast(FieldRules.LOG_KEEP)) }
    }

    private fun rosterFacts(state: FieldState): List<String> {
        val list = rosterPeople(state)
        if (list.isEmpty()) return listOf(if (rosterQuery.isNotEmpty()) "没有叫这个名字的人。" else "这一栏没有人。")
        val fighter = rosterId?.let { id -> list.find { it.id == id } } ?: list.first()
        return listOf(rosterHead(list)) + Season.card(fighter)
    }

    private fun focusedPortrait(
        state: FieldState?,
        band: Band?,
        showRoster: Boolean,
        showOfficers: Boolean,
    ): String? {
        if (state == null) return null
        if (band != null) return band.leaderId
        if (showRoster) {
            val list = rosterPeople(state)
            if (list.isEmpty()) return null
            return rosterId?.takeIf { id -> list.any { it.id == id } } ?: list.first().id
        }
        if (showOfficers) return viewedOfficer ?: cityPick
        if (pactOfficer != null) return pactOfficer
        return cityPick
    }

    private fun drawPortrait() {
        val slot = scene.portraitSlot ?: return
        val state = campaign ?: return
        val id = portraitOfficer ?: return
        val fighter = state.fighters[id] ?: return
        val path = Portraits.path(fighter)
        val texture = portraitTextures.getOrPut(path) {
            val file = Gdx.files.internal(path)
            val fallback = Gdx.files.internal("portraits/${Portraits.fallback(fighter)}.jpg")
            Texture(if (file.exists()) file else fallback).also {
                it.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            }
        }
        batch.draw(texture, slot.x, slot.y, slot.w, slot.h)
    }

    private fun rosterNames(state: FieldState): List<Pair<String, String>> {
        val list = rosterPeople(state)
        if (list.isEmpty()) return emptyList()
        val index = list.indexOfFirst { it.id == rosterId }.coerceAtLeast(0)
        val start = (index / 12) * 12
        return list.drop(start).take(12).map { it.id to it.name }
    }

    private enum class WagonPick { NONE, LABOR, LEADER, ESCORT }

    private fun beginWagon() {
        val state = campaign ?: return
        val site = selectedSite
        if (site == null) {
            campaign = state.copy(log = (state.log + "先点一座自己的城。").takeLast(FieldRules.LOG_KEEP))
            return
        }
        val population = state.stocks[site.id]?.population ?: 0
        if (population < 1) {
            wagonPick = WagonPick.NONE
            campaign = state.copy(log = (state.log + "城里没有民夫。").takeLast(FieldRules.LOG_KEEP))
            return
        }
        wagonLabor = 0
        wagonLeader = null
        wagonPick = WagonPick.LABOR
        cityMenu = "menu-war"
    }

    private fun pressWagon(id: String) {
        val state = campaign ?: return
        val map = atlas ?: return
        val site = selectedSite ?: return
        when {
            id.startsWith("labor-") -> {
                wagonLabor = id.removePrefix("labor-").toIntOrNull() ?: return
                if (cityOfficers(state, site.id).isEmpty()) sendWagon(state, map, site.id, wagonLabor, null, 0)
                else wagonPick = WagonPick.LEADER
            }
            id == "leader-none" -> sendWagon(state, map, site.id, wagonLabor, null, 0)
            id.startsWith("leader-") -> {
                wagonLeader = id.removePrefix("leader-")
                val soldiers = state.stocks[site.id]?.soldiers ?: 0
                if (soldiers <= 0) sendWagon(state, map, site.id, wagonLabor, wagonLeader, 0)
                else wagonPick = WagonPick.ESCORT
            }
            id.startsWith("escort-") -> {
                val escorts = id.removePrefix("escort-").toIntOrNull() ?: return
                sendWagon(state, map, site.id, wagonLabor, wagonLeader, escorts)
            }
        }
    }

    private fun sendWagon(state: FieldState, map: Atlas, siteId: String, laborers: Int, leaderId: String?, escorts: Int) {
        wagonPick = WagonPick.NONE
        wagonLeader = null
        cityMenu = null
        campaign = FieldRules.dispatchSupply(state, siteId, map, laborers, leaderId, escorts)
        refreshReach()
    }

    private fun cityOfficers(state: FieldState, siteId: String): List<Pair<String, String>> {
        return state.bands
            .filter { it.inside && it.siteId == siteId && it.forceId == state.humanId }
            .flatMap { it.members() }
            .distinct()
            .mapNotNull { id -> state.fighters[id]?.let { fighter -> id to fighter.name } }
    }

    private fun wagonCommands(state: FieldState, siteId: String): List<Pair<String, String>> {
        val stock = state.stocks[siteId]
        return when (wagonPick) {
            WagonPick.LABOR -> headChoices(stock?.population ?: 0).map { amount -> "labor-$amount" to "民夫$amount" }
            WagonPick.LEADER -> listOf("leader-none" to "不带将") + cityOfficers(state, siteId).map { (id, name) -> "leader-$id" to name }
            WagonPick.ESCORT -> listOf("escort-0" to "不带兵") + headChoices(stock?.soldiers ?: 0).map { amount -> "escort-$amount" to "兵马$amount" }
            WagonPick.NONE -> emptyList()
        }
    }

    private fun headChoices(total: Int): List<Int> {
        if (total <= 0) return emptyList()
        val values = ArrayList<Int>()
        var amount = 1000
        while (amount < total) {
            values += amount
            amount += 1000
        }
        values += total
        return values
    }

    private fun pressBattle(id: String) {
        val state = campaign ?: return
        val map = atlas ?: return
        val beforeLog = state.log
        when (id) {
            "march" -> {
                val site = selectedSite
                if (site == null) {
                    campaign = state.copy(log = (state.log + "先点一座自己的城。").takeLast(FieldRules.LOG_KEEP))
                } else {
                    pendingMarchFrom = site.id
                    campaign = state.note(RoadMarch.PICK_TARGET)
                }
            }
            "wagon" -> beginWagon()
            "drop" -> {
                val site = selectedSite
                campaign = if (site == null) state.copy(log = (state.log + "先点一座自己的城。").takeLast(FieldRules.LOG_KEEP))
                else FieldRules.dropSiege(state, site.id, map)
            }
            "strike" -> {
                nextTactic = Tactic.NORMAL
                nextScheme = null
                nextSiege = false
                campaign = state.note(AttackPick.HINT)
            }
            "charge" -> {
                nextTactic = Tactic.CHARGE
                nextScheme = null
                nextSiege = false
                campaign = state.copy(log = (state.log + "下一击用冲锋。").takeLast(FieldRules.LOG_KEEP))
            }
            "siege" -> armSiege()
            "sway" -> {
                val captive = state.fighters.values.firstOrNull { it.alive && it.captiveOf == state.humanId }
                val who = focusOfficer()
                campaign = if (captive == null) state.copy(log = (state.log + "不能劝降。").takeLast(FieldRules.LOG_KEEP))
                else FieldRules.persuade(state, captive.id, who)
            }
            "turn" -> {
                val before = state.bands.associate { it.id to Hex(it.q, it.r) }
                val beforeState = state
                campaign = FieldRules.endTurn(state, map, Season.linksOf(sites), sites, paused = localMap != null)
                startEnemyMarches(before)
                campaign?.let { after ->
                    val city = RoadMarch.localToOpen(beforeState, after, sites)
                    if (city != null) {
                        byId[city]?.let { openLocal(it) }
                    } else {
                        RoadMarch.meetToOpen(after, sites)?.let { openField(it) }
                    }
                }
            }
            else -> pressSeason(id)
        }
        hearBattle(beforeLog)
        refreshReach()
    }

    private fun drawLabels() {
        val placed = ArrayList<Pair<Float, Float>>()
        val ordered = sites.sortedBy { labelRank(it) }
        for (site in ordered) {
            val p = project(site.x, site.y)
            val px = p.x
            val py = p.y
            val labelY = labelBaseline(site, py)
            val tooClose = placed.any { hypot(it.first - px, it.second - labelY) < 72f }
            if (tooClose && site.id != selectedSite?.id) continue
            font.color = Color(0.12f, 0.09f, 0.07f, 1f)
            layout.setText(font, site.name)
            font.draw(batch, site.name, px - layout.width / 2f, labelY)
            placed += px to labelY
        }
    }

    /** 城和关的图画得比格子高，名字抬到图上方，避免压在城楼和山崖上。 */
    private fun labelBaseline(site: Site, siteScreenY: Float): Float {
        val spriteH = when (site.kind) {
            SiteKind.CITY -> cityWidth(site) * MapMarks.CITY_ASPECT
            SiteKind.PASS -> passWidth() * MapMarks.PASS_ASPECT
            SiteKind.PORT -> 0f
        }
        if (spriteH <= 0f) return siteScreenY - 22f
        val top = projectWorld(site.x, worldY(site.y) + spriteH * 0.46f)
        return maxOf(siteScreenY - 22f, top.y + 12f)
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

    private fun square(cx: Float, cy: Float, half: Float) {
        shapes.rect(cx - half, cy - half, half * 2f, half * 2f)
    }

    private fun project(dataX: Float, dataY: Float): Vector3 {
        return projectWorld(dataX, worldY(dataY))
    }

    private fun projectWorld(worldX: Float, yWorld: Float): Vector3 {
        cursor.set(worldX, yWorld, 0f)
        camera.project(cursor)
        return cursor
    }

    private fun worldY(dataY: Float) = 1f - dataY

    private fun onTap(screenX: Int, screenY: Int) {
        val yUp = Gdx.graphics.height - screenY
        for (button in scene.buttons) {
            if (screenX.toFloat() in button.x..button.x + button.w && yUp.toFloat() in button.y..button.y + button.h) {
                press(button.id)
                return
            }
        }
        if (overLog(screenX, screenY)) {
            val hit = logHits.lastOrNull { row ->
                val box = row.first
                screenX.toFloat() in box.x..box.x + box.w && yUp.toFloat() in box.y..box.y + box.h
            }
            hit?.second?.hex?.let { lookAtHex(it) }
            return
        }
        if (overMiniMap(screenX, screenY)) {
            jumpMiniMap(screenX, screenY)
            return
        }
        for (panel in scene.panels) {
            if (screenX.toFloat() in panel.x..panel.x + panel.w && yUp.toFloat() in panel.y..panel.y + panel.h) return
        }
        if (holdingInput()) return
        if (localMap != null) {
            tapLocal(screenX, screenY)
            return
        }
        finishFx()
        if (playBattle) {
            val token = bandAt(screenX, screenY)
            if (token != null) {
                selectBand(token)
                return
            }
        }
        cursor.set(screenX.toFloat(), screenY.toFloat(), 0f)
        camera.unproject(cursor)
        val dataX = cursor.x
        val dataY = 1f - cursor.y
        val board = grid
        val cell = board?.atWorld(dataX, dataY)
        val ground = atlas
        val fromHex = if (board != null && ground != null) {
            SitePick.at(
                dataX,
                dataY,
                sites,
                ground,
                board,
                MapMarks.CITY_ASPECT,
                MapMarks.PASS_ASPECT,
            )
        } else {
            SitePick.overviewAt(
                dataX,
                dataY,
                sites,
                NationalOverview.MARK,
                MapMarks.CITY_ASPECT,
                MapMarks.PASS_ASPECT,
            )
        }
        if (fromHex != null) {
            val state = campaign
            if (pendingMarchFrom != null && state != null) {
                startRoadMarch(state, pendingMarchFrom!!, fromHex.id)
                return
            }
            val selected = state?.bands?.find { it.id == selectedBandId && it.forceId == state.humanId }
            val enemyCity = state?.holds?.get(fromHex.id)?.forceId?.let { Diplomacy.canFight(state, state.humanId, it) } == true
            val cityHex = cell ?: ground?.hexOf(fromHex.id)?.let { board?.at(it.q, it.r) }
            if (nextScheme != null && selected != null && enemyCity && cityHex != null &&
                FieldRules.hexDist(selected.q, selected.r, cityHex.q, cityHex.r) <= attackRange(selected)
            ) {
                campaign = state.note("计策不攻城。")
                return
            }
            if (nextSiege && selected != null && enemyCity && cityHex != null &&
                FieldRules.hexDist(selected.q, selected.r, cityHex.q, cityHex.r) <= attackRange(selected)
            ) {
                campaign = state.note("围攻不攻城。")
                return
            }
            pickSite(fromHex, cityHex?.terrain ?: TerrainField.terrainAt(fromHex.x, fromHex.y))
            return
        }
        if (playBattle && cell != null) {
            val occupant = campaign?.bands?.find { !it.inside && it.q == cell.q && it.r == cell.r }
            if (occupant != null) {
                selectBand(occupant)
                return
            }
            if (NationalOverview.SHOW_GRID && moveBand(cell)) return
        }
        val nearest = sites.minByOrNull { hypot(it.x - dataX, it.y - dataY) }
        if (nearest != null) {
            val p = project(nearest.x, nearest.y)
            val pixel = hypot(p.x - screenX, p.y - (Gdx.graphics.height - screenY))
            if (pixel < 28f) {
                val state = campaign
                if (pendingMarchFrom != null && state != null) {
                    startRoadMarch(state, pendingMarchFrom!!, nearest.id)
                    return
                }
                pickSite(nearest, cell?.terrain ?: TerrainField.terrainAt(nearest.x, nearest.y))
                return
            }
        }
        selectedSite = null
        selectedBandId = null
        menuSiteId = null
        cityMenu = null
        wagonPick = WagonPick.NONE
        pendingMarchFrom = null
        closeCityOrder()
        inspected = false
        commandOpen = false
        refreshReach()
        selectedTerrain = Terrain.PLAIN
        terrainPoint = ""
        hasPick = NationalOverview.showsTerrainOnEmptyClick()
    }

    private fun press(id: String) {
        finishFx()
        val target = scene.buttons.find { it.id == id }
        if (target == null || target.enabled) {
            pressPulse[id] = Hud.PRESS_SECONDS
            hear(if (id == "turn") Cue.TURN else Cue.CLICK)
        }
        if (briefing && id == "brief-close") {
            briefing = false
            briefingSeen = true
            layoutButtons()
            return
        }
        if (briefing) return
        if (finished() && id == "again") {
            restartCampaign()
            return
        }
        if (finished() && id == "load") {
            pressBattle("load")
            layoutButtons()
            return
        }
        if (id.startsWith("menu-")) {
            if (id != "menu-war" || cityMenu == "menu-war") wagonPick = WagonPick.NONE
            pendingCity = null
            pactOfficer = null
            pactForce = null
            techPick = false
            cityMenu = if (cityMenu == id) null else id
            layoutButtons()
            return
        }
        if (id.startsWith("officer-")) {
            viewOfficer(id.removePrefix("officer-"))
            layoutButtons()
            return
        }
        if (id == "city-go") {
            confirmCity()
            layoutButtons()
            return
        }
        if (CityOrder.waits(id)) {
            armCityOrder(id)
            layoutButtons()
            return
        }
        if (id.startsWith("scheme-")) {
            pressScheme(id)
            layoutButtons()
            return
        }
        if (id.startsWith("labor-") || id.startsWith("leader-") || id.startsWith("escort-")) {
            pressWagon(id)
            layoutButtons()
            return
        }
        when (id) {
            "log-season" -> {
                val state = campaign
                if (state != null) {
                    val map = atlas
                    battleNotes = BattleLog.sync(battleNotes, state.log, state.season) { text ->
                        if (map == null) null else BattleLog.locate(text, sites, map)
                    }
                }
                logSeason = BattleLog.nextSeason(logSeason, battleNotes.map { it.season })
                logScroll = 0
            }
            CityRealm.BUTTON -> showRealm = !showRealm
            LocalBattleMap.OPEN -> selectedSite?.let { openLocal(it) }
            LocalBattleMap.LEAVE -> leaveLocal()
            LocalFight.MOVE -> {
                localMove = true
                localAttack = false
                localFire = false
                localSchemeOpen = false
                nextScheme = null
                campaign = campaign?.note("再点要去的格子。")
            }
            LocalFight.ATTACK -> {
                localAttack = true
                localMove = false
                localFire = false
                localSchemeOpen = false
                nextScheme = null
                campaign = campaign?.note(AttackPick.HINT)
            }
            LocalFight.FIRE -> {
                localFire = true
                localAttack = false
                localMove = false
                localSchemeOpen = false
                nextScheme = null
                campaign = campaign?.note(LocalFight.FIRE_HINT)
            }
            LocalFight.SCHEME -> {
                localSchemeOpen = !localSchemeOpen
                localFire = false
                localAttack = false
                localMove = false
                nextScheme = null
            }
            LocalFight.END -> {
                val state = campaign
                val map = localMap
                if (state != null && map != null) {
                    val live = map.withWalls(state.stocks[map.site.id]?.walls ?: map.wallHp)
                    campaign = LocalFight.endTurn(state, live)
                    localMap = live.withWalls(campaign?.stocks?.get(map.site.id)?.walls ?: live.wallHp)
                }
                localAttack = false
                localMove = false
                localFire = false
                localSchemeOpen = false
                nextScheme = null
                val openMap = localMap
                if (openMap == null || campaign?.let { LocalFight.stillOpen(openMap, it) } != true) leaveLocal()
            }
            "reset" -> {
                val site = pendingForce?.let { Opening.seat(it) }?.let { byId[it.siteId] }
                if (site != null) lookAt(site)
                else {
                    camera.position.set(0.5f, 0.5f, 0f)
                    camera.zoom = 1f
                }
                selectedSite = null
                selectedBandId = null
                inspected = false
                commandOpen = false
                hasPick = false
                menuSiteId = null
                cityMenu = null
                wagonPick = WagonPick.NONE
                pendingMarchFrom = null
                closeCityOrder()
                nextScheme = null
                nextSiege = false
                refreshReach()
            }
            "march", "strike", "charge", "sway", "turn", "siege",
            "train", "govern", "explore", "envoy",
            "recruit", "calm", "drill", "build", "craft", "tech", "haul", "wagon", "stock", "drop",
            "save", "load", "roster", "find", "next", "search", "employ", "equip",
            -> if (playBattle && !awaitingForce && mapReady() && (!finished() || id == "load")) pressBattle(id)
            "again" -> restartCampaign()
            else -> if (id.startsWith("force-")) chooseForce(id.removePrefix("force-"))
        }
        layoutButtons()
    }

    private fun restartCampaign() {
        campaign = null
        pendingForce = null
        awaitingForce = true
        briefing = false
        rosterOpen = false
        rosterQuery = ""
        rosterCity = null
        rosterId = null
        rosterFilter = 0
        selectedSite = null
        selectedBandId = null
        cityMenu = null
        wagonPick = WagonPick.NONE
        closeCityOrder()
        inspected = false
        commandOpen = false
        hasPick = false
        menuSiteId = null
        nextScheme = null
        nextSiege = false
        openCampaign()
        layoutButtons()
    }

    private fun chooseForce(forceId: String) {
        if (!mapReady()) return
        val seat = Opening.seat(forceId) ?: return
        val site = byId[seat.siteId] ?: return
        pendingForce = forceId
        awaitingForce = false
        briefing = !briefingSeen && !skipFx()
        framed = true
        campaign?.let { state ->
            campaign = state.copy(humanId = forceId, log = (listOf("你是${Names.forceOf(forceId)}，人在${seat.city}。") + state.log).takeLast(FieldRules.LOG_KEEP))
        }
        selectedBandId = null
        cityMenu = null
        wagonPick = WagonPick.NONE
        closeCityOrder()
        pickSite(site, grid?.atWorld(site.x, site.y)?.terrain ?: TerrainField.terrainAt(site.x, site.y))
        lookAt(site)
        layoutButtons()
        Gdx.app.log("InkMap", "对准 ${site.name}")
    }

    private fun lookAt(site: Site) {
        camera.position.set(site.x, worldY(site.y), 0f)
        camera.zoom = cityZoom
        clampCamera()
        camera.update()
    }

    private fun buttonActive(button: HudButton): Boolean = when {
        button.id == CityRealm.BUTTON -> showRealm
        button.id == pendingCity -> true
        button.id.startsWith("officer-") -> {
            val id = button.id.removePrefix("officer-")
            if (rosterOpen && cityMenu == "menu-talent") id == rosterId else id == cityPick
        }
        else -> button.id == cityMenu
    }

    private fun ownCity(site: Site?): Boolean {
        val state = campaign ?: return false
        val hold = site?.let { state.holds[it.id] } ?: return false
        return hold.forceId != null && hold.forceId == state.humanId
    }

    private fun pickSite(site: Site, terrain: Terrain) {
        selectedSite = site
        selectedBandId = null
        selectedTerrain = terrain
        terrainPoint = ""
        hasPick = true
        inspected = true
        commandOpen = ownCity(site)
        refreshReach()
        if (ownCity(site)) {
            if (menuSiteId != site.id) {
                cityMenu = null
                wagonPick = WagonPick.NONE
                closeCityOrder()
            }
            menuSiteId = site.id
        } else {
            menuSiteId = null
            cityMenu = null
            wagonPick = WagonPick.NONE
            closeCityOrder()
        }
    }

    private fun closeCityOrder() {
        pendingCity = null
        cityPick = null
        viewedOfficer = null
        pactOfficer = null
        pactForce = null
        techPick = false
    }

    private fun FieldState.note(line: String) = copy(log = (log + line).takeLast(FieldRules.LOG_KEEP))

    private fun schemeButtons(band: Band): List<Hud.SchemeButton> {
        val map = atlas
        return Scheme.entries.map { scheme ->
            val gate = if (map == null) {
                SchemeGate(scheme, false, false, "这一格没有地形。", "地形")
            } else {
                FieldRules.schemeGate(scheme, band, map, onPass(band))
            }
            val label = when {
                band.supply -> "${scheme.label}·后勤"
                band.inside -> "${scheme.label}·城外"
                band.acted -> "${scheme.label}·已交战"
                !gate.allowed -> SchemeRules.buttonLabel(scheme, gate)
                else -> scheme.label
            }
            Hud.SchemeButton(scheme.id, label, !band.supply && !band.inside && !band.acted && gate.allowed)
        }
    }

    private fun armSiege() {
        val state = campaign ?: return
        val band = state.bands.find { it.id == selectedBandId && it.forceId == state.humanId }
        if (band == null || !FieldRules.siegeReady(state, band)) {
            nextSiege = false
            campaign = state.note("旁边没有能一起打的部队。")
            return
        }
        nextSiege = true
        nextScheme = null
        nextTactic = Tactic.NORMAL
        campaign = state.note("下一击用围攻。")
    }

    private fun pressScheme(id: String) {
        val state = campaign ?: return
        val local = localMap
        if (local != null) {
            pressLocalScheme(state, local, id)
            return
        }
        val map = atlas ?: return
        val band = state.bands.find { it.id == selectedBandId } ?: return
        val scheme = Scheme.entries.firstOrNull { it.id == id } ?: return
        if (band.supply) {
            campaign = state.note("后勤不能放计策。")
            return
        }
        if (band.inside) {
            campaign = state.note("城里的部队要先出征。")
            return
        }
        if (band.acted) {
            campaign = state.note("这支部队本回合已经交过手。")
            return
        }
        val gate = FieldRules.schemeGate(scheme, band, map, onPass(band))
        if (!gate.allowed) {
            nextScheme = null
            campaign = state.note(gate.reason)
            return
        }
        nextScheme = scheme
        nextTactic = Tactic.NORMAL
        nextSiege = false
        campaign = state.note("下一击用${scheme.label}。")
    }

    private fun localSchemeButtons(state: FieldState): List<Hud.SchemeButton>? {
        val map = localMap ?: return null
        val band = state.bands.find { it.id == selectedBandId && it.localQ != null } ?: return null
        return Scheme.entries.map { scheme ->
            val gate = LocalFight.schemeGate(state, map, band, scheme)
            val label = when {
                band.supply -> "${scheme.label}·后勤"
                band.acted -> "${scheme.label}·已交战"
                !gate.allowed -> SchemeRules.buttonLabel(scheme, gate)
                else -> scheme.label
            }
            Hud.SchemeButton(scheme.id, label, !band.supply && !band.acted && gate.allowed)
        }
    }

    private fun pressLocalScheme(state: FieldState, map: LocalBattleMap, id: String) {
        val band = state.bands.find { it.id == selectedBandId && it.forceId == state.humanId && it.localQ != null } ?: return
        val scheme = Scheme.entries.firstOrNull { it.id == id } ?: return
        if (band.supply) {
            campaign = state.note("后勤不能放计策。")
            return
        }
        if (band.acted) {
            campaign = state.note("这支部队本回合已经交过手。")
            return
        }
        val gate = LocalFight.schemeGate(state, map, band, scheme)
        if (!gate.allowed) {
            nextScheme = null
            campaign = state.note(gate.reason)
            return
        }
        nextScheme = scheme
        localFire = false
        localAttack = false
        campaign = state.note("下一击用${scheme.label}。")
    }

    private fun layoutButtons() {
        val width = Gdx.graphics.width.coerceAtLeast(1).toFloat()
        val height = Gdx.graphics.height.coerceAtLeast(1).toFloat()
        val state = campaign
        val band = if (inspected) state?.bands?.find { it.id == selectedBandId } else null
        val site = if (band == null && inspected) selectedSite else null
        val ownOfficer = commandOpen && band != null && state != null && band.forceId == state.humanId && !band.leaderId.isNullOrBlank()
        val showCity = commandOpen && site != null && site.id == menuSiteId && ownCity(site)
        if (ownOfficer) {
            if (cityMenu != null && cityMenu != "menu-battle" && cityMenu != "menu-scheme") cityMenu = null
            wagonPick = WagonPick.NONE
        } else if (!showCity || cityMenu == "menu-battle" || cityMenu == "menu-scheme") {
            cityMenu = null
            wagonPick = WagonPick.NONE
        }
        if (wagonPick != WagonPick.NONE && showCity) cityMenu = "menu-war"
        if (!showCity) pendingCity = null
        val officers = if (showCity && state != null && site != null) CityOrder.present(state, site.id, state.humanId) else emptyList()
        if (viewedOfficer != null && officers.none { it.id == viewedOfficer }) viewedOfficer = null
        if (cityPick != null && officers.none { it.id == cityPick }) cityPick = null
        val showPact = showCity && pactOfficer != null
        val showTech = showCity && techPick
        val showOfficers = showCity && !showPact && !showTech && (
            cityMenu == "menu-officers" || pendingCity?.let { it in CityOrder.needsOfficer } == true
        )
        val showRoster = showCity && rosterOpen && cityMenu == "menu-talent" && pendingCity == null && !showPact && !showTech
        val heading = when {
            band != null && band.supply -> "后勤"
            band != null && state != null -> officerName(state, band)
            site != null -> site.name
            else -> null
        }
        val info = when {
            band != null && state != null -> unitFacts(state, band)
            showPact && state != null -> pactFacts(state)
            showTech && state != null -> techFacts(state)
            showRoster && state != null -> rosterFacts(state)
            showOfficers && state != null && site != null -> officerFacts(state, site)
            site != null && state != null -> cityFacts(state, site)
            else -> emptyList()
        }
        portraitOfficer = focusedPortrait(state, band, showRoster, showOfficers)
        scene = Hud.scene(
            screenW = width,
            screenH = height,
            awaitingForce = awaitingForce,
            inPlay = playBattle && !awaitingForce && mapReady(),
            cityName = if (showCity) site?.name else null,
            season = state?.season ?: 1,
            forceName = state?.let { Names.forceOf(it.humanId) } ?: pendingForce?.let { Names.forceOf(it) }.orEmpty(),
            seats = Opening.seats.map { it.forceId to Names.forceOf(it.forceId) },
            openMenu = cityMenu,
            unitTitle = if (ownOfficer) heading else null,
            info = info,
            infoTitle = if (!showCity && !ownOfficer) heading else null,
            warCommands = if (showCity && wagonPick != WagonPick.NONE && state != null && site != null) {
                wagonCommands(state, site.id)
            } else null,
            schemeButtons = when {
                localMap != null && state != null -> localSchemeButtons(state)
                ownOfficer && band != null -> schemeButtons(band)
                else -> null
            },
            siegeReady = if (ownOfficer && state != null && band != null) FieldRules.siegeReady(state, band) else true,
            names = when {
                showPact && state != null && pactForce == null ->
                    Diplomacy.others(state, state.humanId).map { it to Names.forceOf(it) }
                showPact -> listOf("ally" to "结好", "truce" to "停战", "tribute" to "进贡")
                showTech -> TechKind.entries.map { it.id to it.label }
                showRoster && state != null -> rosterNames(state)
                showOfficers -> officers.map { it.id to it.name }
                else -> emptyList()
            },
            confirm = showCity && pendingCity != null,
            confirmEnabled = pendingCity?.let { CityOrder.canRun(it, cityPick) } == true,
            hintLine = when {
                pendingMarchFrom != null -> Hud.pickTargetHint()
                previewCost != null && previewLeft != null -> Hud.marchHint(previewCost!!, previewLeft!!)
                else -> null
            },
            logFilter = Hud.logFilterLabel(logSeason),
            showPortrait = focusedPortrait(state, band, showRoster, showOfficers) != null,
            awaitingMap = awaitingMap,
            bakeFailed = bakeFailed,
            outcome = if (playBattle && !awaitingForce) campaign?.let { Verdict.of(it) } ?: Outcome.OPEN else Outcome.OPEN,
            briefing = briefing,
            localOpen = localMap != null,
            canOpenLocal = localMap == null && selectedSite != null,
            localTitle = localMap?.let { map -> campaign?.let { LocalFight.titleOf(map, it) } ?: map.site.name },
            localFight = localMap != null && campaign?.let { LocalFight.fighting(it) } == true,
            localSchemeOpen = localSchemeOpen,
        )
    }

    private fun openLocal(site: Site) {
        keepCamX = camera.position.x
        keepCamY = camera.position.y
        keepCamZoom = camera.zoom
        val walls = campaign?.stocks?.get(site.id)?.walls
        localMap = LocalBattleMap.generate(site, sites, walls)
        val state = campaign
        val map = localMap
        if (state != null && map != null) {
            campaign = LocalFight.begin(state, map, sites)
            localMap = map.withWalls(campaign?.stocks?.get(site.id)?.walls ?: map.wallHp)
        }
        localAttack = false
        localMove = false
        localFire = false
        localSchemeOpen = false
        nextScheme = null
        selectedBandId = campaign?.bands?.firstOrNull { it.forceId == campaign?.humanId && it.localQ != null && !it.inside }?.id
        camera.position.set(0.5f, 0.5f, 0f)
        camera.zoom = 1f
        camera.update()
        layoutButtons()
    }

    private fun openField(meet: RoadMeet) {
        keepCamX = camera.position.x
        keepCamY = camera.position.y
        keepCamZoom = camera.zoom
        val from = byId[meet.fromId] ?: return
        val to = byId[meet.toId] ?: return
        localMap = LocalBattleMap.generateField(from, to, sites)
        val state = campaign
        val map = localMap
        if (state != null && map != null) {
            campaign = LocalFight.beginField(state, map, meet)
        }
        localAttack = false
        localMove = false
        localFire = false
        localSchemeOpen = false
        nextScheme = null
        selectedBandId = campaign?.bands?.firstOrNull { it.forceId == campaign?.humanId && it.localQ != null && !it.inside }?.id
        camera.position.set(0.5f, 0.5f, 0f)
        camera.zoom = 1f
        camera.update()
        layoutButtons()
    }

    private fun restoreLocal(state: FieldState) {
        val map = LocalFight.restoreMap(state, sites)
        if (map == null) {
            localMap = null
            localAttack = false
            localMove = false
            localFire = false
            localSchemeOpen = false
            nextScheme = null
            return
        }
        localMap = if (map.field) map else map.withWalls(state.stocks[map.site.id]?.walls ?: map.wallHp)
        localAttack = false
        localMove = false
        localFire = false
        localSchemeOpen = false
        nextScheme = null
        selectedBandId = state.bands.firstOrNull { it.forceId == state.humanId && it.localQ != null && !it.inside }?.id
        camera.position.set(0.5f, 0.5f, 0f)
        camera.zoom = 1f
        camera.update()
    }

    private fun leaveLocal() {
        val map = localMap
        val state = campaign
        if (map != null && state != null && LocalFight.fighting(state)) {
            campaign = LocalFight.leave(state, map)
        }
        localMap = null
        localAttack = false
        localMove = false
        localFire = false
        localSchemeOpen = false
        nextScheme = null
        selectedBandId = null
        camera.position.set(keepCamX, keepCamY, 0f)
        camera.zoom = keepCamZoom
        clampCamera()
        camera.update()
        layoutButtons()
    }

    private fun drawLocal(map: LocalBattleMap) {
        val cell = 1f / LocalBattleMap.SIZE
        val live = map.withWalls(campaign?.stocks?.get(map.site.id)?.walls ?: map.wallHp)
        shapes.projectionMatrix = camera.combined
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (spot in live.cells) {
            val (x, y) = LocalBattleMap.worldOf(spot.q, spot.r)
            val broken = spot.mark == LocalMark.WALL && (spot.wallSide?.let { live.wallHp.getOrNull(it) } ?: 0) <= 0
            val rgb = when {
                broken -> LocalMapPaint.terrainRgb(Terrain.PLAIN)
                spot.mark == LocalMark.WALL -> LocalMapPaint.wallRgb()
                spot.mark == LocalMark.CITY || spot.mark == LocalMark.GATE -> LocalMapPaint.cityRgb()
                spot.mark == LocalMark.DOCK -> LocalMapPaint.dockRgb()
                else -> LocalMapPaint.terrainRgb(spot.terrain)
            }
            shapes.color = Color(rgb.first, rgb.second, rgb.third, 1f)
            fillSquare(x, worldY(y), cell * 0.50f)
        }
        shapes.end()
        val burning = campaign
        if (burning != null && burning.fires.isNotEmpty()) {
            batch.projectionMatrix = camera.combined
            batch.begin()
            for (key in burning.fires.keys) {
                val q = LocalFire.qOf(key)
                val r = LocalFire.rOf(key)
                val (x, y) = LocalBattleMap.worldOf(q, r)
                val size = cell * 0.86f
                batch.draw(fireTexture, x - size / 2f, worldY(y) - size / 2f, size, size)
            }
            batch.end()
        }
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        val state = campaign
        val selected = state?.bands?.find { it.id == selectedBandId && it.localQ != null }
        val targets = if (localAttack && state != null && selected != null) {
            AttackPick.localTargets(state, selected, live)
        } else {
            emptyList()
        }
        val blink = AttackPick.blink(fxClock)
        if (state != null) {
            for (band in state.bands) {
                val q = band.localQ ?: continue
                val r = band.localR ?: continue
                if (band.soldiers <= 0 && !band.supply) continue
                val (x, y) = LocalBattleMap.worldOf(q, r)
                val flashing = AttackPick.flashing(band.id, targets)
                val tint = forceColor(band.forceId)
                if (flashing) {
                    shapes.color = Color(0.92f, 0.78f, 0.22f, blink)
                    fillSquare(x, worldY(y), cell * 0.40f)
                }
                MapMarks.troop(shapes, x, worldY(y), cell * 0.34f, tint, band.kind)
            }
        }
        shapes.end()
        shapes.begin(ShapeRenderer.ShapeType.Line)
        Gdx.gl.glLineWidth(1f)
        shapes.color = Color(0.25f, 0.28f, 0.32f, 0.55f)
        for (spot in live.cells) {
            val (x, y) = LocalBattleMap.worldOf(spot.q, spot.r)
            square(x, worldY(y), cell * 0.48f)
        }
        shapes.end()
    }

    private fun tapLocal(screenX: Int, screenY: Int) {
        val map = localMap ?: return
        val state = campaign ?: return
        cursor.set(screenX.toFloat(), screenY.toFloat(), 0f)
        camera.unproject(cursor)
        val cell = map.pick(cursor.x, 1f - cursor.y) ?: return
        val occupant = state.bands.find { it.localQ == cell.q && it.localR == cell.r && it.soldiers > 0 }
        val selected = state.bands.find { it.id == selectedBandId && it.forceId == state.humanId && it.localQ != null }
        if (occupant != null && occupant.forceId == state.humanId && !localAttack && !localFire && nextScheme == null) {
            selectedBandId = occupant.id
            return
        }
        if (selected == null) {
            if (occupant != null) selectedBandId = occupant.id
            return
        }
        if (localFire) {
            val live = map.withWalls(state.stocks[map.site.id]?.walls ?: map.wallHp)
            campaign = LocalFight.ignite(state, live, selected.id, cell.q, cell.r)
            localFire = false
            return
        }
        val armed = nextScheme
        if (armed != null) {
            val live = map.withWalls(state.stocks[map.site.id]?.walls ?: map.wallHp)
            campaign = LocalFight.scheme(state, live, selected.id, cell.q, cell.r, armed)
            if (campaign?.bands?.find { it.id == selected.id }?.acted == true) nextScheme = null
            localSchemeOpen = false
            return
        }
        if (localAttack) {
            val live = map.withWalls(state.stocks[map.site.id]?.walls ?: map.wallHp)
            val targets = AttackPick.localTargets(state, selected, live)
            val hitToken = occupant != null && AttackPick.flashing(occupant.id, targets)
            val hitWall = cell.mark == LocalMark.WALL
            if (!hitToken && !hitWall) {
                campaign = state.note(AttackPick.HINT)
                return
            }
            val named = occupant?.leaderId ?: occupant?.deputyIds?.firstOrNull() ?: ""
            campaign = LocalFight.strike(state, live, selected.id, cell.q, cell.r, named)
            localAttack = false
            localMap = live.withWalls(campaign?.stocks?.get(map.site.id)?.walls ?: live.wallHp)
            val after = localMap
            if (after == null || campaign?.let { LocalFight.stillOpen(after, it) } != true) leaveLocal()
            return
        }
        val live = map.withWalls(state.stocks[map.site.id]?.walls ?: map.wallHp)
        campaign = LocalFight.move(state, live, selected.id, cell.q, cell.r)
        localMove = false
        val afterMove = campaign
        if (map.field) {
            if (afterMove == null || !LocalFight.stillOpen(map, afterMove)) leaveLocal()
        } else if (afterMove?.holds?.get(map.site.id)?.forceId == state.humanId && afterMove.let { LocalFight.fighting(it) } != true) {
            leaveLocal()
        }
    }

    private fun pactFacts(state: FieldState): List<String> {
        val envoy = pactOfficer?.let { state.fighters[it] }
        val lines = ArrayList<String>()
        if (envoy != null) lines += "${envoy.name}  魅${envoy.charm}"
        val other = pactForce
        if (other == null) lines += "先点一方势力。"
        else {
            lines += Names.forceOf(other)
            lines += "结好花费${Diplomacy.FRIEND_GOLD}，魅力满${Diplomacy.FRIEND_CHARM}才接受。"
            lines += "停战花费${Diplomacy.TRUCE_GOLD}，魅力满${Diplomacy.TRUCE_CHARM}才接受，停${Diplomacy.TRUCE_SEASONS}旬。"
            lines += "进贡金钱${Diplomacy.TRIBUTE_GOLD}、粮草${Diplomacy.TRIBUTE_FOOD}，对方收下。"
        }
        lines += Diplomacy.notes(state, state.humanId)
        return lines
    }

    private fun pickPact(id: String) {
        val state = campaign ?: return
        val site = selectedSite?.id ?: return
        val who = pactOfficer ?: return
        if (pactForce == null) {
            if (Diplomacy.others(state, state.humanId).none { it == id }) return
            pactForce = id
            campaign = state.note("再点结好、停战或进贡。")
            return
        }
        val other = pactForce ?: return
        campaign = when (id) {
            "ally" -> Diplomacy.friend(state, site, who, other)
            "truce" -> Diplomacy.truce(state, site, who, other)
            "tribute" -> Diplomacy.tribute(state, site, who, other)
            else -> return
        }
        pactOfficer = null
        pactForce = null
    }

    private fun techFacts(state: FieldState): List<String> {
        val lines = ArrayList<String>()
        lines += Tech.facts()
        lines += Tech.notes(state, state.humanId)
        return lines
    }

    private fun pickTech(id: String) {
        val state = campaign ?: return
        val site = selectedSite?.id ?: return
        if (TechKind.entries.none { it.id == id }) return
        campaign = Tech.learn(state, site, id)
        techPick = false
    }

    private fun viewOfficer(id: String) {
        val state = campaign ?: return
        if (pactOfficer != null) {
            pickPact(id)
            return
        }
        if (techPick) {
            pickTech(id)
            return
        }
        if (rosterOpen && cityMenu == "menu-talent") {
            val fighter = rosterPeople(state).find { it.id == id } ?: return
            rosterId = fighter.id
            campaign = showCard(state, rosterHead(rosterPeople(state)))
            return
        }
        val site = selectedSite ?: return
        val fighter = CityOrder.present(state, site.id, state.humanId).find { it.id == id } ?: return
        cityPick = fighter.id
        viewedOfficer = fighter.id
        campaign = state.note(Season.card(fighter).first())
    }

    private fun armCityOrder(id: String) {
        val state = campaign ?: return
        val site = selectedSite
        if (site == null || !ownCity(site)) return
        if (id in CityOrder.needsOfficer && CityOrder.present(state, site.id, state.humanId).isEmpty()) {
            pendingCity = null
            campaign = state.note("这座城里没有能安排的人。")
            return
        }
        pendingCity = id
        pactOfficer = null
        pactForce = null
        techPick = false
        campaign = state.note(if (CityOrder.canRun(id, cityPick)) "再点执行。" else "先点一名在城武将。")
    }

    private fun startRoadMarch(state: FieldState, fromId: String, targetId: String) {
        val before = state
        val next = RoadMarch.depart(state, fromId, targetId, sites, atlas)
        pendingMarchFrom = if (next.bands.any { RoadMarch.marching(it) && it.forceId == state.humanId && it.marchFrom == fromId }) {
            null
        } else {
            fromId
        }
        campaign = next
        hearBattle(before.log)
        cityMenu = null
        pendingCity = null
        selectedSite = byId[targetId]
        RoadMarch.meetToOpen(next, sites)?.let { openField(it) }
        refreshReach()
        layoutButtons()
    }

    private fun confirmCity() {
        val state = campaign ?: return
        val cmd = pendingCity ?: return
        if (!CityOrder.canRun(cmd, cityPick)) {
            campaign = state.note("先点一名在城武将。")
            return
        }
        val who = cityPick
        pendingCity = null
        val site = selectedSite?.id
        campaign = when (cmd) {
            "govern" -> Season.assign(state, who!!, Practice.POLITICS)
            "train" -> Season.assign(state, who!!, Practice.WAR)
            "search" -> Season.search(state)
            "employ" -> {
                val wild = Season.roster(state, RosterFilter.WILD, null)
                    .firstOrNull { it.city != null && state.holds[it.city]?.forceId == state.humanId }
                if (who == null || wild == null) state.note("先点一名自己的人，城里也要有在野武将。")
                else Season.employ(state, wild.id, who)
            }
            "envoy" -> {
                if (who == null) state.note("先点一名在城武将。")
                else {
                    pactOfficer = who
                    pactForce = null
                    state.note("先点一方势力。")
                }
            }
            "march" -> {
                if (site == null) state.note("先点一座自己的城。")
                else {
                    pendingMarchFrom = site
                    state.note(RoadMarch.PICK_TARGET)
                }
            }
            "recruit" -> cityAct(state, site) { Season.recruit(state, it) }
            "calm" -> {
                if (who == null || site == null) state.note("先点一名在城武将。")
                else Season.calm(state, site, who)
            }
            "drill" -> cityAct(state, site) { Season.drill(state, it) }
            "stock" -> cityAct(state, site) { Season.prepareSiege(state, it) }
            "haul" -> cityAct(state, site) { Season.transport(state, it, Season.linksOf(sites)) }
            "build" -> cityAct(state, site) {
                val kind = Facility.entries[facilityPick % Facility.entries.size]
                facilityPick++
                Season.build(state, it, kind)
            }
            "craft" -> cityAct(state, site) { Season.craft(state, it) }
            "tech" -> {
                techPick = true
                state.note("先点一项。")
            }
            "save" -> {
                Season.save(state)
                state.note("第 ${state.season} 旬存档了。")
            }
            "load" -> {
                try {
                    val loaded = Season.load(sites = sites)
                    restoreLocal(loaded)
                    loaded.note("读档回到第 ${loaded.season} 旬。")
                } catch (_: Exception) {
                    state.note("没有存档。")
                }
            }
            else -> state
        }
        refreshReach()
    }

    private fun overLog(screenX: Int, screenY: Int): Boolean {
        val slot = scene.logSlot ?: return false
        val yUp = Gdx.graphics.height - screenY
        return screenX.toFloat() in slot.x..slot.x + slot.w && yUp.toFloat() in slot.y..slot.y + slot.h
    }

    private fun miniSlot(): HudRect? {
        if (localMap != null || !scene.inPlay || !mapReady()) return null
        return MiniMap.slot(
            Gdx.graphics.width.toFloat(),
            Gdx.graphics.height.toFloat(),
            scene.scale,
            scene.logSlot,
        )
    }

    private fun overMiniMap(screenX: Int, screenY: Int): Boolean {
        val slot = miniSlot() ?: return false
        val yUp = (Gdx.graphics.height - screenY).toFloat()
        return MiniMap.contains(slot, screenX.toFloat(), yUp)
    }

    private fun jumpMiniMap(screenX: Int, screenY: Int) {
        val slot = miniSlot() ?: return
        val yUp = (Gdx.graphics.height - screenY).toFloat()
        val (worldX, worldY) = MiniMap.worldAt(slot, screenX.toFloat(), yUp)
        camera.position.set(worldX, worldY, 0f)
        clampCamera()
        camera.update()
    }

    private fun drawMiniMapPaper() {
        val slot = miniSlot() ?: return
        drawPaper(slot, scene.scale)
    }

    private fun drawMiniMapThumb() {
        val slot = miniSlot() ?: return
        val map = mapTexture ?: return
        batch.draw(map, slot.x, slot.y, slot.w, slot.h)
    }

    private fun drawMiniMapLabel() {
        val slot = miniSlot() ?: return
        font.data.setScale(scene.scale * 0.72f)
        font.color = Color(0.16f, 0.12f, 0.08f, 1f)
        font.draw(batch, MiniMap.LABEL, slot.x, slot.y + slot.h + 16f * scene.scale)
    }

    private fun drawMiniMapCities() {
        val slot = miniSlot() ?: return
        val half = MiniMap.CITY_DOT * scene.scale
        for (site in sites) {
            val (x, y) = MiniMap.cityAt(slot, site.x, site.y)
            val tint = forceColor(campaign?.holds?.get(site.id)?.forceId ?: site.startForce)
            shapes.color = tint
            shapes.rect(x - half, y - half, half * 2f, half * 2f)
        }
    }

    private fun drawMiniMapView() {
        val slot = miniSlot() ?: return
        val viewW = camera.viewportWidth * camera.zoom
        val viewH = camera.viewportHeight * camera.zoom
        val box = MiniMap.viewBox(slot, camera.position.x, camera.position.y, viewW, viewH)
        if (box.w < 2f || box.h < 2f) return
        shapes.color = Color(0.55f, 0.12f, 0.08f, 0.95f)
        Gdx.gl.glLineWidth(1.8f)
        shapes.rect(box.x, box.y, box.w, box.h)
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
        val titles = Gdx.files.internal("fonts/charset.txt").readString("UTF-8")
        val body = Gdx.files.internal("fonts/body.txt").readString("UTF-8") + Hud.requiredText() + FieldPlay.GLYPHS
        font = generator.generateFont(fontParam(body, 22))
        titleFont = generator.generateFont(fontParam(titles, 34))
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

    private fun applyShot(shot: Shot) {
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
            selectedTerrain = grid?.atWorld(site.x, site.y)?.terrain ?: TerrainField.terrainAt(site.x, site.y)
            terrainPoint = ""
            hasPick = true
        }
        layoutButtons()
    }

    private fun saveShot(name: String, dir: String? = shotDir) {
        val folder = dir ?: return
        val w = Gdx.graphics.backBufferWidth
        val h = Gdx.graphics.backBufferHeight
        val raw = ScreenUtils.getFrameBufferPixmap(0, 0, w, h)
        val flipped = Pixmap(w, h, raw.format)
        for (y in 0 until h) {
            for (x in 0 until w) flipped.drawPixel(x, y, raw.getPixel(x, h - 1 - y))
        }
        val file = Gdx.files.absolute("$folder/$name")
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
                val hit = buttonAt(screenX, screenY)
                heldButton = hit?.id
                hoverButton = hit?.takeIf { it.enabled }?.id
                dragging = hit == null && !overMiniMap(screenX, screenY)
                logDrag = hit == null && overLog(screenX, screenY)
                hoverMarch(screenX, screenY)
                logDragDy = 0f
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
                    if (!holdingInput()) camera.zoom = (pinchZoom * pinchStart / dist).coerceIn(minZoom, maxZoom)
                    clampCamera()
                }
                return true
            }
            if (pointer == 0 && heldButton != null) {
                val hit = buttonAt(screenX, screenY)
                hoverButton = hit?.takeIf { it.enabled }?.id
                pointerX = screenX
                pointerY = screenY
                return true
            }
            if (!holdingInput() && pointer == 0 && dragging) {
                hoverButton = null
                if (logDrag) {
                    val line = 28f * scene.scale
                    if (line > 1f) {
                        logDragDy += pointerY - screenY
                        val steps = (logDragDy / line).toInt()
                        if (steps != 0) {
                            logScroll = (logScroll + steps).coerceAtLeast(0)
                            logDragDy -= steps * line
                        }
                    }
                } else {
                    pan(screenX - pointerX, screenY - pointerY)
                }
                pointerX = screenX
                pointerY = screenY
            }
            return true
        }

        override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
            if (pointer == 0 && hypot((screenX - downX).toFloat(), (screenY - downY).toFloat()) < 10f) onTap(screenX, screenY)
            heldButton = null
            hoverButton = buttonAt(screenX, screenY)?.takeIf { it.enabled }?.id
            if (holdingInput()) return true
            dragging = false
            logDrag = false
            return true
        }

        override fun mouseMoved(screenX: Int, screenY: Int): Boolean {
            hoverButton = buttonAt(screenX, screenY)?.takeIf { it.enabled }?.id
            hoverMarch(screenX, screenY)
            layoutButtons()
            return false
        }

        override fun scrolled(amountX: Float, amountY: Float): Boolean {
            if (holdingInput()) return true
            if (overLog(Gdx.input.x, Gdx.input.y)) {
                logScroll = (logScroll + amountY.toInt()).coerceAtLeast(0)
                return true
            }
            val beforeX = cursorX()
            val beforeY = cursorY()
            camera.zoom = (camera.zoom * (1f + amountY * 0.12f)).coerceIn(minZoom, maxZoom)
            camera.update()
            val afterX = cursorX()
            val afterY = cursorY()
            camera.position.add(beforeX - afterX, beforeY - afterY, 0f)
            clampCamera()
            return true
        }

        override fun keyDown(keycode: Int): Boolean {
            when (keycode) {
                Input.Keys.R -> if (!briefing) press("reset")
                Input.Keys.ESCAPE -> if (briefing) press("brief-close")
                Input.Keys.ENTER -> if (playBattle && !briefing) press("turn")
                Input.Keys.N -> if (playBattle && !briefing) press("strike")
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

    private data class Shot(
        val file: String,
        val hex: Boolean,
        val zoom: Float,
        val cx: Float,
        val cy: Float,
        val siteId: String?,
    )

    companion object {
        private val SHOTS = listOf(
            Shot("map-overview.png", false, 1f, 0.5f, 0.5f, null),
            Shot("map-zoom.png", false, 0.42f, 0.52f, 0.40f, null),
            Shot("map-site.png", false, 0.42f, 0.50f, 0.38f, "xiangyang"),
        )

        private const val MOUNTAIN_STAMPS = 8
        private const val MOUNTAIN_WIDTH = 0.078f

        fun shotDirectory(args: Array<String>): String? {
            val index = args.indexOf("--shots")
            if (index < 0 || index + 1 >= args.size) return null
            return args[index + 1]
        }

        fun battleShotDirectory(args: Array<String>): String? {
            val index = args.indexOf("--battle-shots")
            if (index < 0 || index + 1 >= args.size) return null
            return args[index + 1]
        }

        fun xunDirectory(args: Array<String>): String? {
            val index = args.indexOf("--xun")
            if (index < 0 || index + 1 >= args.size) return null
            return args[index + 1]
        }
    }
}
