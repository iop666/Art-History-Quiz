package com.arthistoryquiz.app

import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.arthistoryquiz.app.data.model.AccentChoice
import com.arthistoryquiz.app.ui.theme.AccentPalette
import com.arthistoryquiz.app.ui.theme.buildArtColors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AccentColorTest {
    @Test
    fun customAccentRoundTripsThroughStoredKey() {
        val rgb = 0x12ABEF
        val key = AccentPalette.customKey(rgb)
        assertEquals("custom:#12ABEF", key)
        assertEquals(rgb, AccentPalette.parseCustomHex(key))
        assertTrue(AccentChoice.fromKey(key).isCustom)

        val light = buildArtColors(false, AccentChoice.CUSTOM, rgb)
        val dark = buildArtColors(true, AccentChoice.CUSTOM, rgb)
        assertEquals(Color(0xFF12ABEF), light.accent)
        assertNotEquals(light.accent, dark.accent)
        assertNotEquals(light.accent, light.accentSoft)
    }

    @Test
    fun customAccentSelectionIsPersistedAlongsideTheActivePreset() = runBlocking {
        val app: ArtHistoryQuizApp = ApplicationProvider.getApplicationContext()
        val repository = app.container.settingsRepository
        repository.setCustomAccent(0x12ABEF)
        val selected = withTimeout(10_000) {
            repository.settings.first { it.accentKey == "custom:#12ABEF" }
        }
        assertEquals(0x12ABEF, selected.customAccentHex)

        repository.setAccent(AccentChoice.BLUE.key)
        val preset = withTimeout(10_000) {
            repository.settings.first { it.accentKey == AccentChoice.BLUE.key }
        }
        assertEquals(0x12ABEF, preset.customAccentHex)
    }
}
