package dev.fnc314.aijobtracker.backend.ranking

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocationScorerTest {
  @Test
  fun testTier1RemoteAndPittsburghAlwaysPositive() {
    val remote = LocationScorer.evaluate("Remote - US", "Fully remote Android engineer")
    assertEquals(8, remote.points)
    assertEquals(LocationTier.TIER_1_POSITIVE, remote.tier)
    assertEquals(WorkMode.REMOTE_FULL, remote.workMode)
    assertEquals("PASS", remote.status)

    val pghOnsite = LocationScorer.evaluate("Pittsburgh, PA", "Full-time in-office at HQ")
    assertEquals(8, pghOnsite.points)
    assertEquals(LocationTier.TIER_1_POSITIVE, pghOnsite.tier)
    assertEquals(WorkMode.ONSITE_FULL_TIME, pghOnsite.workMode)
    assertEquals("PASS", pghOnsite.status)
  }

  @Test
  fun testTier2MajorHubsAndCorridors() {
    val tier2Cities =
      listOf(
        "New York, NY",
        "Chicago, IL",
        "Washington, DC",
        "Atlanta, GA",
        "San Francisco, CA",
        "Los Angeles, CA",
        "Philadelphia, PA",
        "Denver, CO",
        "San Jose, CA",
        "San Diego, CA",
        "Mountain View, CA",
        "Palo Alto, CA",
        "Santa Monica, CA",
        "Irvine, CA",
      )
    for (city in tier2Cities) {
      val res = LocationScorer.evaluate(city, "On-site 5 days in office")
      assertEquals(5, res.points, "Expected +5 for Tier 2 destination $city, got ${res.points}")
      assertEquals(LocationTier.TIER_2_POSITIVE_MAJOR, res.tier, "Expected TIER_2 for $city")
      assertEquals("POSITIVE_MAJOR", res.status)
    }
  }

  @Test
  fun testTier3ProgressiveMetrosShieldedFromStatePenalty() {
    val tier3Cities =
      listOf(
        "Miami, FL",
        "Seattle, WA",
        "Portland, OR",
        "Boston, MA",
        "Minneapolis, MN",
        "Columbus, OH",
        "Cleveland, OH",
        "Cincinnati, OH",
      )
    for (city in tier3Cities) {
      val res = LocationScorer.evaluate(city, "On-site")
      assertEquals(2, res.points, "Expected +2 for Tier 3 destination $city, got ${res.points}")
      assertEquals(LocationTier.TIER_3_POSITIVE_MODERATE, res.tier, "Expected TIER_3 for $city")
      assertEquals("POSITIVE_MODERATE", res.status)
    }
  }

  @Test
  fun testConservativeStateScalingAndProgressiveIslands() {
    val charlotte = LocationScorer.evaluate("Charlotte, NC", "Full-time in-office")
    assertEquals(-5, charlotte.points)
    assertEquals("NC", charlotte.matchedState)
    assertEquals("PENALTY", charlotte.status)

    val dallas = LocationScorer.evaluate("Dallas, TX", "Full-time in-office")
    assertEquals(-12, dallas.points)
    assertEquals("TX", dallas.matchedState)
    assertEquals("PENALTY", dallas.status)

    // Austin TX is a progressive island -> shields -12 Texas state penalty
    val austin = LocationScorer.evaluate("Austin, TX", "Full-time in-office")
    assertEquals(0, austin.points)
    assertEquals("NEUTRAL", austin.status)

    // New Orleans, LA must match Louisiana (strong conservative), NOT Los Angeles Tier 2
    val newOrleans = LocationScorer.evaluate("New Orleans, LA", "On-site")
    assertEquals(-12, newOrleans.points)
    assertEquals("LA", newOrleans.matchedState)
  }

  @Test
  fun testEnglishProseWordsDoNotFalseTriggerTwoLetterStates() {
    val res =
      LocationScorer.evaluate(
        locationHeader = null,
        fullText =
        "Work in a modern Kotlin environment. Looking for strong Android skills in or out of fintech, " +
          "it is ok to ask questions.",
      )
    assertNull(res.matchedState, "Prose words 'in', 'or', 'ok' must not false-match IN/OR/OK")
    assertEquals(0, res.points)
  }

  @Test
  fun testPittsburghBaselineSmallHighColCityByWorkMode() {
    val boulderOnsite = LocationScorer.evaluate("Boulder, CO", "On-site 5 days per week")
    assertEquals(-8, boulderOnsite.points)
    assertEquals(WorkMode.ONSITE_FULL_TIME, boulderOnsite.workMode)
    assertEquals("PENALTY", boulderOnsite.status)

    val boulderHybrid = LocationScorer.evaluate("Boulder, CO", "Hybrid 3 days in office")
    assertEquals(-4, boulderHybrid.points)
    assertEquals(WorkMode.HYBRID, boulderHybrid.workMode)

    val boulderRemote = LocationScorer.evaluate("Boulder, CO (Fully Remote)", "Remote - US")
    assertEquals(8, boulderRemote.points)
    assertEquals(WorkMode.REMOTE_FULL, boulderRemote.workMode)
  }

  @Test
  fun testHardCapAndMaxLocationPenaltyOverride() {
    // Sarasota, FL is both small high-CoL (-8) and strong conservative (-12) = -20 raw -> clamped to -15
    val sarasota = LocationScorer.evaluate("Sarasota, FL", "On-site full time")
    assertEquals(-15, sarasota.points, "Negative location impact must strictly clamp at -15")

    val customCap =
      LocationScorer.evaluate(
        "Sarasota, FL",
        "On-site full time",
        ScoringWeights(location = LocationScoringConfig(maxPenalty = 10)),
      )
    assertEquals(-10, customCap.points)

    val overridden =
      LocationScorer.evaluate(
        "Dallas, TX",
        "On-site full time",
        ScoringWeights(location = LocationScoringConfig(override = true)),
      )
    assertEquals(0, overridden.points)
    assertEquals(LocationTier.OVERRIDDEN, overridden.tier)
    assertEquals("OVERRIDDEN", overridden.status)

    val zeroMult =
      LocationScorer.evaluate(
        "Dallas, TX",
        "On-site full time",
        ScoringWeights(multipliers = BonusMultipliers(location = 0.0)),
      )
    assertEquals(0, zeroMult.points)
    assertEquals("OVERRIDDEN", zeroMult.status)
  }

  @Test
  fun testDynamicUserEditedTiersAndCustomAdjustments() {
    val movedDenverToTier1 =
      ScoringWeights(
        location =
        LocationScoringConfig.DEFAULT.copy(
          tiers =
          LocationTiers(
            tier1 = LocationScoringConfig.DEFAULT_TIER1_DESTINATIONS + "denver",
            tier2 = LocationScoringConfig.DEFAULT_TIER2_DESTINATIONS.filterNot { it == "denver" },
          ),
        ),
      )
    val denverResult = LocationScorer.evaluate("Denver, CO", "On-site", movedDenverToTier1)
    assertEquals(8, denverResult.points)
    assertEquals(LocationTier.TIER_1_POSITIVE, denverResult.tier)

    val addedRaleighIsland =
      ScoringWeights(
        location =
        LocationScoringConfig.DEFAULT.copy(
          regions =
          LocationScoringConfig.DEFAULT.regions.copy(
            progressiveIslands = LocationScoringConfig.DEFAULT_PROGRESSIVE_ISLANDS + "raleigh",
          ),
        ),
      )
    val raleighResult = LocationScorer.evaluate("Raleigh, NC", "On-site", addedRaleighIsland)
    assertEquals(0, raleighResult.points)
    assertEquals("NEUTRAL", raleighResult.status)

    val customCity =
      ScoringWeights(
        location =
        LocationScoringConfig.DEFAULT.copy(
          customCityAdjustments = mapOf("zurich" to 4),
        ),
      )
    val zurichResult = LocationScorer.evaluate("Zurich, Switzerland", "On-site", customCity)
    assertEquals(4, zurichResult.points)
    assertTrue(zurichResult.reason.contains("zurich"))
  }

  @Test
  fun testTitleRemoteSuffixAndHybridTechTermsDoNotMisclassifyRemoteRoles() {
    // Scrape card with city in Location header and "- Remote" in the title (no body description)
    val scrapeCard = LocationScorer.evaluate(
      locationHeader = "Boston, MA",
      fullText = "Title: Software Engineer II (Mobile Developer - Android/Kotlin) - Remote\nCompany: Klaviyo",
    )
    assertEquals(WorkMode.REMOTE_FULL, scrapeCard.workMode)
    assertEquals(8, scrapeCard.points)
    assertEquals(LocationTier.TIER_1_POSITIVE, scrapeCard.tier)

    // Fully remote body that also mentions "hybrid mobile apps" must remain REMOTE_FULL, not HYBRID
    val hybridTechRemote = LocationScorer.evaluate(
      locationHeader = "Boston, MA",
      fullText = "This role is open to fully remote work. Our org builds native and hybrid mobile apps.",
    )
    assertEquals(WorkMode.REMOTE_FULL, hybridTechRemote.workMode)
    assertEquals(8, hybridTechRemote.points)
  }
}
