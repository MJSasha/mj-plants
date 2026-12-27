package dev.mjplants

import org.junit.Assert.*
import org.junit.Test

class RecognitionTest {
    @Test fun stableRankingMapsThePublishedOutputOrder() {
        assertEquals(110, plantLabels.size)
        val scores = FloatArray(110) { -10_000f }
        scores[37] = 10_000f
        scores[35] = 9_998f
        val result = rankPlants(scores)
        assertEquals(listOf("Monstera deliciosa", "Aloe vera"), result.choices.map { plantLabels[it].query })
        assertFalse(result.uncertain)
    }

    @Test fun tiesAndWeakPredictionsNeverLookCertain() {
        val scores = FloatArray(110)
        assertTrue(rankPlants(scores).uncertain)
        scores[43] = 10f
        scores[69] = 10f
        scores[77] = 10f
        val result = rankPlants(scores)
        assertTrue(result.uncertain)
        assertEquals(listOf("Dieffenbachia", "Neoregelia"), result.choices.map { plantLabels[it].query })
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectIncompatibleModel() {
        rankPlants(FloatArray(47))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectInvalidOutput() {
        rankPlants(FloatArray(110) { Float.NaN })
    }
}
