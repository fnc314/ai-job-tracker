---
framework_version: 1.0.0
---

# Job Evaluation Framework

## Core Skill Match Areas

- **Strong Match:** Android Development (Kotlin, Java, Jetpack Compose, KMP), Mobile Architecture, Gradle Build Systems, DevEx Automation (Bash), Technical Leadership.
- **Moderate Match:** Full-Stack/Backend (React Native, Firebase, GCP), Web Development (JS/TS), Security/Authentication Integrations.
- **Weak Match:** Roles exclusively focused on iOS (Swift/Objective-C), embedded systems, or legacy data engineering.

## Career Goals & Motivation Filters

- **Ideal Role:** Principal Android Engineer, Staff Mobile Engineer, or Mobile Architect focusing on large-scale platforms, developer experience (DevEx), and technical strategy.
- **Target Environments:** FinTech/FinServ, Organizations undergoing modernization, and Non-Tech sectors where technical leadership can drive significant business value and "stand out."
- **Key Motivators:** Reducing technical debt, standardizing architecture, mentoring engineering teams, and improving developer tooling/workflows.
- **Location & Salary:**
  - **Personal Financial Parameters (3-Tier Holistic Evaluation & `Salary Tier` Field):** Evaluate every opening against the 3 tiers in `01-candidate-profile.md`, separated by **Local / Remote-from-Pittsburgh** vs. **Relocation**:
    - **Pittsburgh or Remote-from-Pittsburgh:** No second housing footprint; **Tier 1 = Tier 2 = `$150,000`**, and surplus above `$150,000` directly serves **Tier 3** (`4359 Lydia Street, 15207`).
    - **Relocation roles:** **Tier 1** = CoL-adjusted `$150,000` parity; **Tier 2** = Tier 1 **+** carrying **4361 Lydia Street, 15207** without renters; **Tier 3** = Tier 2 **+** saving to buy **4359 Lydia Street, 15207** when the current occupant is done.
    - **`Salary Tier` Field & Fit Influence (up to 10%, Remote Config customizable):** Track `Salary Tier` (`TIER_3`, `TIER_2`, `TIER_1`, `BELOW_TIER_1`, `UNKNOWN`) as a separate field from `Fit`, with up to **10% influence (`maxInfluence = 10` pts)** on `Fit` configured via `remote_config.json` (`scrape_scoring_weights.salaryTier`: `TIER_3 = +10`, `TIER_2 = +5`, `TIER_1 = 0`, `BELOW_TIER_1 = -10`, `UNKNOWN = 0`).
  - **Tier 1 (`+8` / `PASS`):** Fully Remote or Pittsburgh, PA (in-office or remote).
  - **Tier 2 (`+5` / `POSITIVE_MAJOR`):** Major hubs & metro corridors — NYC, Chicago, Washington D.C., Atlanta, San Francisco / Silicon Valley / Bay Area, Los Angeles / Greater LA, Philadelphia, Denver, San Jose, San Diego.
  - **Tier 3 (`+2` / `POSITIVE_MODERATE`):** Progressive / major metros — Miami, Seattle, Portland, Boston, Minneapolis, St. Paul, Columbus, Cleveland, Cincinnati, Baltimore, Madison, Ann Arbor, Sacramento.
  - **Tier 4 (`0` to `-15`):**
    - Conservative / red states scaled by conservatism (`-5` moderate conservative states such as NC, SC, GA, OH, AZ; `-12` strong conservative states such as TX, FL, TN, UT), **shielded (`0` neutral)** by Progressive Islands (Austin, Durham, Chapel Hill, Asheville, Savannah, St. Petersburg) or city-level Tier 2/3 membership (Atlanta, Miami, Columbus, Cleveland, Cincinnati).
    - **Pittsburgh Baseline Small-City High-CoL Rule:** Full-time in-office roles in standalone small cities with `population <= 303,255` **and** `landAreaSqMi <= 55.4` **and** `colIndex > 100.0` incur `-8` pts (`0.5x` = `-4` pts for hybrid; `0` for fully remote).
  - **Confirmed 2026-10-30:** willing to relocate to New York City or Los Angeles, and willing to have a level conversation where the posted req sits below his experience. The $200k+ figure above is the target, not a precondition for applying: he chose to apply to DoorDash's Developer Experience Android req at a $130.6k-$192k national band with the ceiling flagged up front. Comp gets resolved in the recruiter screen, not in the cover letter.
  - **Confirmed 2026-12-01 (Dynamic Weights, 15% Hard Cap & Override):** Location misses are **never a hard veto or disqualifier**. Combined negative location impact is strictly clamped at **-15% (`location.maxPenalty = 15` pts max)**, and dynamic weights/tiers are persisted in Firestore `meta/scoring-weights` (schema v15, bucketed into `dimensions`, `multipliers`, and `location`) and editable in Frontend Settings. Override to `0%` (`location.override = true` / `--ignore-location`) is available anytime.
- **Deal-breakers:** Consulting roles, hybrid application tech stacks (React Native/Flutter) as the primary focus, lack of architectural agency, highly siloed environments, and pure People Management roles (target is Technical Leadership).

## Calibration from Past Applications

- **High-Comp Relocation Signal:** High-comp roles in SF/NYC (OpenAI, Disney) are strong fits despite relocation requirements, provided base compensation clears the $200k threshold to maintain purchasing power parity with Pittsburgh.
- **Sweet Spot:** Roles with "Staff," "Principal," or "Lead Architect" titles (The Trade Desk, Robinhood, Waymo, OpenAI) consistently score 90+ based on the requirement for systemic impact and technical strategy.
- **Exclusion Signal:** Be cautious with "Founding" or "Full Stack" roles where iOS or deep non-GCP/Firebase backend is a primary requirement (e.g., SentiLink rejection).
- **Conversion Reality Check:** Be wary of high fit scores; as of Oct 2026, very few applications have moved to interview stages despite strong technical alignment. Scoring should prioritize "Grounding" and "Surgical Fit" over broad technical matches.

### Updated 2026-10-30 (derived from 81 tracker rows and 79 archived outcomes)

- **Fit score does not predict conversion.** Rejected applications average 82.2 fit (n=19) while interview-stage applications average 77.5 (n=4). Nine rejections scored 88 or higher and produced zero interviews. A score above 90 must no longer be read as "likely to advance"; it means "the resume matches the posting," nothing more.
- **Reddit is a closed door: 0 of 4.** Staff Android Platform (98), Senior Design System (94), Consumer Engineering (89), and Brand Ad Formats (open). Four attempts, highest scores in the dataset, no screen. Cold applications convert elsewhere, so the implication here is specific to Reddit: either find a referral or direct recruiter contact, or stop spending applications on them.
- **Brand-tier targets convert at 0% so far.** OpenAI 0/2 (96, 90), Coinbase 0/2 (88, 88), Capital One 0/1 (95). Keep applying selectively, but do not count them as pipeline; their value today is calibration signal, not expected conversion.
- **Automotive and embedded Android are uncalibrated, not strong.** General Motors (98 and 98) and Scout Motors (98) are the three highest-scoring open applications and have produced zero recruiter contact. Treat high fit on an unproven segment as unknown until a recruiter actually engages.
- **An ATS can misreport its own process, and that can kill an application (Capital One).** Capital One's system reported a required assessment as outstanding, then removed the application from consideration for not completing it, when no assessment had ever been issued. The back-and-forth with their recruiting team was real and unresolved. Lesson: when a portal or automated email claims a required step is pending, escalate in writing immediately and keep the thread, because the automated path treats silence as abandonment regardless of who caused it.
- **Cold applications are the working channel (corrected 2026-10-30).** Four of the five interview processes (YinzCam, Speechify, Fanatics, Fetch) came from cold applications submitted through the company portal. PNC is the exception. Do not conclude that warm introductions are required: the constraint is fit-to-stage alignment and response timing, not the absence of a referral.
- **The generic 70-score bulk tier produces nothing.** Playlist, Instacart, SentiLink, Ulta Beauty, Thomson Reuters, Eight Sleep: six rejections, zero interviews. PNC is excluded from this pattern on purpose, because PNC progressed through full interview rounds and ended in an external hiring freeze, which is not a fit rejection.
- **Interview conversion as of 2026-10-30:** 5 processes reached interviews out of 81 tracked applications (about 6%); 19 rejections (23%); 54 still silent in `applied`. The binding constraint is response volume, not application volume.
