package dev.fnc314.aijobtracker.backend.ranking

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ScoringWeightsTest {

    @Test
    fun testDefaultWeightsSumToOne() {
        val weights = ScoringWeights.DEFAULT
        val sum = weights.dimensions.technical +
            weights.dimensions.experience +
            weights.dimensions.behavioral +
            weights.dimensions.career
        assertEquals(1.0, sum, 0.01, "DEFAULT weights must sum to 1.0")
    }

    @Test
    fun testDefaultWeightsValidate() {
        ScoringWeights.DEFAULT.validate() // Should not throw
    }

    @Test
    fun testInvalidWeightsSumThrows() {
        val weights = ScoringWeights(
            dimensions = DimensionWeights(
                technical = 0.50,
                experience = 0.50,
                behavioral = 0.50,
                career = 0.50,
            ),
        )
        assertFailsWith<IllegalArgumentException> {
            weights.validate()
        }
    }

    @Test
    fun testNegativeWeightsThrow() {
        val weights = ScoringWeights(
            dimensions = DimensionWeights(
                technical = -0.10,
                experience = 0.35,
                behavioral = 0.15,
                career = 0.60,
            ),
        )
        assertFailsWith<IllegalArgumentException> {
            weights.validate()
        }
    }

    @Test
    fun testNegativeMultiplierThrows() {
        val weights = ScoringWeights(
            multipliers = BonusMultipliers(roleLevel = -1.0),
        )
        assertFailsWith<IllegalArgumentException> {
            weights.validate()
        }
    }

    @Test
    fun testCustomValidWeights() {
        val weights = ScoringWeights(
            dimensions = DimensionWeights(
                technical = 0.40,
                experience = 0.20,
                behavioral = 0.10,
                career = 0.30,
            ),
        )
        weights.validate() // Should not throw
    }

    @Test
    fun testZeroWeightDimensionAllowed() {
        val weights = ScoringWeights(
            dimensions = DimensionWeights(
                technical = 0.25,
                experience = 0.25,
                behavioral = 0.50,
                career = 0.0,
            ),
        )
        weights.validate() // Should not throw — zero weight is allowed
    }

    @Test
    fun testSerializationRoundTrip() {
        val weights = ScoringWeights(
            dimensions = DimensionWeights(
                technical = 0.40,
                experience = 0.20,
                behavioral = 0.10,
                career = 0.30,
            ),
            multipliers = BonusMultipliers(
                roleLevel = 1.5,
                sector = 0.8,
                location = 1.2,
            ),
            location = LocationScoringConfig(
                maxPenalty = 10,
                override = true,
            ),
        )
        val encoded = weights.toJson(pretty = true)
        val obj = Json.parseToJsonElement(encoded).jsonObject
        assertTrue("dimensions" in obj)
        assertTrue("multipliers" in obj)
        assertTrue("location" in obj)

        val decoded = ScoringWeights.fromJson(encoded)
        assertEquals(weights, decoded, "Serialization round-trip should preserve all bucketed values")
    }

    @Test
    fun testLegacyFlatJsonLiftsIntoBucketedModel() {
        val legacyFlat = """{"technical": 0.40, "experience": 0.20, "behavioral": 0.10, "career": 0.30, "locationOverride": true, "maxLocationPenalty": 10}"""
        val decoded = ScoringWeights.fromJson(legacyFlat)
        assertEquals(0.40, decoded.dimensions.technical)
        assertEquals(true, decoded.location.override)
        assertEquals(10, decoded.location.maxPenalty)
    }

    @Test
    fun testMaxLocationPenaltyBounds() {
        ScoringWeights(location = LocationScoringConfig(maxPenalty = 0)).validate()
        ScoringWeights(location = LocationScoringConfig(maxPenalty = 15)).validate()
        assertFailsWith<IllegalArgumentException> {
            ScoringWeights(location = LocationScoringConfig(maxPenalty = -1)).validate()
        }
        assertFailsWith<IllegalArgumentException> {
            ScoringWeights(location = LocationScoringConfig(maxPenalty = 16)).validate()
        }
    }

    @Test
    fun testDefaultMatchesCanonicalConfig() {
        val defaults = ScoringWeights.DEFAULT
        defaults.validate()
        assertEquals(0.30, defaults.dimensions.technical)
        assertEquals(0.25, defaults.dimensions.experience)
        assertEquals(0.15, defaults.dimensions.behavioral)
        assertEquals(0.30, defaults.dimensions.career)
        assertEquals(1.0, defaults.multipliers.roleLevel)
        assertEquals(1.0, defaults.multipliers.sector)
        assertEquals(1.0, defaults.multipliers.location)
        assertEquals(15, defaults.location.maxPenalty)
        assertEquals(false, defaults.location.override)

        val loc = defaults.location
        assertEquals(8, loc.bonuses.tier1)
        assertEquals(5, loc.bonuses.tier2)
        assertEquals(2, loc.bonuses.tier3)
        assertEquals(-5, loc.penalties.moderateConservative)
        assertEquals(-12, loc.penalties.strongConservative)
        assertEquals(-8, loc.penalties.smallCityHighCol)
        assertEquals(0.5, loc.hybridPenaltyFactor)
        assertEquals(303_255, loc.baseline.population)
        assertEquals(55.4, loc.baseline.landAreaSqMi)
        assertEquals(100.0, loc.baseline.colIndex)
        assertEquals(listOf("remote", "pittsburgh"), loc.tiers.tier1)
        assertTrue(loc.tiers.tier2.containsAll(listOf("new york", "chicago", "washington dc", "atlanta", "san francisco", "los angeles", "philadelphia", "denver", "san jose", "san diego")))
        assertTrue(loc.tiers.tier3.containsAll(listOf("miami", "seattle", "portland", "boston", "minneapolis", "columbus", "cleveland", "cincinnati")))
        assertTrue(loc.regions.progressiveIslands.containsAll(listOf("atlanta", "miami", "columbus", "cleveland", "cincinnati", "austin")))
        assertTrue(loc.regions.moderateConservativeStates.containsAll(listOf("NC", "SC", "GA", "OH")))
        assertTrue(loc.regions.strongConservativeStates.containsAll(listOf("TX", "FL", "TN", "UT")))

        val roundTripped = ScoringWeights.fromJson(defaults.toJson(pretty = true))
        assertEquals(defaults, roundTripped)
    }
}
