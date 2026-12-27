package dev.mjplants

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class TranslationTextTest {
    @Test fun protectsScientificNamesNumbersAndLinks() = runBlocking {
        val input = "Keep Aloe vera at 18–27 °C, 60–80 % humidity. See https://treemax.app/a2 or species_aloe_vera."
        val result = translateProse(input, "Aloe vera", false) { it.uppercase() }
        assertEquals("KEEP Aloe vera AT 18–27 °C, 60–80 % HUMIDITY. SEE https://treemax.app/a2 OR species_aloe_vera.", result)
    }

    @Test fun mixedQueryPreservesLatinText() = runBlocking {
        val result = translateProse("фикус Ficus elastica 12 cm", "", true) {
            assertEquals("фикус", it)
            "fig"
        }
        assertEquals("fig Ficus elastica 12 cm", result)
    }
}
