package com.example.threeking.ink

import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import java.nio.ByteBuffer
import kotlin.math.hypot
import kotlin.math.min

enum class InkStyle(val title: String) {
    INK("纯墨"),
    WASH("淡彩"),
    SEAL("焦墨"),
}

/**
 * 方格策略底图。陆海轮廓按 262 年三国历史地图，西、北、南接到图框，只有东面是海。
 * 陆地按草原、平原、森林、丘陵和高山分开贴，河里是水，岸边留沙洲。
 * 塞北、西域羌地、交趾和朝鲜置灰，不进行军。
 * 谁的地由离最近的城关港决定。底图本身不染势力色，对局里另铺一层很淡的领地色。
 */
object InkBake {
    const val SIZE = NationalOverview.BAKE_SIZE

    fun texture(style: InkStyle, sites: List<Site>): Texture {
        val pixmap = pixmap(style, sites)
        val texture = Texture(pixmap)
        pixmap.dispose()
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        return texture
    }

    /** 只生成像素，不上传显存。可以在渲染线程之外调用。 */
    fun pixmap(style: InkStyle, sites: List<Site>): Pixmap = paint(style, sites)

    /** 底图像素，给不打开窗口的检查用。 */
    fun raster(style: InkStyle, sites: List<Site>): IntArray = paintSurface(style, sites).px

    /** 这一点离哪方有主的城关最近。海里也能算出最近的一方，着色时会跳过。 */
    fun realmOf(x: Float, y: Float, sites: List<Site>): String? {
        var best: String? = null
        var bestD = Float.POSITIVE_INFINITY
        for (site in sites) {
            val force = site.startForce ?: continue
            val dx = x - site.x
            val dy = y - site.y
            val distance = dx * dx + dy * dy
            if (distance < bestD) {
                bestD = distance
                best = force
            }
        }
        return best
    }

    @Suppress("UNUSED_PARAMETER")
    private fun paint(style: InkStyle, sites: List<Site>): Pixmap = paintSurface(style, sites).toPixmap()

    private fun paintSurface(style: InkStyle, sites: List<Site>): Surface {
        TerrainField.bindSites(sites)
        val surface = Surface(SIZE, SIZE)
        surface.fillTerrain()
        surface.paintBorders()
        surface.paintShores()
        surface.paintCoast()
        return surface
    }

    private class Surface(val w: Int, val h: Int) {
        val px = IntArray(w * h)
        val kind = ByteArray(w * h)
        val playableMask = BooleanArray(w * h)
        val neighborMask = BooleanArray(w * h)

        fun fillTerrain() {
            for (y in 0 until h) {
                val v = yToV(y)
                val row = y * w
                for (x in 0 until w) {
                    val u = xToU(x)
                    val i = row + x
                    playableMask[i] = Geo.landAt(u, v)
                    neighborMask[i] = !playableMask[i] && Geo.neighborAt(u, v)
                    px[i] = colorAt(u, v, x, y)
                    kind[i] = kindAt(u, v, i)
                }
            }
        }

        /** 陆地交界在 3 个像素内把两边颜色掺在一起。路心不参与，免得路上被抹平。 */
        fun paintBorders() {
            val src = px.copyOf()
            val radius = 3
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val i = y * w + x
                    if (kind[i] == KIND_ROAD) continue
                    var mixed = false
                    var r = 0
                    var g = 0
                    var b = 0
                    var n = 0
                    val y0 = (y - radius).coerceAtLeast(0)
                    val y1 = (y + radius).coerceAtMost(h - 1)
                    val x0 = (x - radius).coerceAtLeast(0)
                    val x1 = (x + radius).coerceAtMost(w - 1)
                    for (ny in y0..y1) {
                        val nrow = ny * w
                        for (nx in x0..x1) {
                            val ni = nrow + nx
                            if (kind[ni] != kind[i]) mixed = true
                            val p = src[ni]
                            r += (p shr 16) and 255
                            g += (p shr 8) and 255
                            b += p and 255
                            n++
                        }
                    }
                    if (!mixed || n == 0) continue
                    val t = 0.42f
                    val dst = src[i]
                    px[i] = pack(
                        (((dst shr 16) and 255) * (1f - t) + (r / n) * t).toInt(),
                        (((dst shr 8) and 255) * (1f - t) + (g / n) * t).toInt(),
                        ((dst and 255) * (1f - t) + (b / n) * t).toInt(),
                    )
                }
            }
        }

        fun paintShores() {
            val bankW = 0.010f
            for (y in 1 until h - 1) {
                val v = yToV(y)
                for (x in 1 until w - 1) {
                    val u = xToU(x)
                    if (!Geo.landAt(u, v) || wet(u, v)) continue
                    val river = riverDistance(u, v)
                    val lake = lakeEdge(u, v)
                    val bank = min(river - riverWidth(u, v), lake)
                    if (bank in 0f..bankW) {
                        val t = 1f - bank / bankW
                        blend(x, y, 186, 168, 112, 0.18f + t * 0.36f)
                    }
                }
            }
        }

        fun paintCoast() {
            val beach = Rgb(214, 206, 168)
            val deep = Rgb(22, 58, 86)
            val foreign = Rgb(78, 76, 70)
            val radius = 4
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val i = y * w + x
                    val playable = playableMask[i]
                    val neighbor = neighborMask[i]
                    if (!playable && !neighbor && kind[i] != KIND_SEA) continue
                    var sea = 0
                    var land = 0
                    var gray = 0
                    val y0 = (y - radius).coerceAtLeast(0)
                    val y1 = (y + radius).coerceAtMost(h - 1)
                    val x0 = (x - radius).coerceAtLeast(0)
                    val x1 = (x + radius).coerceAtMost(w - 1)
                    for (ny in y0..y1) {
                        val nrow = ny * w
                        for (nx in x0..x1) {
                            val ni = nrow + nx
                            when {
                                playableMask[ni] -> land++
                                neighborMask[ni] -> gray++
                                else -> sea++
                            }
                        }
                    }
                    val total = (sea + land + gray).coerceAtLeast(1)
                    if (playable && sea > 0) {
                        val t = (sea.toFloat() / total).coerceIn(0f, 1f)
                        blend(x, y, beach.r, beach.g, beach.b, 0.18f + t * 0.42f)
                    } else if (kind[i] == KIND_SEA && land + gray > 0) {
                        val t = ((land + gray).toFloat() / total).coerceIn(0f, 1f)
                        blend(x, y, deep.r, deep.g, deep.b, 0.16f + t * 0.38f)
                    } else if (neighbor && (sea > 0 || land > 0)) {
                        blend(x, y, foreign.r, foreign.g, foreign.b, 0.22f)
                    }
                }
            }
        }

        private fun shoreMask(x: Int, y: Int): Boolean {
            if (x < 0 || y < 0 || y >= h) return true
            if (x >= w) return false
            val i = y * w + x
            return playableMask[i] || neighborMask[i]
        }

        private fun colorAt(u: Float, v: Float, x: Int, y: Int): Int {
            val terrain = TerrainField.groundAt(u, v)
            val painted = if (terrain == Terrain.MOUNTAIN || terrain == Terrain.HILL) {
                TerrainField.coverAt(u, v)
            } else {
                terrain
            }
            val n = Geo.noise(x * 0.045f, y * 0.045f)
            val fine = Geo.noise(x * 0.19f + 3.2f, y * 0.19f)
            val grain = Geo.noise(x * 0.41f + 8.1f, y * 0.41f)
            if (painted == Terrain.SEA && neighborMask[y * w + x]) return neighborColor(n, fine, grain)
            val ground = when (painted) {
                Terrain.SEA -> seaColor(u, v, n, fine)
                Terrain.WATER, Terrain.FORD -> waterColor(u, v, n, fine, painted == Terrain.FORD)
                Terrain.MOUNTAIN, Terrain.HILL -> plainColor(n, fine, grain)
                Terrain.FOREST -> forestColor(n, fine, grain)
                Terrain.GRASS -> grassColor(n, fine, grain)
                Terrain.PLAIN, Terrain.ROAD -> plainColor(n, fine, grain)
                Terrain.PLANK -> pack(mix(124, 146, n), mix(94, 114, n), mix(62, 78, fine))
            }
            val shaded = if (terrain == Terrain.MOUNTAIN || terrain == Terrain.HILL) {
                shadePeak(ground, u, v, terrain)
            } else {
                ground
            }
            return wearRoad(shaded, painted, u, v, n, fine)
        }

        /** 山和丘在底图上留一层淡影，全图不贴山形时仍能看出山脉。 */
        private fun shadePeak(base: Int, u: Float, v: Float, terrain: Terrain): Int {
            val dist = TerrainField.peakDistance(u, v)
            val t = (1f - dist / TerrainField.HILL_REACH).coerceIn(0f, 1f)
            val strength = if (terrain == Terrain.MOUNTAIN) MOUNTAIN_SHADE else HILL_SHADE
            return mixPacked(base, pack(MOUNTAIN_R, MOUNTAIN_G, MOUNTAIN_B), t * strength)
        }

        private fun kindAt(u: Float, v: Float, i: Int): Byte {
            if (neighborMask[i]) return KIND_GRAY
            if (!playableMask[i]) return KIND_SEA
            val terrain = TerrainField.groundAt(u, v)
            val painted = if (terrain == Terrain.MOUNTAIN || terrain == Terrain.HILL) {
                TerrainField.coverAt(u, v)
            } else {
                terrain
            }
            if (painted == Terrain.PLAIN || painted == Terrain.GRASS ||
                painted == Terrain.FOREST || painted == Terrain.HILL
            ) {
                if (TerrainField.roadDistance(u, v) < TerrainField.ROAD_HALF) return KIND_ROAD
            }
            return when (painted) {
                Terrain.SEA -> KIND_SEA
                Terrain.WATER, Terrain.FORD -> KIND_WATER
                Terrain.FOREST -> KIND_FOREST
                Terrain.GRASS -> KIND_GRASS
                Terrain.PLANK -> KIND_PLANK
                else -> KIND_PLAIN
            }
        }

        /** 土路顺着当地地面轻轻磨损，路边淡掉，不另画一条色带。 */
        private fun wearRoad(base: Int, terrain: Terrain, u: Float, v: Float, n: Float, fine: Float): Int {
            if (terrain != Terrain.PLAIN && terrain != Terrain.GRASS &&
                terrain != Terrain.FOREST && terrain != Terrain.HILL
            ) {
                return base
            }
            val dist = TerrainField.roadDistance(u, v)
            if (dist >= TerrainField.ROAD_FADE) return base
            val t = (1f - dist / TerrainField.ROAD_FADE).coerceIn(0f, 1f)
            val wear = t * t * (3f - 2f * t)
            val patch = 0.62f + Geo.noise(u * 86f + n, v * 86f + fine) * 0.38f
            val worn = pack(
                (((base shr 16) and 255) * 0.90f).toInt(),
                (((base shr 8) and 255) * 0.88f).toInt(),
                ((base and 255) * 0.80f).toInt() + 6,
            )
            val strength = if (terrain == Terrain.FOREST) 0.46f else 0.34f
            return mixPacked(base, worn, wear * patch * strength)
        }

        private fun neighborColor(n: Float, fine: Float, grain: Float): Int {
            return pack(
                mix(112, 132, n),
                mix(110, 128, fine),
                mix(102, 118, grain),
            )
        }

        private fun seaColor(u: Float, v: Float, n: Float, fine: Float): Int {
            val wave = Geo.noise(u * 18f, v * 18f)
            val deep = 0.55f + n * 0.25f
            return pack(
                mix(28, 62, wave * deep),
                mix(78, 118, fine),
                mix(118, 158, n),
            )
        }

        private fun waterColor(u: Float, v: Float, n: Float, fine: Float, ford: Boolean): Int {
            val dist = riverDistance(u, v)
            val width = riverWidth(u, v).coerceAtLeast(0.008f)
            val mid = (1f - (dist / width).coerceIn(0f, 1f))
            val r = mix(46, 86, n) - (mid * 18f).toInt()
            val g = mix(108, 148, fine) - (mid * 10f).toInt()
            val b = mix(148, 186, n)
            if (ford) return pack(r + 18, g + 16, b + 8)
            return pack(r, g, b)
        }

        private fun forestColor(n: Float, fine: Float, grain: Float): Int {
            val canopy = fine > 0.62f || grain > 0.78f
            return if (canopy) {
                pack(mix(22, 46, n), mix(78, 108, fine), mix(28, 48, grain))
            } else {
                pack(mix(38, 64, n), mix(92, 122, fine), mix(36, 58, grain))
            }
        }

        private fun grassColor(n: Float, fine: Float, grain: Float): Int {
            val tuft = grain > 0.68f
            return if (tuft) {
                pack(mix(132, 158, n), mix(154, 178, fine), mix(58, 78, grain))
            } else {
                pack(mix(150, 180, n), mix(168, 196, fine), mix(64, 86, grain))
            }
        }

        private fun plainColor(n: Float, fine: Float, grain: Float): Int {
            val field = Geo.noise(n * 5.5f + 1.4f, fine * 5.5f)
            return pack(
                mix(168, 196, field),
                mix(154, 176, n),
                mix(92, 114, grain),
            )
        }

        fun blend(x: Int, y: Int, r: Int, g: Int, b: Int, alpha: Float) {
            if (x !in 0 until w || y !in 0 until h) return
            val t = alpha.coerceIn(0f, 1f)
            if (t <= 0.004f) return
            val i = y * w + x
            val dst = px[i]
            val dr = (dst shr 16) and 255
            val dg = (dst shr 8) and 255
            val db = dst and 255
            px[i] = pack(
                dr + ((r - dr) * t).toInt(),
                dg + ((g - dg) * t).toInt(),
                db + ((b - db) * t).toInt(),
            )
        }

        fun toPixmap(): Pixmap {
            val pixmap = Pixmap(w, h, Pixmap.Format.RGBA8888)
            val buffer: ByteBuffer = pixmap.pixels
            buffer.position(0)
            for (p in px) {
                buffer.put(((p shr 16) and 255).toByte())
                buffer.put(((p shr 8) and 255).toByte())
                buffer.put((p and 255).toByte())
                buffer.put(255.toByte())
            }
            buffer.position(0)
            return pixmap
        }

        private fun uToX(u: Float) = (u * (w - 1)).toInt()
        private fun vToY(v: Float) = (v * (h - 1)).toInt()
        private fun xToU(x: Int) = x / (w - 1f)
        private fun yToV(y: Int) = y / (h - 1f)
    }

    private fun wet(u: Float, v: Float): Boolean {
        if (!Geo.landAt(u, v) || Geo.inLake(u, v)) return true
        return riverDistance(u, v) < riverWidth(u, v)
    }

    private fun riverDistance(u: Float, v: Float): Float {
        return min(
            Geo.distToChain(u, v, Geo.yellow),
            min(Geo.distToChain(u, v, Geo.yangtze), Geo.distToChain(u, v, Geo.han)),
        )
    }

    private fun riverWidth(u: Float, v: Float): Float {
        val yellow = Geo.distToChain(u, v, Geo.yellow)
        val yangtze = Geo.distToChain(u, v, Geo.yangtze)
        val han = Geo.distToChain(u, v, Geo.han)
        return when (min(yellow, min(yangtze, han))) {
            yellow -> 0.012f
            yangtze -> 0.014f
            else -> 0.008f
        }
    }

    private fun lakeEdge(u: Float, v: Float): Float {
        var best = 9f
        for (lake in Geo.lakes) {
            val nx = (u - lake.x) / lake.rx
            val ny = (v - lake.y) / lake.ry
            val inside = hypot(nx, ny)
            val edge = if (inside <= 1f) 0f else (inside - 1f) * min(lake.rx, lake.ry)
            best = min(best, edge)
        }
        return best
    }

    private fun mix(lo: Int, hi: Int, t: Float) = lo + ((hi - lo) * t).toInt()

    private fun mixPacked(from: Int, to: Int, t: Float): Int {
        val u = t.coerceIn(0f, 1f)
        return pack(
            mix((from shr 16) and 255, (to shr 16) and 255, u),
            mix((from shr 8) and 255, (to shr 8) and 255, u),
            mix(from and 255, to and 255, u),
        )
    }

    private fun pack(r: Int, g: Int, b: Int): Int {
        val rr = r.coerceIn(0, 255)
        val gg = g.coerceIn(0, 255)
        val bb = b.coerceIn(0, 255)
        return (rr shl 16) or (gg shl 8) or bb
    }

    private data class Rgb(val r: Int, val g: Int, val b: Int)

    private const val MOUNTAIN_SHADE = 0.38f
    private const val HILL_SHADE = 0.18f
    private const val MOUNTAIN_R = 86
    private const val MOUNTAIN_G = 78
    private const val MOUNTAIN_B = 62
    private const val KIND_SEA: Byte = 0
    private const val KIND_WATER: Byte = 1
    private const val KIND_GRAY: Byte = 2
    private const val KIND_FOREST: Byte = 3
    private const val KIND_GRASS: Byte = 4
    private const val KIND_PLAIN: Byte = 5
    private const val KIND_PLANK: Byte = 6
    private const val KIND_ROAD: Byte = 7
}
