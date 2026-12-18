package com.example.threeking.ink

/**
 * 屏幕上的按钮和提示。坐标是像素，y 向上。
 * 点中自己的城后，右侧先出现父级一列；点开某个父级，才在左边展开它的子按钮。
 * 结束回合留在底栏，不跟这列挤在一起。底栏和按钮都是不透光的。
 */
data class HudButton(
    val id: String,
    val label: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
)

data class HudRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
) {
    fun contains(button: HudButton): Boolean {
        return button.x >= x - 0.5f && button.y >= y - 0.5f &&
            button.x + button.w <= x + w + 0.5f &&
            button.y + button.h <= y + h + 0.5f
    }
}

/** y 是第一行文字的基线。 */
data class HudText(
    val text: String,
    val x: Float,
    val y: Float,
    val wrapWidth: Float,
)

data class HudScene(
    val buttons: List<HudButton>,
    val panels: List<HudRect>,
    val hint: HudText?,
    val turnLine: HudText?,
    val cityTitle: HudText?,
    val logSlot: HudRect?,
    val scale: Float,
    val inPlay: Boolean,
) {
    companion object {
        val EMPTY = HudScene(emptyList(), emptyList(), null, null, null, null, 1f, false)
    }
}

object Hud {
    const val PANEL_ALPHA = 1f

    data class CityGroup(val id: String, val label: String, val commands: List<Pair<String, String>>)

    val cityGroups = listOf(
        CityGroup(
            "menu-civil",
            "内政",
            listOf(
                "govern" to "内政",
                "recruit" to "征兵",
                "train" to "训练",
                "build" to "设施",
                "craft" to "工坊",
                "haul" to "运输",
            ),
        ),
        CityGroup(
            "menu-talent",
            "人才",
            listOf(
                "search" to "寻访",
                "explore" to "探索",
                "employ" to "登用",
                "envoy" to "外交",
            ),
        ),
        CityGroup(
            "menu-war",
            "军事",
            listOf(
                "march" to "出征",
                "drill" to "练兵",
                "wagon" to "拨粮",
                "stock" to "守备",
                "drop" to "守城",
                "equip" to "装备",
            ),
        ),
    )

    val fieldCommands = listOf(
        "name" to "点名",
        "charge" to "冲锋",
        "sway" to "劝降",
        "save" to "存档",
        "load" to "读档",
        "roster" to "名册",
        "next" to "下一位",
    )

    val styleCommands = listOf(
        "hex" to "格线",
        "reset" to "复位",
    )

    fun playHint() =
        "点中自己的城后，先点内政、人才或军事，再点里面的命令。点部队，再点格子移动。点敌军是交战。城内兵被清光才占城。点结束回合进入下一旬。"

    fun awaitHint() = "选一方势力。选完会对准主公所在的城。"

    fun browseHint() = "拖动平移，滚轮缩放。点格子看地形，点城关看名字。"

    fun turnLine(season: Int, forceName: String) = "第${season}旬，${forceName}的回合"

    fun cityTitle(cityName: String) = cityName

    fun uiScale(screenH: Float) = (screenH / 900f).coerceIn(0.9f, 1.35f)

    fun buttonWidth(label: String, scale: Float) = (24f + label.length * 28f) * scale

    fun buttonHeight(scale: Float) = 48f * scale

    fun requiredText(): String = buildString {
        append(playHint())
        append(awaitHint())
        append(browseHint())
        append("结束回合")
        append(turnLine(12, "你"))
        for (name in Names.force.values) append(turnLine(1, name))
        append(cityTitle("襄阳"))
        for (group in cityGroups) {
            append(group.label)
            for ((_, label) in group.commands) append(label)
        }
        for ((_, label) in fieldCommands + styleCommands) append(label)
        append("0123456789")
        append("建安五年官渡")
    }

    fun scene(
        screenW: Float,
        screenH: Float,
        awaitingForce: Boolean,
        inPlay: Boolean,
        cityName: String?,
        season: Int,
        forceName: String,
        seats: List<Pair<String, String>>,
        openMenu: String? = null,
    ): HudScene {
        if (awaitingForce) return forcePicker(screenW, screenH, seats)
        val scale = uiScale(screenH)
        val gap = 8f * scale
        val margin = 16f * scale
        val buttons = ArrayList<HudButton>()
        val panels = ArrayList<HudRect>()
        buttons += styleRow(screenW, screenH, scale, margin, gap, panels)
        if (!inPlay) {
            val hintH = 44f * scale
            val hint = HudText(browseHint(), margin, hintH - 12f * scale, screenW - margin * 2)
            panels += HudRect(0f, 0f, screenW, hintH)
            return HudScene(buttons, panels, hint, null, null, null, scale, false)
        }
        val playing = playBar(screenW, screenH, scale, margin, gap, cityName, openMenu, season, forceName)
        buttons += playing.buttons
        panels += playing.panels
        return HudScene(
            buttons,
            panels,
            playing.hint,
            playing.turnLine,
            playing.cityTitle,
            playing.logSlot,
            scale,
            true,
        )
    }

    private data class PlayBar(
        val buttons: List<HudButton>,
        val panels: List<HudRect>,
        val hint: HudText,
        val turnLine: HudText,
        val cityTitle: HudText?,
        val logSlot: HudRect,
    )

    private fun playBar(
        screenW: Float,
        screenH: Float,
        scale: Float,
        margin: Float,
        gap: Float,
        cityName: String?,
        openMenu: String?,
        season: Int,
        forceName: String,
    ): PlayBar {
        val bh = buttonHeight(scale)
        val right = screenW - margin
        val buttons = ArrayList<HudButton>()
        var cursor = margin
        val endW = buttonWidth("结束回合", scale)
        val end = HudButton("turn", "结束回合", margin, cursor, endW, bh)
        buttons += end
        val who = forceName.ifBlank { "你" }
        val turn = HudText(turnLine(season, who), end.x + end.w + 12f * scale, end.y + bh * 0.72f, right - (end.x + end.w))
        cursor = end.y + bh + gap
        val field = placeRows(fieldCommands, margin, cursor, right, scale)
        buttons += field.first
        cursor = field.second + gap

        val logH = 84f * scale
        val logSlot = HudRect(margin, cursor, screenW - margin * 2, logH)
        cursor += logH + gap
        val hintH = 72f * scale
        val hint = HudText(playHint(), margin, cursor + hintH - 10f * scale, screenW - margin * 2)
        cursor += hintH
        val bar = HudRect(0f, 0f, screenW, cursor + 8f * scale)
        val panels = arrayListOf(bar)
        var title: HudText? = null
        if (!cityName.isNullOrBlank()) {
            val column = cityColumn(screenW, screenH, scale, margin, gap, cityName, openMenu, bar.h)
            buttons += column.buttons
            panels += column.panel
            title = column.title
        }
        return PlayBar(buttons, panels, hint, turn, title, logSlot)
    }

    private data class CityColumn(val buttons: List<HudButton>, val panel: HudRect, val title: HudText)

    private fun cityColumn(
        screenW: Float,
        screenH: Float,
        scale: Float,
        margin: Float,
        gap: Float,
        cityName: String,
        openMenu: String?,
        floor: Float,
    ): CityColumn {
        val bh = buttonHeight(scale)
        val parentW = cityGroups.maxOf { buttonWidth(it.label, scale) }
        val open = cityGroups.find { it.id == openMenu }
        val childW = open?.commands?.maxOf { buttonWidth(it.second, scale) } ?: 0f
        val right = screenW - margin
        val parentX = right - parentW
        val childX = parentX - gap - childW
        val styleClear = screenH - margin - bh - 8f * scale
        val panelTop = styleClear - gap
        val titleBaseline = panelTop - 26f * scale
        val firstY = titleBaseline - 16f * scale - bh
        val buttons = ArrayList<HudButton>()
        cityGroups.forEachIndexed { index, group ->
            val y = firstY - index * (bh + gap)
            buttons += HudButton(group.id, group.label, parentX, y, parentW, bh)
        }
        open?.commands?.forEachIndexed { index, (id, label) ->
            val y = firstY - index * (bh + gap)
            buttons += HudButton(id, label, childX, y, childW, bh)
        }
        val lowest = buttons.minOf { it.y }
        val shift = if (lowest < floor + gap) floor + gap - lowest else 0f
        val placed = if (shift == 0f) buttons else buttons.map { it.copy(y = it.y + shift) }
        val pad = 10f * scale
        val left = placed.minOf { it.x } - pad
        val bottom = placed.minOf { it.y } - pad
        val top = panelTop + shift
        val panel = HudRect(left, bottom, right + pad - left, top - bottom)
        val title = HudText(cityTitle(cityName), left + pad, titleBaseline + shift, right - left)
        return CityColumn(placed, panel, title)
    }

    private fun styleRow(
        screenW: Float,
        screenH: Float,
        scale: Float,
        margin: Float,
        gap: Float,
        panels: MutableList<HudRect>,
    ): List<HudButton> {
        val bh = buttonHeight(scale)
        val buttons = ArrayList<HudButton>()
        var x = screenW - margin
        val y = screenH - margin - bh
        for ((id, label) in styleCommands.asReversed()) {
            val w = buttonWidth(label, scale)
            x -= w
            buttons += HudButton(id, label, x, y, w, bh)
            x -= gap
        }
        val left = buttons.minOf { it.x } - 8f * scale
        panels += HudRect(left, y - 8f * scale, screenW - margin - left + 8f * scale, bh + 16f * scale)
        return buttons
    }

    private fun forcePicker(screenW: Float, screenH: Float, seats: List<Pair<String, String>>): HudScene {
        val scale = uiScale(screenH)
        val columns = 4
        val gap = 16f * scale
        val w = 168f * scale
        val h = 56f * scale
        val rows = (seats.size + columns - 1) / columns
        val totalW = columns * w + (columns - 1) * gap
        val totalH = rows * h + (rows - 1) * gap
        val left = (screenW - totalW) / 2f
        val bottom = (screenH - totalH) / 2f
        val buttons = ArrayList<HudButton>()
        seats.forEachIndexed { index, (id, label) ->
            val col = index % columns
            val row = index / columns
            val x = left + col * (w + gap)
            val y = bottom + (rows - 1 - row) * (h + gap)
            buttons += HudButton("force-$id", label, x, y, w, h)
        }
        val pad = 12f * scale
        val panel = HudRect(left - pad, bottom - pad, totalW + pad * 2, totalH + pad * 2)
        val hintH = 64f * scale
        val hint = HudText(awaitHint(), 24f * scale, screenH - 28f * scale, screenW - 48f * scale)
        val hintPanel = HudRect(0f, screenH - hintH, screenW, hintH)
        return HudScene(buttons, listOf(panel, hintPanel), hint, null, null, null, scale, false)
    }

    private fun placeRows(
        items: List<Pair<String, String>>,
        left: Float,
        bottom: Float,
        right: Float,
        scale: Float,
    ): Pair<List<HudButton>, Float> {
        val gap = 8f * scale
        val bh = buttonHeight(scale)
        val lines = ArrayList<List<Pair<String, String>>>()
        var line = ArrayList<Pair<String, String>>()
        var x = left
        for (item in items) {
            val w = buttonWidth(item.second, scale)
            if (line.isNotEmpty() && x + w > right + 0.5f) {
                lines += line
                line = ArrayList()
                x = left
            }
            line += item
            x += w + gap
        }
        if (line.isNotEmpty()) lines += line
        val placed = ArrayList<HudButton>()
        var y = bottom
        for (row in lines) {
            var rx = left
            for ((id, label) in row) {
                val width = buttonWidth(label, scale)
                placed += HudButton(id, label, rx, y, width, bh)
                rx += width + gap
            }
            y += bh + gap
        }
        val top = if (lines.isEmpty()) bottom else y - gap
        return placed to top
    }
}
