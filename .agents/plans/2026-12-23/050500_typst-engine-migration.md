# Implementation Plan: Typst Engine Migration, Company Prominent Color & Toolkit Wiring

**Status:** Completed  
**Date:** 2026-12-23  
**Target:** `records`, `backend`, and repository toolkits (`records/proto`, `tracker.schema.json`, `backend/Dockerfile`, `backend/artifact-compilation`, `backend/service`, `backend/company-metadata-enrichment`, `backend/ai`, `.agents/`, `.config/mise/tasks/`)  
**Harness:** Antigravity  
**Model:** Gemini 4 Neon  
**Session:** ccd8e055-f096-4916-b4f0-b7cf9dd2641d  

---

## 1. Executive Summary & Goals

### 1.1 Context & Intent: Complete Cutover to Typst + Persisted Brand Color

The canonical templates and design tokens have already been designed and migrated in a separate chat:

- `templates/typst/tokens.typ`: Shared design tokens (typography, margins, canonical vertical spacing hierarchy) with built-in Typst WCAG AA relative luminance checking (`accessible-prominent()`).
- `templates/cv/typst/resume.typ` & `main_example.typ`: Tech Minimalist CV template supporting dynamic `#resume(prominent-color: ...)` injection.
- `templates/cover-letters/typst/letter.typ` & `cover_example.typ`: Matching Cover Letter template supporting dynamic `#letter(prominent-color: ...)`.

There is **no requirement or anticipation to roll back to LaTeX**. We are performing a **complete cutover**:

- LaTeX compiler engines, classes, and packages (including `texlive-*` in `backend/Dockerfile`) are fully decommissioned.
- Typst becomes the **sole document compilation engine** across `@backend` (both local JVM and Cloud Run API deployments) and local toolkits.
- Every employer's resolved **`prominent_color`** (hex string, e.g. `#1E3A8A`) is persisted on the Firestore `companies/{companyId}` document and modeled in `@records` (`company.proto` + `tracker.schema.json`), ensuring consistent branding across repeated applications, cover letters, and UI surfaces.

### 1.2 Core Objectives

1. **Domain Schema & Records (`records/proto`, `tracker.schema.json`):**
   - Add `string prominent_color = 18;` to `message Company` in `records/proto/src/main/proto/tracker/company.proto`.
   - Add `prominentColor` (nullable hex string, pattern `^#[0-9A-Fa-f]{6}$`) to `tracker.schema.json` under the Company definition.
   - Regenerate/verify `@records` protobuf/parser bindings and Firestore serialization.
2. **Toolchain & Container Integration:**
   - Pin `typst` in `mise.toml` (already staged) for local dev and CLI toolkits.
   - Replace `texlive-*` apt packages in `backend/Dockerfile` with the standalone `typst` Linux binary and bundle `templates/` + standard sans-serif fonts (`fontconfig`, `fonts-liberation` / `fonts-dejavu-core`) into the container image so Cloud Run API calls work identically to local execution.
3. **Backend Engine Migration (`backend/artifact-compilation`):**
   - Replace `LatexCompilerEngine` with `TypstCompilerEngine` as the sole compiler engine.
   - Decommission `LatexCompilerEngine` completely.
   - Support `--root` resolution so `#import` paths to shared templates (`tokens.typ`, `resume.typ`, `letter.typ`) resolve cleanly whether invoked via local CLI or remote Cloud Run HTTP API.
   - Update `DocumentCompilerService` and unit tests.
4. **Backend Dynamic Brand Palette, Firestore Persistence & Service Orchestration (`backend/company-metadata-enrichment`, `backend/ai`, `backend/service`):**
   - Implement `BrandColorResolver` in `backend/company-metadata-enrichment` to resolve an employer's primary brand color hex (from persisted Firestore `companies/{id}.prominentColor`, enrichment metadata, curated overrides, or neutral fallback `#1E3A8A`).
   - Persist resolved `prominentColor` back to Firestore `companies/{companyId}` when newly discovered or updated.
   - Update `DefaultAiClientServices.kt` (in `backend/ai/client`) to draft Typst markup importing `resume.typ` / `letter.typ` and passing `prominent-color`.
   - Update `ArtifactJobRunner.kt` to write `main_<stem>.typ` and `cover_<stem>.typ`, compile via `DocumentCompilerService`, and upload `.pdf` + `.typ` to GCS / Firestore.
   - Update `CompilerRoutes.kt` (`POST /compiler/compile`) to compile Typst sources directly to PDF.
5. **Local Toolkits & Agent Workflows:**
   - Update `.config/mise/tasks/artifacts/` tasks to compile/sync `.typ` files with `typst compile`.
   - Update `.agents/commands/apply.md` and `.agents/commands/add-template.md` to operate strictly on `.typ` and `typst compile`, removing obsolete LaTeX commands.
6. **Minor Release:**
   - Ship the cutover as minor release **`5.17.0`** via `mise run release 5.17.0`.

---

## 2. Architecture & Design Principles

```mermaid
flowchart TD
    subgraph Records["@records & Firestore Schema"]
        CompanyProto["company.proto\nCompany.prominent_color = 18"]
        SchemaJson["tracker.schema.json\nCompany.prominentColor"]
        FirestoreDB[("Firestore\ncompanies/{companyId}.prominentColor")]
        CompanyProto -.-> FirestoreDB
        SchemaJson -.-> FirestoreDB
    end

    subgraph LocalWorkflows["Local Toolkits & Agent Commands"]
        ApplyCmd["/apply &lt;url&gt;"] --> LocalDraft["Local Agent Draft\n(.typ importing resume.typ / letter.typ)"]
        LocalDraft --> TypstCLI["typst compile --root . &lt;src&gt;.typ &lt;out&gt;.pdf"]
        MiseTasks["mise run artifacts:*"] --> TypstCLI
    end

    subgraph RemoteAPI["@backend HTTP API (Cloud Run / Local Ktor)"]
        ApplyAPI["POST /v1/apply / ArtifactJobRunner"] --> BrandColorResolver["BrandColorResolver\n(company-metadata-enrichment)"]
        BrandColorResolver <--> FirestoreDB
        ApplyAPI --> AiDrafting["DefaultAiClientServices\n(Drafts .typ with prominent-color)"]
        AiDrafting --> CompilerService["DocumentCompilerService"]
        CompileAPI["POST /compiler/compile"] --> CompilerService
    end

    subgraph BackendEngine["backend:artifact-compilation (Container & JVM)"]
        CompilerService --> TypstEngine["TypstCompilerEngine\n(typst compile --root &lt;templatesRoot&gt;)"]
        TypstEngine --> GeneratedPDF["main_*.pdf & cover_*.pdf"]
    end
```

### 2.1 Local vs. `@backend` API Parity

- **Template Resolution (`--root`):** Both local `typst compile` and `TypstCompilerEngine` pass `--root` pointing to the workspace root (locally) or `/app` (in Docker where `templates/` is copied to `/app/templates/`).
- **Single Source of Truth for Brand Color:** `companies/{companyId}.prominentColor` in Firestore stores the canonical hex color. `tokens.typ`'s `accessible-prominent()` guarantees WCAG AA contrast ($\ge$ 4.5:1 on white) at render time.
- **Container Footprint:** Replacing `texlive-*` in `backend/Dockerfile` with the single `typst` binary shrinks the Docker image by >1 GB and cuts Cloud Build times dramatically.
- **Sole Compiler Execution:** Typst is the only compiler engine in production. No LaTeX fallback or dual-maintenance complexity.
- **Konsist Architectural Compliance:** All new or updated classes in `records/` and `backend/` strictly declare explicit visibility (`public`, `internal`, `private`) and comprehensive KDoc comments for non-private declarations.

---

## 3. Proposed Changes & Implementation Steps

### Phase 0: Clean Git Baseline

- Ensure the working tree is clean before beginning implementation (commit or stash the pre-existing `mise.toml` + `templates/**/typst/` changes if needed, or confirm with the user).

### Phase 1: Records & Firestore Schema (`records/`, `tracker.schema.json`)

- **`records/proto/src/main/proto/tracker/company.proto`**:
  - Add `string prominent_color = 18;` to `message Company`.
- **`tracker.schema.json`**:
  - Add `prominentColor` property to Company schema definition (`type: ["string", "null"]`, `pattern: "^#[0-9A-Fa-f]{6}$"`).
- Verify `:records-proto` and `:records-parser` build and pass all tests.

### Phase 2: Toolchain & Docker Container Setup

- **`mise.toml`**: Verify `typst = "0.13.0"` is pinned under `[tools]`.
- **`backend/Dockerfile`**:
  - Remove `texlive-*` apt packages.
  - Install `typst` binary (pinned version matching `mise.toml`) and minimal system sans-serif fonts (`fontconfig`, `fonts-liberation` / `fonts-dejavu-core`).
  - Copy `templates/` into `/app/templates/` so `TypstCompilerEngine` can resolve `#import` statements during Cloud Run API calls.

### Phase 3: Compiler Engine Migration (`backend/artifact-compilation`)

- **Implement `TypstCompilerEngine.kt`:**
  - Implements `DocumentCompilerEngine`.
  - Executes `typst compile --root <rootDir> <input.typ> <output.pdf>` in a sandboxed temp directory.
  - Formats diagnostic error output (file, line, column, error message) into `CompilationResult.log`.
- **Update `DocumentCompilerService.kt`:**
  - Standardize on `compileTypst(typstSource: String, outputFileName: String): Flow<CompilationResult>`.
  - Delete `LatexCompilerEngine.kt`.
- **Unit Tests:**
  - `TypstCompilerEngineTest.kt` covering successful PDF compilation, `#import` resolution, syntax error reporting, and process timeout.

### Phase 4: Brand Color Resolution & AI Drafting (`backend/company-metadata-enrichment`, `backend/ai`)

- **`BrandColorResolver.kt`:**
  - Resolve primary brand color hex for a given company (checking persisted `Company.prominentColor`, curated overrides, or neutral fallback `#1E3A8A`).
- **`DefaultAiClientServices.kt` (`backend/ai/client`):**
  - Replace LaTeX drafting prompts and fallback templates with Typst drafting prompts and fallback templates using `#import` of `resume.typ` and `letter.typ` with `prominent-color`.

### Phase 5: Service Orchestration & API Routes (`backend/service`)

- **`ArtifactJobRunner.kt`:**
  - Update `ArtifactPathContext` and file stems (`main_<stem>.typ`, `cover_<stem>.typ`).
  - Resolve company brand color via `BrandColorResolver`, persist `prominentColor` to Firestore `companies/{companyId}` when absent, and pass into drafting context.
  - Compile via `DocumentCompilerService.compileTypst(...)`.
  - Copy output PDFs to `artifactDir` and register in `ArtifactJobSnapshot` and Firestore/GCS.
- **`CompilerRoutes.kt`:**
  - Update `POST /compiler/compile` to invoke `compileTypst` and return structured `CompilationResult` JSON.

### Phase 6: Local Toolkits & Agent Commands

- **`.config/mise/tasks/artifacts/`:**
  - Update or add `compile.zsh` task to compile `.typ` files with `typst compile`.
- **`.agents/commands/apply.md`:**
  - Set `<CV_EXT>` and `<COVER_EXT>` strictly to `.typ`.
  - Set compile command to `typst compile <source>.typ <output>.pdf`.
  - Update prompt instructions to instantiate `#resume()` and `#letter()` with employer `prominentColor` (and persist it to `companies/{companyId}` if not already set).
- **`.agents/commands/add-template.md`:**
  - Standardize template registration guidelines exclusively around Typst.

---

## 4. Verification Plan & Testing Checklist

### 4.1 Automated Verification

- [ ] Run `./gradlew :records-proto:test :records-parser:test` (proto & schema bindings pass).
- [ ] Run `./gradlew :backend-artifact-compilation:test` (Typst compilation tests pass).
- [ ] Run `./gradlew :backend-company-metadata-enrichment:test` (Brand color resolver tests pass).
- [ ] Run `./gradlew :backend-service:test` (Compiler routes and artifact runner tests pass).
- [ ] Run `mise run konsist` (Repository-wide explicit visibility and KDoc rules pass).
- [ ] Run `mise run detekt` (Zero violations).

### 4.2 Manual Verification

- [ ] Run a test compile using `TypstCompilerEngine` on `templates/cv/typst/main_example.typ` and `templates/cover-letters/typst/cover_example.typ`.
- [ ] Confirm that passing an employer brand color (e.g., `#FFCC00` vs `#1E3A8A`) produces the expected accessible tone in the compiled PDF.

---

## 5. Bookkeeping & Release

- [ ] Plan persisted at `.agents/plans/2026-12-23/050500_typst-engine-migration.md`
- [ ] Registry `.agents/plans/README.md` row updated
- [ ] Plan exposed as active conversation artifact
- [ ] Craft a single commit of all changed files
- [ ] Cut new minor release **`5.17.0`** via `mise run release 5.17.0` (updates `CHANGELOG.md`, bumps `gradle/local.versions.toml` and `gradle.properties`, tags `version/5.17.0`, and pushes branch + tag to `origin`)
