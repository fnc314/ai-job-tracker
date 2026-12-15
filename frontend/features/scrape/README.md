# Feature: Scrape

> [!NOTE]
> **Quick Facts**
>
> - **Modules**: `features/scrape/domain`, `features/scrape/data`, `features/scrape/ui`, and the umbrella `features/scrape/module`
> - **Module Tier**: Feature / User Experience (Clean Architecture: Domain, Data, UI)
> - **Package Base**: `dev.fnc314.aijobtracker.frontend.features.scrape`

## Overview

The scrape feature searches selected job portals, presents discovered postings for triage, and keeps scrape sessions available in history. It is split into domain, data, and Compose UI modules.

## Architecture

- **Domain** defines `ScrapeRepository`, scrape models, and use cases including `LaunchScrapeUseCase`.
- **Data** implements the repository and provides network and fixture-backed data sources.
- **UI** exposes scrape and history screens, with `ScrapeViewModel` managing content, loading, error, and launch-progress state.

## Launch and progress

The network data source starts a run with `POST /jobs/scrape?async=true`. When the server returns a job identifier, it polls `GET /scrape/jobs/{jobId}` every two seconds, forwards `completedPortals` and `totalPortals` updates through the repository and launch use case, and returns the completed session identifier on `SUCCESS` or `COMPLETED`. Portal-status snapshots are also translated into completed/total portal counts. A `FAILED` job raises an error using the server-provided message when available. If the server instead returns a synchronous session response, its session identifier is returned directly for backward compatibility.

## Key Gradle Modules

- `features/scrape/domain`
- `features/scrape/data`
- `features/scrape/ui`
- `features/scrape/module`