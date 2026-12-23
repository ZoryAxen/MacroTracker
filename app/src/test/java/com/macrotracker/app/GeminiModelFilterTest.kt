package com.macrotracker.app

import com.macrotracker.app.data.remote.GeminiModelFilter
import com.macrotracker.app.data.remote.GeminiModelInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiModelFilterTest {

    private fun model(
        name: String,
        methods: List<String> = listOf("generateContent")
    ) = GeminiModelInfo(
        name = "models/$name",
        supportedGenerationMethods = methods
    )

    @Test
    fun filtersRealisticModelsPayloadToWorkingFlashModelsOnly() {
        val rawModels = listOf(
            // Working general-purpose Flash & Flash-Lite models
            model("gemini-2.5-flash"),
            model("gemini-2.5-flash-lite"),
            model("gemini-3-flash-preview"),
            model("gemini-3.1-flash-lite-preview"),
            model("gemini-flash-latest"),
            model("gemini-flash-lite-latest"),
            // Non-working / specialized / excluded models
            model("gemini-2.5-pro"),
            model("gemini-pro-latest"),
            model("gemini-2.5-flash-image"),
            model("gemini-2.0-flash-exp-image-generation"),
            model("gemini-2.5-flash-preview-tts"),
            model("gemini-3.8-flash-tts"),
            model("gemini-2.5-flash-native-audio-preview-09-2025"),
            model("gemini-2.0-flash-live-001"),
            model("gemini-live-2.5-flash-preview"),
            model("gemini-3.1-flash-live-preview"),
            model("gemini-omni-1.2-flash"),
            model("gemini-2.0-flash-thinking-exp"),
            model("gemini-2.0-flash-001"),
            model("gemini-2.5-flash-lite-preview-06-17"),
            model("gemini-robotics-er-1.5-preview"),
            model("gemini-2.5-computer-use-preview-10-2025"),
            model("gemini-embedding-001"),
            model("gemma-3-27b-it"),
            model("gemini-3.5-flash", methods = listOf("embedContent"))
        )

        val result = GeminiModelFilter.filterAndSort(rawModels)

        assertEquals(
            listOf(
                "gemini-3-flash-preview",
                "gemini-2.5-flash",
                "gemini-flash-latest",
                "gemini-3.1-flash-lite-preview",
                "gemini-2.5-flash-lite",
                "gemini-flash-lite-latest"
            ),
            result
        )
    }

    @Test
    fun deduplicatesUndatedPreviewWhenStableExists_andKeepsPreviewWithoutStable() {
        val rawModels = listOf(
            model("gemini-2.5-flash"),
            model("gemini-2.5-flash-preview"),
            model("gemini-3-flash-preview")
        )

        val result = GeminiModelFilter.filterAndSort(rawModels)

        assertEquals(
            listOf(
                "gemini-3-flash-preview",
                "gemini-2.5-flash"
            ),
            result
        )
    }

    @Test
    fun hidesLegacy20FlashWhenModernExists_andFallsBackWhenOnly20Exists() {
        val mixed = listOf(
            model("gemini-2.0-flash"),
            model("gemini-2.0-flash-lite"),
            model("gemini-2.5-flash")
        )
        assertEquals(
            listOf("gemini-2.5-flash"),
            GeminiModelFilter.filterAndSort(mixed)
        )

        val legacyOnly = listOf(
            model("gemini-2.0-flash-lite"),
            model("gemini-2.0-flash"),
            model("gemini-2.5-pro")
        )
        assertEquals(
            listOf("gemini-2.0-flash", "gemini-2.0-flash-lite"),
            GeminiModelFilter.filterAndSort(legacyOnly)
        )
    }

    @Test
    fun mergeWithDefaults_preservesValidFlash_deduplicatesDefaults_andIgnoresUnsupported() {
        assertTrue(GeminiModelFilter.isSupportedFlashModel("gemini-3-flash-preview"))
        assertFalse(GeminiModelFilter.isSupportedFlashModel("gemini-2.5-pro"))
        assertFalse(GeminiModelFilter.isSupportedFlashModel("gemini-2.5-flash-image"))

        assertEquals(
            listOf(
                "gemini-3-flash-preview",
                "gemini-2.5-flash",
                "gemini-flash-latest",
                "gemini-2.5-flash-lite",
                "gemini-flash-lite-latest"
            ),
            GeminiModelFilter.mergeWithDefaults("gemini-3-flash-preview")
        )

        assertEquals(
            GeminiModelFilter.DEFAULT_MODELS,
            GeminiModelFilter.mergeWithDefaults("gemini-2.5-flash")
        )

        assertEquals(
            GeminiModelFilter.DEFAULT_MODELS,
            GeminiModelFilter.mergeWithDefaults("gemini-2.5-pro")
        )

        assertEquals(
            GeminiModelFilter.DEFAULT_MODELS,
            GeminiModelFilter.mergeWithDefaults("gemini-2.5-flash-image")
        )
    }
}
