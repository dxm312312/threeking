package com.example.threeking.ink

import com.badlogic.gdx.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapMarksTest {
    @Test
    fun portShowsDockPlanksPilesAndABoat() {
        val tags = MapMarks.portParts(1f).map { it.tag }
        assertEquals(3, tags.count { it == "plank" })
        assertEquals(2, tags.count { it == "pile" })
        assertTrue(tags.containsAll(listOf("deck", "pier", "hull", "bow", "cabin", "mast", "sail")))
    }

    @Test
    fun eachTroopKindKeepsItsOwnMarks() {
        val tint = Color(0.55f, 0.18f, 0.18f, 1f)
        val sword = tags(TroopKind.SWORD, tint)
        val spear = tags(TroopKind.SPEAR, tint)
        val halberd = tags(TroopKind.HALBERD, tint)
        val cavalry = tags(TroopKind.CAVALRY, tint)
        val bow = tags(TroopKind.BOW, tint)
        assertTrue(sword.containsAll(listOf("blade", "guard", "pommel")))
        assertTrue(spear.containsAll(listOf("shaft", "tip")))
        assertTrue(halberd.containsAll(listOf("shaft", "axe", "tip")))
        assertTrue(cavalry.containsAll(listOf("horse", "rider")))
        assertTrue(bow.containsAll(listOf("limb", "string", "arrow")))
        assertEquals(2, bow.count { it == "limb" })
        val recipes = listOf(sword, spear, halberd, cavalry, bow)
        assertEquals(recipes.size, recipes.toSet().size)
        for (kindTags in recipes) {
            assertTrue(kindTags.containsAll(listOf("shadow", "edge", "plate")))
        }
    }

    @Test
    fun cartShowsBedGrainRailsAndFourWheels() {
        val tags = MapMarks.cartParts(1f).map { it.tag }
        assertTrue(tags.containsAll(listOf("bed", "grain", "tongue")))
        assertEquals(2, tags.count { it == "rail" })
        assertEquals(4, tags.count { it == "wheel" })
        assertEquals(4, tags.count { it == "hub" })
    }

    private fun tags(kind: TroopKind, tint: Color): List<String> {
        return MapMarks.troopParts(1f, tint, kind).map { it.tag }
    }
}
