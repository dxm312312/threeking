package com.example.threeking.ink

import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import java.nio.ByteBuffer
import kotlin.math.hypot

enum class InkStyle(val title: String) {
    INK("纯墨"),
    WASH("淡彩"),
    SEAL("焦墨"),
}

/**
 * 方格策略底图。海、黄河、长江、汉水、湖泊和山脊的位置不动。
 * 陆地按草地、耕地、树林、丘陵和山分开贴，不再平涂，也不用势力色染地形。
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
        surface.fillTextured()
        surface.ridgesFlat()
        surface.coastFlat()
        return surface.toPixmap()
    }


    private class Surface(val w: Int, val h: Int) {
        val px = IntArray(w * h)

        fun fillTextured() {
            val step = 4
            val cols = (w + step - 1) / step
            val rows = (h + step - 1) / step
            val kinds = ByteArray(cols * rows)
            for (gy in 0 until rows) {
                val v = yToV((gy * step).coerceAtMost(h - 1))
                val row = gy * cols
                for (gx in 0 until cols) {
                    val u = xToU((gx * step).coerceAtMost(w - 1))
                    kinds[row + gx] = sampleKind(u, v)
                }
            }
            for (y in 0 until h) {
                val gy = (y / step).coerceAtMost(rows - 1)
                val row = y * w
                val kindRow = gy * cols
                for (x in 0 until w) {
                    val gx = (x / step).coerceAtMost(cols - 1)
                    px[row + x] = textureOf(kinds[kindRow + gx].toInt(), x, y)
                }
            }
        }

        fun ridgesFlat() {
            val stone = Rgb(108, 104, 96)
            for (ridge in Geo.ridges) strokeChain(ridge, 0.009f, stone, 1f, skipWater = true)
        }

        fun coastFlat() {
            val poly = Geo.land
            val ink = Rgb(36, 72, 92)
            for (i in poly.indices) {
                val a = poly[i]
                val b = poly[(i + 1) % poly.size]
                stroke(
                    uToX(a.first).toFloat(), vToY(a.second).toFloat(),
                    uToX(b.first).toFloat(), vToY(b.second).toFloat(),
                    1.6f, ink, 1f,
                )
            }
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
                val px = ax + (bx - ax) * t
                val py = ay + (by - ay) * t
                stamp(px, py, radius, color.r, color.g, color.b, alpha, skipWater)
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
                    if (skipWater && waterAt(x, y)) continue
                    blend(x, y, r, g, b, alpha)
                }
            }
        }

        private fun waterAt(x: Int, y: Int): Boolean {
            if (x !in 0 until w || y !in 0 until h) return false
            val u = xToU(x)
            val v = yToV(y)
            if (!Geo.landAt(u, v) || Geo.inLake(u, v)) return true
            return Geo.distToChain(u, v, Geo.yellow) < 0.012f ||
                Geo.distToChain(u, v, Geo.yangtze) < 0.014f ||
                Geo.distToChain(u, v, Geo.han) < 0.008f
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

    private fun sampleKind(u: Float, v: Float): Byte {
        val terrain = TerrainField.terrainAt(u, v)
        if (terrain == Terrain.PLAIN && Geo.noise(u * 7.5f, v * 7.5f) > 0.58f) return 6
        return when (terrain) {
            Terrain.SEA -> 0
            Terrain.WATER, Terrain.FORD -> 1
            Terrain.MOUNTAIN -> 2
            Terrain.HILL -> 3
            Terrain.FOREST -> 4
            Terrain.PLAIN -> 5
            Terrain.ROAD -> 7
            Terrain.PLANK -> 8
        }.toByte()
    }

    private fun textureOf(kind: Int, x: Int, y: Int): Int {
        val n = Geo.noise(x * 0.07f, y * 0.07f)
        val fine = Geo.noise(x * 0.23f + 4f, y * 0.23f)
        return when (kind) {
            0 -> pack(mix(48, 70, n), mix(96, 124, n), mix(138, 162, fine))
            1 -> pack(mix(58, 96, n), mix(118, 156, fine), mix(156, 186, n))
            2 -> pack(mix(118, 146, n), mix(110, 134, n), mix(96, 116, fine))
            3 -> if (fine > 0.62f) pack(mix(168, 196, n), mix(156, 176, n), mix(118, 138, fine))
            else pack(mix(132, 158, n), mix(128, 146, n), mix(78, 96, fine))
            4 -> if (fine > 0.74f) pack(mix(28, 52, n), mix(72, 96, n), mix(36, 52, fine))
            else pack(mix(52, 78, n), mix(96, 124, n), mix(48, 68, fine))
            6 -> {
                val furrow = ((x / 5) + (y / 11)) % 2 == 0
                if (furrow) pack(mix(176, 198, n), mix(156, 172, n), mix(72, 92, fine))
                else pack(mix(154, 172, n), mix(138, 154, n), mix(64, 80, fine))
            }
            7 -> pack(mix(168, 188, n), mix(146, 164, n), mix(102, 118, fine))
            8 -> pack(mix(132, 154, n), mix(102, 122, n), mix(68, 84, fine))
            else -> pack(mix(118, 156, n), mix(142, 176, n), mix(64, 88, fine))
        }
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
