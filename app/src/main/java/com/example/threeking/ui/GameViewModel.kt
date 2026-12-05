package com.example.threeking.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.threeking.data.SaveStore
import com.example.threeking.domain.Command
import com.example.threeking.domain.GameState
import com.example.threeking.domain.newGame
import com.example.threeking.domain.reduce

enum class Screen { MENU, LORDS, CODEX, GAME }

class GameViewModel {
    var screen by mutableStateOf(Screen.MENU)
        private set

    var game by mutableStateOf<GameState?>(null)
        private set

    fun showMenu() {
        screen = Screen.MENU
    }

    fun showLords() {
        screen = Screen.LORDS
    }

    fun showCodex() {
        screen = Screen.CODEX
    }

    fun start(forceId: String) {
        game = newGame(forceId)
        screen = Screen.GAME
    }

    fun act(command: Command) {
        val current = game ?: return
        game = reduce(current, command)
    }

    fun save(context: Context, slot: Int) {
        val current = game ?: return
        game = runCatching {
            SaveStore.write(context, slot, current)
            current.copy(flash = "已存入第${slot}档")
        }.getOrElse {
            current.copy(flash = "存档失败")
        }
    }

    fun load(context: Context, slot: Int): Boolean {
        val loaded = SaveStore.read(context, slot) ?: return false
        game = loaded
        screen = Screen.GAME
        return true
    }
}
