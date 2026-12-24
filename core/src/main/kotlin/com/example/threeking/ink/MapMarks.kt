package com.example.threeking.ink

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer

/** 城和关用原来的贴图。港、部队、后勤仍按俯视记号来画。 */
object MapMarks {
    /** `assets/map/city.png` 是 768×465。 */
    const val CITY_ASPECT = 465f / 768f
    /** `assets/map/pass.png` 是 768×534。 */
    const val PASS_ASPECT = 534f / 768f

    fun city(shapes: ShapeRenderer, cx: Float, cy: Float, width: Float, capital: Boolean, wear: Float) {
        val wall = Color(0.62f - 0.10f * wear, 0.50f - 0.12f * wear, 0.34f - 0.08f * wear, 1f)
        val yard = Color(0.78f, 0.70f, 0.52f, 1f)
        val roof = Color(0.38f, 0.28f, 0.20f, 1f)
        val half = width / 2f
        shapes.color = Color(0.16f, 0.12f, 0.08f, 0.28f)
        shapes.rect(cx - half + width * 0.04f, cy - half - width * 0.04f, width, width)
        shapes.color = wall
        shapes.rect(cx - half, cy - half, width, width)
        val inset = width * if (capital) 0.14f else 0.18f
        shapes.color = yard
        shapes.rect(cx - half + inset, cy - half + inset, width - inset * 2f, width - inset * 2f)
        val hall = width * if (capital) 0.34f else 0.28f
        shapes.color = roof
        shapes.rect(cx - hall / 2f, cy - hall / 2f, hall, hall)
        val tower = width * 0.16f
        shapes.color = wall
        shapes.rect(cx - half, cy - half, tower, tower)
        shapes.rect(cx + half - tower, cy - half, tower, tower)
        shapes.rect(cx - half, cy + half - tower, tower, tower)
        shapes.rect(cx + half - tower, cy + half - tower, tower, tower)
        if (capital) {
            shapes.color = Color(0.48f, 0.22f, 0.16f, 1f)
            shapes.rect(cx - hall * 0.22f, cy - hall * 0.22f, hall * 0.44f, hall * 0.44f)
        }
    }

    fun pass(shapes: ShapeRenderer, cx: Float, cy: Float, width: Float, wear: Float, open: Boolean) {
        val wall = if (open) {
            Color(0.58f - 0.08f * wear, 0.48f - 0.10f * wear, 0.34f, 1f)
        } else {
            Color(0.72f, 0.32f, 0.26f, 0.70f)
        }
        val h = width * 0.42f
        shapes.color = Color(0.16f, 0.12f, 0.08f, 0.26f)
        shapes.rect(cx - width / 2f + width * 0.03f, cy - h / 2f - width * 0.03f, width, h)
        shapes.color = wall
        shapes.rect(cx - width / 2f, cy - h / 2f, width, h)
        shapes.color = Color(0.30f, 0.24f, 0.18f, 1f)
        val gate = width * 0.18f
        shapes.rect(cx - gate / 2f, cy - h / 2f, gate, h)
        val tower = width * 0.20f
        shapes.color = wall
        shapes.rect(cx - width / 2f, cy - tower / 2f, tower, tower)
        shapes.rect(cx + width / 2f - tower, cy - tower / 2f, tower, tower)
    }

    fun port(shapes: ShapeRenderer, cx: Float, cy: Float, size: Float) {
        shapes.color = Color(0.46f, 0.36f, 0.22f, 1f)
        shapes.rect(cx - size * 0.42f, cy - size * 0.10f, size * 0.84f, size * 0.18f)
        shapes.rect(cx - size * 0.08f, cy - size * 0.38f, size * 0.16f, size * 0.56f)
        shapes.color = Color(0.28f, 0.34f, 0.40f, 1f)
        shapes.rect(cx + size * 0.06f, cy + size * 0.08f, size * 0.34f, size * 0.14f)
        shapes.triangle(
            cx + size * 0.40f, cy + size * 0.08f,
            cx + size * 0.40f, cy + size * 0.22f,
            cx + size * 0.54f, cy + size * 0.15f,
        )
    }

    fun troop(shapes: ShapeRenderer, cx: Float, cy: Float, size: Float, tint: Color, kind: TroopKind) {
        shapes.color = Color(0.12f, 0.09f, 0.07f, 0.40f)
        shapes.rect(cx - size / 2f + size * 0.08f, cy - size / 2f - size * 0.08f, size, size)
        shapes.color = tint
        shapes.rect(cx - size / 2f, cy - size / 2f, size, size)
        shapes.color = Color(0.96f, 0.93f, 0.84f, 0.95f)
        when (kind) {
            TroopKind.SWORD -> shapes.rect(cx - size * 0.08f, cy - size * 0.28f, size * 0.16f, size * 0.56f)
            TroopKind.SPEAR -> shapes.rect(cx - size * 0.06f, cy - size * 0.34f, size * 0.12f, size * 0.68f)
            TroopKind.HALBERD -> {
                shapes.rect(cx - size * 0.06f, cy - size * 0.32f, size * 0.12f, size * 0.64f)
                shapes.rect(cx - size * 0.26f, cy + size * 0.10f, size * 0.52f, size * 0.12f)
            }
            TroopKind.CAVALRY -> shapes.triangle(
                cx, cy + size * 0.30f,
                cx - size * 0.26f, cy - size * 0.22f,
                cx + size * 0.26f, cy - size * 0.22f,
            )
            TroopKind.BOW -> {
                shapes.rect(cx - size * 0.28f, cy - size * 0.06f, size * 0.56f, size * 0.12f)
                shapes.rect(cx - size * 0.06f, cy - size * 0.28f, size * 0.12f, size * 0.56f)
            }
        }
    }

    fun cart(shapes: ShapeRenderer, cx: Float, cy: Float, size: Float) {
        shapes.color = Color(0.16f, 0.12f, 0.08f, 0.35f)
        shapes.rect(cx - size * 0.42f + size * 0.06f, cy - size * 0.28f - size * 0.06f, size * 0.84f, size * 0.56f)
        shapes.color = Color(0.52f, 0.36f, 0.20f, 1f)
        shapes.rect(cx - size * 0.42f, cy - size * 0.28f, size * 0.84f, size * 0.56f)
        shapes.color = Color(0.28f, 0.20f, 0.12f, 1f)
        shapes.circle(cx - size * 0.28f, cy - size * 0.30f, size * 0.12f)
        shapes.circle(cx + size * 0.28f, cy - size * 0.30f, size * 0.12f)
        shapes.circle(cx - size * 0.28f, cy + size * 0.30f, size * 0.12f)
        shapes.circle(cx + size * 0.28f, cy + size * 0.30f, size * 0.12f)
    }

    fun garrison(shapes: ShapeRenderer, cx: Float, cy: Float, size: Float, tint: Color) {
        shapes.color = tint
        shapes.rect(cx - size * 0.08f, cy - size * 0.28f, size * 0.10f, size * 0.56f)
        shapes.triangle(
            cx + size * 0.02f, cy + size * 0.28f,
            cx + size * 0.02f, cy + size * 0.04f,
            cx + size * 0.30f, cy + size * 0.16f,
        )
    }
}
