# Implementation Plan: Unified Scrape Pipeline and JSON-Driven HTML Review

**Status:** Completed  
**Date:** 2026-12-15  
**Target:** repository-wide  
**Harness:** Junie  
**Model:** gpt-6-luna  
**Session:** session-261215-104132-dbop  

---

## 1. Executive Summary & Goals

Unify `/scrape` and the Mise scrape entry point behind one Kotlin-backed pipeline that determines the eligible roles for review, enriches them when possible, stores the result as JSON, and opens a polished local HTML review page. Keep the report template source-controlled and stable; a scrape or refresh updates the JSON data rather than generating a new HTML snapshot.

The completed implementation excludes confirmed repeats and listings with explicit closed or expired evidence, while retaining unknown-availability postings in a clearly marked `UNVERIFIED` group. Optional Hunter.io company metadata is best-effort, and scraping does not change application lifecycle status.

## 2. Architecture & Design Principles

- Extend the existing Kotlin CLI and Mise wrappers instead of introducing a parallel scraper or web application.
- Keep the current-run eligibility decision and JSON report in the shared CLI pipeline, comparing portal results with local and Firestore history and tracked applications.
- Use Hunter.io only for optional company metadata through the established client boundary; missing credentials, rate limits, empty responses, and failures must preserve postings without inventing data.
- Serve the tracked HTML resource and refreshed JSON from the existing loopback server. Do not generate or rewrite an HTML snapshot for each run.
- Keep the browser request same-origin and render untrusted posting/company content as text.

## 3. Proposed Changes & Implementation Steps

1. Unify scrape execution and current-run eligibility through the Kotlin CLI; route the Mise search task through the same pipeline and report portal failures without discarding valid results.
2. Deduplicate against `seen_jobs.json`, Firestore scrape history, and tracked applications; exclude repeats and explicit closed/expired postings, and preserve unknown availability as `UNVERIFIED` with available evidence.
3. Enrich eligible roles with bounded, deduplicated Hunter company metadata lookups and atomically persist the eligible current-run JSON report without mutating application status.
4. Serve the unchanged source-controlled HTML template and refreshed JSON from the loopback server; display verified-open roles before a prominent unverified group.
5. Update `/scrape`, Mise wrappers, and scrape/report documentation to use the unified pipeline and open the local review page by default.

## 4. Verification Plan & Testing Checklist

- [x] CLI scrape and review tests cover eligibility, serialization, enrichment fallback, and stable-template serving.
- [x] `./gradlew :frontend:apps:cli:test` passed (16 tests).
- [x] `mise run detekt`, `mise run dev:konsist`, and `./gradlew :frontend:apps:cli:detekt` passed.
- [x] `git diff --check` passed.
- [x] No live scrape was run; report JSON refreshes on the next invocation.

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-15/133900_unify-scrape-html-review.md` using the canonical structure.
- [x] Registry row added with matching `Completed` status.
- [x] Scrape implementation and documentation changes committed in one changeset.
- [x] Changes pushed to `origin/main`.
