# Implementation Plan: Fix In-App PDF/Markdown Viewer & DAO Cancellation Logging

**Status:** Completed  
**Date:** 2026-12-10  
**Target:** `frontend`  
**Harness:** Antigravity (orchestrator) + Junie CLI (primary implementer)  
**Model:** Gemini 4 Neon (Low)  
**Session:** d679f75e-b2ca-43f2-864b-3bc2c5aac037  

---

## 1. Executive Summary & Goals

Device logcat triage (`SM_S908U1`, `APP_PID=2573`) and code inspection identified 4 issues:

1. **Cloud `.pdf` and `.md` artifacts bypass `DocumentViewerRoute`:** In `ArtifactsList.kt`, `isCloudArtifact` (`artifact.storage != null`) short-circuits `onClick` to `onArtifactClick(artifact)` and skips the `isPdf` / `isMd` navigation branch.
2. **Unsigned backend URL in `DocumentsViewerRepositoryImpl`:** `gs://...` is rewritten to `${RemoteNetworkConfig.baseUrl}/artifacts/content?url=...` without `X-API-Key` or signed-link parameters, which `ApiKeyAuthPlugin` rejects.
3. **Binary `.pdf` fetched as UTF-8 `String`:** `LoadArtifactContentUseCase` returns `String` via `networkDataSource.get(target)`, corrupting binary `.pdf` bytes instead of passing raw `ByteArray` to `PdfViewer(documentBytes: ByteArray)`.
4. **`LocalJobAppsListDS` logs `CancellationException` as `ERROR`:** `LocalJobAppsListDS` catches `kotlinx.coroutines.JobCancellationException` on startup/sync cancellation and logs it as an error instead of rethrowing `CancellationException`.

This plan fixes all 4 issues, delegates implementation to **Junie CLI**, and verifies on both JVM unit tests and the attached `SM_S908U1` device.

---

## 2. Architecture & Design Principles

1. **Binary-Safe `NetworkDataSource`:** Add `getBytes(url: String, headers: Map<String, String> = emptyMap()): ByteArray` (and optional `headers` on `get`) so binary `.pdf` downloads never pass through UTF-8 `String` decoding.
2. **Authenticated Cloud Artifact Fetching:** When `DocumentsViewerRepositoryImpl` targets `RemoteNetworkConfig.baseUrl`, attach `X-API-Key` (matching existing authenticated backend calls).
3. **Typed `ArtifactContent`:** `LoadArtifactContentUseCase` returns a sealed `ArtifactContent`:
   - `ArtifactContent.Text(val text: String)` for `.md` / text artifacts -> `Markdown(...)`
   - `ArtifactContent.Binary(val bytes: ByteArray)` for `.pdf` artifacts -> `PdfViewer(documentBytes)`
4. **Unified Cloud + Local Tap Routing:** In `ArtifactsList.kt`, cloud `.pdf` and `.md` artifacts route to `DocumentViewerRoute(applicationId, artifact.id)` (respecting `settings.renderMarkdownInternally` for `.md`, while keeping external-open available).
5. **Clean Coroutine Cancellation:** `LocalJobAppsListDS` rethrows `CancellationException` before catching `Exception`.

---

## 3. Proposed Changes & Implementation Steps (Junie CLI Delegation)

### Track A — Core Network, Documents Viewer Data/Domain & DAO Fix (*Junie CLI*)

- `frontend/core/data/.../source/NetworkDataSource.kt` & Ktor implementation: add `getBytes(url, headers)` and optional `headers` on `get`.
- `frontend/features/documents-viewer/data/.../DocumentsViewerRepositoryImpl.kt`: add `fetchBytes` / `fetchText` with `X-API-Key` header for `RemoteNetworkConfig.baseUrl`.
- `frontend/features/documents-viewer/domain/.../LoadArtifactContentUseCase.kt` & `LoadArtifactContentUseCaseImpl.kt`: return sealed `ArtifactContent` (`Text` vs `Binary`), detecting `.pdf` by filename or `contentType`.
- `LocalJobAppsListDS`: rethrow `CancellationException` before logging/handling errors.

### Track B — UI Wiring & Unit Tests (*Junie CLI*)

- `frontend/features/documents-viewer/ui/.../DocumentViewerScreen.kt`: render `ArtifactContent.Text` via `Markdown(...)` and `ArtifactContent.Binary` via `PdfViewer(documentBytes)`.
- `frontend/features/job-application-details/ui/.../component/ArtifactsList.kt`: route cloud `.pdf` and `.md` taps to `DocumentViewerRoute(applicationId, artifact.id)`.
- Unit tests for `DocumentsViewerRepositoryImpl`, `LoadArtifactContentUseCaseImpl` (binary PDF round-trip without UTF-8 corruption, Markdown text), and `LocalJobAppsListDS` cancellation rethrow.

---

## 4. Verification Plan & Testing Checklist

- [ ] `./gradlew :frontend:core:data:jvmTest :frontend:features:documents-viewer:data:jvmTest :frontend:features:documents-viewer:domain:jvmTest :frontend:features:job-application-details:ui:jvmTest --no-daemon`
- [ ] `mise run detekt frontend`
- [ ] Install debug APK on attached `SM_S908U1` (`mise run frontend:android:install`), tap a `.pdf` and `.md` artifact on `salesforce--senior-staff-software-engineer-android`, and verify via `adb logcat` that both render cleanly with zero `LocalJobAppsListDS` cancellation errors.

---

## 5. Bookkeeping

- [x] Plan persisted at `frontend/.agents/plans/2026-12-10/005000_fix-in-app-pdf-md-viewer-and-dao-cancellation.md`
- [x] Registry `frontend/.agents/plans/README.md` row added / status synchronized
- [ ] Craft a single commit of all changed files
- [ ] Stage changed files and craft a commit message based on the name of this file
- [ ] Push `git push origin main`
