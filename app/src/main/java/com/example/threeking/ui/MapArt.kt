package com.example.threeking.ui

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.example.threeking.domain.MapBoard
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

internal fun mapX(value: Float, width: Float) = (0.08f + value.coerceIn(0f, 1f) * 0.84f) * width

internal fun mapY(value: Float, height: Float) = (0.08f + value.coerceIn(0f, 1f) * 0.84f) * height

internal fun DrawScope.drawCampaignTerrain(width: Float, height: Float) {
    val unit = campaignCell(width, height)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF6AA0B4), Color(0xFF1E556C), Color(0xFF123646)),
            center = Offset(width * 0.82f, height * 0.48f),
            radius = width * 0.95f,
        ),
    )
    drawWave(0.91f, 0.99f, 0.28f, width, height)
    drawWave(0.90f, 0.99f, 0.44f, width, height)
    drawWave(0.91f, 0.99f, 0.56f, width, height)
    drawWave(0.18f, 0.36f, 0.995f, width, height)

    val land = pathOf(ChinaTerrain.land, width, height, close = true)
    drawPath(
        land,
        Color(0xFF3A3128),
        style = Stroke(width = (unit * 0.14f).coerceAtLeast(2.4f), join = StrokeJoin.Round),
    )
    drawPath(
        land,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFE6D3A6), Color(0xFFD2BE90), Color(0xFFC4B083)),
            start = Offset(0f, mapY(0f, height)),
            end = Offset(0f, mapY(1f, height)),
        ),
    )
    clipPath(land) {
        drawPath(northOf(ChinaTerrain.yellow, width, height), Color(0xFFE7D7AE).copy(alpha = 0.55f))
        drawPath(southOf(ChinaTerrain.yangtze, width, height), Color(0xFF6E8F52).copy(alpha = 0.62f))
        normOval(0.18f, 0.73f, 0.07f, 0.045f, Color(0xFF8FA86A).copy(alpha = 0.7f), width, height)
        normOval(0.08f, 0.36f, 0.055f, 0.12f, Color(0xFF6A5C50).copy(alpha = 0.45f), width, height)
        normOval(0.24f, 0.47f, 0.12f, 0.03f, Color(0xFF6A5C50).copy(alpha = 0.4f), width, height)
        normOval(0.09f, 0.70f, 0.05f, 0.10f, Color(0xFF5E5348).copy(alpha = 0.42f), width, height)
        ChinaTerrain.peaks.forEach { peak ->
            val center = Offset(mapX(peak.x, width), mapY(peak.y, height))
            drawPeak(center, unit * 0.46f * peak.scale, unit * 0.52f * peak.scale)
        }
        normOval(0.40f, 0.86f, 0.028f, 0.016f, Color(0xFF3E87A6), width, height)
        normOval(0.77f, 0.73f, 0.022f, 0.014f, Color(0xFF3E87A6), width, height)
    }
    drawPath(
        land,
        Color(0xFFF4E7CC).copy(alpha = 0.9f),
        style = Stroke(width = (unit * 0.035f).coerceAtLeast(1.1f), join = StrokeJoin.Round),
    )
    drawRiver(ChinaTerrain.yellow, unit * 0.10f, width, height)
    drawRiver(ChinaTerrain.han, unit * 0.065f, width, height)
    drawRiver(ChinaTerrain.yangtze, unit * 0.14f, width, height)
}

internal fun DrawScope.drawCampaignGrid(width: Float, height: Float) {
    val color = Color.White.copy(alpha = 0.16f)
    val x0 = mapX(0f, width)
    val x1 = mapX(1f, width)
    val y0 = mapY(0f, height)
    val y1 = mapY(1f, height)
    for (col in 0 until MapBoard.COLS) {
        val x = mapX(MapBoard.normX(col), width)
        drawLine(color, Offset(x, y0), Offset(x, y1), strokeWidth = 1f)
    }
    for (row in 0 until MapBoard.ROWS) {
        val y = mapY(MapBoard.normY(row), height)
        drawLine(color, Offset(x0, y), Offset(x1, y), strokeWidth = 1f)
    }
}

internal fun DrawScope.drawMoveMarks(
    width: Float,
    height: Float,
    reachable: Set<MapBoard.Cell>,
    attackable: Set<MapBoard.Cell>,
) {
    val stepX = mapX(MapBoard.normX(1), width) - mapX(0f, width)
    val stepY = mapY(MapBoard.normY(1), height) - mapY(0f, height)
    val tile = Size(stepX * 0.92f, stepY * 0.92f)
    val radius = CornerRadius(stepX * 0.12f, stepY * 0.12f)
    fun paint(cells: Set<MapBoard.Cell>, color: Color) {
        for (cell in cells) {
            val center = Offset(mapX(MapBoard.normX(cell.col), width), mapY(MapBoard.normY(cell.row), height))
            drawRoundRect(
                color,
                topLeft = Offset(center.x - tile.width / 2f, center.y - tile.height / 2f),
                size = tile,
                cornerRadius = radius,
            )
        }
    }
    paint(reachable, Color(0x554F9A62))
    paint(attackable, Color(0x66C4503C))
}

internal fun DrawScope.drawTown(center: Offset, tier: Int, tint: Color, selected: Boolean, unit: Float) {
    val w = unit * when (tier) {
        1 -> 0.72f
        3 -> 0.42f
        else -> 0.54f
    }
    val wallH = w * 0.46f
    val left = center.x - w / 2f
    val wallTop = center.y - wallH * 0.15f
    drawOval(
        Color(0x33000000),
        topLeft = Offset(left + w * 0.08f, wallTop + wallH * 0.72f),
        size = Size(w * 0.84f, wallH * 0.28f),
    )
    if (tier == 1) {
        val tw = w * 0.22f
        drawRect(Color(0xFFD9CEB8), Offset(left - tw * 0.2f, wallTop - tw * 0.55f), Size(tw, wallH * 0.85f))
        drawRect(Color(0xFFD9CEB8), Offset(left + w - tw * 0.8f, wallTop - tw * 0.55f), Size(tw, wallH * 0.85f))
        drawEave(Offset(left + tw * 0.3f, wallTop - tw * 0.55f), tw * 1.45f, tw * 0.55f, tint)
        drawEave(Offset(left + w - tw * 0.3f, wallTop - tw * 0.55f), tw * 1.45f, tw * 0.55f, tint)
    }
    drawRect(Color(0xFFE7DCC6), Offset(left, wallTop), Size(w, wallH))
    drawRect(Color(0xFF5A4838), Offset(left, wallTop), Size(w, wallH), style = Stroke(width = 1.15f))
    if (tier == 1) {
        val merlon = w / 7f
        for (i in 0..6) {
            if (i % 2 == 0) {
                drawRect(Color(0xFFE7DCC6), Offset(left + i * merlon, wallTop - merlon * 0.38f), Size(merlon * 0.7f, merlon * 0.42f))
            }
        }
    }
    val houseW = w * 0.42f
    val houseLeft = center.x - houseW / 2f
    drawRect(Color(0xFFCDB892), Offset(houseLeft, wallTop + wallH * 0.22f), Size(houseW, wallH * 0.42f))
    drawEave(Offset(center.x, wallTop + wallH * 0.08f), houseW * 1.35f, houseW * 0.48f, tint)
    val gateW = w * 0.16f
    val gateH = wallH * 0.34f
    drawRoundRect(
        Color(0xFF2C241C),
        topLeft = Offset(center.x - gateW / 2f, wallTop + wallH - gateH),
        size = Size(gateW, gateH),
        cornerRadius = CornerRadius(gateW / 2f, gateW / 2f),
    )
    drawPennant(Offset(left + w - unit * 0.02f, wallTop - unit * 0.22f), tint, unit * 0.7f)
    if (selected) {
        drawRoundRect(
            Color(0xFFC6A15B),
            topLeft = Offset(left - unit * 0.08f, wallTop - unit * 0.28f),
            size = Size(w + unit * 0.16f, wallH + unit * 0.42f),
            cornerRadius = CornerRadius(unit * 0.06f, unit * 0.06f),
            style = Stroke(width = (unit * 0.055f).coerceAtLeast(1.6f)),
        )
    }
}

internal fun DrawScope.drawPassFort(center: Offset, tint: Color, selected: Boolean, unit: Float) {
    val w = unit * 0.66f
    val h = unit * 0.50f
    val towerW = w * 0.28f
    val left = center.x - w / 2f
    val towerTop = center.y - h * 0.48f
    val towerH = h * 1.05f
    drawOval(
        Color(0x33000000),
        topLeft = Offset(left + w * 0.1f, center.y + h * 0.42f),
        size = Size(w * 0.8f, h * 0.22f),
    )
    drawRect(Color(0xFFD7CCB6), Offset(left + towerW * 0.45f, center.y - h * 0.02f), Size(w - towerW * 0.9f, h * 0.55f))
    drawRect(Color(0xFFCDBFA6), Offset(left, towerTop), Size(towerW, towerH))
    drawRect(Color(0xFFCDBFA6), Offset(left + w - towerW, towerTop), Size(towerW, towerH))
    drawRect(Color(0xFF4E4034), Offset(left, towerTop), Size(towerW, towerH), style = Stroke(1.05f))
    drawRect(Color(0xFF4E4034), Offset(left + w - towerW, towerTop), Size(towerW, towerH), style = Stroke(1.05f))
    drawEave(Offset(left + towerW / 2f, towerTop), towerW * 1.5f, towerW * 0.62f, tint)
    drawEave(Offset(left + w - towerW / 2f, towerTop), towerW * 1.5f, towerW * 0.62f, tint)
    val gateW = towerW * 0.55f
    val gateH = h * 0.36f
    drawRoundRect(
        Color(0xFF2C241C),
        topLeft = Offset(center.x - gateW / 2f, center.y + h * 0.08f),
        size = Size(gateW, gateH),
        cornerRadius = CornerRadius(gateW / 2f, gateW / 2f),
    )
    drawPennant(Offset(left + w - towerW * 0.35f, towerTop - unit * 0.02f), tint, unit * 0.62f)
    if (selected) {
        drawRoundRect(
            Color(0xFFC6A15B),
            topLeft = Offset(left - unit * 0.06f, towerTop - unit * 0.16f),
            size = Size(w + unit * 0.12f, towerH + unit * 0.28f),
            cornerRadius = CornerRadius(unit * 0.05f, unit * 0.05f),
            style = Stroke(width = (unit * 0.055f).coerceAtLeast(1.6f)),
        )
    }
}

internal fun DrawScope.drawArmyBanner(center: Offset, tint: Color, unit: Float) {
    drawOval(
        Color(0x40000000),
        topLeft = Offset(center.x - unit * 0.28f, center.y + unit * 0.22f),
        size = Size(unit * 0.62f, unit * 0.16f),
    )
    val spots = arrayOf(
        -0.22f to 0.02f, 0.02f to 0.06f, 0.24f to 0.01f,
        -0.12f to 0.20f, 0.14f to 0.18f,
    )
    val head = unit * 0.055f
    for ((dx, dy) in spots) {
        val p = center + Offset(dx * unit, dy * unit)
        drawCircle(Color(0xFF2A241C), radius = head, center = p + Offset(0f, -head * 1.3f))
        drawRoundRect(
            Color(0xFF6B5344),
            topLeft = Offset(p.x - head, p.y - head * 0.2f),
            size = Size(head * 2f, head * 2.3f),
            cornerRadius = CornerRadius(head * 0.3f, head * 0.3f),
        )
    }
    drawPennant(center + Offset(unit * 0.30f, -unit * 0.34f), tint, unit)
}

internal fun drawMapLabel(canvas: android.graphics.Canvas, text: String, x: Float, y: Float, textSize: Float) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        this.textSize = textSize
    }
    val halo = textSize * 0.09f
    paint.color = android.graphics.Color.parseColor("#F7F1E4")
    canvas.drawText(text, x - halo, y, paint)
    canvas.drawText(text, x + halo, y, paint)
    canvas.drawText(text, x, y - halo, paint)
    canvas.drawText(text, x, y + halo, paint)
    paint.color = android.graphics.Color.parseColor("#241C14")
    canvas.drawText(text, x, y, paint)
}

internal fun campaignCell(width: Float, height: Float): Float {
    val stepX = mapX(MapBoard.normX(1), width) - mapX(0f, width)
    val stepY = mapY(MapBoard.normY(1), height) - mapY(0f, height)
    return min(stepX, stepY)
}

private fun DrawScope.drawPeak(center: Offset, width: Float, height: Float) {
    val apex = Offset(center.x, center.y - height * 0.62f)
    val left = Offset(center.x - width * 0.58f, center.y + height * 0.18f)
    val right = Offset(center.x + width * 0.64f, center.y + height * 0.12f)
    val foot = Offset(center.x + width * 0.02f, center.y + height * 0.28f)
    val shade = Path().apply {
        moveTo(apex.x, apex.y)
        lineTo(left.x, left.y)
        lineTo(foot.x, foot.y)
        close()
    }
    val light = Path().apply {
        moveTo(apex.x, apex.y)
        lineTo(foot.x, foot.y)
        lineTo(right.x, right.y)
        close()
    }
    drawPath(shade, Color(0xFF5A5046))
    drawPath(light, Color(0xFF8C7D6E))
    drawLine(Color(0xFFE4D5C0), apex, Offset(apex.x + width * 0.06f, apex.y + height * 0.36f), strokeWidth = 1.15f)
}

private fun DrawScope.drawEave(apex: Offset, width: Float, rise: Float, tint: Color) {
    val path = Path().apply {
        moveTo(apex.x, apex.y)
        lineTo(apex.x + width / 2f, apex.y + rise)
        lineTo(apex.x - width / 2f, apex.y + rise)
        close()
    }
    drawPath(path, tint)
    drawLine(
        Color(0xFF2A2118).copy(alpha = 0.55f),
        Offset(apex.x - width / 2f, apex.y + rise),
        Offset(apex.x + width / 2f, apex.y + rise),
        strokeWidth = 1f,
    )
}

private fun DrawScope.drawPennant(origin: Offset, tint: Color, unit: Float) {
    drawLine(
        Color(0xFF3A2E24),
        origin + Offset(0f, unit * 0.36f),
        origin,
        strokeWidth = (unit * 0.045f).coerceAtLeast(1.15f),
        cap = StrokeCap.Round,
    )
    val flag = Path().apply {
        moveTo(origin.x, origin.y)
        lineTo(origin.x + unit * 0.28f, origin.y + unit * 0.09f)
        lineTo(origin.x, origin.y + unit * 0.18f)
        close()
    }
    drawPath(flag, tint)
    drawPath(flag, Color(0xFF241C14), style = Stroke(width = (unit * 0.03f).coerceAtLeast(0.8f)))
}

private fun DrawScope.drawRiver(pts: List<Pair<Float, Float>>, widthPx: Float, width: Float, height: Float) {
    val path = pathOf(pts, width, height, close = false)
    drawPath(
        path,
        Color(0xFF9ED0DE),
        style = Stroke(width = widthPx * 1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
        path,
        Color(0xFF2C6E8C),
        style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.normOval(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, width: Float, height: Float) {
    val rw = rx * 0.84f * width
    val rh = ry * 0.84f * height
    drawOval(color, Offset(mapX(cx, width) - rw, mapY(cy, height) - rh), Size(rw * 2f, rh * 2f))
}

private fun DrawScope.drawWave(x0: Float, x1: Float, yNorm: Float, width: Float, height: Float) {
    val path = Path()
    val steps = 8
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val x = mapX(x0 + (x1 - x0) * t, width)
        val y = mapY(yNorm, height) + sin(t * PI.toFloat() * 2f) * height * 0.008f
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, Color(0x88E7F4F8), style = Stroke(width = 1.3f, cap = StrokeCap.Round))
}

private fun pathOf(pts: List<Pair<Float, Float>>, width: Float, height: Float, close: Boolean): Path {
    val path = Path()
    pts.forEachIndexed { index, (x, y) ->
        val px = mapX(x, width)
        val py = mapY(y, height)
        if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    if (close) path.close()
    return path
}

private fun northOf(river: List<Pair<Float, Float>>, width: Float, height: Float): Path {
    val path = pathOf(river, width, height, close = false)
    path.lineTo(mapX(1f, width), mapY(0f, height))
    path.lineTo(mapX(0f, width), mapY(0f, height))
    path.close()
    return path
}

private fun southOf(river: List<Pair<Float, Float>>, width: Float, height: Float): Path {
    val path = pathOf(river, width, height, close = false)
    path.lineTo(mapX(1f, width), mapY(1f, height))
    path.lineTo(mapX(0f, width), mapY(1f, height))
    path.close()
    return path
}
