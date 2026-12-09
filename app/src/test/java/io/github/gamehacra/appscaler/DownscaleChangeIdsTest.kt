package io.github.gamehacra.appscaler

import io.github.gamehacra.appscaler.compat.DownscaleChangeIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownscaleChangeIdsTest {

    @Test
    fun `all scale steps between 30 and 90 map to unique change IDs`() {
        val expectedPercents = listOf(30, 35, 40, 45, 50, 55, 60, 65, 70, 75, 80, 85, 90)
        assertEquals(expectedPercents, DownscaleChangeIds.SCALE_PERCENT_TO_CHANGE_ID.keys.toList())

        val ids = DownscaleChangeIds.SCALE_PERCENT_TO_CHANGE_ID.values
        assertEquals(expectedPercents.size, ids.toSet().size)
        assertFalse(ids.contains(DownscaleChangeIds.DOWNSCALED))
        assertFalse(DownscaleChangeIds.ALL_MANAGED_CHANGE_IDS.contains(DownscaleChangeIds.DOWNSCALED_INVERSE))
    }

    @Test
    fun `95 percent is not supported and snaps cleanly`() {
        assertFalse(DownscaleChangeIds.SUPPORTED_SCALES_PERCENT.contains(95))
        assertNull(DownscaleChangeIds.percentToChangeId(95))
        val snapped = DownscaleChangeIds.snapToSupportedPercent(95)
        assertTrue(snapped == 90 || snapped == 100)
    }

    @Test
    fun `supported scales include 30 to 90 and 100 native`() {
        assertEquals(14, DownscaleChangeIds.SUPPORTED_SCALES_PERCENT.size)
        assertNotNull(DownscaleChangeIds.percentToChangeId(70))
        assertNull(DownscaleChangeIds.percentToChangeId(100))
    }

    @Test
    fun `scaled dimensions and gpu reduction calculate accurately`() {
        assertEquals(756 to 1680, DownscaleChangeIds.scaledDimensions(1080, 2400, 70))
        assertEquals(1080 to 2400, DownscaleChangeIds.scaledDimensions(1080, 2400, 100))
        assertEquals(51, DownscaleChangeIds.gpuPixelReductionPercent(70))
        assertEquals(75, DownscaleChangeIds.gpuPixelReductionPercent(50))
        assertEquals(0, DownscaleChangeIds.gpuPixelReductionPercent(100))
    }
}
