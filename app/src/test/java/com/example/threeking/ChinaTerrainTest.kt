package com.example.threeking

import com.example.threeking.domain.Content
import com.example.threeking.ui.ChinaTerrain
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChinaTerrainTest {
    @Test
    fun citiesAndPassesSitOnLand() {
        for (city in Content.cities) {
            assertTrue("${city.name} 应画在陆地上", ChinaTerrain.onLand(city.x, city.y))
        }
        assertFalse(ChinaTerrain.onLand(0.97f, 0.45f))
        assertFalse(ChinaTerrain.onLand(0.50f, 0.01f))
    }
}
