package com.example.threeking.ink

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer

/** 记号上的一块形状。坐标相对记号中心，给绘制和测试共用。 */
internal sealed class MarkPart {
    abstract val tag: String

    data class Box(
        override val tag: String,
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float,
        val color: Color,
    ) : MarkPart()

    data class Disc(
        override val tag: String,
        val x: Float,
        val y: Float,
        val r: Float,
        val color: Color,
    ) : MarkPart()

    data class Tri(
        override val tag: String,
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val x3: Float,
        val y3: Float,
        val color: Color,
    ) : MarkPart()
}

/** 城和关用原来的贴图。港、部队、后勤仍按俯视记号来画。 */
object MapMarks {
    /** `assets/map/city.png` 是 768×465。 */
    const val CITY_ASPECT = 465f / 768f
    /** `assets/map/pass.png` 是 768×534。 */
    const val PASS_ASPECT = 534f / 768f

    private val shadow = Color(0.16f, 0.12f, 0.08f, 0.32f)
    private val wood = Color(0.46f, 0.36f, 0.22f, 1f)
    private val woodDark = Color(0.32f, 0.24f, 0.14f, 1f)
    private val plank = Color(0.58f, 0.46f, 0.28f, 1f)
    private val hull = Color(0.28f, 0.34f, 0.40f, 1f)
    private val cabin = Color(0.72f, 0.64f, 0.48f, 1f)
    private val ivory = Color(0.96f, 0.93f, 0.84f, 0.95f)
    private val plateEdge = Color(0.12f, 0.09f, 0.07f, 0.85f)
    private val cartBed = Color(0.52f, 0.36f, 0.20f, 1f)
    private val cartGrain = Color(0.78f, 0.66f, 0.38f, 1f)
    private val cartWheel = Color(0.28f, 0.20f, 0.12f, 1f)
    private val cartHub = Color(0.62f, 0.50f, 0.32f, 1f)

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
        paint(shapes, cx, cy, portParts(size))
    }

    fun troop(shapes: ShapeRenderer, cx: Float, cy: Float, size: Float, tint: Color, kind: TroopKind) {
        paint(shapes, cx, cy, troopParts(size, tint, kind))
    }

    fun cart(shapes: ShapeRenderer, cx: Float, cy: Float, size: Float) {
        paint(shapes, cx, cy, cartParts(size))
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

    internal fun portParts(size: Float): List<MarkPart> {
        val s = size
        return listOf(
            MarkPart.Box("shadow", -s * 0.40f, -s * 0.16f, s * 0.86f, s * 0.28f, shadow),
            MarkPart.Box("deck", -s * 0.44f, -s * 0.08f, s * 0.70f, s * 0.22f, wood),
            MarkPart.Box("plank", -s * 0.42f, -s * 0.04f, s * 0.66f, s * 0.035f, plank),
            MarkPart.Box("plank", -s * 0.42f, s * 0.02f, s * 0.66f, s * 0.035f, plank),
            MarkPart.Box("plank", -s * 0.42f, s * 0.08f, s * 0.66f, s * 0.035f, plank),
            MarkPart.Box("pier", -s * 0.08f, -s * 0.40f, s * 0.16f, s * 0.54f, woodDark),
            MarkPart.Box("pile", -s * 0.40f, -s * 0.16f, s * 0.06f, s * 0.12f, woodDark),
            MarkPart.Box("pile", s * 0.16f, -s * 0.16f, s * 0.06f, s * 0.12f, woodDark),
            MarkPart.Box("hull", s * 0.04f, s * 0.10f, s * 0.36f, s * 0.16f, hull),
            MarkPart.Tri(
                "bow",
                s * 0.40f, s * 0.10f,
                s * 0.40f, s * 0.26f,
                s * 0.56f, s * 0.18f,
                hull,
            ),
            MarkPart.Box("cabin", s * 0.10f, s * 0.14f, s * 0.14f, s * 0.10f, cabin),
            MarkPart.Box("mast", s * 0.20f, s * 0.24f, s * 0.035f, s * 0.22f, woodDark),
            MarkPart.Tri(
                "sail",
                s * 0.235f, s * 0.28f,
                s * 0.235f, s * 0.44f,
                s * 0.40f, s * 0.34f,
                ivory,
            ),
        )
    }

    internal fun troopParts(size: Float, tint: Color, kind: TroopKind): List<MarkPart> {
        val s = size
        val parts = ArrayList<MarkPart>()
        parts += MarkPart.Box("shadow", -s * 0.46f, -s * 0.54f, s, s, Color(0.12f, 0.09f, 0.07f, 0.40f))
        parts += MarkPart.Box("edge", -s * 0.52f, -s * 0.52f, s * 1.04f, s * 1.04f, plateEdge)
        parts += MarkPart.Box("plate", -s * 0.50f, -s * 0.50f, s, s, tint)
        parts += kindParts(s, kind)
        return parts
    }

    internal fun cartParts(size: Float): List<MarkPart> {
        val s = size
        return listOf(
            MarkPart.Box("shadow", -s * 0.36f, -s * 0.34f, s * 0.84f, s * 0.56f, Color(0.16f, 0.12f, 0.08f, 0.35f)),
            MarkPart.Box("bed", -s * 0.42f, -s * 0.22f, s * 0.84f, s * 0.48f, cartBed),
            MarkPart.Box("rail", -s * 0.42f, s * 0.20f, s * 0.84f, s * 0.06f, woodDark),
            MarkPart.Box("rail", -s * 0.42f, -s * 0.22f, s * 0.84f, s * 0.06f, woodDark),
            MarkPart.Box("grain", -s * 0.28f, -s * 0.10f, s * 0.56f, s * 0.26f, cartGrain),
            MarkPart.Box("tongue", s * 0.40f, -s * 0.04f, s * 0.18f, s * 0.08f, woodDark),
            MarkPart.Disc("wheel", -s * 0.28f, -s * 0.30f, s * 0.12f, cartWheel),
            MarkPart.Disc("wheel", s * 0.28f, -s * 0.30f, s * 0.12f, cartWheel),
            MarkPart.Disc("wheel", -s * 0.28f, s * 0.30f, s * 0.12f, cartWheel),
            MarkPart.Disc("wheel", s * 0.28f, s * 0.30f, s * 0.12f, cartWheel),
            MarkPart.Disc("hub", -s * 0.28f, -s * 0.30f, s * 0.05f, cartHub),
            MarkPart.Disc("hub", s * 0.28f, -s * 0.30f, s * 0.05f, cartHub),
            MarkPart.Disc("hub", -s * 0.28f, s * 0.30f, s * 0.05f, cartHub),
            MarkPart.Disc("hub", s * 0.28f, s * 0.30f, s * 0.05f, cartHub),
        )
    }

    private fun kindParts(size: Float, kind: TroopKind): List<MarkPart> {
        val s = size
        return when (kind) {
            TroopKind.SWORD -> listOf(
                MarkPart.Box("blade", -s * 0.07f, -s * 0.22f, s * 0.14f, s * 0.46f, ivory),
                MarkPart.Box("guard", -s * 0.20f, -s * 0.26f, s * 0.40f, s * 0.08f, ivory),
                MarkPart.Box("pommel", -s * 0.06f, -s * 0.36f, s * 0.12f, s * 0.10f, ivory),
            )
            TroopKind.SPEAR -> listOf(
                MarkPart.Box("shaft", -s * 0.05f, -s * 0.34f, s * 0.10f, s * 0.56f, ivory),
                MarkPart.Tri(
                    "tip",
                    0f, s * 0.38f,
                    -s * 0.12f, s * 0.18f,
                    s * 0.12f, s * 0.18f,
                    ivory,
                ),
            )
            TroopKind.HALBERD -> listOf(
                MarkPart.Box("shaft", -s * 0.05f, -s * 0.34f, s * 0.10f, s * 0.60f, ivory),
                MarkPart.Tri(
                    "axe",
                    s * 0.05f, s * 0.08f,
                    s * 0.05f, s * 0.30f,
                    s * 0.30f, s * 0.18f,
                    ivory,
                ),
                MarkPart.Tri(
                    "tip",
                    0f, s * 0.40f,
                    -s * 0.10f, s * 0.24f,
                    s * 0.10f, s * 0.24f,
                    ivory,
                ),
            )
            TroopKind.CAVALRY -> listOf(
                MarkPart.Tri(
                    "horse",
                    0f, s * 0.22f,
                    -s * 0.28f, -s * 0.24f,
                    s * 0.28f, -s * 0.24f,
                    ivory,
                ),
                MarkPart.Box("rider", -s * 0.08f, s * 0.10f, s * 0.16f, s * 0.18f, ivory),
            )
            TroopKind.BOW -> listOf(
                MarkPart.Box("limb", -s * 0.30f, -s * 0.28f, s * 0.10f, s * 0.56f, ivory),
                MarkPart.Box("limb", s * 0.20f, -s * 0.28f, s * 0.10f, s * 0.56f, ivory),
                MarkPart.Box("string", -s * 0.22f, -s * 0.04f, s * 0.44f, s * 0.08f, ivory),
                MarkPart.Box("arrow", -s * 0.04f, -s * 0.30f, s * 0.08f, s * 0.52f, ivory),
            )
        }
    }

    private fun paint(shapes: ShapeRenderer, cx: Float, cy: Float, parts: List<MarkPart>) {
        for (part in parts) {
            when (part) {
                is MarkPart.Box -> {
                    shapes.color = part.color
                    shapes.rect(cx + part.x, cy + part.y, part.w, part.h)
                }
                is MarkPart.Disc -> {
                    shapes.color = part.color
                    shapes.circle(cx + part.x, cy + part.y, part.r)
                }
                is MarkPart.Tri -> {
                    shapes.color = part.color
                    shapes.triangle(
                        cx + part.x1, cy + part.y1,
                        cx + part.x2, cy + part.y2,
                        cx + part.x3, cy + part.y3,
                    )
                }
            }
        }
    }
}
