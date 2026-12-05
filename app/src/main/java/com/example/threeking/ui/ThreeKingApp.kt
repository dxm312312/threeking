package com.example.threeking.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.threeking.data.SaveStore
import com.example.threeking.domain.Content
import com.example.threeking.domain.cname

@Composable
fun ThreeKingApp() {
    val vm = remember { GameViewModel() }
    when (vm.screen) {
        Screen.MENU -> MenuScreen(
            onNew = vm::showLords,
            onCodex = vm::showCodex,
            onLoad = vm::load,
        )
        Screen.LORDS -> LordScreen(onBack = vm::showMenu, onStart = vm::start)
        Screen.CODEX -> CodexScreen(onBack = vm::showMenu)
        Screen.GAME -> {
            val state = vm.game
            val context = LocalContext.current
            if (state != null) {
                Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
                    Column(Modifier.fillMaxSize().padding(padding)) {
                        GameScreen(
                            state = state,
                            onCommand = vm::act,
                            onSave = { slot -> vm.save(context, slot) },
                            onExit = vm::showMenu,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuScreen(
    onNew: () -> Unit,
    onCodex: () -> Unit,
    onLoad: (android.content.Context, Int) -> Boolean,
) {
    val context = LocalContext.current
    val saves = (1..3).map { SaveStore.peek(context, it) }
    var picking by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("三国 · 官渡", style = MaterialTheme.typography.headlineLarge, color = Color(0xFFC6A15B))
            Text("建安五年至十年", modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))
            Button(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text("新游戏") }
            Button(
                onClick = { picking = true },
                enabled = saves.any { it != null },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) { Text("继续") }
            Button(onClick = onCodex, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("武将图鉴") }
            if (message.isNotBlank()) Text(message, modifier = Modifier.padding(top = 16.dp))
            Text("扮演一方诸侯。每季三次行动，六年为限。", modifier = Modifier.padding(top = 28.dp))
        }
    }
    if (picking) {
        SlotDialog(
            title = "读取存档",
            onPick = { slot ->
                picking = false
                if (saves[slot - 1] == null || !onLoad(context, slot)) message = "这一档是空的"
            },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun LordScreen(onBack: () -> Unit, onStart: (String) -> Unit) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("选择君主", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
                    TextButton(onClick = onBack) { Text("返回") }
                }
            }
            items(Content.forces, key = { it.id }) { force ->
                val ruler = Content.officer(force.rulerId)
                val cities = Content.cities.filter { it.startForce == force.id }
                Card(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Portrait(ruler.id, ruler.name, Color(force.color), Modifier.size(72.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(force.name, style = MaterialTheme.typography.titleLarge)
                            if (ruler.courtesy.isNotBlank()) Text("字 ${ruler.courtesy}")
                            Text(force.blurb, style = MaterialTheme.typography.bodyMedium)
                            Text("${cities.size} 城  兵 ${cities.sumOf { it.troops }}")
                            Text(if (force.rivalId == null) "目标：占据九城，或在六年后城池最多" else "宿敌：${Content.force(force.rivalId).name}")
                        }
                    }
                    Button(onClick = { onStart(force.id) }, modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                        Text("就任${force.name}")
                    }
                }
            }
        }
    }
}

@Composable
private fun CodexScreen(onBack: () -> Unit) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("武将", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
                    TextButton(onClick = onBack) { Text("返回") }
                }
            }
            items(Content.officers, key = { it.id }) { officer ->
                val forceName = officer.forceId?.let { Content.force(it).name } ?: "在野"
                Card(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Row(Modifier.padding(12.dp)) {
                        Portrait(
                            officer.id,
                            officer.name,
                            Color(officer.forceId?.let { Content.force(it).color } ?: 0xFF8A8175.toInt()),
                            Modifier.size(64.dp),
                        )
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(
                                officer.name + if (officer.courtesy.isBlank()) "" else " · ${officer.courtesy}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text("$forceName  ${Content.city(officer.cityId).name}  ${officer.troop.cname()}")
                            Text("统 ${officer.lead}  武 ${officer.war}  智 ${officer.intellect}  政 ${officer.politics}  魅 ${officer.charm}")
                            Text(officer.bio)
                        }
                    }
                }
            }
        }
    }
}
