package dev.fnc314.aijobtracker.frontend.core.widgets

import kotlin.test.Test
import kotlin.test.assertEquals

class FitTierTest {
    @Test
    fun `given each score boundary when resolving fit tier then expected category is returned`() {
        assertEquals(FitTier.Primary, FitTier.fromScore(85))
        assertEquals(FitTier.Secondary, FitTier.fromScore(70))
        assertEquals(FitTier.Tertiary, FitTier.fromScore(55))
        assertEquals(FitTier.Error, FitTier.fromScore(54))
    }

    @Test
    fun `given a score outside the valid range when resolving fit tier then score is clamped`() {
        assertEquals(FitTier.Error, FitTier.fromScore(-1))
        assertEquals(FitTier.Primary, FitTier.fromScore(101))
    }
}
