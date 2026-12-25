# Implementation Plan: Brand Logo Redesign (Original 3-Color Spectrum Palette)

**Status:** Draft / Proposed  
**Date:** 2026-12-23  
**Target:** repository-wide (`assets/branding/`, `docs/site/`, `frontend/core/design-system/`, `frontend/apps/{android,ios,desktop,web}/`)  
**Harness:** Antigravity  
**Model:** Gemini Neon (Low)  
**Session:** 55471618-f199-4273-a3f3-86c0116e83ff  

---

## 1. Executive Summary & Goals

Replace the existing repository logo and cross-platform app icons with a crisp, original mark anchored on the **default Typst documentation brand color** (`prominent: #1E3A8A` in `templates/typst/tokens.typ`) and expanded using **Material Design 3 Expressive (`SchemeExpressive`)** HCT hue-rotation formulae:

| M3 Expressive Role | Hex | HCT Derivation & Usage |
| :--- | :--- | :--- |
| **Primary (Anchor — Typst `prominent`)** | `#1E3A8A` | Seed hue `H ≈ 265°` (Deep Royal Navy); Dark mode tone `T80`: `#B4C5FF` |
| **Secondary (Expressive Rotation)** | `#D9465F` | M3 Expressive warm hue rotation (`H ≈ 350°`, Vibrant Rose-Coral); Dark mode `T80`: `#FFB2BC` |
| **Tertiary (Expressive Complementary)** | `#009E8E` | M3 Expressive cool complementary rotation (`H ≈ 175°`, Expressive Teal); Dark mode `T80`: `#5CE5D4` |
| **Neutral Surface (Typst `text-strong`)** | `#111827` / `#FFFFFF` | Dark icon/card surface (`#111827`) and light adaptive background (`#FFFFFF`) |

### Modern OS & Multi-Size Icon Principles

- **Android (Adaptive + Material You Monochrome)**: `108dp` canvas with all geometry inside the `72dp` safe zone, plus a clean single-path `ic_launcher_monochrome.xml` silhouette so Material You themed icons tint cleanly.
- **iOS 18+ (Light, Dark, Tinted)**: Full-bleed `1024×1024` square `AppIcon.appiconset` (no baked-in squircle) with dedicated **Light**, **Dark** (deep slate `#111827` surface), and **Tinted** (monochrome mask) variants.
- **macOS & Desktop**: Rounded-squircle `icon.icns` (16px–1024px @1x/@2x) and `icon.ico` in `frontend/apps/desktop/src/jvmMain/resources/icons/`.
- **Web & Docs (`https://ai-job-tracker.fnc314.dev`)**: Multi-size `favicon.ico` (16/32/48px) and `favicon.svg` with bold strokes and zero thin hairlines so 16×16px browser tabs stay sharp.
- **In-App Clickable References**: Clean `brand_icon_1024.svg` and `brand_logo.svg` in `frontend/core/design-system` that remain legible at 16–24dp inline sizes.

---

## 2. Evolved Modular Briefcase Options (User Selection Required)

> [!IMPORTANT]
> Please review the 3 transparent-background Modular Briefcase evolutions (**B1**, **B2**, **B3**) plus the Light / Dark (M3 T80) / Monochrome-Tintable OS sheet (**B4**) and reply with your favorite (**B1**, **B2**, or **B3**) to roll out across all platforms.

- **Option B1 — Spark Clasp (Transparent)**: Pure transparent cutout around the Teal 4-point AI sparkle clasp — masks cleanly onto any OS background, scales best down to 16×16px favicons.
- **Option B2 — Geometric "AI" Monogram Cutout (Transparent)**: Bold geometric `AI` knocked out of the Navy body with a subtle AI sparkle on the Rose-Coral flap.
- **Option B3 — Teal "AI" Pill Clasp (Transparent)**: Rounded Teal pill clasp with transparent `AI` lettering bridging the Rose-Coral flap and Navy body.
- **B4 — Light / Dark / Monochrome-Tintable Sheet**: Shows how the Modular Briefcase adapts across Light (`#FFFFFF`), Dark (`#111827` with M3 Expressive `T80` tones `#B4C5FF`, `#FFB2BC`, `#5CE5D4`), and single-color Monochrome/Tintable OS icons (Android Material You & iOS 18 Tinted).

---

## 3. Proposed Changes & Implementation Steps (After Selection)

### Component 1: Canonical Brand SVGs

- **[MODIFY]** `assets/branding/brand_icon.svg` — square icon mark (no text)
- **[MODIFY]** `assets/branding/brand_logo.svg` — horizontal lockup (icon + `AI Job Tracker` wordmark)

### Component 2: Documentation Site & Web Favicons (`ai-job-tracker.fnc314.dev`)

- **[MODIFY]** `docs/site/favicon.svg` & `docs/site/favicon.ico` (multi-size 16/32/48px ICO)
- **[MODIFY]** `frontend/apps/web/src/webMain/resources/favicon.svg` & `favicon.ico`

### Component 3: Compose Multiplatform Design System (In-App Clickable References)

- **[MODIFY]** `frontend/core/design-system/src/commonMain/resources/drawable/brand_icon_1024.svg`
- **[MODIFY]** `frontend/core/design-system/src/commonMain/resources/drawable/brand_logo.svg`

### Component 4: Native Mobile & Desktop App Icons

- **[MODIFY]** Android Adaptive & Monochrome (`frontend/apps/android/src/main/res/`):
  - `drawable-v24/ic_launcher_foreground.xml` (108dp canvas / 72dp safe zone)
  - `drawable/ic_launcher_background.xml` (`#FFFFFF`)
  - `drawable/ic_launcher_monochrome.xml` (single-color Material You tintable silhouette)
- **[MODIFY]** iOS 18+ AppIcon (`frontend/apps/ios/iosApp/Assets.xcassets/AppIcon.appiconset/`):
  - Light (`1024×1024`), Dark (`1024×1024` on `#111827`), and Tinted (`1024×1024` monochrome) PNGs + updated `Contents.json`.
- **[MODIFY]** macOS / Desktop (`frontend/apps/desktop/src/jvmMain/resources/icons/`):
  - `icon.icns` (via `iconutil`) and `icon.ico` (multi-size 16/32/48/256px).

---

## 4. Verification Plan & Testing Checklist

1. **Multi-Size & Tintable Check**: Inspect rendered 16px, 48px, 1024px, Dark, and Monochrome/Tinted variants.
2. **Build & Docs Site Verification**:

   ```zsh
   ./gradlew :buildDocsSite -PsiteOutput=build/gh-pages -PsiteDomain=ai-job-tracker.fnc314.dev
   ./gradlew -p frontend :apps:android:assembleDebug
   ```

3. **Static Analysis**:

   ```zsh
   mise run lint
   ```

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-23/164600_brand-logo-redesign-spectrum-palette.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [ ] Craft a single commit of all changed files
- [ ] Stage changed files and craft a commit message based on the name of this file
- [ ] Push `git push origin main`
