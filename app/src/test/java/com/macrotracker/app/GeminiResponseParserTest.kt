package com.macrotracker.app

import com.macrotracker.app.data.remote.GeminiResponseParser
import com.macrotracker.app.domain.MealTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GeminiResponseParserTest {

    @Test
    fun parsesCleanStructuredJson() {
        val raw = """
            {
              "mealTitle": "Chicken Rice Bowl",
              "suggestedTag": "LUNCH",
              "assistantReply": "Estimated 180g cooked chicken breast and 1 cup steamed rice.",
              "items": [
                {
                  "name": "Grilled Chicken Breast",
                  "quantityLabel": "180g cooked",
                  "calories": 297,
                  "proteinGrams": 55.8,
                  "carbsGrams": 0,
                  "fatGrams": 6.5
                },
                {
                  "name": "Steamed Jasmine Rice",
                  "quantityLabel": "1 cup",
                  "calories": 205,
                  "proteinGrams": 4.2,
                  "carbsGrams": 44.5,
                  "fatGrams": 0.4
                }
              ]
            }
        """.trimIndent()

        val result = GeminiResponseParser.parseAnalysis(raw)
        assertEquals("Chicken Rice Bowl", result.mealTitle)
        assertEquals(MealTag.LUNCH, result.suggestedTag)
        assertEquals(2, result.items.size)
        assertEquals(55.8, result.items[0].proteinGrams, 0.01)
    }

    @Test
    fun stripsMarkdownFencesAndClampsNegativeValues() {
        val raw = """
            ```json
            {
              "mealTitle": "Protein Shake",
              "suggestedTag": "UNKNOWN",
              "assistantReply": "Logged shake.",
              "items": [
                {
                  "name": "Whey Isolate",
                  "quantityLabel": "1 scoop",
                  "calories": 120,
                  "proteinGrams": 27,
                  "carbsGrams": -2,
                  "fatGrams": 0.5
                }
              ]
            }
            ```
        """.trimIndent()

        val result = GeminiResponseParser.parseAnalysis(raw)
        assertEquals("Protein Shake", result.mealTitle)
        assertNull(result.suggestedTag)
        assertEquals(0.0, result.items[0].carbsGrams, 0.001)
    }
}
