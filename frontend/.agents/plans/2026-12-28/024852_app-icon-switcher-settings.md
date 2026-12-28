# Implementation Plan: App-Icon Switcher in Settings Across All Build Targets

**Status:** Completed  
**Date:** 2026-12-28 (Completed 2026-12-28)  
**Target:** `frontend`  
**Harness:** Antigravity  
**Model:** Gemini Neon (Low)  
**Session:** 50f43d56-a679-450a-ad9e-a3a921d0a371  

---

## 1. Executive Summary & Goals

Expand `frontend/features/settings` to include an **App Icon** switcher across all 5 KMP build targets (Android, iOS, Desktop JVM, Web JS, and Web WasmJS), persisted in `AppSettings`. All **7** interlocking serif **AJT** monogram icon variants are always available on every platform, including **two Pride variants**:

| Enum Value | Asset Variant | Description |
| :--- | :--- | :--- |
| `ORIGINAL` *(default)* | `01-original` | Charcoal on Warm Ivory |
| `RED_ON_BLACK` | `02-red-on-black` | Red on Black |
| `INVERTED_ORIGINAL` | `03-inverted-original` | Warm Ivory on Charcoal |
| `INVERTED_RED` | `04-inverted-red` | Inverted Red |
| `PRIDE_RAINBOW_FIELD` | `05-pride-rainbow` | Rainbow field background with blocked-out/solid monogram letters |
| `PRIDE_RAINBOW_LETTERS` | `07-pride-rainbow-letters` | Solid charcoal (`#1A1A1A`) background with rainbow-gradient monogram letters (derived from canonical AJT SVG paths) |
| `MONOTONE_TINTABLE` | `06-monotone-tintable` | Monotone Tintable |

---

## 2. Architecture & Design Principles

- **Always Available**: All 7 icon variants are unconditionally available across Android, iOS, Desktop JVM, Web JS, and Web WasmJS.
- **Homescreen Preview Window**: `AppIconSettingsCard` includes a live **Homescreen Preview** window showing the currently selected icon inside a rounded launcher mask with the `"AI Job Tracker"` app label over a subtle wallpaper backdrop, so there is zero confusion when switching icons.
- **MVI & Multiplatform Abstraction**: `SettingsViewModel` persists `AppIconVariant` via `UpdateSettingsUseCase` and delegates native icon switching to an `expect object AppIconSwitcher` with `actual` implementations per target.
- **Design System Compliance**: All UI dimensions use `MaterialTheme.spacing.*` and `MaterialTheme.componentSizes.*` tokens (zero hardcoded `dp` literals), with explicit visibility modifiers and KDoc on all non-private declarations.

---

## 3. Proposed Changes & Implementation Steps

### Component 1: Shared Domain & Persistence (`frontend/core/data`)

- **[MODIFY]** `AppSettings.kt`: Add `@Serializable public enum class AppIconVariant` (all 7 variants above) and `public val appIconVariant: AppIconVariant = AppIconVariant.ORIGINAL`.
- **[MODIFY]** `PlatformCapabilities.kt` (+ 5 `actual` files): Add `public val supportsAppIconSwitching: Boolean` (`true` across Android, iOS, JVM, JS, and WasmJS).

### Component 2: Platform Icon Switcher Abstraction (`frontend/features/settings/ui`)

- **[NEW]** `AppIconSwitcher.kt` (`commonMain`): `public expect object AppIconSwitcher { public fun applyIcon(variant: AppIconVariant) }`
- **[NEW]** `AppIconSwitcher.android.kt` (`androidMain`): `PackageManager.setComponentEnabledSetting` with `DONT_KILL_APP` across 7 `activity-alias` entries.
- **[NEW]** `AppIconSwitcher.ios.kt` (`iosMain`): `UIApplication.sharedApplication.setAlternateIconName(...)` (`null` for `ORIGINAL`, or alternate `.appiconset` name for the other 6).
- **[NEW]** `AppIconSwitcher.jvm.kt` (`jvmMain`): `java.awt.Taskbar.getTaskbar().iconImage` with bundled 512px PNG.
- **[NEW]** `AppIconSwitcher.js.kt` & `AppIconSwitcher.wasmJs.kt`: Update `<link rel="icon" type="image/svg+xml">` `href` in `document.head` to `icons/<variant>.svg`.

### Component 3: Settings MVI State, Intent, ViewModel & UI (`frontend/features/settings/ui`)

- **[MODIFY]** `SettingsUiIntent.kt`: Add `ChangeAppIcon(variant: AppIconVariant)` and `appIconVariant` / `supportsAppIconSwitching` on `SettingsUiModel`.
- **[MODIFY]** `SettingsViewModel.kt`: Persist `appIconVariant` via `UpdateSettingsUseCase` and call `AppIconSwitcher.applyIcon(intent.variant)`.
- **[NEW]** `AppIconSettingsCard.kt`: Material 3 card with the **Homescreen Preview** window at the top and a 7-item selectable icon grid below using `MaterialTheme.spacing.*` / `MaterialTheme.componentSizes.*` tokens.
- **[MODIFY]** `SettingsScreen.kt`: Wire `AppIconSettingsCard` into the Appearance section when `model.supportsAppIconSwitching` is true.

### Component 4: Per-Target Native Assets & Configuration

- **Android (`frontend/apps/android/`)**: Per-variant adaptive icon resources (including `PRIDE_RAINBOW_FIELD` and `PRIDE_RAINBOW_LETTERS`) + 7 `<activity-alias>` entries in `AndroidManifest.xml`.
- **iOS (`frontend/apps/ios/`)**: 6 alternate `.appiconset` folders in `Assets.xcassets/` + `ASSETCATALOG_COMPILER_INCLUDE_ALL_APPICON_ASSETS = YES` in `project.pbxproj`.
- **Desktop (`frontend/apps/desktop/`)**: Bundle 7 `512×512` PNGs in `src/jvmMain/resources/icons/` and observe `AppSettings.appIconVariant` in `Main.kt` for `Window(icon = ...)` and `Taskbar`.
- **Web (`frontend/apps/web/`)**: Bundle 7 SVGs in `src/webMain/resources/icons/<variant>.svg` and apply the persisted icon on startup.

---

## 4. Verification Plan & Testing Checklist

1. **Unit Tests**: `./gradlew -p frontend :features:settings:data:allTests :features:settings:ui:jvmTest`
2. **Multi-Target Compilation**:
   - `./gradlew -p frontend :apps:android:assembleDebug`
   - `./gradlew -p frontend :apps:desktop:compileKotlin`
   - `./gradlew -p frontend :apps:web:compileKotlinJs :apps:web:compileKotlinWasmJs`
3. **Static Analysis**: `mise run detekt && mise run konsist`

---

## 5. Bookkeeping

- [x] Plan persisted at `frontend/.agents/plans/2026-12-28/024852_app-icon-switcher-settings.md` (kebab-case title)
- [x] Registry `README.md` row added / status synchronized
- [x] Craft a single commit of all changed files
- [x] Stage changed files and craft a commit message based on the name of this file
- [x] Push `git push origin main`
- [x] Cut minor release via `mise run release --minor`
