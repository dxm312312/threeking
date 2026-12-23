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
 * 谁的地仍由离最近的有主城关决定，只用于城关和部队，不画进地面。
 */
object InkBake {
    const val SIZE = 1600

    fun texture(style: InkStyle, sites: List<Site>): Texture {
        val pixmap = pixmap(style, sites)
        val texture = Texture(pixmap)
        pixmap.dispose()
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        return texture
    }

    /** 只生成像素，不上传显存。可以在渲染线程之外调用。 */
    fun pixmap(style: InkStyle, sites: List<Site>): Pixmap = paint(style, sites)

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
    private fun paint(style: InkStyle, sites: List<Site>): Pixmap {
        val surface = Surface(SIZE, SIZE)
        surface.fillTerrain()
        surface.paintShores()
        surface.paintRidges()
        surface.paintCoast()
        return surface.toPixmap()
    }

    private class Surface(val w: Int, val h: Int) {
        val px = IntArray(w * h)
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
                }
            }
        }

        fun paintShores() {
            for (y in 1 until h - 1) {
                val v = yToV(y)
                for (x in 1 until w - 1) {
                    val u = xToU(x)
                    if (!Geo.landAt(u, v) || wet(u, v)) continue
                    val river = riverDistance(u, v)
                    val lake = lakeEdge(u, v)
                    val bank = min(river - riverWidth(u, v), lake)
                    if (bank in 0f..0.0075f) {
                        val t = 1f - bank / 0.0075f
                        blend(x, y, 186, 168, 112, 0.28f + t * 0.42f)
                    }
                }
            }
        }

        fun paintRidges() {
            val stone = Rgb(118, 110, 96)
            val shade = Rgb(82, 76, 66)
            for (ridge in Geo.ridges) {
                strokeChain(ridge, 0.0085f, shade, 0.34f, skipWater = true)
                strokeChain(ridge, 0.0042f, stone, 0.62f, skipWater = true)
            }
        }

        fun paintCoast() {
            val foam = Rgb(214, 226, 214)
            val ink = Rgb(28, 68, 92)
            val foreign = Rgb(78, 76, 70)
            for (y in 1 until h - 1) {
                for (x in 1 until w - 1) {
                    val i = y * w + x
                    val playable = playableMask[i]
                    val neighbor = neighborMask[i]
                    if (!playable && !neighbor) continue
                    if (shoreMask(x + 1, y) && shoreMask(x - 1, y) && shoreMask(x, y + 1) && shoreMask(x, y - 1)) continue
                    if (playable) {
                        blend(x, y, foam.r, foam.g, foam.b, 0.28f)
                        blend(x, y, ink.r, ink.g, ink.b, 0.72f)
                    } else {
                        blend(x, y, foreign.r, foreign.g, foreign.b, 0.70f)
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
            val terrain = TerrainField.terrainAt(u, v)
            val n = Geo.noise(x * 0.045f, y * 0.045f)
            val fine = Geo.noise(x * 0.19f + 3.2f, y * 0.19f)
            val grain = Geo.noise(x * 0.41f + 8.1f, y * 0.41f)
            if (terrain == Terrain.SEA && neighborMask[y * w + x]) return neighborColor(n, fine, grain)
            return when (terrain) {
                Terrain.SEA -> seaColor(u, v, n, fine)
                Terrain.WATER, Terrain.FORD -> waterColor(u, v, n, fine, terrain == Terrain.FORD)
                Terrain.MOUNTAIN -> mountainColor(u, v, n, fine)
                Terrain.HILL -> hillColor(n, fine, grain)
                Terrain.FOREST -> forestColor(n, fine, grain)
                Terrain.GRASS -> grassColor(n, fine, grain)
                Terrain.PLAIN -> plainColor(n, fine, grain)
                Terrain.ROAD -> pack(mix(156, 176, n), mix(132, 150, n), mix(88, 104, fine))
                Terrain.PLANK -> pack(mix(124, 146, n), mix(94, 114, n), mix(62, 78, fine))
            }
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

        private fun mountainColor(u: Float, v: Float, n: Float, fine: Float): Int {
            val peak = nearestPeak(u, v)
            val height = ((0.032f - peak) / 0.032f).coerceIn(0f, 1f)
            val rock = Geo.noise(u * 42f, v * 42f)
            val ridge = Geo.noise(u * 18f + 2.4f, v * 18f)
            val r = mix(96, 186, height) + ((rock - 0.5f) * 26f).toInt() - ((ridge - 0.5f) * 18f).toInt()
            val g = mix(90, 172, height) + ((n - 0.5f) * 18f).toInt()
            val b = mix(78, 150, fine) + (height * 16f).toInt()
            return pack(r, g, b)
        }

        private fun hillColor(n: Float, fine: Float, grain: Float): Int {
            val roll = if (fine > 0.58f) 12 else -8
            return pack(
                mix(132, 162, n) + roll,
                mix(128, 150, grain) + roll / 2,
                mix(78, 102, fine),
            )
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

        private fun strokeChain(
            chain: List<Pair<Float, Float>>,
            radiusWorld: Float,
            color: Rgb,
            alpha: Float,
            skipWater: Boolean = false,
        ) {
            val radius = radiusWorld * w
            for (i in 0 until chain.lastIndex) {
                val a = chain[i]
                val b = chain[i + 1]
                stroke(
                    uToX(a.first).toFloat(), vToY(a.second).toFloat(),
                    uToX(b.first).toFloat(), vToY(b.second).toFloat(),
                    radius, color, alpha, skipWater,
                )
            }
        }

        private fun stroke(
            ax: Float, ay: Float, bx: Float, by: Float,
            radius: Float, color: Rgb, alpha: Float, skipWater: Boolean = false,
        ) {
            val len = hypot(bx - ax, by - ay)
            val steps = (len / (radius * 0.42f)).toInt().coerceAtLeast(1)
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                stamp(ax + (bx - ax) * t, ay + (by - ay) * t, radius, color.r, color.g, color.b, alpha, skipWater)
            }
        }

        private fun stamp(
            cx: Float, cy: Float, radius: Float,
            r: Int, g: Int, b: Int, alpha: Float, skipWater: Boolean = false,
        ) {
            val rad = radius.coerceAtLeast(1f)
            val box = rad.toInt() + 1
            val ix = cx.toInt()
            val iy = cy.toInt()
            val rr = rad * rad
            for (y in iy - box..iy + box) {
                for (x in ix - box..ix + box) {
                    val dx = x - cx
                    val dy = y - cy
                    if (dx * dx + dy * dy > rr) continue
                    if (skipWater && waterPixel(x, y)) continue
                    blend(x, y, r, g, b, alpha)
                }
            }
        }

        private fun waterPixel(x: Int, y: Int): Boolean {
            if (x !in 0 until w || y !in 0 until h) return false
            return wet(xToU(x), yToV(y))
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

    private fun nearestPeak(x: Float, y: Float): Float {
        var best = 9f
        for (peak in Geo.peaks) {
            val d = hypot(x - peak.x, y - peak.y) / peak.scale
            best = min(best, d)
        }
        return best
    }

    private fun mix(lo: Int, hi: Int, t: Float) = lo + ((hi - lo) * t).toInt()

    private fun pack(r: Int, g: Int, b: Int): Int {
        val rr = r.coerceIn(0, 255)
        val gg = g.coerceIn(0, 255)
        val bb = b.coerceIn(0, 255)
        return (rr shl 16) or (gg shl 8) or bb
    }

    private data class Rgb(val r: Int, val g: Int, val b: Int)
}
