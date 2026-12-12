package com.example.threeking.ui

/**
 * 与城关同一套 0..1 坐标的山水示意。
 * 陆地包住全部城关；黄河、长江从城点之间穿过，关口留在山脊的缺口上。
 */
internal object ChinaTerrain {
    data class Peak(val x: Float, val y: Float, val scale: Float)

    val land: List<Pair<Float, Float>> = listOf(
        0.04f to 0.20f, 0.12f to 0.08f, 0.26f to 0.04f, 0.42f to 0.05f, 0.58f to 0.06f, 0.72f to 0.08f,
        0.80f to 0.12f, 0.88f to 0.16f, 0.84f to 0.24f, 0.90f to 0.32f, 0.84f to 0.40f, 0.90f to 0.50f,
        0.86f to 0.58f, 0.93f to 0.66f, 0.96f to 0.74f, 0.90f to 0.84f, 0.76f to 0.92f, 0.60f to 0.98f,
        0.46f to 1.00f, 0.32f to 0.96f, 0.18f to 0.88f, 0.08f to 0.76f, 0.03f to 0.60f, 0.02f to 0.44f,
        0.03f to 0.30f,
    )

    val yellow: List<Pair<Float, Float>> = listOf(
        0.04f to 0.40f, 0.18f to 0.38f, 0.32f to 0.36f, 0.46f to 0.32f,
        0.52f to 0.30f, 0.66f to 0.30f, 0.78f to 0.26f, 0.94f to 0.18f,
    )

    val yangtze: List<Pair<Float, Float>> = listOf(
        0.04f to 0.78f, 0.16f to 0.80f, 0.28f to 0.78f, 0.40f to 0.79f, 0.52f to 0.80f,
        0.64f to 0.76f, 0.74f to 0.67f, 0.86f to 0.61f, 0.96f to 0.58f,
    )

    val han: List<Pair<Float, Float>> = listOf(
        0.42f to 0.68f, 0.46f to 0.74f, 0.49f to 0.80f,
    )

    val peaks: List<Peak> = listOf(
        Peak(0.06f, 0.22f, 1.1f), Peak(0.09f, 0.28f, 0.9f), Peak(0.05f, 0.34f, 1.0f),
        Peak(0.10f, 0.38f, 0.85f), Peak(0.07f, 0.44f, 1.05f),
        Peak(0.36f, 0.08f, 0.9f), Peak(0.40f, 0.12f, 1.05f), Peak(0.34f, 0.16f, 0.8f),
        Peak(0.16f, 0.46f, 1.0f), Peak(0.20f, 0.48f, 1.15f), Peak(0.24f, 0.46f, 0.9f),
        Peak(0.34f, 0.47f, 1.1f), Peak(0.36f, 0.46f, 0.85f), Peak(0.36f, 0.56f, 0.75f),
        Peak(0.14f, 0.62f, 1.05f), Peak(0.12f, 0.66f, 0.9f),
        Peak(0.06f, 0.58f, 1.15f), Peak(0.08f, 0.68f, 1.2f), Peak(0.14f, 0.80f, 1.0f),
        Peak(0.22f, 0.84f, 0.85f),
        Peak(0.36f, 0.93f, 0.75f), Peak(0.62f, 0.94f, 0.8f),
        Peak(0.92f, 0.72f, 0.7f),
    )

    fun onLand(x: Float, y: Float): Boolean {
        val poly = land
        var inside = false
        var j = poly.lastIndex
        for (i in poly.indices) {
            val xi = poly[i].first
            val yi = poly[i].second
            val xj = poly[j].first
            val yj = poly[j].second
            val cross = (yi > y) != (yj > y)
            if (cross && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }
}
