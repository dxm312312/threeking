package com.example.threeking.ink

/**
 * 全国图概览。格子只留给后面的小地图。
 * 开局不铺全国作战格，点空地只取消选中。
 */
object NationalOverview {
    const val BAKE_SIZE = 1024
    const val MARK = 1f / 64f
    const val STARTUP_LAND_CELLS = 0
    const val SHOW_GRID = false
    const val GRID_TOGGLE = false
    const val WASH_TILES = 48

    fun showsTerrainOnEmptyClick() = false

    fun startupLog() = "陆地格 $STARTUP_LAND_CELLS"
}
