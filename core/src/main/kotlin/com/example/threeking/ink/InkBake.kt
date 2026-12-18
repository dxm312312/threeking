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
 * 方格策略底图：平涂海、陆、河和山脊，再铺建安五年八方的色块。
 * 谁的地仍是离最近的有主城关。格子、城关和文字另外画。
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
        surface.fillFlat()
        surface.realmsFlat(sites)
        surface.ridgesFlat()
        surface.riversFlat()
        surface.coastFlat()
        return surface.toPixmap()
    }


    private class Surface(val w: Int, val h: Int) {
        val px = IntArray(w * h)

        fun fillFlat() {
            val sea = pack(64, 122, 156)
            val land = pack(186, 178, 140)
            for (i in px.indices) px[i] = sea
            for (y in 0 until h) {
                val v = yToV(y)
                val row = y * w
                for (x in 0 until w) {
                    if (Geo.landAt(xToU(x), v)) px[row + x] = land
                }
            }
        }

        fun ridgesFlat() {
            val stone = Rgb(108, 104, 96)
            for (ridge in Geo.ridges) strokeChain(ridge, 0.009f, stone, 1f)
        }

        fun riversFlat() {
            val water = Rgb(46, 116, 164)
            strokeChain(Geo.yellow, 0.012f, water, 1f)
            strokeChain(Geo.han, 0.008f, water, 1f)
            strokeChain(Geo.yangtze, 0.014f, water, 1f)
            for (lake in Geo.lakes) stampEllipse(lake.x, lake.y, lake.rx, lake.ry, water, 1f)
        }

        fun realmsFlat(sites: List<Site>) {
            val seeds = sites.filter { it.startForce != null }
            if (seeds.isEmpty()) return
            for (y in 0 until h) {
                val v = yToV(y)
                for (x in 0 until w) {
                    val u = xToU(x)
                    if (!Geo.landAt(u, v) || Geo.inLake(u, v)) continue
                    val force = InkBake.realmOf(u, v, seeds)
                    val color = styledRealm(force)
                    blend(x, y, color.r, color.g, color.b, 0.46f)
                }
            }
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


        private fun strokeChain(chain: List<Pair<Float, Float>>, radiusWorld: Float, color: Rgb, alpha: Float) {
            val radius = radiusWorld * w
            for (i in 0 until chain.lastIndex) {
                val a = chain[i]
                val b = chain[i + 1]
                stroke(
                    uToX(a.first).toFloat(), vToY(a.second).toFloat(),
                    uToX(b.first).toFloat(), vToY(b.second).toFloat(),
                    radius, color, alpha,
                )
            }
        }

        private fun stroke(ax: Float, ay: Float, bx: Float, by: Float, radius: Float, color: Rgb, alpha: Float) {
            val len = hypot(bx - ax, by - ay)
            val steps = (len / (radius * 0.42f)).toInt().coerceAtLeast(1)
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val px = ax + (bx - ax) * t
                val py = ay + (by - ay) * t
                val wobble = 0f
                val ox = if (len < 1f) 0f else -(by - ay) / len * wobble
                val oy = if (len < 1f) 0f else (bx - ax) / len * wobble
                stamp(px + ox, py + oy, radius, color.r, color.g, color.b, alpha)
            }
        }

        private fun stampEllipse(cx: Float, cy: Float, rx: Float, ry: Float, color: Rgb, alpha: Float) {
            val px = uToX(cx)
            val py = vToY(cy)
            val prx = (rx * w).toInt() + 1
            val pry = (ry * h).toInt() + 1
            for (y in py - pry..py + pry) {
                for (x in px - prx..px + prx) {
                    val nx = (x - px) / (rx * w)
                    val ny = (y - py) / (ry * h)
                    val d = nx * nx + ny * ny
                    if (d > 1f) continue
                    blend(x, y, color.r, color.g, color.b, alpha)
                }
            }
        }

        private fun stamp(cx: Float, cy: Float, radius: Float, r: Int, g: Int, b: Int, alpha: Float) {
            val rad = radius.coerceAtLeast(1f)
            val box = rad.toInt() + 1
            val ix = cx.toInt()
            val iy = cy.toInt()
            val rr = rad * rad
            for (y in iy - box..iy + box) {
                for (x in ix - box..ix + box) {
                    val dx = x - cx
                    val dy = y - cy
                    val d2 = dx * dx + dy * dy
                    if (d2 > rr) continue
                    blend(x, y, r, g, b, alpha)
                }
            }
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

    private fun styledRealm(force: String?): Rgb = when (force) {
        "cao" -> Rgb(176, 64, 58)
        "yuan" -> Rgb(52, 92, 168)
        "liu" -> Rgb(46, 132, 86)
        "sun" -> Rgb(196, 116, 42)
        "biao" -> Rgb(124, 96, 168)
        "zhang" -> Rgb(168, 124, 64)
        "ma" -> Rgb(156, 64, 96)
        "lu" -> Rgb(78, 122, 72)
        else -> Rgb(150, 138, 122)
    }


    private fun pack(r: Int, g: Int, b: Int): Int {
        val rr = r.coerceIn(0, 255)
        val gg = g.coerceIn(0, 255)
        val bb = b.coerceIn(0, 255)
        return (rr shl 16) or (gg shl 8) or bb
    }

    private data class Rgb(val r: Int, val g: Int, val b: Int)
}
