package com.example.threeking.ink

/**
 * 小地图。缩略图铺在战报右侧，框出当前镜头，点一下就把镜头移过去。
 * 城关仍用原来的坐标，只是按比例落到小地图上。
 */
object MiniMap {
    const val SIZE = 168f
    const val PAD = 8f
    const val CITY_DOT = 3.2f
    const val LABEL = "小地图"

    fun slot(screenW: Float, screenH: Float, scale: Float, log: HudRect?): HudRect {
        val size = (SIZE * scale).coerceAtMost(screenW * 0.22f).coerceAtMost(screenH * 0.28f)
        val pad = PAD * scale
        val left = if (log != null) log.x + log.w + pad else pad
        val bottom = (log?.y ?: (36f * scale)) + pad
        val maxLeft = (screenW - pad - size).coerceAtLeast(pad)
        return HudRect(left.coerceAtMost(maxLeft), bottom, size, size)
    }

    fun contains(slot: HudRect, x: Float, yUp: Float): Boolean {
        return x in slot.x..slot.x + slot.w && yUp in slot.y..slot.y + slot.h
    }

    fun worldAt(slot: HudRect, x: Float, yUp: Float): Pair<Float, Float> {
        val u = ((x - slot.x) / slot.w).coerceIn(0f, 1f)
        val v = ((yUp - slot.y) / slot.h).coerceIn(0f, 1f)
        return u to v
    }

    fun viewBox(slot: HudRect, camX: Float, camY: Float, viewW: Float, viewH: Float): HudRect {
        val raw = HudRect(
            slot.x + (camX - viewW / 2f) * slot.w,
            slot.y + (camY - viewH / 2f) * slot.h,
            viewW * slot.w,
            viewH * slot.h,
        )
        return clip(raw, slot)
    }

    fun cityAt(slot: HudRect, siteX: Float, siteY: Float): Pair<Float, Float> {
        return (slot.x + siteX * slot.w) to (slot.y + (1f - siteY) * slot.h)
    }

    fun clip(inner: HudRect, outer: HudRect): HudRect {
        val left = inner.x.coerceAtLeast(outer.x)
        val bottom = inner.y.coerceAtLeast(outer.y)
        val right = (inner.x + inner.w).coerceAtMost(outer.x + outer.w)
        val top = (inner.y + inner.h).coerceAtMost(outer.y + outer.h)
        return HudRect(left, bottom, (right - left).coerceAtLeast(0f), (top - bottom).coerceAtLeast(0f))
    }
}
