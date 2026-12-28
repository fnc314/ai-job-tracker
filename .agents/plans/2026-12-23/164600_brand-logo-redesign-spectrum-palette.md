# Implementation Plan: Brand Logo Redesign (Interlocking Serif AJT Monogram)

**Status:** Completed  
**Date:** 2026-12-23 (Completed 2026-12-28)  
**Target:** repository-wide (`assets/branding/`, `docs/site/`, `frontend/core/design-system/`, `frontend/apps/{android,ios,desktop,web}/`)  
**Harness:** Antigravity  
**Model:** Gemini Neon (Low)  
**Session:** 55471618-f199-4273-a3f3-86c0116e83ff  

---

## 1. Executive Summary & Finalized Brand Mark

Distributed the finalized **interlocking serif "AJT" monogram** brand bundle from `assets/branding/ai-job-tracker-brand-assets.zip` across the repository, documentation site, Compose Multiplatform design system, and all native/web/desktop applications.

- **Primary Mark**: `01-original` — warm ivory/cream (`#FAF7F2`) and charcoal (`#1A1A1A`) interlocking serif AJT monogram.
- **Android (Adaptive + Material You Monochrome)**: `108dp` VectorDrawable canvas (`viewportWidth="1024"`, `viewportHeight="1024"`) with geometry scaled at `0.68` inside the safe zone, `#1A1A1A` adaptive background, `#FAF7F2` foreground, and `#FFFFFF` single-color monochrome silhouette, plus `mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png`.
- **iOS 18+ (Light, Dark, Tinted)**: Full-bleed `1024×1024` `AppIcon-1024x1024-{light,dark,tinted}.png` in `AppIcon.appiconset/` with updated `Contents.json`.
- **macOS & Desktop**: `icon.icns` (generated via `sips` + `iconutil` from `AppIcon-1024x1024-light.png`), `icon.ico`, and `icon.png` wired into `compose.desktop.application.nativeDistributions` (`macOS`, `windows`, `linux`).
- **Web & Docs (`https://ai-job-tracker.fnc314.dev`)**: Multi-size `favicon.ico`, `favicon.svg`, `favicon-{16x16,32x32}.png`, `android-chrome-{192x192,512x512,maskable-512x512}.png`, `apple-touch-icon.png`, and `site.webmanifest`.

---

## 2. Distributed Changes

### Component 1: Canonical Brand SVGs & Design System

- **[MODIFY]** `assets/branding/brand_icon.svg` (`svg/01-original.svg`)
- **[MODIFY]** `assets/branding/brand_logo.svg` (`svg/01-original.svg`)
- **[MODIFY]** `frontend/core/design-system/src/commonMain/resources/drawable/brand_icon_1024.svg`
- **[MODIFY]** `frontend/core/design-system/src/commonMain/resources/drawable/brand_logo.svg`

### Component 2: Documentation Site (`docs/site/`)

- **[MODIFY/ADD]** `docs/site/{favicon.ico,favicon.svg,favicon-16x16.png,favicon-32x32.png,android-chrome-192x192.png,android-chrome-512x512.png,android-chrome-maskable-512x512.png,apple-touch-icon.png,site.webmanifest}`
- **[MODIFY]** `docs/site/templates/landing.html` — added `apple-touch-icon` and `manifest` links in `<head>`.

### Component 3: Web App (`frontend/apps/web/src/webMain/resources/`)

- **[MODIFY/ADD]** `frontend/apps/web/src/webMain/resources/{favicon.ico,favicon.svg,favicon-16x16.png,favicon-32x32.png,android-chrome-192x192.png,android-chrome-512x512.png,android-chrome-maskable-512x512.png,apple-touch-icon.png,site.webmanifest}`
- **[MODIFY]** `frontend/apps/web/src/webMain/resources/index.html` — added `<link rel="manifest" href="site.webmanifest">` in `<head>`.

### Component 4: Native Mobile & Desktop App Icons

- **[MODIFY/ADD]** Android (`frontend/apps/android/src/main/res/`):
  - `mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png`
  - `drawable/ic_launcher_background.xml` (`#1A1A1A`)
  - `drawable-v24/ic_launcher_foreground.xml` (`#FAF7F2` AJT monogram)
  - `drawable/ic_launcher_monochrome.xml` (`#FFFFFF` AJT monogram)
- **[MODIFY/ADD]** iOS (`frontend/apps/ios/iosApp/Assets.xcassets/AppIcon.appiconset/`):
  - `AppIcon-1024x1024-light.png`, `AppIcon-1024x1024-dark.png`, `AppIcon-1024x1024-tinted.png`
  - `Contents.json`
- **[MODIFY/ADD]** Desktop (`frontend/apps/desktop/`):
  - `src/jvmMain/resources/icons/{icon.icns,icon.ico,icon.png}`
  - `build.gradle.kts` (`nativeDistributions` `macOS`, `windows`, `linux` `iconFile`)

---

## 3. Verification

```zsh
./gradlew :buildDocsSite -PsiteOutput=build/gh-pages -PsiteDomain=ai-job-tracker.fnc314.dev
./gradlew -p frontend :apps:android:assembleDebug
./gradlew -p frontend :apps:desktop:compileKotlin
```

---

## 4. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-23/164600_brand-logo-redesign-spectrum-palette.md`
- [x] Registry `README.md` row synchronized (`Completed`)
- [x] Brand assets distributed across docs, design-system, web, Android, iOS, and Desktop
