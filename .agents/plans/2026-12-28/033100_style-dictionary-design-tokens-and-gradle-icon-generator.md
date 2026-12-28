# Implementation Plan: Style Dictionary Design Tokens & Gradle Single-Source Icon Generator

**Status:** Completed  
**Date:** 2026-12-28  
**Target:** repository-wide (`design-tokens`, `docs/site`, `gradle/tools`, `frontend`, `mise`)  
**Harness:** Antigravity  
**Model:** Gemini 3.5  
**Session:** 50f43d56-a679-450a-ad9e-a3a921d0a371  

---

## 1. Executive Summary & Goals

Establish a single-source-of-truth design token and brand-icon pipeline:

1. **Tooling via `mise`**: `$PATH` currently has `rsvg-convert` (`2.63.5`) and `inkscape` via Homebrew (neither in `mise registry`), whereas `resvg` is a first-class `mise` registry tool (`aqua:linebender/resvg`, prebuilt binary for macOS & Linux). Declare both `"npm:style-dictionary"` (latest, starting from `5.5.2`) and `resvg` (latest) in `mise.toml`, ensure all `mise.toml` tools are at their latest versions (`mise outdated` / `mise upgrade --bump`), and wire `mise` tasks (`mise run tokens:build` / `mise run icons:generate`).
2. **Cross-platform design tokens (`design-tokens/`)**: Author DTCG-compliant JSON token files covering:
   - Material 3 light/dark theme tokens (replacing hand-maintained `docs/site/css/material3-tokens.css`),
   - Brand palette & gradient tokens (including the 6-stop Pride rainbow gradient),
   - All 7 `AppIconVariant` definitions (`original`, `red_on_black`, `inverted_original`, `inverted_red`, `pride_rainbow_field`, `pride_rainbow_letters`, `monotone_tintable`).
3. **Style Dictionary outputs**:
   - `docs/site/css/material3-tokens.css` (CSS custom properties for light/dark + `[data-theme]` + brand/gradient variables),
   - `design-tokens/build/brand-icons.json` (resolved structured manifest consumed by Gradle).
4. **Gradle icon-generation task (`GenerateBrandIconsTask`)**:
   - Implemented in `gradle/tools/plugins-docs` (or a dedicated `plugins-branding` / root task) with full explicit visibility & KDoc per `AGENTS.md`.
   - Reads `assets/branding/brand_icon_master.svg` + `design-tokens/build/brand-icons.json`.
   - Emits all 7 concrete SVGs, Android VectorDrawables (`ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`), and rasterizes PNGs (`512`, `1024`, `mipmap-*`, `docs/site` favicons, `.icns`, `.ico`) across all 5 KMP targets + `docs/site`.

---

## 2. Architecture & Design Principles

### How Rainbow Patterns Are Encapsulated in a Single Variable

A **paint** in both CSS and SVG can be either a solid color or a gradient, represented uniformly via a single token reference:

1. **In DTCG JSON (`design-tokens/tokens/brand.tokens.json`)**:
   The rainbow is defined once as a `$type: "gradient"` token:

   ```json
   {
     "brand": {
       "color": {
         "cream": { "$type": "color", "$value": "#FAF7F2" },
         "ink": { "$type": "color", "$value": "#1A1A1A" },
         "crimson": { "$type": "color", "$value": "#D93829" },
         "white": { "$type": "color", "$value": "#FFFFFF" }
       },
       "gradient": {
         "pride": {
           "$type": "gradient",
           "$value": {
             "angle": "135deg",
             "x1": "0%", "y1": "0%", "x2": "100%", "y2": "100%",
             "stops": [
               { "position": "0%",   "color": "#E40303" },
               { "position": "20%",  "color": "#FF8C00" },
               { "position": "40%",  "color": "#FFED00" },
               { "position": "60%",  "color": "#008026" },
               { "position": "80%",  "color": "#24408E" },
               { "position": "100%", "color": "#732982" }
             ]
           }
         }
       }
     }
   }
   ```

   Each icon variant references just **two single variables** — `background` and `foreground`:

   ```json
   "pride_rainbow_field": {
     "background": { "$value": "{brand.gradient.pride}" },
     "foreground": { "$value": "{brand.color.ink}" }
   },
   "pride_rainbow_letters": {
     "background": { "$value": "{brand.color.ink}" },
     "foreground": { "$value": "{brand.gradient.pride}" }
   }
   ```

2. **In CSS (`docs/site/css/material3-tokens.css`)**:
   A custom Style Dictionary transform converts `$type: "gradient"` into a single CSS custom property:

   ```css
   --brand-gradient-pride: linear-gradient(135deg, #E40303 0%, #FF8C00 20%, #FFED00 40%, #008026 60%, #24408E 80%, #732982 100%);
   ```

3. **In SVG (`assets/branding/brand_icon_master.svg`)**:
   SVG `fill` attributes cannot take CSS `linear-gradient(...)` directly, but they **do** accept either `#RRGGBB` or `url(#prideGrad)` as a single `<paint>` value. The master SVG uses two placeholders (`{{bg}}` and `{{fg}}`) plus an optional `{{defs}}` block. The Gradle task renders `<linearGradient id="prideGrad">` into `{{defs}}` whenever `background` or `foreground` is a gradient token, and substitutes `url(#prideGrad)` as that single paint value.

```mermaid
flowchart LR
  Tokens["design-tokens/tokens/*.json"] --> SD["style-dictionary (via mise)"]
  SD --> CSS["docs/site/css/material3-tokens.css"]
  SD --> JSON["design-tokens/build/brand-icons.json"]
  Master["assets/branding/brand_icon_master.svg"] --> Gradle[":generateBrandIcons (Gradle)"]
  JSON --> Gradle
  Gradle --> Web["Web SVGs & Favicons"]
  Gradle --> Android["Android VectorDrawables & mipmaps"]
  Gradle --> iOS["iOS AppIcon*.appiconset PNGs"]
  Gradle --> Desktop["Desktop PNG / ICNS / ICO"]
  Gradle --> Settings["Settings composeResources PNGs"]
  Gradle --> Docs["docs/site Favicons"]
```

---

## 3. Proposed Changes & Implementation Steps

### Phase 1 — `mise` & `style-dictionary` Setup

- **`[MODIFY]` `mise.toml`**: Add `"npm:style-dictionary"` (latest, starting from `5.5.2`) and `resvg` (latest, via `aqua:linebender/resvg`) under `[tools]`, and ensure all `mise.toml` tools are on their latest versions via `mise outdated` / `mise upgrade --bump`.
- **`[NEW]` `design-tokens/style-dictionary.config.mjs`**: Configure Style Dictionary v4 with:
  - Custom `gradient/css` value transform (`$type === "gradient"` -> `linear-gradient(...)`).
  - `css` platform outputting `docs/site/css/material3-tokens.css` (preserving `:root`, `@media (prefers-color-scheme: dark)`, `[data-theme="dark"]`, `[data-theme="light"]`, plus `--brand-*` tokens).
  - `json/brand-icons` platform outputting `design-tokens/build/brand-icons.json` with resolved hex colors and structured gradient stops for all 7 variants.
- **`[NEW]` `design-tokens/tokens/material3.tokens.json`**: Migrate existing Material 3 light/dark/typography/shape/elevation tokens from `docs/site/css/material3-tokens.css`.
- **`[NEW]` `design-tokens/tokens/brand.tokens.json`**: Define brand colors, the `pride` gradient, and all 7 `icon.variants.*` entries.
- **`[NEW]` `.config/mise/tasks/tokens/build.zsh`**: Runs `style-dictionary build --config design-tokens/style-dictionary.config.mjs`.

### Phase 2 — Single-Source Master SVG

- **`[NEW]` `assets/branding/brand_icon_master.svg`**: Canonical 1024×1024 AJT monogram template (with the widened A–J gap) parameterized with `{{defs}}`, `{{bg}}`, `{{fg}}`, and `{{ariaLabel}}`.

### Phase 3 — Gradle Icon Generator Task

- **`[NEW]` `gradle/tools/plugins-docs/src/main/kotlin/dev/fnc314/aijobtracker/gradletools/docs/branding/GenerateBrandIconsTask.kt`** (with explicit visibility + KDoc):
  - `@InputFile masterSvg: RegularFileProperty` (`assets/branding/brand_icon_master.svg`)
  - `@InputFile tokensJson: RegularFileProperty` (`design-tokens/build/brand-icons.json`)
  - `@OutputDirectory` / target output paths for:
    - `frontend/apps/web/src/webMain/resources/icons/*.svg` (all 7 variants)
    - `frontend/features/settings/ui/src/commonMain/composeResources/drawable/app_icon_*.png`
    - `frontend/apps/desktop/src/jvmMain/resources/icons/{icon.png,icon.icns,icon.ico,app_icon_*.png}`
    - `frontend/apps/ios/iosApp/Assets.xcassets/AppIcon*.appiconset/*.png`
    - `frontend/apps/android/src/main/res/{drawable-nodpi/ic_launcher_*.png,mipmap-*/ic_launcher.png,drawable-v24/ic_launcher_foreground.xml,drawable/ic_launcher_monochrome.xml}`
    - `docs/site/{favicon*,android-chrome*,apple-touch-icon.png}` and `assets/branding/brand_icon.svg`
  - Uses `resvg` (installed via `mise`) for crisp SVG→PNG rasterization and pure-Kotlin `.icns`/`.ico` packing (no Apache Batik, Homebrew, or macOS `iconutil` dependency).
- **`[MODIFY]` `build.gradle.kts`**: Register `:generateBrandIcons` task (and wire optional dependency on `tokens:build` via `mise` or a `buildDesignTokens` `Exec` task).
- **`[NEW]` `.config/mise/tasks/icons/generate.zsh`**: Runs `mise run tokens:build && ./gradlew :generateBrandIcons`.

### Phase 4 — Verification & Docs Integration

- Verify `docs/site/css/material3-tokens.css` diff is semantically equivalent to the previous hand-written file plus the new `--brand-*` tokens.
- Verify `./gradlew :buildDocsSite -PsiteOutput=build/gh-pages -PsiteDomain=ai-job-tracker.fnc314.dev` succeeds.
- Verify `./gradlew :generateBrandIcons` is idempotent and produces valid SVGs/PNGs/VectorDrawables.
- Run `mise run detekt`, `mise run konsist`, and frontend compile checks.

---

### Phase 5 — Latest Version Audit (`mise.toml` & `gradle/libs.versions.toml`)

- Run `mise outdated` / `mise upgrade --bump` so all tools in `mise.toml` (including `npm:style-dictionary`) are at their latest versions.
- Audit all dependency and plugin versions in `gradle/libs.versions.toml` and update outdated entries (plus any newly added dependencies like Apache Batik) to their latest compatible versions.
- Re-run full Gradle builds, unit tests, `mise run detekt`, and `mise run konsist` to verify compatibility.

---

## 4. Verification Plan & Testing Checklist

- [x] `mise install` verifies latest `"npm:style-dictionary"` and `resvg` cleanly
- [x] `mise run tokens:build` generates `docs/site/css/material3-tokens.css` and `design-tokens/build/brand-icons.json`
- [x] `./gradlew :generateBrandIcons` succeeds and is up-to-date on a second run
- [x] `./gradlew :buildDocsSite -PsiteOutput=build/gh-pages -PsiteDomain=ai-job-tracker.fnc314.dev` passes with zero broken links
- [x] `gradle/libs.versions.toml` audited and updated to latest compatible versions
- [x] `mise run detekt` and `mise run konsist` pass (verifying explicit visibility & KDoc on `GenerateBrandIconsTask`)
- [x] `./gradlew -p frontend :features:settings:ui:jvmTest :apps:android:assembleDebug :apps:desktop:compileKotlin :apps:web:compileKotlinJs` pass

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-28/033100_style-dictionary-design-tokens-and-gradle-icon-generator.md`
- [x] Registry `.agents/plans/README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Cut a new minor release via `mise run release 6.5.0` (bumps version, updates `CHANGELOG.md`, tags `version/6.5.0`, and pushes branch + tag to `origin`)
