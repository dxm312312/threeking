@file:JvmName("DesktopLauncher")

package com.example.threeking.desktop

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.example.threeking.ink.InkMapGame

fun main(args: Array<String>) {
    val config = Lwjgl3ApplicationConfiguration()
        config.setTitle("三国 · 大地图部队")
    config.setWindowedMode(1600, 900)
    config.useVsync(false)
    config.setForegroundFPS(60)
    config.setInitialBackgroundColor(com.badlogic.gdx.graphics.Color.valueOf("EDE4D0"))
    Lwjgl3Application(InkMapGame(args), config)
}
