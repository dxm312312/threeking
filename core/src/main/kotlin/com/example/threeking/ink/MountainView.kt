package com.example.threeking.ink

/** 山峰贴图只在放大后出现。全图靠底图上的山影看出山脉。 */
object MountainView {
    const val STAMP_BELOW_ZOOM = 0.55f

    fun stampsVisible(zoom: Float): Boolean = zoom < STAMP_BELOW_ZOOM
}
