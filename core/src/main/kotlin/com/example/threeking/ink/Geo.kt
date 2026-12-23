package com.example.threeking.ink

import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min

/**
 * 建安年间的中国示意。坐标 0..1，西小东大，北小南大。
 * 陆海轮廓按 262 年三国历史地图：西、北、南接到图框，东面是海，有渤海、山东半岛和辽东。
 * 黄河走河套后入渤海，长江出三峡东入海，汉水在夏口入江。
 */
object Geo {
    /** 河套向北，潼关折东，再入渤海。白马、官渡、孟津都压在这条线上。 */
    val yellow: List<Pair<Float, Float>> = listOf(
        0.24f to 0.34f, 0.27f to 0.28f, 0.30f to 0.22f, 0.34f to 0.195f, 0.40f to 0.195f,
        0.45f to 0.195f, 0.48f to 0.22f, 0.47f to 0.28f, 0.46f to 0.34f, 0.492f to 0.362f,
        0.542f to 0.352f, 0.578f to 0.322f, 0.62f to 0.28f, 0.66f to 0.24f,
    )

    /** 自西向东，过江州、三峡、江陵，在夏口接汉水，再过赤壁、采石、京口入海。 */
    val yangtze: List<Pair<Float, Float>> = listOf(
        0.26f to 0.64f, 0.352f to 0.612f, 0.418f to 0.598f, 0.462f to 0.588f, 0.50f to 0.575f,
        0.538f to 0.572f, 0.562f to 0.562f, 0.578f to 0.582f, 0.618f to 0.588f, 0.65f to 0.57f,
        0.688f to 0.542f, 0.732f to 0.512f, 0.74f to 0.518f,
    )

    /** 汉中以南东流，经襄阳北侧，在夏口入江。 */
    val han: List<Pair<Float, Float>> = listOf(
        0.382f to 0.490f, 0.44f to 0.52f, 0.50f to 0.53f, 0.562f to 0.562f,
    )

    data class Peak(val x: Float, val y: Float, val scale: Float)

    /** 祁连、阴山、陇山、秦岭、太行、大巴、三峡、南岭。关口留在山脊的缺口上。 */
    val peaks: List<Peak> = listOf(
        Peak(0.16f, 0.22f, 0.9f), Peak(0.22f, 0.20f, 0.8f),
        Peak(0.30f, 0.16f, 0.85f), Peak(0.38f, 0.14f, 0.8f), Peak(0.46f, 0.13f, 0.8f),
        Peak(0.34f, 0.12f, 0.8f), Peak(0.42f, 0.11f, 0.75f),
        Peak(0.26f, 0.32f, 0.9f), Peak(0.32f, 0.30f, 0.85f),
        Peak(0.34f, 0.44f, 1.0f), Peak(0.38f, 0.44f, 0.85f), Peak(0.44f, 0.45f, 0.8f), Peak(0.50f, 0.44f, 0.85f),
        Peak(0.52f, 0.20f, 0.9f), Peak(0.53f, 0.26f, 0.85f), Peak(0.52f, 0.32f, 0.8f),
        Peak(0.36f, 0.52f, 0.9f), Peak(0.42f, 0.54f, 0.9f),
        Peak(0.44f, 0.60f, 0.75f), Peak(0.48f, 0.62f, 0.75f),
        Peak(0.22f, 0.62f, 1.0f), Peak(0.20f, 0.72f, 1.05f), Peak(0.24f, 0.80f, 0.9f),
        Peak(0.46f, 0.78f, 0.8f), Peak(0.56f, 0.80f, 0.85f),
        Peak(0.66f, 0.56f, 0.7f),
    )

    /** 画在底图上的山脊。缺口留给潼关、阳平、武关、剑阁。 */
    val ridges: List<List<Pair<Float, Float>>> = listOf(
        listOf(0.14f to 0.22f, 0.24f to 0.20f),
        listOf(0.32f to 0.12f, 0.44f to 0.11f),
        listOf(0.24f to 0.32f, 0.32f to 0.30f),
        listOf(0.34f to 0.44f, 0.40f to 0.44f),
        listOf(0.46f to 0.44f, 0.52f to 0.45f),
        listOf(0.52f to 0.18f, 0.53f to 0.28f),
        listOf(0.52f to 0.30f, 0.52f to 0.34f),
        listOf(0.34f to 0.50f, 0.38f to 0.54f),
        listOf(0.40f to 0.54f, 0.44f to 0.56f),
        listOf(0.43f to 0.59f, 0.47f to 0.61f),
        listOf(0.47f to 0.61f, 0.50f to 0.63f),
        listOf(0.20f to 0.60f, 0.24f to 0.80f),
        listOf(0.44f to 0.78f, 0.58f to 0.80f),
        listOf(0.64f to 0.54f, 0.68f to 0.58f),
    )

    data class Lake(val x: Float, val y: Float, val rx: Float, val ry: Float)

    val lakes: List<Lake> = listOf(
        Lake(0.52f, 0.63f, 0.028f, 0.018f),
        Lake(0.64f, 0.60f, 0.022f, 0.016f),
    )

    /** 栈道穿秦岭、剑阁一带的山脊，格子中心能落到栈道上。 */
    val plank: List<Pair<Pair<Float, Float>, Pair<Float, Float>>> = listOf(
        (0.36f to 0.44f) to (0.40f to 0.47f),
        (0.32f to 0.52f) to (0.34f to 0.54f),
        (0.43f to 0.59f) to (0.47f to 0.61f),
    )

    private val perm = IntArray(512).also { table ->
        val source = IntArray(256) { it }
        var seed = 20251216
        for (i in 255 downTo 1) {
            seed = seed * 1103515245 + 12345
            val j = (seed ushr 16 and 0x7fff) % (i + 1)
            val tmp = source[i]
            source[i] = source[j]
            source[j] = tmp
        }
        for (i in 0 until 512) table[i] = source[i and 255]
    }

    fun noise(x: Float, y: Float): Float {
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val fx = x - floor(x)
        val fy = y - floor(y)
        val ux = fx * fx * (3f - 2f * fx)
        val uy = fy * fy * (3f - 2f * fy)
        fun h(ix: Int, iy: Int): Float {
            val n = perm[(ix and 255) + perm[iy and 255]]
            return (n and 255) / 255f
        }
        val a = h(x0, y0)
        val b = h(x0 + 1, y0)
        val c = h(x0, y0 + 1)
        val d = h(x0 + 1, y0 + 1)
        return a + (b - a) * ux + (c - a) * uy + (a - b - c + d) * ux * uy
    }

    fun onLand(x: Float, y: Float): Boolean = LandMask.landAt(x, y) && !LandMask.neighborAt(x, y)

    fun onNeighbor(x: Float, y: Float): Boolean = LandMask.neighborAt(x, y)

    /** 中原可行走陆地。轮廓取 262 年三国历史地图的陆海格子。 */
    fun landAt(x: Float, y: Float): Boolean = onLand(x, y)

    /** 塞北、西域羌地、交趾和朝鲜。已经算进中原的点不再算邻境。 */
    fun neighborAt(x: Float, y: Float): Boolean = onNeighbor(x, y) && !onLand(x, y)

    fun distToChain(x: Float, y: Float, chain: List<Pair<Float, Float>>): Float {
        var best = 9f
        for (i in 0 until chain.lastIndex) {
            best = min(best, distToSeg(x, y, chain[i].first, chain[i].second, chain[i + 1].first, chain[i + 1].second))
        }
        return best
    }

    fun distToSeg(x: Float, y: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val len2 = dx * dx + dy * dy
        if (len2 <= 1e-8f) return hypot(x - ax, y - ay)
        val t = ((x - ax) * dx + (y - ay) * dy) / len2
        val clamped = t.coerceIn(0f, 1f)
        return hypot(x - (ax + dx * clamped), y - (ay + dy * clamped))
    }

    fun inLake(x: Float, y: Float): Boolean {
        for (lake in lakes) {
            val nx = (x - lake.x) / lake.rx
            val ny = (y - lake.y) / lake.ry
            if (nx * nx + ny * ny <= 1f) return true
        }
        return false
    }

    /** 这条河在该经度上的大致纬度，用来分南北设色。 */
    fun chainY(chain: List<Pair<Float, Float>>, x: Float): Float {
        for (i in 0 until chain.lastIndex) {
            val a = chain[i]
            val b = chain[i + 1]
            val left = minOf(a.first, b.first)
            val right = maxOf(a.first, b.first)
            if (x < left || x > right) continue
            val span = b.first - a.first
            if (kotlin.math.abs(span) < 1e-4f) return a.second
            val t = (x - a.first) / span
            return a.second + (b.second - a.second) * t
        }
        return if (x < chain.first().first) chain.first().second else chain.last().second
    }
}
