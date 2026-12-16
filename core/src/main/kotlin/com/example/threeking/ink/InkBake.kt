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
 * 把山水画进一张贴图。格子、城关和文字另外画，放大后仍然清楚。
 */
object InkBake {
    const val SIZE = 1600

    fun texture(style: InkStyle): Texture {
        val pixmap = paint(style)
        val texture = Texture(pixmap)
        pixmap.dispose()
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        return texture
    }

    private fun paint(style: InkStyle): Pixmap {
        val surface = Surface(SIZE, SIZE)
        val paper = paperOf(style)
        val ink = inkOf(style)
        surface.fillPaper(paper, style)
        surface.washLandAndSea(style, paper)
        surface.mountains(style, ink)
        surface.rivers(style, paper)
        surface.forests(style)
        surface.coast(ink)
        return surface.toPixmap()
    }

    private fun paperOf(style: InkStyle): Rgb = when (style) {
        InkStyle.INK -> Rgb(236, 230, 216)
        InkStyle.WASH -> Rgb(242, 232, 208)
        InkStyle.SEAL -> Rgb(214, 196, 164)
    }

    private fun inkOf(style: InkStyle): Rgb = when (style) {
        InkStyle.INK -> Rgb(42, 38, 34)
        InkStyle.WASH -> Rgb(48, 40, 32)
        InkStyle.SEAL -> Rgb(22, 16, 12)
    }

    private class Surface(val w: Int, val h: Int) {
        val px = IntArray(w * h)

        fun fillPaper(paper: Rgb, style: InkStyle) {
            val stain = if (style == InkStyle.SEAL) 28 else 16
            for (y in 0 until h) {
                val v = y / (h - 1f)
                val row = y * w
                for (x in 0 until w) {
                    val u = x / (w - 1f)
                    val grain = Geo.noise(u * 4.2f, v * 4.2f)
                    val speckle = Geo.noise(u * 210f, v * 210f)
                    var r = paper.r + ((grain - 0.5f) * 18f).toInt()
                    var g = paper.g + ((grain - 0.5f) * 16f).toInt()
                    var b = paper.b + ((grain - 0.5f) * 12f).toInt()
                    if (speckle > 0.86f) {
                        r -= stain / 3
                        g -= stain / 3
                        b -= stain / 4
                    }
                    if (y % 4 == 0) {
                        r -= 2
                        g -= 2
                        b -= 1
                    }
                    px[row + x] = pack(r, g, b)
                }
            }
        }

        fun washLandAndSea(style: InkStyle, paper: Rgb) {
            for (y in 0 until h) {
                val v = y / (h - 1f)
                for (x in 0 until w) {
                    val u = x / (w - 1f)
                    val ju = u + (Geo.noise(u * 17f, v * 17f) - 0.5f) * 0.030f
                    val jv = v + (Geo.noise(u * 17f + 4.2f, v * 17f) - 0.5f) * 0.030f
                    if (Geo.landAt(ju, jv)) {
                        val tone = landTone(style, u, v)
                        val ripple = Geo.noise(u * 9f, v * 9f)
                        blend(x, y, tone.r, tone.g, tone.b, 0.62f + ripple * 0.08f)
                    } else {
                        val sea = seaTone(style)
                        val wave = 0.5f + 0.5f * kotlin.math.sin(v * 90f + Geo.noise(u * 6f, v * 2f) * 3f)
                        blend(x, y, sea.r, sea.g, sea.b, 0.45f + wave * 0.18f)
                        if (wave > 0.82f) blend(x, y, paper.r, paper.g, paper.b, 0.12f)
                    }
                }
            }
        }

        fun mountains(style: InkStyle, ink: Rgb) {
            val weight = if (style == InkStyle.SEAL) 1.25f else 1f
            for (peak in Geo.peaks) {
                val reach = 0.050f * peak.scale
                val box = (reach * w).toInt() + 2
                val cx = uToX(peak.x)
                val cy = vToY(peak.y)
                for (y in cy - box..cy + box) {
                    for (x in cx - box..cx + box) {
                        if (x !in 0 until w || y !in 0 until h) continue
                        val u = xToU(x)
                        val v = yToV(y)
                        if (!Geo.landAt(u, v)) continue
                        val d = hypot(u - peak.x, v - peak.y)
                        if (d > reach) continue
                        val shade = (1f - d / reach)
                        val mass = shade * shade * 0.28f * weight
                        blend(x, y, ink.r + 40, ink.g + 36, ink.b + 30, mass)
                        val fiber = Geo.noise(u * 150f, v * 26f)
                        val down = Geo.noise(u * 18f + peak.x * 10f, v * 70f)
                        if (fiber > 0.56f && down > 0.34f && shade > 0.15f) {
                            blend(x, y, ink.r, ink.g, ink.b, (0.18f + shade * 0.55f) * weight)
                        }
                    }
                }
            }
        }

        fun rivers(style: InkStyle, paper: Rgb) {
            val water = when (style) {
                InkStyle.INK -> Rgb(158, 166, 168)
                InkStyle.WASH -> Rgb(132, 170, 182)
                InkStyle.SEAL -> Rgb(64, 92, 102)
            }
            strokeChain(Geo.yellow, 0.009f, water, 0.55f)
            strokeChain(Geo.yellow, 0.004f, paper, 0.45f)
            strokeChain(Geo.han, 0.0055f, water, 0.5f)
            strokeChain(Geo.han, 0.0024f, paper, 0.4f)
            strokeChain(Geo.yangtze, 0.012f, water, 0.58f)
            strokeChain(Geo.yangtze, 0.005f, paper, 0.5f)
            for (lake in Geo.lakes) {
                stampEllipse(lake.x, lake.y, lake.rx, lake.ry, water, 0.62f)
                stampEllipse(lake.x, lake.y, lake.rx * 0.55f, lake.ry * 0.5f, paper, 0.28f)
            }
        }

        fun forests(style: InkStyle) {
            val leaf = when (style) {
                InkStyle.INK -> Rgb(62, 64, 52)
                InkStyle.WASH -> Rgb(58, 78, 48)
                InkStyle.SEAL -> Rgb(28, 36, 22)
            }
            val step = 5
            var y = 0
            while (y < h) {
                val v = yToV(y)
                var x = 0
                while (x < w) {
                    val u = xToU(x)
                    if (Geo.landAt(u, v) && !Geo.inLake(u, v)) {
                        val south = v > Geo.chainY(Geo.yangtze, u) + 0.015f
                        val shu = u < 0.32f && v > 0.58f
                        val clump = Geo.noise(u * 36f, v * 36f)
                        if ((south && clump > 0.58f) || (shu && clump > 0.62f)) {
                            val dab = Geo.noise(u * 80f, v * 80f)
                            if (dab > 0.45f && Geo.distToChain(u, v, Geo.yangtze) > 0.016f) {
                                blend(x, y, leaf.r, leaf.g, leaf.b, 0.55f)
                                blend(x + 1, y, leaf.r, leaf.g, leaf.b, 0.35f)
                                blend(x, y + 1, leaf.r, leaf.g, leaf.b, 0.28f)
                            }
                        }
                    }
                    x += step
                }
                y += step
            }
        }

        fun coast(ink: Rgb) {
            val poly = Geo.land
            for (i in poly.indices) {
                val a = poly[i]
                val b = poly[(i + 1) % poly.size]
                val ax = uToX(a.first).toFloat()
                val ay = vToY(a.second).toFloat()
                val bx = uToX(b.first).toFloat()
                val by = vToY(b.second).toFloat()
                val len = hypot(bx - ax, by - ay)
                val steps = (len / 3f).toInt().coerceAtLeast(1)
                for (s in 0..steps) {
                    val t = s / steps.toFloat()
                    val x = ax + (bx - ax) * t
                    val y = ay + (by - ay) * t
                    val u = xToU(x.toInt())
                    val v = yToV(y.toInt())
                    if (Geo.noise(u * 40f, v * 40f) < 0.28f) continue
                    val nx = -(by - ay) / len
                    val ny = (bx - ax) / len
                    val reach = 2f + Geo.noise(u * 15f, v * 15f) * 5f
                    stamp(x - nx * reach * 0.3f, y - ny * reach * 0.3f, reach, ink.r, ink.g, ink.b, 0.45f)
                }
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
                val wobble = (Geo.noise(px * 0.04f, py * 0.04f) - 0.5f) * radius * 0.9f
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
                    blend(x, y, color.r, color.g, color.b, alpha * (1f - d))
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
                    val fall = 1f - d2 / rr
                    blend(x, y, r, g, b, alpha * fall * fall)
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

    private fun landTone(style: InkStyle, u: Float, v: Float): Rgb {
        val north = v < Geo.chainY(Geo.yellow, u)
        val south = v > Geo.chainY(Geo.yangtze, u)
        return when (style) {
            InkStyle.INK -> Rgb(208, 200, 184)
            InkStyle.WASH -> when {
                north -> Rgb(216, 190, 146)
                south -> Rgb(168, 178, 142)
                else -> Rgb(204, 190, 162)
            }
            InkStyle.SEAL -> when {
                north -> Rgb(176, 146, 102)
                south -> Rgb(124, 128, 96)
                else -> Rgb(156, 136, 106)
            }
        }
    }

    private fun seaTone(style: InkStyle): Rgb = when (style) {
        InkStyle.INK -> Rgb(168, 176, 178)
        InkStyle.WASH -> Rgb(138, 172, 184)
        InkStyle.SEAL -> Rgb(72, 100, 110)
    }

    private fun pack(r: Int, g: Int, b: Int): Int {
        val rr = r.coerceIn(0, 255)
        val gg = g.coerceIn(0, 255)
        val bb = b.coerceIn(0, 255)
        return (rr shl 16) or (gg shl 8) or bb
    }

    private data class Rgb(val r: Int, val g: Int, val b: Int)
}
